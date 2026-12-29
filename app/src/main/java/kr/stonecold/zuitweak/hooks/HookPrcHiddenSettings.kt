package kr.stonecold.zuitweak.hooks

import kr.stonecold.zuitweak.R
import kr.stonecold.zuitweak.common.LanguageUtil
import kr.stonecold.zuitweak.common.XC_LoadPackage
import kr.stonecold.zuitweak.common.XC_MethodReplacement
import kr.stonecold.zuitweak.common.XposedUtil
import java.lang.reflect.Method

abstract class PrcSettingsVisibilityHook : HookBaseHandleLoadPackage() {
    final override val hookTargetRegion = arrayOf("PRC")
    final override val hookTargetPackage = arrayOf("com.android.settings")
    final override val hookTargetPackageOptional = emptyArray<String>()

    protected abstract val controller: String
    protected open val methodName = "getAvailabilityStatus"
    protected open val returnType: Class<*> = Integer.TYPE
    protected open val returnValue: Any = 0

    private fun findMethod(loader: ClassLoader, className: String, name: String, expected: Class<*>): Method? =
        runCatching { Class.forName(className, false, loader).getDeclaredMethod(name) }
            .getOrNull()?.takeIf { it.returnType == expected }

    final override fun isSupportedHookPoint(classLoader: ClassLoader): Boolean =
        findMethod(classLoader, controller, methodName, returnType) != null

    final override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != "com.android.settings") return
        val method = findMethod(lpparam.classLoader, controller, methodName, returnType) ?: return
        XposedUtil.executeHook(tag, lpparam, method.declaringClass, methodName, XC_MethodReplacement.returnConstant(returnValue))
        afterRegister(lpparam)
    }

    protected open fun afterRegister(lpparam: XC_LoadPackage.LoadPackageParam) = Unit

    protected fun enableBooleanMethod(lpparam: XC_LoadPackage.LoadPackageParam, className: String, name: String) {
        val method = findMethod(lpparam.classLoader, className, name, java.lang.Boolean.TYPE) ?: return
        XposedUtil.executeHook(tag, lpparam, method.declaringClass, name, XC_MethodReplacement.returnConstant(true))
    }
}

class HookEnablePrcMediaControls : PrcSettingsVisibilityHook() {
    override val controller = "com.android.settings.sound.MediaControlsParentPreferenceController"
    override val menuItem get() = HookMenuItem(HookMenuCategory.PRC, LanguageUtil.getString(R.string.hook_prc_media_title), LanguageUtil.getString(R.string.hook_prc_media_desc), defaultSelected = false)
}

class HookEnablePrcFocusMode : PrcSettingsVisibilityHook() {
    override val controller = "com.lenovo.settings.zen.NotifiFreePreferenceController"
    override val menuItem get() = HookMenuItem(HookMenuCategory.PRC, LanguageUtil.getString(R.string.hook_prc_focus_title), LanguageUtil.getString(R.string.hook_prc_focus_desc), defaultSelected = false)

    override fun afterRegister(lpparam: XC_LoadPackage.LoadPackageParam) {
        enableBooleanMethod(lpparam, "com.lenovo.settings.advancedfeatures.LabFeaturePreferenceController", "isFocusModeEnable")
        enableBooleanMethod(lpparam, "com.lenovo.settings.homepage.controller.TopLevelAdvancedPreferenceController", "isFocusModeEnable")
    }
}

class HookEnablePrcRestrictedApps : PrcSettingsVisibilityHook() {
    override val controller = "com.android.settings.fuelgauge.RestrictAppPreferenceController"
    override val menuItem get() = HookMenuItem(HookMenuCategory.PRC, LanguageUtil.getString(R.string.hook_prc_restricted_title), LanguageUtil.getString(R.string.hook_prc_restricted_desc), defaultSelected = false)
}

class HookEnablePrcAlarmRingtone : PrcSettingsVisibilityHook() {
    override val controller = "com.android.settings.notification.AlarmRingtonePreferenceController"
    override val methodName = "isAvailable"
    override val returnType: Class<*> = java.lang.Boolean.TYPE
    override val returnValue: Any = true
    override val menuItem get() = HookMenuItem(HookMenuCategory.PRC, LanguageUtil.getString(R.string.hook_prc_alarm_title), LanguageUtil.getString(R.string.hook_prc_alarm_desc), defaultSelected = false)
}
