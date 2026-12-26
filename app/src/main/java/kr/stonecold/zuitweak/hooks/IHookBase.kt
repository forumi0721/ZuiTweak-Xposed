package kr.stonecold.zuitweak.hooks

import android.content.Context
import dalvik.system.PathClassLoader
import kr.stonecold.zuitweak.common.*
import java.io.File

interface IHookBase {
    val tag: String
        get() = this::class.java.simpleName

    val menuItem: HookMenuItem

    val hookTargetDevice: Array<String>
    val hookTargetRegion: Array<String>
    val hookTargetVersion: Array<String>

    val hookTargetPackage: Array<String>
    val hookTargetPackageOptional: Array<String>

    fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam)

    fun handleInitPackageResources(resparam: XC_InitPackageResources.InitPackageResourcesParam)
}

data class HookMenuItem(
    val category: HookMenuCategory,
    val title: String,
    val description: String,
    val defaultSelected: Boolean = true,
    val isDebug: Boolean = false
)

enum class HookMenuCategory {
    COMMON,
    ROW,
    PRC,
    DEVICE,
    UNFUCKZUI,
    DEVELOPMENT,
}

abstract class HookBase : IHookBase {
    override val hookTargetDevice: Array<String> = emptyArray()
    override val hookTargetRegion: Array<String> = emptyArray()
    override val hookTargetVersion: Array<String> = emptyArray()

    override val hookTargetPackage: Array<String> = emptyArray()
    override val hookTargetPackageOptional: Array<String> = emptyArray()

    open fun isEnabledCustomCheck(): Boolean {
        return true
    }

    open fun isSupportedHookPoint(classLoader: ClassLoader): Boolean {
        return true
    }

    private fun buildTargetClassLoader(context: Context): ClassLoader? {
        val targetPkg = hookTargetPackage.firstOrNull() ?: return null
        if (targetPkg == "android" || targetPkg == "system") {
            val paths = listOf("/system/framework/services.jar", "/system/framework/framework.jar")
                .filter { File(it).isFile }
                .joinToString(File.pathSeparator)
            return if (paths.isNotEmpty()) {
                runCatching { PathClassLoader(paths, ClassLoader.getSystemClassLoader()) }.getOrNull()
            } else {
                null
            }
        }
        return runCatching {
            @Suppress("DEPRECATION")
            val info = context.packageManager.getApplicationInfo(targetPkg, 0)
            val apkPaths = listOf(info.sourceDir) + (info.splitSourceDirs?.toList() ?: emptyList())
            PathClassLoader(apkPaths.joinToString(File.pathSeparator), ClassLoader.getSystemClassLoader())
        }.getOrNull()
    }

    fun isEnabledHook(packageName: String): Pair<Boolean, String> {
        val isHookPrefsEnabled = XposedPrefsUtil.isFeatureEnabled(this.javaClass.simpleName, menuItem.defaultSelected)
        val isPackageMatch = hookTargetPackage.isEmpty() || (hookTargetPackage.contains(packageName) || hookTargetPackageOptional.contains(packageName))
        val isDeviceMatch = hookTargetDevice.isEmpty() || hookTargetDevice.contains(Constants.deviceModel)
        val isRegionMatch = hookTargetRegion.isEmpty() || hookTargetRegion.contains(Constants.deviceRegion)
        val isVersionMatch = hookTargetVersion.isEmpty() || hookTargetVersion.contains(Constants.deviceVersion)
        val isEnabledCustom = isEnabledCustomCheck()

        val result = isHookPrefsEnabled && isPackageMatch && isDeviceMatch && isRegionMatch && isVersionMatch && isEnabledCustom
        var message = ""
        val detailInfo = mutableListOf<String>()
        if (!isHookPrefsEnabled) {
            @Suppress("KotlinConstantConditions")
            detailInfo.add("PrefEnabled: $isHookPrefsEnabled")
        }
        if (!isPackageMatch) {
            @Suppress("KotlinConstantConditions")
            detailInfo.add("PackageMatch: $isPackageMatch")
        }
        if (!isDeviceMatch) {
            @Suppress("KotlinConstantConditions")
            detailInfo.add("DeviceMatch: $isDeviceMatch")
        }
        if (!isRegionMatch) {
            @Suppress("KotlinConstantConditions")
            detailInfo.add("RegionMatch: $isRegionMatch")
        }
        if (!isVersionMatch) {
            @Suppress("KotlinConstantConditions")
            detailInfo.add("VersionMatch: $isVersionMatch")
        }
        if (!isEnabledCustom) {
            @Suppress("KotlinConstantConditions")
            detailInfo.add("CustomEnabled: $isEnabledCustom")
        }
        if (detailInfo.isNotEmpty()) {
            message = detailInfo.joinToString(", ")
        }

        return Pair(result, message)
    }

