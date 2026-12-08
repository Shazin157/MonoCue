package com.fullscreenreminders.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.fullscreenreminders.AppContainer
import com.fullscreenreminders.MainActivity
import com.fullscreenreminders.R
import com.fullscreenreminders.domain.Reminder
import com.fullscreenreminders.domain.ReminderStatus
import com.fullscreenreminders.domain.UrgencyLevel

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val reminderId = intent?.getStringExtra(AlarmScheduler.EXTRA_REMINDER_ID) ?: return
        val repo = AppContainer.repository(context)
        val reminder = repo.getReminder(reminderId) ?: return
        if (!reminder.enabled || reminder.status == ReminderStatus.COMPLETED) return

        NotificationChannels.ensureCreated(context)

        if (reminder.urgency == UrgencyLevel.FULL_SCREEN) {
            val serviceIntent = Intent(context, AlarmAudioService::class.java).apply {
                putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminder.id)
            }
            ContextCompat.startForegroundService(context, serviceIntent)
        } else {
            postGentleNotification(context, reminder)
        }
    }

    private fun postGentleNotification(context: Context, reminder: Reminder) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val openAppIntent = PendingIntent.getActivity(
            context,
            reminder.id.hashCode(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozeMins = reminder.snoozePresetsMinutes.firstOrNull() ?: 15
        val snoozePi = PendingIntent.getBroadcast(
            context,
            reminder.id.hashCode() + 10,
            Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_SNOOZE
                putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminder.id)
                putExtra(NotificationActionReceiver.EXTRA_SNOOZE_MINUTES, snoozeMins)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val dismissPi = PendingIntent.getBroadcast(
            context,
            reminder.id.hashCode() + 20,
            Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_DISMISS
                putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminder.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_GENTLE_REMINDER)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(reminder.title)
            .setContentText(reminder.notes.ifBlank { reminder.sourceLabel() })
            .setContentIntent(openAppIntent)
            .setAutoCancel(true)
            .addAction(0, "Snooze ${snoozeMins}m", snoozePi)
            .addAction(0, "Done", dismissPi)
            .build()

        nm.notify(reminder.id.hashCode(), notification)
    }
}
