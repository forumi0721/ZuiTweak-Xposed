package kr.stonecold.zuitweak.hooks

import android.content.ComponentName
import android.content.Intent
import kr.stonecold.zuitweak.R
import kr.stonecold.zuitweak.common.AndroidAppHelper
import kr.stonecold.zuitweak.common.LanguageUtil
import kr.stonecold.zuitweak.common.XC_LoadPackage
import kr.stonecold.zuitweak.common.XC_MethodHook
import kr.stonecold.zuitweak.common.XposedUtil

abstract class RowSettingsVisibilityHook : HookBaseHandleLoadPackage() {
    final override val hookTargetRegion = arrayOf("ROW")
    final override val hookTargetPackage = arrayOf("com.android.settings")
    final override val hookTargetPackageOptional = emptyArray<String>()
    protected abstract val controller: String
    protected open val requiredActivity: ComponentName? = null

    private fun findMethod(loader: ClassLoader) =
        runCatching { Class.forName(controller, false, loader).getDeclaredMethod("getAvailabilityStatus") }
            .getOrNull()?.takeIf { it.returnType == Integer.TYPE }

    final override fun isSupportedHookPoint(classLoader: ClassLoader) = findMethod(classLoader) != null

    final override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != "com.android.settings") return
        val method = findMethod(lpparam.classLoader) ?: return
        XposedUtil.executeHook(tag, lpparam, method.declaringClass, method.name, object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                if (param.hasThrowable()) return
                val activity = requiredActivity
                if (activity != null) {
                    val context = AndroidAppHelper.currentApplication() ?: return
                    if (Intent().setComponent(activity).resolveActivity(context.packageManager) == null) return
                }
                param.result = 0
            }
        })
    }
}

class HookEnableRowBadgeManager : RowSettingsVisibilityHook() {
    override val controller = "com.lenovo.settings.notification.BadgeManagerController"
    override val requiredActivity = ComponentName("com.zui.homesettings", "com.zui.notification.setting.AppSuperscriptManagerListActivity")
    override val menuItem get() = HookMenuItem(HookMenuCategory.ROW, LanguageUtil.getString(R.string.hook_row_badge_title), LanguageUtil.getString(R.string.hook_row_badge_desc), defaultSelected = false)
}

class HookEnableRowGameHdr : RowSettingsVisibilityHook() {
    override val controller = "com.lenovo.settings.display.GameEnhancePreferenceController"
    override val menuItem get() = HookMenuItem(HookMenuCategory.ROW, LanguageUtil.getString(R.string.hook_row_game_hdr_title), LanguageUtil.getString(R.string.hook_row_game_hdr_desc), defaultSelected = false)
}
