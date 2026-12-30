package kr.stonecold.zuitweak

import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam
import kr.stonecold.zuitweak.common.*
import kr.stonecold.zuitweak.hooks.*

@Suppress("unused")
class XposedInit : XposedModule() {
    private val tag: String = this.javaClass.simpleName

    companion object {
        var modulePath: String? = null
        var handleLoadPackagePackages: Array<String> = emptyArray()
        var handleInitPackageResourcesPackages: Array<String> = emptyArray()
    }

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        XposedUtil.attach(this)
        XposedPrefsUtil.attach(this)

        modulePath = runCatching { moduleApplicationInfo.sourceDir }.getOrNull()
        XposedUtil.xposedDebug(tag, "Module Path: $modulePath (process=${param.processName})")

        val hooks = HookManager.getAllHooks()

        handleLoadPackagePackages = hooks
            .filterIsInstance<HookBaseHandleLoadPackage>()
            .filter { hook -> !hook.menuItem.isDebug || BuildConfig.DEBUG }
            .flatMap { it.hookTargetPackage.asList() + it.hookTargetPackageOptional.asList() }
            .distinct()
            .toTypedArray()
        XposedUtil.xposedDebug(tag, "HandleLoadPackage Packages: ${handleLoadPackagePackages.joinToString(", ")}")

        handleInitPackageResourcesPackages = hooks
            .filterIsInstance<HookBaseHandleInitPackageResources>()
            .filter { hook -> !hook.menuItem.isDebug || BuildConfig.DEBUG }
            .flatMap { it.hookTargetPackage.asList() + it.hookTargetPackageOptional.asList() }
            .distinct()
            .toTypedArray()
        XposedUtil.xposedDebug(tag, "HandleInitPackageResources Packages: ${handleInitPackageResourcesPackages.joinToString(", ")}")
    }

    override fun onSystemServerStarting(param: SystemServerStartingParam) {
        XposedUtil.attach(this)
        XposedPrefsUtil.attach(this)
        dispatchLoadPackage(XC_LoadPackage.LoadPackageParam("android", param.classLoader, null))
    }

    override fun onPackageReady(param: PackageReadyParam) {
        XposedUtil.attach(this)
        XposedPrefsUtil.attach(this)

        val lpparam = XC_LoadPackage.LoadPackageParam(param.packageName, param.classLoader, param.applicationInfo)
        if (param.packageName == "com.zui.launcher" || param.packageName == "com.zui.desktoplauncher") {
            LauncherIconHook.install(lpparam)
        }
        dispatchLoadPackage(lpparam)

        val resparam = XC_InitPackageResources.InitPackageResourcesParam(param.packageName, XResources(param.packageName))
        dispatchInitPackageResources(resparam)
        ResourceHookManager.installHooks(this, param.packageName)
    }

    private fun dispatchLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (Constants.deviceModel != "TB371FC" && Constants.deviceModel != "TB320FC") {
            XposedUtil.xposedError(tag, "Device Model: ${Constants.deviceModel} - This device is not supported")
            return
        }

        if (handleLoadPackagePackages.isEmpty() || !handleLoadPackagePackages.contains(lpparam.packageName)) {
            return
        }

        val hooks = HookManager.getAllHooks()
        val filterHooks = hooks.filterIsInstance<HookBaseHandleLoadPackage>()
            .filter { hook -> hook.hookTargetPackage.contains(lpparam.packageName) || hook.hookTargetPackageOptional.contains(lpparam.packageName) }
            .filter { hook -> !hook.menuItem.isDebug || BuildConfig.DEBUG }

        if (filterHooks.isEmpty()) {
            return
        }

        XposedUtil.xposedInfo(tag, "HandleLoadPackage Loaded App: ${lpparam.packageName}")

        filterHooks.forEach { hook ->
            val localTag = "${hook.javaClass.simpleName}[${lpparam.packageName}]"
            try {
                XposedUtil.xposedDebug(localTag, "Checking hook")
                val (isEnabled, message) = hook.isEnabledHook(lpparam.packageName)
                if (isEnabled) {
                    XposedUtil.xposedInfo(localTag, "handleLoadPackage triggered")
                    hook.handleLoadPackage(lpparam)
                } else {
                    XposedUtil.xposedDebug(localTag, "handleLoadPackage not triggered: $message")
                }
            } catch (e: Exception) {
                XposedUtil.xposedException(localTag, "Error during handleLoadPackage: ${e.message}")
            }
        }
    }

    private fun dispatchInitPackageResources(resparam: XC_InitPackageResources.InitPackageResourcesParam) {
        if (Constants.deviceModel != "TB371FC" && Constants.deviceModel != "TB320FC") {
            XposedUtil.xposedError(tag, "Device Model: ${Constants.deviceModel} - This device is not supported")
            return
        }

        dispatchInitPackageResourcesCustom(resparam)

        if (handleInitPackageResourcesPackages.isEmpty() || !handleInitPackageResourcesPackages.contains(resparam.packageName)) {
            return
        }

        val hooks = HookManager.getAllHooks()
        val filterHooks = hooks.filterIsInstance<HookBaseHandleInitPackageResources>()
            .filter { hook -> hook.hookTargetPackage.contains(resparam.packageName) || hook.hookTargetPackageOptional.contains(resparam.packageName) }
            .filter { hook -> !hook.menuItem.isDebug || BuildConfig.DEBUG }

        if (filterHooks.isEmpty()) {
            return
        }

        XposedUtil.xposedInfo(tag, "HandleInitPackageResources Loaded App: ${resparam.packageName}")

        filterHooks.forEach { hook ->
            val localTag = "${hook.javaClass.simpleName}[${resparam.packageName}]"
            try {
                XposedUtil.xposedDebug(localTag, "Checking hook")
                val (isEnabled, message) = hook.isEnabledHook(resparam.packageName)
                if (isEnabled) {
                    XposedUtil.xposedInfo(localTag, "handleInitPackageResources triggered")
                    hook.handleInitPackageResources(resparam)
                } else {
                    XposedUtil.xposedDebug(localTag, "handleInitPackageResources not triggered: $message")
                }
            } catch (e: Exception) {
                XposedUtil.xposedException(localTag, "Error during handleInitPackageResources: ${e.message}")
            }
        }
    }

    private fun dispatchInitPackageResourcesCustom(resparam: XC_InitPackageResources.InitPackageResourcesParam) {
        val hooks = HookManager.getAllHooks()
        val filterHooks = hooks.filterIsInstance<HookBaseHandleLoadPackage>()
            .filter { hook -> hook.updateRes != null && hook.hookTargetPackageRes.contains(resparam.packageName) }
            .filter { hook -> !hook.menuItem.isDebug || BuildConfig.DEBUG }

        if (filterHooks.isEmpty()) {
            return
        }

        XposedUtil.xposedInfo(tag, "HandleInitPackageResources Loaded App: ${resparam.packageName}")

        filterHooks.forEach { hook ->
            val localTag = "${hook.javaClass.simpleName}[${resparam.packageName}]"
            try {
                XposedUtil.xposedDebug(localTag, "Checking hook")
                val (isEnabled, message) = hook.isEnabledHookRes(resparam.packageName)
                if (isEnabled) {
                    XposedUtil.xposedInfo(localTag, "updateRes triggered")
                    hook.updateRes?.invoke(resparam)
                } else {
                    XposedUtil.xposedDebug(localTag, "updateRes not triggered: $message")
                }
            } catch (e: Exception) {
                XposedUtil.xposedException(localTag, "Error during updateRes: ${e.message}")
            }
        }
    }
}
