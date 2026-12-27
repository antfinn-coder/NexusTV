package com.lite.tvlauncher

import android.app.Application
import com.lite.tvlauncher.data.local.SettingsStore

class LauncherApp : Application() {
    lateinit var settings: SettingsStore
        private set

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this)
    }
}
