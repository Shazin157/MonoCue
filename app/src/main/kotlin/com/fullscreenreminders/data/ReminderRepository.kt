package com.fullscreenreminders.data

import android.content.ContentValues
import android.database.Cursor
import com.fullscreenreminders.domain.DEFAULT_SNOOZE_PRESETS
import com.fullscreenreminders.domain.DeviceCalendarConfig
import com.fullscreenreminders.domain.DeviceCalendarEvent
import com.fullscreenreminders.domain.IcsFeedConfig
import com.fullscreenreminders.domain.IcsParser
import com.fullscreenreminders.domain.RecurrenceEngine
import com.fullscreenreminders.domain.RecurrenceRule
import com.fullscreenreminders.domain.Reminder
import com.fullscreenreminders.domain.ReminderSource
import com.fullscreenreminders.domain.ReminderStatus
import com.fullscreenreminders.domain.StrictDismissMode
import com.fullscreenreminders.domain.SyncSummary
import com.fullscreenreminders.domain.UrgencyLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.ZoneId
import java.util.UUID

interface ReminderRepository {
    val remindersFlow: Flow<List<Reminder>>
    val icsFeedsFlow: Flow<List<IcsFeedConfig>>
    val deviceCalendarsFlow: Flow<List<DeviceCalendarConfig>>

