#!/system/bin/sh
expected="$(sed -n 's/^fingerprint=//p' "$MODPATH/zuitweak.properties")"
[ -n "$expected" ] && [ "$(getprop ro.build.fingerprint)" = "$expected" ] || abort 'This module does not match the installed firmware.'
set_perm_recursive "$MODPATH" 0 0 0755 0644
for f in apply.sh runtime-state.sh service.sh uninstall.sh post-fs-data.sh; do set_perm "$MODPATH/$f" 0 0 0755; done
for f in "$MODPATH"/files/stonecold-aapt/*/*/aapt; do [ ! -f "$f" ] || chmod 755 "$f"; done
MODDIR="$MODPATH" OLD_MODDIR=/data/adb/modules/zuitweak-zui sh "$MODPATH/apply.sh" || abort 'ZUI module setup failed'
