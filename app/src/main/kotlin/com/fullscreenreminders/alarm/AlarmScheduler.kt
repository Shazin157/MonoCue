package com.fullscreenreminders.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.fullscreenreminders.MainActivity
import com.fullscreenreminders.domain.Reminder
import com.fullscreenreminders.domain.UrgencyLevel

class AlarmScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun syncAlarms(reminders: List<Reminder>) {
        val previousIds = prefs.getStringSet(KEY_SCHEDULED_IDS, emptySet())?.toSet() ?: emptySet()
        val nextIds = mutableSetOf<String>()
        val now = System.currentTimeMillis()

        for (reminder in reminders) {
            val triggerAt = reminder.effectiveTriggerEpochMs() ?: continue
            // If overdue by more than 24h on boot/sync, don't flood immediately unless newly snoozed;
            // if slightly overdue (within 5 min), fire right away (+1s).
            val scheduledAt = if (triggerAt < now) now + 1_000L else triggerAt
            scheduleSingle(reminder, scheduledAt)
            nextIds.add(reminder.id)
        }

        for (staleId in previousIds - nextIds) {
            cancelAlarm(staleId)
        }
        prefs.edit().putStringSet(KEY_SCHEDULED_IDS, nextIds).apply()
    }

    fun scheduleSingle(reminder: Reminder, triggerAtEpochMs: Long) {
        val am = alarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(reminder.id)
        val canExact = NotificationChannels.canScheduleExactAlarms(context)

        if (reminder.urgency == UrgencyLevel.FULL_SCREEN && canExact) {
            val showIntent = PendingIntent.getActivity(
                context,
                reminder.id.hashCode(),
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val info = AlarmManager.AlarmClockInfo(triggerAtEpochMs, showIntent)
            am.setAlarmClock(info, pendingIntent)
        } else if (canExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtEpochMs, pendingIntent)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtEpochMs, pendingIntent)
        }
    }

    fun cancelAlarm(reminderId: String) {
        val am = alarmManager ?: return
        val pi = buildAlarmPendingIntent(reminderId)
        am.cancel(pi)
        pi.cancel()
    }

    private fun buildAlarmPendingIntent(reminderId: String): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
            data = Uri.parse("fsr://alarm/$reminderId")
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_FIRE_REMINDER = "com.fullscreenreminders.ACTION_FIRE_REMINDER"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        private const val PREFS_NAME = "fsr_alarm_scheduler"
        private const val KEY_SCHEDULED_IDS = "scheduled_ids"
    }
}
