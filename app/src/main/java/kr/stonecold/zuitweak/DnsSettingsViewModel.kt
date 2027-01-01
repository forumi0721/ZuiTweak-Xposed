package kr.stonecold.zuitweak

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kr.stonecold.zuitweak.root.SuRootRunner

data class DnsSettingsState(val value: String? = null, val busy: Boolean = false, val error: Boolean = false)

class DnsSettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val mutableState = MutableStateFlow(DnsSettingsState())
    val state = mutableState.asStateFlow()
    private val root = SuRootRunner()
    private val preferences = application.getSharedPreferences("dns_setting_restore", 0)

    fun refresh() = run(null)
    fun setEnabled(enabled: Boolean) = run(enabled)

    private fun run(enabled: Boolean?) {
        if (mutableState.value.busy) return
        mutableState.value = mutableState.value.copy(busy = true, error = false)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val current = command("settings get global zux_wifi_dns_config_user")
                    if (enabled == true && current != TARGET) {
                        check(preferences.edit().putString("previous", current).commit())
                        command("settings put global zux_wifi_dns_config_user $TARGET")
                    } else if (enabled == false && current == TARGET) {
                        val previous = preferences.getString("previous", null)
                        if (previous == null || previous == "null") {
                            command("settings delete global zux_wifi_dns_config_user")
                        } else {
                            val quoted = "'" + previous.replace("'", "'\\''") + "'"
                            command("settings put global zux_wifi_dns_config_user $quoted")
                        }
                    }
                    val actual = command("settings get global zux_wifi_dns_config_user")
                    if (enabled == true) check(actual == TARGET)
                    if (enabled == false) check(actual != TARGET)
                    if (enabled == false) preferences.edit().remove("previous").commit()
                    Result.success(actual)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            mutableState.value = DnsSettingsState(value = result.getOrNull(), error = result.isFailure)
        }
    }

    private suspend fun command(script: String): String {
        val result = root.run(script, 15_000)
        check(result.exitCode == 0 && !result.timedOut) { result.error.ifBlank { "root command failed" } }
        return result.output.trim()
    }

    companion object { const val TARGET = "127.0.0.1" }
}
