package kr.stonecold.zuitweak.hooks

import kr.stonecold.zuitweak.R
import kr.stonecold.zuitweak.common.*

class HookEnableTurnScreenOn : HookBaseHandleLoadPackage() {
    override val menuItem get() = HookMenuItem(
        category = HookMenuCategory.UNFUCKZUI,
        title = LanguageUtil.getString(R.string.hook_enable_turn_screen_on_title),
        description = LanguageUtil.getString(R.string.hook_enable_turn_screen_on_desc),
        defaultSelected = false,
    )
    override val hookTargetRegion = arrayOf("PRC")
    override val hookTargetPackage = arrayOf("com.android.settings")

    override fun isSupportedHookPoint(classLoader: ClassLoader): Boolean = runCatching {
        val screen = XposedHelpers.findClass(SCREEN_CLASS, classLoader)
        XposedHelpers.findMethodExact(screen, "onCreate", android.os.Bundle::class.java)
        val utils = XposedHelpers.findClass(UTILS_CLASS, classLoader)
        XposedHelpers.findMethodExact(utils, "isPrcVersion")
        true
    }.getOrDefault(false)

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        val callback = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val inSpecialAccessScreen = Thread.currentThread().stackTrace.any {
                    (it.className == SCREEN_CLASS && it.methodName == "onCreate") ||
                        (it.className.startsWith("$SCREEN_CLASS\$") && it.methodName == "getNonIndexableKeys")
                }
                if (inSpecialAccessScreen) param.result = false
            }
        }
        XposedUtil.executeHook(tag, lpparam, UTILS_CLASS, "isPrcVersion", callback)
    }

    private companion object {
        const val SCREEN_CLASS = "com.android.settings.applications.specialaccess.SpecialAccessSettings"
        const val UTILS_CLASS = "com.lenovo.common.utils.LenovoUtils"
    }
}
