#!/system/bin/sh
MODDIR=${0%/*}
. "$MODDIR/runtime-state.sh"
until [ "$(getprop sys.boot_completed)" = 1 ]; do sleep 1; done
. "$MODDIR/config.prop"
managed_setting system system_locales "$zui_korean_patch" ko-KR
managed_promotion_property "$zui_block_promotions"
managed_google_packages "$zui_google_play"
if [ "$zui_korean_patch" = Y ]; then
    rm -f /data/data/com.zui.desktoplauncher/databases/global_search.db /data/data/com.zui.launcher/databases/global_search.db
    rm -f /data/user/*/com.zui.desktoplauncher/databases/global_search.db /data/user/*/com.zui.launcher/databases/global_search.db
fi
if [ "$zui_pen_service" = Y ]; then
    [ -n "$(resetprop -v persist.sys.lenovo.pen.sn)" ] || resetprop -v -n persist.sys.lenovo.pen.sn 00000000
    [ -n "$(resetprop -v persist.vendor.pen)" ] || resetprop -v -n persist.vendor.pen 1,1
fi
