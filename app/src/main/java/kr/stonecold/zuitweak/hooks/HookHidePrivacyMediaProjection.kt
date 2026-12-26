package kr.stonecold.zuitweak.hooks

import kr.stonecold.zuitweak.R
import kr.stonecold.zuitweak.common.LanguageUtil
import kr.stonecold.zuitweak.common.XC_LoadPackage
import kr.stonecold.zuitweak.common.XC_MethodReplacement
import kr.stonecold.zuitweak.common.XposedUtil

@Suppress("unused")
class HookHidePrivacyMediaProjection : HookBaseHandleLoadPackage() {
    override val menuItem
        get() = HookMenuItem(
            category = HookMenuCategory.COMMON,
            title = LanguageUtil.getString(R.string.hook_hide_privacy_media_projection_title),
            description = LanguageUtil.getString(R.string.hook_hide_privacy_media_projection_desc),
            defaultSelected = false,
        )

    override val hookTargetDevice: Array<String> = emptyArray()
    override val hookTargetRegion: Array<String> = emptyArray()
    override val hookTargetVersion: Array<String> = emptyArray()

    override val hookTargetPackage: Array<String> = arrayOf("com.android.systemui")
    override val hookTargetPackageOptional: Array<String> = emptyArray()

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != "com.android.systemui") return
        val className = "com.android.systemui.privacy.PrivacyConfig"
        XposedUtil.executeHook(tag, lpparam, className, "isMediaProjectionAvailable", XC_MethodReplacement.returnConstant(false))
        XposedUtil.executeHook(tag, lpparam, className, "getMediaProjectionAvailable", XC_MethodReplacement.returnConstant(false))
    }
}
