package kr.stonecold.zuitweak.module

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kr.stonecold.zuitweak.common.Constants
import kr.stonecold.zuitweak.rro.RroRepository

data class ZuiModuleUiState(
    val root: Boolean = false,
    val busy: Boolean = false,
    val status: String = "루트 권한 확인 중",
    val message: String? = null,
    val options: ZuiModuleOptions = ZuiModuleOptions(),
    val update: String? = null,
    val legacyActive: Boolean = false,
)

class ZuiModuleViewModel(app: Application) : AndroidViewModel(app) {
    private val preferences = app.getSharedPreferences("zui_module_options", 0)
    private val repository = ZuiModuleRepository(app)
    private val rro = RroRepository(File(app.cacheDir, "rro-cache"))
    private var rroCheckJob: Job? = null
    private val mutableState = MutableStateFlow(ZuiModuleUiState(options = loadOptions()))
    val state = mutableState.asStateFlow()
    val model = Constants.deviceModel
    val region = Constants.deviceRegion
    val major = Constants.deviceVersion.substringBefore('.').toIntOrNull() ?: 0
    val supported = model in setOf("TB371FC", "TB320FC") && major in 15..17

    private fun loadOptions() = ZuiModuleOptions(
        preferences.getBoolean("korean", false), preferences.getBoolean("promotions", false),
        preferences.getBoolean("google", false), preferences.getBoolean("debloat", false),
        preferences.getBoolean("keyboard", false), preferences.getBoolean("pen", false), preferences.getBoolean("gps", false),
    )

    private fun optionsEditor(options: ZuiModuleOptions) =
        preferences.edit().putBoolean("korean", options.korean).putBoolean("promotions", options.promotions)
            .putBoolean("google", options.google).putBoolean("debloat", options.debloat)
            .putBoolean("keyboard", options.keyboard).putBoolean("pen", options.pen).putBoolean("gps", options.gps)

    fun setOptions(options: ZuiModuleOptions) {
        optionsEditor(options).apply()
        mutableState.value = mutableState.value.copy(options = options)
    }

    private suspend fun persistOptions() = withContext(Dispatchers.IO) {
        check(optionsEditor(state.value.options).commit()) { "설정을 저장하지 못했습니다." }
    }

    fun refresh() {
        if (mutableState.value.busy) return
        mutableState.value = mutableState.value.copy(busy = true)
        viewModelScope.launch {
            try {
                val raw = repository.status()
                val stateText = when (raw.lineSequence().firstOrNull()) {
                    "absent" -> "모듈이 설치되지 않았습니다."
                    "pending" -> "설치 또는 업데이트 대기 중입니다. 재부팅하세요."
                    "remove" -> "삭제 대기 중입니다. 재부팅하세요."
                    "disabled" -> "모듈이 비활성화되어 있습니다."
                    "installed" -> {
                        val moduleVersion = raw.lineSequence().firstOrNull { it.startsWith("moduleVersion=") }?.substringAfter('=')?.toIntOrNull()
                        if (moduleVersion != null && moduleVersion < ZuiModuleRepository.MODULE_VERSION) "모듈 업데이트가 필요합니다. 다시 설치하세요."
                        else {
                            val overlays = raw.lineSequence().firstOrNull { it.startsWith("overlayEnabled=") }?.substringAfter('=')?.toIntOrNull()
                            if (overlays != null) "모듈이 설치되어 있습니다. 활성화된 한국어 RRO: $overlays 개 (대상별 적용 확인 필요)"
                            else "모듈이 설치되어 있습니다. 실제 적용 여부는 별도 확인이 필요합니다."
                        }
                    }
                    else -> "모듈 상태를 확인할 수 없습니다."
                }
                val lines = raw.lineSequence().toSet()
                val legacy = "legacy-active" in lines
                val pending = "migration-reboot" in lines || "legacy-restore-pending" in lines || "legacy-update-pending" in lines || "legacy-migration-backup" in lines
                if (legacy) {
                    val old = state.value.options
                    setOptions(old.copy(
                        korean = "zui_korean_patch=Y" in lines, promotions = "zui_block_promotions=Y" in lines,
                        google = "zui_google_play=Y" in lines, debloat = "zui_debloat_apps=Y" in lines,
                        keyboard = "zui_keyboard_mapping=Y" in lines, pen = "zui_pen_service=Y" in lines,
                        gps = "zui_gps_feature=Y" in lines,
                    ))
                }
                mutableState.value = mutableState.value.copy(root = true, busy = false, status = stateText + if (legacy) "\nStoneColdConf의 ZUI 설정을 감지했습니다. 설정을 이전한 뒤 재부팅하세요." else if (pending) "\nStoneColdConf의 업데이트 또는 기존 상태 복구가 완료되지 않았습니다. 모듈 상태를 확인하고 재부팅하세요." else "", legacyActive = legacy)
                if (model == "TB371FC" && region == "PRC" && major == 16) {
                    rroCheckJob?.cancel()
                    rroCheckJob = viewModelScope.launch {
                        val update = try {
                            val catalog = rro.catalog(model, region, major)
                            val latest = catalog.packages.maxByOrNull { it.versionCode }
                            val installed = raw.lineSequence().firstOrNull { it.startsWith("rroVersionCode=") }?.substringAfter('=')?.toIntOrNull()
                            if (latest == null) "이 기기에 맞는 RRO가 없습니다."
                            else if (installed != null && installed > 0 && latest.versionCode > installed) "한국어 RRO 업데이트 가능: ${latest.version} · 저장소 ${catalog.repositoryVersion}"
                            else "최신 한국어 RRO: ${latest.version} · 저장소 ${catalog.repositoryVersion}"
                        } catch (e: CancellationException) { throw e } catch (_: Exception) { "RRO 업데이트를 확인하지 못했습니다." }
                        mutableState.value = mutableState.value.copy(update = update)
                    }
                }
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                mutableState.value = mutableState.value.copy(root = false, busy = false, status = e.message ?: "루트 권한을 확인할 수 없습니다.")
            }
        }
    }

    fun migrate() = runOperation { persistOptions(); repository.migrateLegacy() }
    fun install() = runOperation { persistOptions(); repository.install(state.value.options, model, region, major, Build.FINGERPRINT) }
    fun remove() = runOperation { repository.remove() }

    private fun runOperation(block: suspend () -> String) {
        if (state.value.busy || !state.value.root) return
        mutableState.value = state.value.copy(busy = true, message = null)
        viewModelScope.launch {
            try {
                val message = block()
                mutableState.value = state.value.copy(busy = false, message = message)
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                mutableState.value = state.value.copy(busy = false, message = e.message ?: "작업에 실패했습니다.")
            }
            refresh()
        }
    }
}
