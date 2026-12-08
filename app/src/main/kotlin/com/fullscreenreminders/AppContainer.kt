package com.fullscreenreminders

import android.content.Context
import com.fullscreenreminders.alarm.AlarmScheduler
import com.fullscreenreminders.data.ReminderDatabaseHelper
import com.fullscreenreminders.data.ReminderRepository
import com.fullscreenreminders.data.SqliteReminderRepository
import com.fullscreenreminders.data.ThemePreferences

object AppContainer {
    @Volatile
    private var repoInstance: ReminderRepository? = null

    @Volatile
    private var schedulerInstance: AlarmScheduler? = null

    @Volatile
    private var themePrefsInstance: ThemePreferences? = null

    fun repository(context: Context): ReminderRepository {
        return repoInstance ?: synchronized(this) {
            repoInstance ?: SqliteReminderRepository(
                ReminderDatabaseHelper(context.applicationContext),
            ).also { repoInstance = it }
        }
    }

    fun alarmScheduler(context: Context): AlarmScheduler {
        return schedulerInstance ?: synchronized(this) {
            schedulerInstance ?: AlarmScheduler(context.applicationContext).also {
                schedulerInstance = it
            }
        }
    }

    fun themePreferences(context: Context): ThemePreferences {
        return themePrefsInstance ?: synchronized(this) {
            themePrefsInstance ?: ThemePreferences(context.applicationContext).also {
                themePrefsInstance = it
            }
        }
    }
}
