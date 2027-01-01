#!/system/bin/sh

set -e

# WebUI and root managers may launch this script with a restrictive umask.
# Overlay directories must remain searchable by Android system services.
umask 022

MODDIR="${MODDIR:-${0%/*}}"
CONFIG_FILE="${MODDIR}/config.prop"
OLD_MODDIR="${OLD_MODDIR:-$MODDIR}"

if [ ! -f "$CONFIG_FILE" ]; then
	echo "Error: config.prop not found at $CONFIG_FILE" >&2
	exit 1
fi

# Load configuration
. "$CONFIG_FILE"

# Validate device-specific payload before changing the assembled module.
model="$(getprop ro.product.model | tr '[:lower:]' '[:upper:]')"
[ "$model" = "LENOVO TB-J606F" ] && model="TBJ606F"
zui_version="$(getprop ro.com.zui.version)"
major_version="${zui_version%%.*}"
region="$(getprop ro.config.lgsi.region | tr '[:lower:]' '[:upper:]')"
for feature in "$zui_block_promotions" "$zui_korean_patch" "$zui_google_play" "$zui_debloat_apps" "$zui_keyboard_mapping" "$zui_pen_service" "$zui_gps_feature"; do
    if [ "$feature" = Y ]; then
        case "$model:$major_version" in TB371FC:15|TB371FC:16|TB371FC:17|TB320FC:15|TB320FC:16|TB320FC:17) ;; *) echo "Unsupported ZUI device: $model / $zui_version" >&2; exit 1 ;; esac
        break
    fi
done
if [ "${zui_korean_patch}" = Y ]; then
    if [ "$model" != TB371FC ] || [ "$region" != PRC ] || [ "$major_version" != 16 ] || [ ! -d "$MODDIR/files/stonecold-zui-kr/$major_version" ]; then
        echo "Unsupported Korean patch: model=$model region=$region ZUI=$zui_version (requires TB371FC PRC ZUI 16)" >&2
        exit 1
    fi
fi

# Detect root environment
environment=""
if [ -e "/data/adb/magisk/magiskinit" ]; then
	environment="magisk"
elif [ -e "/data/adb/ksu/bin/ksud" ]; then
	environment="kernelsu"
elif [ -e "/data/adb/ap/bin/apd" ]; then
	environment="apatch"
else
	environment="magisk"
fi

# Build separately: a failed apply must leave the previous module intact.
stage="${MODDIR}/.apply-stage.$$"
trap 'rm -rf "$stage"' EXIT HUP INT TERM
mkdir -p "$stage/system"
system_path="$stage/system"
system_ext_path="$system_path/system_ext"
product_path="$system_path/product"
vendor_path="$system_path/vendor"
prop_file="$stage/system.prop"
: > "$prop_file"

