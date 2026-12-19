package com.example

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import com.example.data.local.AppDatabase
import com.example.data.repository.MedicationRepository
import com.example.reminder.NotificationSoundManager
import com.example.util.RtlLocaleHelper

class MedReminderApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val repository: MedicationRepository by lazy { MedicationRepository(database) }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(RtlLocaleHelper.applyPersianRtlContext(base))
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(RtlLocaleHelper.applyPersianRtlConfiguration(newConfig))
    }

    override fun onCreate() {
        super.onCreate()
        NotificationSoundManager.ensureInitialChannelsIfAbsent(this)
    }
}
