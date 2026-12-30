package kr.stonecold.zuitweak

import android.content.ComponentName
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Process
import android.os.UserHandle
import kr.stonecold.zuitweak.common.AndroidAppHelper
import kr.stonecold.zuitweak.common.XC_LoadPackage
import kr.stonecold.zuitweak.common.XC_MethodHook
import kr.stonecold.zuitweak.common.XposedUtil

/** Remove only Android's synthetic app-details entry when the user hid our launcher activity. */
object LauncherIconHook {
    fun install(param: XC_LoadPackage.LoadPackageParam) {
        XposedUtil.executeHook(
            "LauncherIconHook", param, LauncherApps::class.java, "getActivityList",
            String::class.java, UserHandle::class.java,
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (param.hasThrowable() || param.args[1] != Process.myUserHandle()) return
                    val app = AndroidAppHelper.currentApplication() ?: return
                    val hidden = runCatching {
                        app.packageManager.getComponentEnabledSetting(
                            ComponentName("kr.stonecold.zuitweak", "kr.stonecold.zuitweak.MainActivity"),
                        ) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    }.getOrDefault(false)
                    if (!hidden) return
                    val activities = param.result as? List<*> ?: return
                    param.result = activities.filterNot {
                        val component = (it as? LauncherActivityInfo)?.componentName
                        shouldHideSyntheticIcon(component?.packageName, component?.className, hidden)
                    }
                }
            },
        )
    }
}

internal fun shouldHideSyntheticIcon(packageName: String?, className: String?, hidden: Boolean): Boolean =
    hidden && packageName == "kr.stonecold.zuitweak" && className == "android.app.AppDetailsActivity"
