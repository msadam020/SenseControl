package com.sensecontrol.app

import android.app.Application
import com.sensecontrol.app.core.SettingsRepository

class SenseControlApp : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        settingsRepository = SettingsRepository(this)
    }

    companion object {
        lateinit var instance: SenseControlApp
            private set
    }
}
