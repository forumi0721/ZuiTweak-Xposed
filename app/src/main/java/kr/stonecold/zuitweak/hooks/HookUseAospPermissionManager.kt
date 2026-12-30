package kr.stonecold.zuitweak.hooks

import android.content.Context
import android.content.Intent
import kr.stonecold.zuitweak.R
import kr.stonecold.zuitweak.common.*

class HookUseAospPermissionManager : HookBaseHandleLoadPackage() {
    override val menuItem get() = HookMenuItem(
        category = HookMenuCategory.UNFUCKZUI,
        title = LanguageUtil.getString(R.string.hook_use_aosp_permission_manager_title),
        description = LanguageUtil.getString(R.string.hook_use_aosp_permission_manager_desc),
        defaultSelected = false,
    )
    override val hookTargetRegion = arrayOf("PRC")
    override val hookTargetPackage = arrayOf("com.android.settings")

    override fun isSupportedHookPoint(classLoader: ClassLoader): Boolean = runCatching {
        val target = XposedHelpers.findClass(CLASS_NAME, classLoader)
        XposedHelpers.findMethodExact(target, METHOD_NAME, "androidx.preference.Preference")
        true
    }.getOrDefault(false)

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        val callback = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    val preference = param.args[0] ?: return
                    val key = XposedHelpers.callMethod(preference, "getKey")
                    if (key != XposedHelpers.callMethod(param.thisObject, "getPreferenceKey")) return
                    val context = XposedHelpers.getObjectField(param.thisObject, "mContext") as? Context ?: return
                    val intent = Intent("android.intent.action.MANAGE_PERMISSIONS")
                    if (intent.resolveActivity(context.packageManager) == null) return
                    context.startActivity(intent)
                    param.result = true
                } catch (e: Throwable) {
                    XposedUtil.handleHookException(tag, e, CLASS_NAME, METHOD_NAME)
                }
            }
        }
        XposedUtil.executeHook(tag, lpparam, CLASS_NAME, METHOD_NAME, "androidx.preference.Preference", callback)
    }

    private companion object {
        const val CLASS_NAME = "com.lenovo.settings.privacy.PrivacyManagerPreferenceController"
        const val METHOD_NAME = "handlePreferenceTreeClick"
    }
}
