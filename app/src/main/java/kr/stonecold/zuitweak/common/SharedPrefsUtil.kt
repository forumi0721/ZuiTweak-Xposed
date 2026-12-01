package kr.stonecold.zuitweak.common

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kr.stonecold.zuitweak.HookOption

@Suppress("unused")
object SharedPrefsUtil {
    private const val TAG = "SharedPrefsUtil"
    private var sharedPreferences: SharedPreferences? = null
    private var xposedService: XposedService? = null
    private var hasRegisteredListener: Boolean = false

    var isInitialized: Boolean = false
        private set

    var onStatusChanged: ((Boolean) -> Unit)? = null

    fun registerServiceListener() {
        if (hasRegisteredListener) {
            return
        }
        hasRegisteredListener = true

        XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
            override fun onServiceBind(service: XposedService) {
                Log.d(TAG, "XposedService bound successfully. Framework: ${service.frameworkName} ${service.frameworkVersion}")
                xposedService = service
                try {
                    sharedPreferences = service.getRemotePreferences(Constants.PREFS_NAME)
                    isInitialized = true
                    onStatusChanged?.invoke(true)
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to getRemotePreferences from XposedService: ${t.message}", t)
                    isInitialized = false
                    onStatusChanged?.invoke(false)
                }
            }

            override fun onServiceDied(service: XposedService) {
                Log.w(TAG, "XposedService died")
                xposedService = null
                sharedPreferences = null
                isInitialized = false
                onStatusChanged?.invoke(false)
            }
        })
    }

    fun init(context: Context) {
        registerServiceListener()
        if (isInitialized && sharedPreferences != null) {
            return
        }

        // Fallback for reading when service is not bound yet or offline
        if (sharedPreferences == null) {
            val targetContext = context.applicationContext ?: context
            sharedPreferences = targetContext.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun syncOptions(options: List<HookOption>, isSupportedDevice: Boolean) {
        val prefs = sharedPreferences ?: return

        prefs.edit(commit = true) {
            for (option in options) {
                if (!isSupportedDevice || !option.isEnabledOption) {
                    if (prefs.contains(option.key)) {
                        remove(option.key)
                    }
                } else if (!prefs.contains(option.key)) {
                    putBoolean(option.key, option.defaultEnabled)
                }
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> getOptionValue(key: String, defaultValue: T): T {
        val prefs = sharedPreferences
            ?: throw UninitializedPropertyAccessException("SharedPrefsUtil has not been initialized. Call init(context) first.")

        return when (defaultValue) {
            is Boolean -> prefs.getBoolean(key, defaultValue) as T
            is Int -> prefs.getInt(key, defaultValue) as T
            is Float -> prefs.getFloat(key, defaultValue) as T
            is Long -> prefs.getLong(key, defaultValue) as T
            is String -> (prefs.getString(key, defaultValue) ?: defaultValue) as T
            else -> throw IllegalArgumentException("Unsupported type.")
        }
    }

    fun <T> setOptionValue(key: String, value: T) {
        val prefs = sharedPreferences
            ?: throw UninitializedPropertyAccessException("SharedPrefsUtil has not been initialized. Call init(context) first.")

        prefs.edit(commit = true) {
            when (value) {
                is Boolean -> putBoolean(key, value)
                is Int -> putInt(key, value)
                is Float -> putFloat(key, value)
                is Long -> putLong(key, value)
                is String -> putString(key, value)
                else -> throw IllegalArgumentException("Unsupported type.")
            }
        }
    }

    fun deleteOptionValue(key: String) {
        val prefs = sharedPreferences
            ?: throw UninitializedPropertyAccessException("SharedPrefsUtil has not been initialized. Call init(context) first.")

        if (prefs.contains(key)) {
            prefs.edit(commit = true) {
                remove(key)
            }
        }
    }

    fun getAllOptions(): Map<String, *> {
        val prefs = sharedPreferences
            ?: throw UninitializedPropertyAccessException("SharedPrefsUtil has not been initialized. Call init(context) first.")

        return prefs.all
    }

    fun clearAllOptions() {
        val prefs = sharedPreferences
            ?: throw UninitializedPropertyAccessException("SharedPrefsUtil has not been initialized. Call init(context) first.")

        prefs.edit(commit = true) {
            clear()
        }
    }
}
