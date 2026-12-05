package com.devmode.unlocker

import android.app.Application

class DevModeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: DevModeApp
            private set
    }
}