    fun isEnabledMenu(context: Context): Pair<Boolean, String> {
        val isPackageMatch = hookTargetPackage.all { pkg -> Util.isPackageInstalled(context, pkg) }
        val isDeviceMatch = hookTargetDevice.isEmpty() || hookTargetDevice.contains(Constants.deviceModel)
        val isRegionMatch = hookTargetRegion.isEmpty() || hookTargetRegion.contains(Constants.deviceRegion)
        val isVersionMatch = hookTargetVersion.isEmpty() || hookTargetVersion.contains(Constants.deviceVersion)
        val isEnabledCustom = isEnabledCustomCheck()

        val result = isPackageMatch && isDeviceMatch && isRegionMatch && isVersionMatch && isEnabledCustom
        val reasons = mutableListOf<String>()
        if (!isPackageMatch) {
            reasons.add("대상 앱 미설치")
        }
        if (!isDeviceMatch) {
            reasons.add("미지원 기기 (${hookTargetDevice.joinToString()})")
        }
        if (!isRegionMatch) {
            reasons.add("미지원 지역 (${hookTargetRegion.joinToString()})")
        }
        if (!isVersionMatch) {
            reasons.add("미지원 버전 (${hookTargetVersion.joinToString()})")
        }
        if (!isEnabledCustom) {
            reasons.add("기기 조건 미충족")
        }
        if (result) {
            val loader = buildTargetClassLoader(context)
            val supported = loader?.let { runCatching { isSupportedHookPoint(it) }.getOrDefault(true) } ?: true
            if (!supported) {
                return Pair(false, "지원되는 후킹 지점을 확인할 수 없습니다.")
            }
        }
        return Pair(result, reasons.joinToString(", "))
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {}

    override fun handleInitPackageResources(resparam: XC_InitPackageResources.InitPackageResourcesParam) {}
}

abstract class HookBaseHandleLoadPackage : HookBase() {
    open val hookTargetPackageRes: Array<String> = emptyArray()

    open var updateRes: ((resparam: XC_InitPackageResources.InitPackageResourcesParam) -> Unit)? = null

    fun isEnabledHookRes(packageName: String): Pair<Boolean, String> {
        val isHookPrefsEnabled = XposedPrefsUtil.isFeatureEnabled(this.javaClass.simpleName, menuItem.defaultSelected)
        val isPackageMatch = hookTargetPackageRes.contains(packageName)
        val isDeviceMatch = hookTargetDevice.isEmpty() || hookTargetDevice.contains(Constants.deviceModel)
        val isRegionMatch = hookTargetRegion.isEmpty() || hookTargetRegion.contains(Constants.deviceRegion)
        val isVersionMatch = hookTargetVersion.isEmpty() || hookTargetVersion.contains(Constants.deviceVersion)
        val isEnabledCustom = isEnabledCustomCheck()

        val result = isHookPrefsEnabled && isPackageMatch && isDeviceMatch && isRegionMatch && isVersionMatch && isEnabledCustom
        var message = ""
        val detailInfo = mutableListOf<String>()
        if (!isHookPrefsEnabled) {
            @Suppress("KotlinConstantConditions")
            detailInfo.add("PrefEnabled: $isHookPrefsEnabled")
        }
        if (!isPackageMatch) {
            @Suppress("KotlinConstantConditions")
            detailInfo.add("PackageMatch: $isPackageMatch")
        }
        if (!isDeviceMatch) {
            @Suppress("KotlinConstantConditions")
            detailInfo.add("DeviceMatch: $isDeviceMatch")
        }
        if (!isRegionMatch) {
            @Suppress("KotlinConstantConditions")
            detailInfo.add("RegionMatch: $isRegionMatch")
        }
        if (!isVersionMatch) {
            @Suppress("KotlinConstantConditions")
            detailInfo.add("VersionMatch: $isVersionMatch")
        }
        if (!isEnabledCustom) {
            @Suppress("KotlinConstantConditions")
            detailInfo.add("CustomEnabled: $isEnabledCustom")
        }
        if (detailInfo.isNotEmpty()) {
            message = detailInfo.joinToString(", ")
        }

        return Pair(result, message)
    }
}

abstract class HookBaseHandleInitPackageResources : HookBase()