    fun listReminders(): List<Reminder>
    fun getReminder(id: String): Reminder?
    fun createReminder(
        title: String,
        notes: String = "",
        dueAtEpochMs: Long,
        timezone: String = ZoneId.systemDefault().id,
        recurrence: RecurrenceRule = RecurrenceRule.None,
        urgency: UrgencyLevel = UrgencyLevel.FULL_SCREEN,
        strictDismiss: StrictDismissMode = StrictDismissMode.Hold(3),
        snoozePresetsMinutes: List<Int> = DEFAULT_SNOOZE_PRESETS,
        soundUri: String? = null,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Reminder

    fun updateReminder(reminder: Reminder, nowEpochMs: Long = System.currentTimeMillis()): Reminder
    fun deleteReminder(id: String)
    fun setReminderEnabled(id: String, enabled: Boolean, nowEpochMs: Long = System.currentTimeMillis()): Reminder?
    fun snoozeReminder(id: String, snoozeMinutes: Int, nowEpochMs: Long = System.currentTimeMillis()): Reminder?
    fun dismissReminder(id: String, nowEpochMs: Long = System.currentTimeMillis()): Reminder?

    fun listIcsFeeds(): List<IcsFeedConfig>
    fun upsertIcsFeed(feed: IcsFeedConfig): IcsFeedConfig
    fun deleteIcsFeed(feedId: String)
    fun importIcsContent(
        feedId: String,
        icsText: String,
        defaultTimezone: String = ZoneId.systemDefault().id,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): SyncSummary

    fun listDeviceCalendars(): List<DeviceCalendarConfig>
    fun mergeDiscoveredDeviceCalendars(discovered: List<DeviceCalendarConfig>)
    fun updateDeviceCalendarConfig(config: DeviceCalendarConfig)
    fun syncDeviceCalendarEvents(
        events: List<DeviceCalendarEvent>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): SyncSummary
}

class SqliteReminderRepository(
    private val dbHelper: ReminderDatabaseHelper,
) : ReminderRepository {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val lock = Any()
    private val _reminders = MutableStateFlow<List<Reminder>>(emptyList())
    private val _icsFeeds = MutableStateFlow<List<IcsFeedConfig>>(emptyList())
    private val _deviceCalendars = MutableStateFlow<List<DeviceCalendarConfig>>(emptyList())

    override val remindersFlow: Flow<List<Reminder>> = _reminders.asStateFlow()
    override val icsFeedsFlow: Flow<List<IcsFeedConfig>> = _icsFeeds.asStateFlow()
    override val deviceCalendarsFlow: Flow<List<DeviceCalendarConfig>> = _deviceCalendars.asStateFlow()

    init {
        refreshAllFlows()
    }

    private fun refreshAllFlows() {
        _reminders.value = listReminders()
        _icsFeeds.value = listIcsFeeds()
        _deviceCalendars.value = listDeviceCalendars()
    }

    override fun listReminders(): List<Reminder> = synchronized(lock) {
        val db = dbHelper.readableDatabase
        val out = mutableListOf<Reminder>()
        db.rawQuery(
            """
            SELECT id, title, notes, due_at_epoch_ms, snoozed_until_epoch_ms, timezone,
                   recurrence_json, urgency, strict_dismiss_json, snooze_presets_json,
                   sound_uri, source_json, status, enabled, created_at_epoch_ms, updated_at_epoch_ms
            FROM reminders
            ORDER BY COALESCE(snoozed_until_epoch_ms, due_at_epoch_ms) ASC
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(cursorToReminder(cursor))
            }
        }
        out
    }

    override fun getReminder(id: String): Reminder? = synchronized(lock) {
        val db = dbHelper.readableDatabase
        db.rawQuery(
            """
            SELECT id, title, notes, due_at_epoch_ms, snoozed_until_epoch_ms, timezone,
                   recurrence_json, urgency, strict_dismiss_json, snooze_presets_json,
                   sound_uri, source_json, status, enabled, created_at_epoch_ms, updated_at_epoch_ms
            FROM reminders WHERE id = ?
            """.trimIndent(),
            arrayOf(id),
        ).use { cursor ->
            if (cursor.moveToFirst()) cursorToReminder(cursor) else null
        }
    }

    override fun createReminder(
        title: String,
        notes: String,
        dueAtEpochMs: Long,
        timezone: String,
        recurrence: RecurrenceRule,
        urgency: UrgencyLevel,
        strictDismiss: StrictDismissMode,
        snoozePresetsMinutes: List<Int>,
        soundUri: String?,
        nowEpochMs: Long,
    ): Reminder {
        val cleanTitle = title.trim().ifBlank { "Untitled Reminder" }
        val presets = snoozePresetsMinutes.ifEmpty { DEFAULT_SNOOZE_PRESETS }
        val reminder = Reminder(
            id = UUID.randomUUID().toString(),
            title = cleanTitle,
            notes = notes.trim(),
            dueAtEpochMs = dueAtEpochMs,
            snoozedUntilEpochMs = null,
            timezone = timezone.ifBlank { ZoneId.systemDefault().id },
            recurrence = recurrence,
            urgency = urgency,
            strictDismiss = strictDismiss,
            snoozePresetsMinutes = presets,
            soundUri = soundUri,
            source = ReminderSource.Manual,
            status = ReminderStatus.ACTIVE,
            enabled = true,
            createdAtEpochMs = nowEpochMs,
            updatedAtEpochMs = nowEpochMs,
        )
        synchronized(lock) {
            upsertReminderInternal(reminder)
            _reminders.value = listReminders()
        }
        return reminder
    }

    override fun updateReminder(reminder: Reminder, nowEpochMs: Long): Reminder {
        val updated = reminder.copy(
            title = reminder.title.trim().ifBlank { "Untitled Reminder" },
            snoozePresetsMinutes = reminder.snoozePresetsMinutes.ifEmpty { DEFAULT_SNOOZE_PRESETS },
            updatedAtEpochMs = nowEpochMs,
        )
        synchronized(lock) {
            upsertReminderInternal(updated)
            _reminders.value = listReminders()
        }
        return updated
    }

    override fun deleteReminder(id: String) {
        synchronized(lock) {
            dbHelper.writableDatabase.delete("reminders", "id = ?", arrayOf(id))
            _reminders.value = listReminders()
        }
    }

    override fun setReminderEnabled(id: String, enabled: Boolean, nowEpochMs: Long): Reminder? =
        synchronized(lock) {
            val existing = getReminder(id) ?: return null
            val nextStatus = if (enabled && existing.status == ReminderStatus.COMPLETED) {
                ReminderStatus.ACTIVE
            } else {
                existing.status
            }
            val updated = existing.copy(
                enabled = enabled,
                status = nextStatus,
                updatedAtEpochMs = nowEpochMs,
            )
            upsertReminderInternal(updated)
            _reminders.value = listReminders()
            updated
        }

    override fun snoozeReminder(id: String, snoozeMinutes: Int, nowEpochMs: Long): Reminder? =
        synchronized(lock) {
            val existing = getReminder(id) ?: return null
            val snoozed = RecurrenceEngine.applySnooze(existing, snoozeMinutes, nowEpochMs)
            upsertReminderInternal(snoozed)
            _reminders.value = listReminders()
            snoozed
        }

    override fun dismissReminder(id: String, nowEpochMs: Long): Reminder? =
        synchronized(lock) {
            val existing = getReminder(id) ?: return null
            val dismissed = RecurrenceEngine.applyDismiss(existing, nowEpochMs)
            upsertReminderInternal(dismissed)
            _reminders.value = listReminders()
            dismissed
        }

    override fun listIcsFeeds(): List<IcsFeedConfig> = synchronized(lock) {
        val out = mutableListOf<IcsFeedConfig>()
        dbHelper.readableDatabase.rawQuery(
            """
            SELECT id, name, url, default_urgency, default_strict_dismiss_json,
                   lead_minutes, enabled, last_synced_epoch_ms
            FROM ics_feeds ORDER BY name ASC
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(cursorToFeed(cursor))
            }
        }
        out
    }

