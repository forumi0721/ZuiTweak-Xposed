package kr.stonecold.zuitweak.hooks

import android.app.Activity
import android.content.Intent
import android.os.Process
import kr.stonecold.zuitweak.R
import kr.stonecold.zuitweak.common.*

class HookUseAospAppPermissions : HookBaseHandleLoadPackage() {
    override val menuItem
        get() = HookMenuItem(
            category = HookMenuCategory.UNFUCKZUI,
            title = LanguageUtil.getString(R.string.hook_use_aosp_app_permissions_title),
            description = LanguageUtil.getString(R.string.hook_use_aosp_app_permissions_desc),
            defaultSelected = false,
        )

    override val hookTargetDevice: Array<String> = emptyArray()
    override val hookTargetRegion: Array<String> = arrayOf("PRC")
    override val hookTargetVersion: Array<String> = emptyArray()
    override val hookTargetPackage: Array<String> = arrayOf("com.android.settings")
    override val hookTargetPackageOptional: Array<String> = emptyArray()

    override fun isSupportedHookPoint(classLoader: ClassLoader): Boolean = runCatching {
        val target = XposedHelpers.findClass("com.android.settings.applications.appinfo.AppInfoDashboardFragment", classLoader)
        XposedHelpers.findMethodExact(target, "startManagePermissionsActivity")
        true
    }.getOrDefault(false)

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        val className = "com.android.settings.applications.appinfo.AppInfoDashboardFragment"
        val methodName = "startManagePermissionsActivity"
        val callback = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    val fragment = param.thisObject
                    val userId = XposedHelpers.getIntField(fragment, "mUserId")
                    // The standard intent uses the current user; retain ZUI handling for other profiles.
                    val currentUserId = XposedHelpers.callMethod(Process.myUserHandle(), "getIdentifier") as Int
                    if (userId != currentUserId) return
                    val packageName = XposedHelpers.getObjectField(fragment, "mPackageName") as? String
                    if (packageName.isNullOrBlank()) return
                    val activity = XposedHelpers.callMethod(fragment, "getActivity") as? Activity ?: return
                    val intent = Intent("android.intent.action.MANAGE_APP_PERMISSIONS")
                        .putExtra(Intent.EXTRA_PACKAGE_NAME, packageName)
                        .putExtra("hideInfoButton", true)
                    if (intent.resolveActivity(activity.packageManager) == null) return
                    XposedHelpers.callMethod(activity, "startActivityForResult", intent, 1)
                    param.result = null
                } catch (e: Throwable) {
                    XposedUtil.handleHookException(tag, e, className, methodName)
                }
            }
        }
        XposedUtil.executeHook(tag, lpparam, className, methodName, callback)
    }
}
