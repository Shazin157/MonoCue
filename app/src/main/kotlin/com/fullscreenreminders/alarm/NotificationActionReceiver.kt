package com.fullscreenreminders.alarm

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fullscreenreminders.AppContainer

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val reminderId = intent?.getStringExtra(AlarmScheduler.EXTRA_REMINDER_ID) ?: return
        val repo = AppContainer.repository(context)
        val scheduler = AppContainer.alarmScheduler(context)

        when (intent.action) {
            ACTION_SNOOZE -> {
                val mins = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 15)
                repo.snoozeReminder(reminderId, mins)
                AlarmAudioService.stop(context)
                context.getSystemService(NotificationManager::class.java)?.cancel(reminderId.hashCode())
                scheduler.syncAlarms(repo.listReminders())
            }
            ACTION_DISMISS -> {
                repo.dismissReminder(reminderId)
                AlarmAudioService.stop(context)
                context.getSystemService(NotificationManager::class.java)?.cancel(reminderId.hashCode())
                scheduler.syncAlarms(repo.listReminders())
            }
        }
    }

    companion object {
        const val ACTION_SNOOZE = "com.fullscreenreminders.ACTION_SNOOZE"
        const val ACTION_DISMISS = "com.fullscreenreminders.ACTION_DISMISS"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    }
}