    override fun upsertIcsFeed(feed: IcsFeedConfig): IcsFeedConfig = synchronized(lock) {
        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put("id", feed.id)
            put("name", feed.name.trim().ifBlank { "Calendar Feed" })
            put("url", feed.url.trim())
            put("default_urgency", feed.defaultUrgency.name)
            put("default_strict_dismiss_json", json.encodeToString(feed.defaultStrictDismiss))
            put("lead_minutes", feed.leadMinutes.coerceAtLeast(0))
            put("enabled", if (feed.enabled) 1 else 0)
            if (feed.lastSyncedEpochMs != null) {
                put("last_synced_epoch_ms", feed.lastSyncedEpochMs)
            } else {
                putNull("last_synced_epoch_ms")
            }
        }
        db.insertWithOnConflict("ics_feeds", null, values, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        _icsFeeds.value = listIcsFeeds()
        feed
    }

    override fun deleteIcsFeed(feedId: String) {
        synchronized(lock) {
            val db = dbHelper.writableDatabase
            db.delete("reminders", "source_key LIKE ?", arrayOf("ics:$feedId:%"))
            db.delete("ics_feeds", "id = ?", arrayOf(feedId))
            _reminders.value = listReminders()
            _icsFeeds.value = listIcsFeeds()
        }
    }

