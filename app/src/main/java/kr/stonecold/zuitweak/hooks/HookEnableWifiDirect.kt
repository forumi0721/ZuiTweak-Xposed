package kr.stonecold.zuitweak.hooks

import android.content.Context
import kr.stonecold.zuitweak.R
import kr.stonecold.zuitweak.common.*

@Suppress("unused")
class HookEnableWifiDirect : HookBaseHandleLoadPackage() {
    override val menuItem
        get() = HookMenuItem(
            category = HookMenuCategory.COMMON,
            title = LanguageUtil.getString(R.string.hook_enable_wifidirect_title),
            description = LanguageUtil.getString(R.string.hook_enable_wifidirect_desc),
            defaultSelected = false,
        )

    override val hookTargetDevice: Array<String> = emptyArray()
    override val hookTargetRegion: Array<String> = emptyArray()
    override val hookTargetVersion: Array<String> = emptyArray()

    override val hookTargetPackage: Array<String> = arrayOf("com.android.settings")
    override val hookTargetPackageOptional: Array<String> = emptyArray()

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        when (lpparam.packageName) {
            "com.android.settings" -> {
                hookWifiEnterpriseRestrictionUtilsIsWifiTetheringAllowed(lpparam)
            }
        }
    }

    private fun hookWifiEnterpriseRestrictionUtilsIsWifiTetheringAllowed(lpparam: XC_LoadPackage.LoadPackageParam) {
        val className = "com.android.settingslib.wifi.WifiEnterpriseRestrictionUtils"
        val methodName = "isWifiDirectAllowed"
        val parameterTypes = arrayOf<Any>(Context::class.java)
        val callback = XC_MethodReplacement.returnConstant(true)

        XposedUtil.executeHook(tag, lpparam, className, methodName, *parameterTypes, callback)
    }
}
