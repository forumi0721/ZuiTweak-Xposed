package kr.stonecold.zuitweak.hooks

import android.content.Context
import android.content.Intent
import android.os.Process
import android.view.View
import kr.stonecold.zuitweak.R
import kr.stonecold.zuitweak.common.*
import java.lang.reflect.Method

class HookUseGoogleFilesStorage : HookBaseHandleLoadPackage() {
    override val menuItem get() = HookMenuItem(
        category = HookMenuCategory.UNFUCKZUI,
        title = LanguageUtil.getString(R.string.hook_use_google_files_storage_title),
        description = LanguageUtil.getString(R.string.hook_use_google_files_storage_desc),
        defaultSelected = false,
    )
    override val hookTargetRegion = arrayOf("PRC")
    override val hookTargetPackage = arrayOf("com.android.settings")

    private fun findClickHandler(classLoader: ClassLoader): Method? =
        XposedHelpers.findClassIfExists(CLASS_NAME, classLoader)?.declaredMethods?.singleOrNull {
            it.name.startsWith("lambda\$displayPreference\$0") &&
                it.parameterTypes.contentEquals(arrayOf(View::class.java)) && it.returnType == Void.TYPE
        }

    override fun isSupportedHookPoint(classLoader: ClassLoader): Boolean = findClickHandler(classLoader) != null

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        val method = findClickHandler(lpparam.classLoader) ?: return
        XposedUtil.hookExecutable(method, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    val controller = param.thisObject
                    val userId = XposedHelpers.getIntField(controller, "mUserId")
                    val currentUserId = XposedHelpers.callMethod(Process.myUserHandle(), "getIdentifier") as Int
                    if (userId != currentUserId) return
                    val context = XposedHelpers.getObjectField(controller, "mContext") as? Context ?: return
                    val intent = Intent("android.os.storage.action.MANAGE_STORAGE")
                        .setPackage("com.google.android.apps.nbu.files")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (intent.resolveActivity(context.packageManager) == null) return
                    context.startActivity(intent)
                    param.result = null
                } catch (e: Throwable) {
                    XposedUtil.handleHookException(tag, e, CLASS_NAME, method.name)
                }
            }
        })
    }

    private companion object {
        const val CLASS_NAME = "com.lenovo.settings.system.storage.FreeUpSpacePreferenceController"
    }
}
