package kr.stonecold.zuitweak.common

import android.content.SharedPreferences
import io.github.libxposed.api.XposedInterface

@Suppress("unused")
object XposedPrefsUtil {
    private const val TAG = "XposedPrefsUtil"

    private var xposed: XposedInterface? = null
    private var remotePrefs: SharedPreferences? = null

    fun attach(xposed: XposedInterface) {
        if (this.xposed !== xposed) {
            this.xposed = xposed
            this.remotePrefs = null
        }
    }

    private fun getPrefs(): SharedPreferences? {
        remotePrefs?.let { return it }
        val xp = xposed ?: return null
        return try {
            xp.getRemotePreferences(Constants.PREFS_NAME).also { remotePrefs = it }
        } catch (t: Throwable) {
            XposedUtil.xposedDebug(TAG, "Failed to get remote preferences: ${t.message}")
            null
        }
    }

    fun isFeatureEnabled(featureName: String, defaultValue: Boolean = false): Boolean {
        return getOptionValue(featureName, defaultValue)
    }

    fun reload() {
        // RemotePreferences in libxposed stays synchronized automatically.
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> getOptionValue(key: String, defaultValue: T): T {
        val prefs = getPrefs() ?: return defaultValue
        return try {
            when (defaultValue) {
                is Boolean -> prefs.getBoolean(key, defaultValue) as T
                is Int -> prefs.getInt(key, defaultValue) as T
                is Float -> prefs.getFloat(key, defaultValue) as T
                is Long -> prefs.getLong(key, defaultValue) as T
                is String -> (prefs.getString(key, defaultValue) ?: defaultValue) as T
                else -> throw IllegalArgumentException("Unsupported type.")
            }
        } catch (t: Throwable) {
            XposedUtil.xposedDebug(TAG, "Failed to read preference '$key': ${t.message}")
            defaultValue
        }
    }
}
