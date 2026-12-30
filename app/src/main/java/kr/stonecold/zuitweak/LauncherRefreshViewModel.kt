package kr.stonecold.zuitweak

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import java.io.File

sealed interface LauncherRefreshState {
    data object Idle : LauncherRefreshState
    data object Running : LauncherRefreshState
    data object Success : LauncherRefreshState
    data class Error(val message: String) : LauncherRefreshState
}

class LauncherRefreshViewModel(application: Application) : AndroidViewModel(application) {
    private val mutableState = MutableStateFlow<LauncherRefreshState>(LauncherRefreshState.Idle)
    val state = mutableState.asStateFlow()

    fun refresh() {
        if (mutableState.value is LauncherRefreshState.Running) return
        mutableState.value = LauncherRefreshState.Running
        viewModelScope.launch {
            mutableState.value = withContext(Dispatchers.IO) {
                try {
                    val log = File.createTempFile("launcher-refresh-", ".log", getApplication<Application>().cacheDir)
                    try {
                        val process = ProcessBuilder("su", "-c", SCRIPT)
                            .redirectErrorStream(true)
                            .redirectOutput(log)
                            .start()
                        if (!process.waitFor(180, TimeUnit.SECONDS)) {
                            process.destroyForcibly()
                            LauncherRefreshState.Error("timeout; check launcher compilation state")
                        } else if (process.exitValue() == 0) {
                            LauncherRefreshState.Success
                        } else {
                            val detail = log.readText().takeLast(1500).trim()
                            LauncherRefreshState.Error(detail.ifEmpty { "root command failed (${process.exitValue()})" })
                        }
                    } finally {
                        log.delete()
                    }
                } catch (e: Exception) {
                    LauncherRefreshState.Error(e.localizedMessage ?: "root command failed")
                }
            }
        }
    }

    private companion object {
        // Restore speed even if a later step fails after verify was applied.
        const val SCRIPT = """
            restore_needed=0
            restore() { if [ "${'$'}restore_needed" = 1 ]; then cmd package compile -m speed -f com.zui.launcher; fi; }
            trap restore EXIT
            cmd package compile -m verify -f com.zui.launcher || exit 1
            restore_needed=1
            am force-stop com.zui.launcher || exit 1
            am start -a android.intent.action.MAIN -c android.intent.category.HOME || exit 1
            cmd package compile -m speed -f com.zui.launcher || exit 1
            restore_needed=0
            am force-stop com.zui.launcher || exit 1
            am start -a android.intent.action.MAIN -c android.intent.category.HOME || exit 1
        """
    }
}
