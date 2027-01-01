#!/system/bin/sh
# State is kept outside the module directory so upgrades do not discard it.
STATE_DIR=/data/adb/zuitweak-state
mkdir -p "$STATE_DIR" || exit 1
chmod 700 "$STATE_DIR" || exit 1

settings_retry() {
    local attempt=1 output
    while [ "$attempt" -le 10 ]; do
        # settings passes its output descriptor to system_server. A pipe is
        # needed because system_server cannot write to /data/adb state files.
        if output="$(settings "$@" 2>&1)"; then
            [ -z "$output" ] || printf '%s\n' "$output"
            return 0
        fi
        echo "settings $1 $2 $3 failed (attempt $attempt/10)" >&2
        [ -z "$output" ] || printf '%s\n' "$output" >&2
        if [ "$attempt" -lt 10 ]; then sleep 1; fi
        attempt=$((attempt + 1))
    done
    return 1
}

managed_setting() {
    namespace="$1"; key="$2"; enabled="$3"; desired="$4"
    state="$STATE_DIR/setting-$namespace-$key"
    if [ "$enabled" = Y ]; then
        if [ ! -f "$state" ]; then
            settings_retry get "$namespace" "$key" > "$state.tmp" || { rm -f "$state.tmp"; return 1; }
            mv "$state.tmp" "$state" || return 1
        fi
        settings_retry put "$namespace" "$key" "$desired"
    elif [ -f "$state" ]; then
        previous="$(cat "$state")"
        current="$(settings_retry get "$namespace" "$key")" || return 1
        if [ "$current" = "$desired" ]; then
            if [ "$previous" = null ]; then settings_retry delete "$namespace" "$key" || return 1
            else settings_retry put "$namespace" "$key" "$previous" || return 1; fi
        fi
        rm -f "$state"
    fi
}

managed_promotion_property() {
    local state="$STATE_DIR/property-lenovo-setup-privacy" current previous
    current="$(getprop persist.sys.lenovo_setup_privacy)" || return 1
    if [ "$1" = Y ]; then
        if [ ! -f "$state" ]; then
            printf '%s\n' "$current" > "$state.tmp" && mv "$state.tmp" "$state" || return 1
        fi
        setprop persist.sys.lenovo_setup_privacy true || return 1
    elif [ -f "$state" ]; then
        previous="$(cat "$state")" || return 1
        if [ "$current" = true ]; then
            if [ -n "$previous" ]; then setprop persist.sys.lenovo_setup_privacy "$previous" || return 1
            else resetprop -p --delete persist.sys.lenovo_setup_privacy || return 1; fi
        fi
        rm -f "$state"
    fi
}

managed_google_packages() {
    state="$STATE_DIR/google-enabled"
    if [ "$1" = Y ]; then
        for pkg in com.google.android.gsf com.android.vending com.google.android.printservice.recommendation com.google.android.ext.shared com.google.android.onetimeinitializer com.google.android.configupdater com.google.android.gms; do
            if pm list packages --user 0 -d | grep -Fxq "package:$pkg"; then
                original=$(dumpsys package "$pkg" | sed -n '/User 0:/{s/.* enabled=\([0-9][0-9]*\).*/\1/p;q;}')
                case "$original" in 2|3|4) ;; *) echo "Cannot determine enabled state for $pkg" >&2; return 1 ;; esac
                if ! [ -f "$state" ] || ! grep -q "^$pkg " "$state"; then
                    printf '%s %s\n' "$pkg" "$original" >> "$state" || return 1
                fi
                pm enable --user 0 "$pkg" >/dev/null || return 1
            fi
        done
    elif [ -f "$state" ]; then
        while read -r pkg original; do
            [ -n "$pkg" ] || continue
            case "$original" in 2) action=disable ;; 3|'') action=disable-user ;; 4) action=disable-until-used ;; *) return 1 ;; esac
            pm "$action" --user 0 "$pkg" >/dev/null || return 1
        done < "$state"
        rm -f "$state"
    fi
}


restore_zui_state() {
    managed_setting system system_locales N ko-KR
    managed_promotion_property N
    managed_google_packages N
}