# Magisk hides a directory with .replace and a single file with an empty file.
# OverlayFS/NoMount consume the conventional character-device whiteout (c 0 0).
module_relative_path() {
    source_path="$1"
    case "$source_path" in
        /system/*) relative="${source_path#/system/}" ;;
        /product/*|/vendor/*|/system_ext/*) relative="${source_path#/}" ;;
        *) return 1 ;;
    esac
}

previously_hidden() {
    module_relative_path "$1" || return 1
    previous="$OLD_MODDIR/system/$relative"
    [ -c "$previous" ] || [ -f "$previous/.replace" ] || [ -f "$previous" ]
}

hide_system_path() {
    module_relative_path "$1" || { echo "Skipping non-system package path: $1" >&2; return 0; }
    target="$system_path/$relative"
    [ ! -e "$target" ] || return 0
    mkdir -p "${target%/*}"
    if [ "$environment" = magisk ]; then
        if [ -d "$source_path" ] || [ -f "$OLD_MODDIR/system/$relative/.replace" ]; then mkdir -p "$target"; : > "$target/.replace"
        else : > "$target"; fi
    else
        mknod "$target" c 0 0
    fi
}

index_preinstall_apks() {
    local abi sdk arch api aapt root apk pkg
    : > "$stage/preinstall-index"
    abi="$(getprop ro.product.cpu.abi)"
    case "$abi" in x86_64*) arch=x86_64 ;; arm64*) arch=arm64 ;; *) arch= ;; esac
    sdk="$(getprop ro.build.version.sdk)"
    if [ "${sdk:-0}" -ge 35 ] 2>/dev/null; then api=35
    elif [ "${sdk:-0}" -ge 33 ] 2>/dev/null; then api=33
    elif [ "${sdk:-0}" -ge 29 ] 2>/dev/null; then api=29
    else api=26; fi
    aapt="$MODDIR/files/stonecold-aapt/$arch/$api/aapt"
    if [ ! -x "$aapt" ]; then aapt="$(command -v aapt || true)"; fi
    if [ -z "$aapt" ] || [ ! -x "$aapt" ]; then
        echo "Cannot inspect ROM preinstall APKs: aapt unavailable" >&2
        return 0
    fi
    for root in /system/preinstall /product/preinstall /system_ext/preinstall /vendor/preinstall; do
        [ -d "$root" ] || continue
        find "$root" -type f -name '*.apk' | while IFS= read -r apk; do
            pkg="$("$aapt" dump badging "$apk" 2>/dev/null | sed -n "s/^package: name='\([^']*\)'.*/\1/p" | head -n 1)"
            [ -z "$pkg" ] || printf '%s\t%s\n' "$pkg" "$apk" >> "$stage/preinstall-index"
        done
    done
}