    override fun importIcsContent(
        feedId: String,
        icsText: String,
        defaultTimezone: String,
        nowEpochMs: Long,
    ): SyncSummary = synchronized(lock) {
        val feed = listIcsFeeds().firstOrNull { it.id == feedId } ?: return SyncSummary()
        if (!feed.enabled) return SyncSummary()

        val parsed = IcsParser.parseEvents(icsText, defaultTimezone)
        val leadMs = feed.leadMinutes.coerceAtLeast(0).toLong() * 60_000L
        val seenKeys = mutableSetOf<String>()
        var created = 0
        var updated = 0

        val existingByKey = listReminders()
            .mapNotNull { r -> r.sourceKey()?.let { it to r } }
            .toMap()

        for (evt in parsed) {
            if (evt.cancelled) continue
            val baseDue = evt.startEpochMs - leadMs
            val nextDue = if (baseDue > nowEpochMs) {
                baseDue
            } else {
                RecurrenceEngine.nextOccurrenceEpochMs(baseDue, nowEpochMs, evt.timezone, evt.recurrence)
            } ?: continue

            val source = ReminderSource.IcsFeed(feed.id, feed.name, evt.uid)
            val key = "ics:${feed.id}:${evt.uid}"
            seenKeys.add(key)

            val existing = existingByKey[key]
            if (existing != null) {
                if (existing.title != evt.summary ||
                    existing.notes != evt.description ||
                    existing.dueAtEpochMs != nextDue
                ) {
                    upsertReminderInternal(
                        existing.copy(
                            title = evt.summary,
                            notes = evt.description,
                            dueAtEpochMs = nextDue,
                            timezone = evt.timezone,
                            recurrence = evt.recurrence,
                            updatedAtEpochMs = nowEpochMs,
                        ),
                    )
                    updated++
                }
            } else {
                upsertReminderInternal(
                    Reminder(
                        id = UUID.randomUUID().toString(),
                        title = evt.summary,
                        notes = evt.description,
                        dueAtEpochMs = nextDue,
                        timezone = evt.timezone,
                        recurrence = evt.recurrence,
                        urgency = feed.defaultUrgency,
                        strictDismiss = feed.defaultStrictDismiss,
                        snoozePresetsMinutes = DEFAULT_SNOOZE_PRESETS,
                        source = source,
                        status = ReminderStatus.ACTIVE,
                        enabled = true,
                        createdAtEpochMs = nowEpochMs,
                        updatedAtEpochMs = nowEpochMs,
                    ),
                )
                created++
            }
        }

        var removed = 0
        for ((key, rem) in existingByKey) {
            if (key.startsWith("ics:${feed.id}:") && !seenKeys.contains(key) && rem.status != ReminderStatus.SNOOZED) {
                dbHelper.writableDatabase.delete("reminders", "id = ?", arrayOf(rem.id))
                removed++
            }
        }

        upsertIcsFeed(feed.copy(lastSyncedEpochMs = nowEpochMs))
        _reminders.value = listReminders()
        SyncSummary(created, updated, removed)
    }

