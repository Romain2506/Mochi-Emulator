package com.mochi.emulator

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MochiApplication : Application() {
    private lateinit var settingsBackup: SettingsBackup

    override fun onCreate() {
        super.onCreate()
        settingsBackup = SettingsBackup(this)
    }
}
