package com.fullscreenreminders

import android.app.Application
import com.fullscreenreminders.alarm.NotificationChannels
import com.fullscreenreminders.sync.IcsSyncWorker

class FullScreenRemindersApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureCreated(this)
        val repo = AppContainer.repository(this)
        AppContainer.alarmScheduler(this).syncAlarms(repo.listReminders())
        IcsSyncWorker.schedulePeriodic(this)
    }
}
