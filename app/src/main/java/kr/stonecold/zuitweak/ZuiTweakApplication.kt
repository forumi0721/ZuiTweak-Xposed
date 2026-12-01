package kr.stonecold.zuitweak

import android.app.Application
import android.content.Context
import kr.stonecold.zuitweak.common.SharedPrefsUtil

class ZuiTweakApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        appContext = this
        SharedPrefsUtil.registerServiceListener()
    }

    companion object {
        lateinit var appContext: Context
            private set

        val isAppContextInitialized: Boolean
            get() = ::appContext.isInitialized
    }
}
