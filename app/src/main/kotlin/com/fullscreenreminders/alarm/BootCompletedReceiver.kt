package com.fullscreenreminders.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fullscreenreminders.AppContainer
import com.fullscreenreminders.sync.IcsSyncWorker

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val repo = AppContainer.repository(context)
            AppContainer.alarmScheduler(context).syncAlarms(repo.listReminders())
            IcsSyncWorker.schedulePeriodic(context)
        }
    }
}