hide_packages() {
    for pkg in "$@"; do
        pm_paths="$(pm path "$pkg" 2>/dev/null || true)"
        paths="$(printf '%s\n' "$pm_paths" | awk '/^package:\/(system|product|vendor|system_ext)\//')"
        if [ -z "$paths" ] && [ -f "$OLD_MODDIR/debloat-paths" ]; then
            paths="$(awk -F '\t' -v pkg="$pkg" '$1 == pkg { print "package:" $2 }' "$OLD_MODDIR/debloat-paths")"
        fi
        if [ -z "$paths" ]; then
            paths="$(dumpsys package "$pkg" 2>/dev/null | awk -v pkg="$pkg" '
                /^[[:space:]]*Package \[/ { wanted = index($0, "Package [" pkg "]") > 0; next }
                wanted && /^[[:space:]]*codePath=\/(system|product|vendor|system_ext)\// {
                    sub(/^[[:space:]]*codePath=/, ""); print "package:" $0; wanted=0
                }
            ')"
        fi
        preinstall_paths=""
        if [ -f "$stage/preinstall-index" ]; then
            preinstall_paths="$(awk -F '\t' -v pkg="$pkg" '$1 == pkg { print "package:" $2 }' "$stage/preinstall-index")"
        fi
        paths="$(printf '%s\n%s\n' "$paths" "$preinstall_paths" | awk 'NF && !seen[$0]++')"
        if [ -z "$paths" ]; then
            case "$pm_paths" in *package:/data/app/*) echo "No ROM copy found for $pkg; leaving installed app untouched" ;; esac
            continue
        fi
        echo "$paths" | while IFS= read -r line; do
            path="${line#package:}"
            case "$path" in /system/*|/product/*|/vendor/*|/system_ext/*) printf '%s\t%s\n' "$pkg" "$path" >> "$stage/debloat-paths"; hide_system_path "$path" ;; *) echo "Skipping non-system package: $pkg ($path)" >&2 ;; esac
        done
    done
}

# ZUI 1. Korean Patch
if [ "${zui_korean_patch}" = "Y" ]; then
	echo "[+] Applying ZUI Korean Patch..."
	cat "${MODDIR}/files/stonecold-zui-kr/system.prop" >> "${prop_file}"
	echo "" >> "${prop_file}"
    rro_dir="${MODDIR}/files/stonecold-zui-kr/${major_version}"
	if [ -d "$rro_dir" ]; then
		mkdir -p "${product_path}/overlay"
		for rro in "$rro_dir"/*.apk
		do
			[ -e "${rro}" ] || continue
			bn="$(basename "${rro}")"
			to_name="StoneColdOverlay${bn%.apk}.apk"
			[ "${bn}" = "framework-res.apk" ] && to_name="StoneColdOverlayFrameworkRes.apk"
			cp -a "${rro}" "${product_path}/overlay/${to_name}"
		done
	fi
fi

# ZUI 2. Google Play Activation
if [ "${zui_google_play}" = "Y" ]; then
	echo "[+] Applying ZUI Google Play Activation..."

    if [ -e /product/priv-app/GooglePlayServicesUpdater ]; then
        hide_system_path /product/priv-app/GooglePlayServicesUpdater
    fi
	cp -a "${MODDIR}/files/stonecold-playstore/com.android.vending.apk" /sdcard/Phonesky.apk 2>/dev/null || true
	mkdir -p "${product_path}/etc/permissions"
	cp -a "${MODDIR}/files/stonecold-playstore/services.cn.google.xml" "${product_path}/etc/permissions/"
fi

# ZUI 3. Disable/Uninstall Unused Apps
if [ "${zui_debloat_apps}" = "Y" ]; then
	echo "[+] Applying ZUI Debloat Apps..."
	index_preinstall_apks
	cat "${MODDIR}/files/stonecold-debloat/system.prop" >> "${prop_file}"
	echo "" >> "${prop_file}"
	pkgs3="cn.wps.moffice_eng com.baidu.netdisk com.google.android.apps.books com.google.android.apps.youtube.kids com.google.android.play.games com.lenovo.club.app com.lenovo.hyperengine com.lenovo.menu_assistant com.motorola.mobiledesktop com.myscript.calculator.lenovo com.myscript.nebo.lenovo com.newskyer.draw com.qiyi.video.pad com.sina.weibo com.smile.gifmaker com.sohu.inputmethod.sogou.oem com.tencent.qqmusic com.zui.calculator com.zui.calendar com.zui.calendar.overlay.avengers com.zui.calendar.overlay.blue com.zui.calendar.overlay.golden com.zui.calendar.overlay.grace com.zui.calendar.overlay.mains com.zui.calendar.overlay.mostbeautiful com.zui.calendar.overlay.paintingr com.zui.calendar.overlay.pink com.zui.calendar.overlay.superhero com.zui.recorder com.zui.weather io.moreless.tide net.huanci.hsjpro"

	pkgs=""
	case "${model}" in
		"TB320FC") pkgs="com.android.dreams.phototable com.google.android.apps.nbu.files com.google.android.calendar com.google.android.contacts com.google.android.accessibility.switchaccess com.google.android.gm com.google.android.apps.tachyon com.lenovo.weathercenter com.google.android.apps.youtube.kids com.lenovo.hec.lenovoextend com.google.android.apps.mediahome.launcher com.google.android.partnersetup com.google.android.videos com.google.android.feedback com.google.android.apps.maps com.google.android.apps.docs com.tblenovo.center com.google.android.apps.safetyhub com.lenovo.rt com.google.android.apps.messaging com.google.android.apps.kids.home com.motorola.mobiledesktop" ;;
		"TB371FC") pkgs="com.lenovo.lsf.device com.lenovo.leos.cloud.sync com.zui.udevice com.tblenovo.lenovowhatsnew com.zui.clone com.zui.contacts com.zui.engine com.google.android.partnersetup com.lenovo.browser.hd com.lenovo.lfh.tianjiao.tablet com.lenovo.lsf com.baidu.map.location com.zui.filemanager com.lenovo.leos.appstore com.lenovo.levoice.caption com.motorola.readyforsignature.app com.zui.xlog android.autoinstalls.config.Lenovo.tablet com.lenovo.levoice_agent com.lenovo.levoice.trigger com.lenovo.ue.device com.zui.SecretCode" ;;
	esac
    hide_packages $pkgs3 $pkgs
fi

# ZUI 4. Keyboard Mapping Change
if [ "${zui_keyboard_mapping}" = "Y" ]; then
	echo "[+] Applying ZUI Keyboard Mapping Change..."
	mkdir -p "${system_path}/usr/keylayout"
	cp -a "${MODDIR}/files/stonecold-keylayout/Vendor_17ef_Product_6175.kl" "${system_path}/usr/keylayout/Vendor_17ef_Product_6175.kl"
fi

# ZUI 5. Pen Service Activation
# ZUI GPS Feature XML Overlay
if [ "${zui_gps_feature}" = "Y" ]; then
	echo "[+] Applying ZUI GPS Feature XML..."
	mkdir -p "${system_path}/etc/permissions"
	cat << 'EOF' > "${system_path}/etc/permissions/android.hardware.location.gps.xml"
<?xml version="1.0" encoding="utf-8"?>
<permissions>
    <feature name="android.hardware.location" />
    <feature name="android.hardware.location.gps" />
</permissions>
EOF
	chmod 644 "${system_path}/etc/permissions/android.hardware.location.gps.xml"
fi

if [ "${zui_pen_service}" = "Y" ]; then
	echo "[+] Applying ZUI Pen Service Activation..."
	cat "${MODDIR}/files/stonecold-penservice/system.prop" >> "${prop_file}"
	echo "" >> "${prop_file}"
fi

# Match each existing destination's metadata instead of applying one label to
# every partition. New files use their destination directory's ownership and
# label, with ordinary data files non-executable and tools executable.
stat_bin="/system/bin/stat"
[ -x "$stat_bin" ] || stat_bin="stat"
chcon_bin="/system/bin/chcon"
[ -x "$chcon_bin" ] || chcon_bin="chcon"
find "$system_path" \( -type d -o -type f \) | while IFS= read -r item; do
    rel="${item#"$system_path"}"
    case "$rel" in
        /product|/product/*|/vendor|/vendor/*|/system_ext|/system_ext/*) destination="$rel" ;;
        *) destination="/system${rel}" ;;
    esac
    case "$item" in */.replace) continue ;; esac
    ref="$destination"
    if [ ! -e "$ref" ]; then
        ref="${ref%/*}"
        while [ ! -e "$ref" ] && [ -n "$ref" ]; do ref="${ref%/*}"; done
        [ -n "$ref" ] || { echo "No metadata reference for $destination" >&2; exit 1; }
        new=Y
    else
        new=N
    fi
    metadata="$("$stat_bin" -L -c '%a %u %g %C' "$ref")" || exit 1
    set -- $metadata
    [ "$#" -eq 4 ] || { echo "Invalid metadata for $ref" >&2; exit 1; }
    mode="$1"; owner="$2"; group="$3"; context="$4"
    if [ "$new" = Y ] && [ -d "$item" ]; then
        mode=755
    elif [ "$new" = Y ] && [ -f "$item" ]; then
        case "$destination" in /system/bin/*|/system_ext/bin/*|/product/bin/*|/vendor/bin/*)
            case "$destination" in *.jar|*.xml|*.apk|*.zip|*.so) mode=644 ;; *) mode=755 ;; esac ;;
            *) mode=644 ;;
        esac
        owner=0
        group=0
    fi
    # JAR archives must remain non-executable even when a previously mounted
    # copy inherited executable permissions from the module installer.
    if [ -f "$item" ]; then
        case "$item" in *.jar) mode=644 ;; esac
    fi
    chown "$owner:$group" "$item"
    chmod "$mode" "$item"
    case "$context" in
        *:*:*:*) "$chcon_bin" "$context" "$item" ;;
    esac
done

# Commit only after the staged tree was assembled successfully.
rm -rf "$MODDIR/.system-previous"
[ ! -e "$MODDIR/system" ] || mv "$MODDIR/system" "$MODDIR/.system-previous"
if ! mv "$system_path" "$MODDIR/system"; then
    [ ! -e "$MODDIR/.system-previous" ] || mv "$MODDIR/.system-previous" "$MODDIR/system"
    exit 1
fi
mv "$prop_file" "$MODDIR/system.prop"
if [ -f "$stage/debloat-paths" ]; then mv "$stage/debloat-paths" "$MODDIR/debloat-paths"; else rm -f "$MODDIR/debloat-paths"; fi
rm -rf "$MODDIR/.system-previous"
echo "Done. Please reboot to apply all changes."
