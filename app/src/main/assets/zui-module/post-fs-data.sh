#!/system/bin/sh
MODDIR=${0%/*}
expected="$(sed -n 's/^fingerprint=//p' "$MODDIR/zuitweak.properties")"
if [ -z "$expected" ] || [ "$(getprop ro.build.fingerprint)" != "$expected" ]; then
    touch "$MODDIR/disable"
fi
