package com.fullscreenreminders.sync

import android.content.ContentUris
import android.content.Context
import android.provider.CalendarContract
import com.fullscreenreminders.alarm.NotificationChannels
import com.fullscreenreminders.domain.DeviceCalendarConfig
import com.fullscreenreminders.domain.DeviceCalendarEvent
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object DeviceCalendarReader {
    fun discoverCalendars(context: Context): List<DeviceCalendarConfig> {
        if (!NotificationChannels.hasReadCalendarPermission(context)) return emptyList()

        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.VISIBLE,
        )

        val out = mutableListOf<DeviceCalendarConfig>()
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME + " ASC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0).toString()
                    val name = cursor.getString(1) ?: "Calendar"
                    val account = cursor.getString(2) ?: ""
                    out.add(
                        DeviceCalendarConfig(
                            calendarId = id,
                            displayName = name,
                            accountName = account,
                            enabled = false,
                        ),
                    )
                }
            }
        }
        return out
    }

    fun readUpcomingEvents(
        context: Context,
        enabledConfigs: List<DeviceCalendarConfig>,
        horizonDays: Long = 14L,
    ): List<DeviceCalendarEvent> {
        if (!NotificationChannels.hasReadCalendarPermission(context)) return emptyList()
        val activeConfigs = enabledConfigs.filter { it.enabled }.associateBy { it.calendarId }
        if (activeConfigs.isEmpty()) return emptyList()

        val now = System.currentTimeMillis()
        val startRange = now - TimeUnit.MINUTES.toMillis(5)
        val endRange = now + TimeUnit.DAYS.toMillis(horizonDays)

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startRange)
        ContentUris.appendId(builder, endRange)

        val projection = arrayOf(
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.EVENT_TIMEZONE,
            CalendarContract.Instances.ALL_DAY,
        )

        val events = mutableListOf<DeviceCalendarEvent>()
        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                CalendarContract.Instances.BEGIN + " ASC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val calId = cursor.getLong(0).toString()
                    val cfg = activeConfigs[calId] ?: continue
                    val eventId = cursor.getLong(1).toString()
                    val title = cursor.getString(2)?.takeIf { it.isNotBlank() } ?: "(Untitled Event)"
                    val desc = cursor.getString(3) ?: ""
                    val beginMs = cursor.getLong(4)
                    val tz = cursor.getString(5)?.takeIf { it.isNotBlank() } ?: ZoneId.systemDefault().id
                    val allDay = cursor.getInt(6) != 0
                    if (allDay) continue

                    events.add(
                        DeviceCalendarEvent(
                            calendarId = calId,
                            calendarName = cfg.displayName,
                            eventId = "${eventId}_$beginMs",
                            title = title,
                            description = desc,
                            startEpochMs = beginMs,
                            timezone = tz,
                            urgency = cfg.defaultUrgency,
                            strictDismiss = cfg.defaultStrictDismiss,
                            leadMinutes = cfg.leadMinutes,
                        ),
                    )
                }
            }
        }
        return events
    }
}