    override fun listDeviceCalendars(): List<DeviceCalendarConfig> = synchronized(lock) {
        val out = mutableListOf<DeviceCalendarConfig>()
        dbHelper.readableDatabase.rawQuery(
            """
            SELECT calendar_id, display_name, account_name, enabled, default_urgency,
                   default_strict_dismiss_json, lead_minutes
            FROM device_calendars ORDER BY display_name ASC
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(cursorToDeviceCalendar(cursor))
            }
        }
        out
    }

    override fun mergeDiscoveredDeviceCalendars(discovered: List<DeviceCalendarConfig>) =
        synchronized(lock) {
            val existing = listDeviceCalendars().associateBy { it.calendarId }
            val db = dbHelper.writableDatabase
            for (cal in discovered) {
                val prev = existing[cal.calendarId]
                val merged = if (prev != null) {
                    prev.copy(displayName = cal.displayName, accountName = cal.accountName)
                } else {
                    cal
                }
                val values = ContentValues().apply {
                    put("calendar_id", merged.calendarId)
                    put("display_name", merged.displayName)
                    put("account_name", merged.accountName)
                    put("enabled", if (merged.enabled) 1 else 0)
                    put("default_urgency", merged.defaultUrgency.name)
                    put("default_strict_dismiss_json", json.encodeToString(merged.defaultStrictDismiss))
                    put("lead_minutes", merged.leadMinutes)
                }
                db.insertWithOnConflict("device_calendars", null, values, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
            }
            _deviceCalendars.value = listDeviceCalendars()
        }

    override fun updateDeviceCalendarConfig(config: DeviceCalendarConfig) = synchronized(lock) {
        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put("calendar_id", config.calendarId)
            put("display_name", config.displayName)
            put("account_name", config.accountName)
            put("enabled", if (config.enabled) 1 else 0)
            put("default_urgency", config.defaultUrgency.name)
            put("default_strict_dismiss_json", json.encodeToString(config.defaultStrictDismiss))
            put("lead_minutes", config.leadMinutes.coerceAtLeast(0))
        }
        db.insertWithOnConflict("device_calendars", null, values, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        if (!config.enabled) {
            db.delete("reminders", "source_key LIKE ?", arrayOf("devcal:${config.calendarId}:%"))
            _reminders.value = listReminders()
        }
        _deviceCalendars.value = listDeviceCalendars()
    }

    override fun syncDeviceCalendarEvents(
        events: List<DeviceCalendarEvent>,
        nowEpochMs: Long,
    ): SyncSummary = synchronized(lock) {
        val existingByKey = listReminders()
            .mapNotNull { r -> r.sourceKey()?.let { it to r } }
            .toMap()

        val seenKeys = mutableSetOf<String>()
        var created = 0
        var updated = 0

        for (evt in events) {
            val dueMs = evt.startEpochMs - evt.leadMinutes.coerceAtLeast(0).toLong() * 60_000L
            if (dueMs <= nowEpochMs - 60_000L) continue

            val source = ReminderSource.DeviceCalendar(evt.calendarId, evt.calendarName, evt.eventId)
            val key = "devcal:${evt.calendarId}:${evt.eventId}"
            seenKeys.add(key)

            val existing = existingByKey[key]
            if (existing != null) {
                if (existing.title != evt.title ||
                    existing.notes != evt.description ||
                    existing.dueAtEpochMs != dueMs ||
                    existing.urgency != evt.urgency ||
                    existing.strictDismiss != evt.strictDismiss
                ) {
                    upsertReminderInternal(
                        existing.copy(
                            title = evt.title,
                            notes = evt.description,
                            dueAtEpochMs = dueMs,
                            timezone = evt.timezone,
                            urgency = evt.urgency,
                            strictDismiss = evt.strictDismiss,
                            updatedAtEpochMs = nowEpochMs,
                        ),
                    )
                    updated++
                }
            } else {
                upsertReminderInternal(
                    Reminder(
                        id = UUID.randomUUID().toString(),
                        title = evt.title,
                        notes = evt.description,
                        dueAtEpochMs = dueMs,
                        timezone = evt.timezone,
                        recurrence = RecurrenceRule.None,
                        urgency = evt.urgency,
                        strictDismiss = evt.strictDismiss,
                        snoozePresetsMinutes = DEFAULT_SNOOZE_PRESETS,
                        source = source,
                        status = ReminderStatus.ACTIVE,
                        enabled = true,
                        createdAtEpochMs = nowEpochMs,
                        updatedAtEpochMs = nowEpochMs,
                    ),
                )
                created++
            }
        }

        var removed = 0
        for ((key, rem) in existingByKey) {
            if (key.startsWith("devcal:") && !seenKeys.contains(key) && rem.status != ReminderStatus.SNOOZED) {
                dbHelper.writableDatabase.delete("reminders", "id = ?", arrayOf(rem.id))
                removed++
            }
        }

        _reminders.value = listReminders()
        SyncSummary(created, updated, removed)
    }

    private fun upsertReminderInternal(reminder: Reminder) {
        val values = ContentValues().apply {
            put("id", reminder.id)
            put("title", reminder.title)
            put("notes", reminder.notes)
            put("due_at_epoch_ms", reminder.dueAtEpochMs)
            if (reminder.snoozedUntilEpochMs != null) {
                put("snoozed_until_epoch_ms", reminder.snoozedUntilEpochMs)
            } else {
                putNull("snoozed_until_epoch_ms")
            }
            put("timezone", reminder.timezone)
            put("recurrence_json", json.encodeToString(reminder.recurrence))
            put("urgency", reminder.urgency.name)
            put("strict_dismiss_json", json.encodeToString(reminder.strictDismiss))
            put("snooze_presets_json", json.encodeToString(reminder.snoozePresetsMinutes))
            if (reminder.soundUri != null) put("sound_uri", reminder.soundUri) else putNull("sound_uri")
            put("source_json", json.encodeToString(reminder.source))
            val key = reminder.sourceKey()
            if (key != null) put("source_key", key) else putNull("source_key")
            put("status", reminder.status.name)
            put("enabled", if (reminder.enabled) 1 else 0)
            put("created_at_epoch_ms", reminder.createdAtEpochMs)
            put("updated_at_epoch_ms", reminder.updatedAtEpochMs)
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            "reminders",
            null,
            values,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    private fun cursorToReminder(cursor: Cursor): Reminder {
        val recurrenceJson = cursor.getString(6)
        val urgencyStr = cursor.getString(7)
        val strictJson = cursor.getString(8)
        val presetsJson = cursor.getString(9)
        val sourceJson = cursor.getString(11)
        val statusStr = cursor.getString(12)

        return Reminder(
            id = cursor.getString(0),
            title = cursor.getString(1),
            notes = cursor.getString(2),
            dueAtEpochMs = cursor.getLong(3),
            snoozedUntilEpochMs = if (cursor.isNull(4)) null else cursor.getLong(4),
            timezone = cursor.getString(5),
            recurrence = runCatching { json.decodeFromString<RecurrenceRule>(recurrenceJson) }
                .getOrDefault(RecurrenceRule.None),
            urgency = runCatching { UrgencyLevel.valueOf(urgencyStr) }
                .getOrDefault(UrgencyLevel.FULL_SCREEN),
            strictDismiss = runCatching { json.decodeFromString<StrictDismissMode>(strictJson) }
                .getOrDefault(StrictDismissMode.None),
            snoozePresetsMinutes = runCatching { json.decodeFromString<List<Int>>(presetsJson) }
                .getOrDefault(DEFAULT_SNOOZE_PRESETS),
            soundUri = if (cursor.isNull(10)) null else cursor.getString(10),
            source = runCatching { json.decodeFromString<ReminderSource>(sourceJson) }
                .getOrDefault(ReminderSource.Manual),
            status = runCatching { ReminderStatus.valueOf(statusStr) }
                .getOrDefault(ReminderStatus.ACTIVE),
            enabled = cursor.getInt(13) != 0,
            createdAtEpochMs = cursor.getLong(14),
            updatedAtEpochMs = cursor.getLong(15),
        )
    }

    private fun cursorToFeed(cursor: Cursor): IcsFeedConfig {
        val urgencyStr = cursor.getString(3)
        val strictJson = cursor.getString(4)
        return IcsFeedConfig(
            id = cursor.getString(0),
            name = cursor.getString(1),
            url = cursor.getString(2),
            defaultUrgency = runCatching { UrgencyLevel.valueOf(urgencyStr) }
                .getOrDefault(UrgencyLevel.GENTLE),
            defaultStrictDismiss = runCatching { json.decodeFromString<StrictDismissMode>(strictJson) }
                .getOrDefault(StrictDismissMode.None),
            leadMinutes = cursor.getInt(5),
            enabled = cursor.getInt(6) != 0,
            lastSyncedEpochMs = if (cursor.isNull(7)) null else cursor.getLong(7),
        )
    }

    private fun cursorToDeviceCalendar(cursor: Cursor): DeviceCalendarConfig {
        val urgencyStr = cursor.getString(4)
        val strictJson = cursor.getString(5)
        return DeviceCalendarConfig(
            calendarId = cursor.getString(0),
            displayName = cursor.getString(1),
            accountName = cursor.getString(2),
            enabled = cursor.getInt(3) != 0,
            defaultUrgency = runCatching { UrgencyLevel.valueOf(urgencyStr) }
                .getOrDefault(UrgencyLevel.GENTLE),
            defaultStrictDismiss = runCatching { json.decodeFromString<StrictDismissMode>(strictJson) }
                .getOrDefault(StrictDismissMode.None),
            leadMinutes = cursor.getInt(6),
        )
    }
}
