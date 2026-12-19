package com.example

import android.app.Application
import com.example.data.SonicDatabase
import com.example.data.SonicRepository
import com.example.shortcuts.DpiNotificationManager

class SonicApp : Application() {
    val database: SonicDatabase by lazy { SonicDatabase.getInstance(this) }
    val repository: SonicRepository by lazy { SonicRepository(this, database.sonicDao()) }

    override fun onCreate() {
        super.onCreate()
        DpiNotificationManager.ensureChannels(this)
    }
}
