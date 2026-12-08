package com.fullscreenreminders.domain

import kotlinx.serialization.Serializable

@Serializable
enum class UrgencyLevel {
    GENTLE,
    FULL_SCREEN,
}

@Serializable
sealed interface StrictDismissMode {
    @Serializable
    data object None : StrictDismissMode

    @Serializable
    data class Hold(val seconds: Int = 3) : StrictDismissMode

    @Serializable
    data object Slide : StrictDismissMode

    @Serializable
    data object MathChallenge : StrictDismissMode

    @Serializable
    data class TypePhrase(val phrase: String = "DONE") : StrictDismissMode
}

/**
 * Weekday numbering follows ISO 8601: 1 = Monday .. 7 = Sunday.
 */
@Serializable
sealed interface RecurrenceRule {
    @Serializable
    data object None : RecurrenceRule

    @Serializable
    data class IntervalMinutes(val minutes: Int) : RecurrenceRule

    @Serializable
    data class Daily(val interval: Int = 1) : RecurrenceRule

    @Serializable
    data class Weekly(val interval: Int = 1, val weekdays: List<Int> = emptyList()) : RecurrenceRule

    @Serializable
    data class Monthly(val interval: Int = 1, val dayOfMonth: Int? = null) : RecurrenceRule

    @Serializable
    data class RRule(val rule: String) : RecurrenceRule
}

@Serializable
sealed interface ReminderSource {
    @Serializable
    data object Manual : ReminderSource

    @Serializable
    data class DeviceCalendar(
        val calendarId: String,
        val calendarName: String,
        val eventId: String,
    ) : ReminderSource

    @Serializable
    data class IcsFeed(
        val feedId: String,
        val feedName: String,
        val uid: String,
    ) : ReminderSource
}

@Serializable
enum class ReminderStatus {
    ACTIVE,
    SNOOZED,
    COMPLETED,
}

data class Reminder(
    val id: String,
    val title: String,
    val notes: String = "",
    val dueAtEpochMs: Long,
    val snoozedUntilEpochMs: Long? = null,
    val timezone: String,
    val recurrence: RecurrenceRule = RecurrenceRule.None,
    val urgency: UrgencyLevel = UrgencyLevel.FULL_SCREEN,
    val strictDismiss: StrictDismissMode = StrictDismissMode.None,
    val snoozePresetsMinutes: List<Int> = DEFAULT_SNOOZE_PRESETS,
    val soundUri: String? = null,
    val source: ReminderSource = ReminderSource.Manual,
    val status: ReminderStatus = ReminderStatus.ACTIVE,
    val enabled: Boolean = true,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
) {
    fun effectiveTriggerEpochMs(): Long? {
        if (!enabled || status == ReminderStatus.COMPLETED) return null
        return snoozedUntilEpochMs ?: dueAtEpochMs
    }

    fun sourceKey(): String? = when (source) {
        is ReminderSource.Manual -> null
        is ReminderSource.DeviceCalendar -> "devcal:${source.calendarId}:${source.eventId}"
        is ReminderSource.IcsFeed -> "ics:${source.feedId}:${source.uid}"
    }

    fun sourceLabel(): String = when (source) {
        is ReminderSource.Manual -> "Reminder"
        is ReminderSource.DeviceCalendar -> source.calendarName.ifBlank { "Device Calendar" }
        is ReminderSource.IcsFeed -> source.feedName.ifBlank { "Calendar Feed" }
    }
}

data class ParsedReminderDraft(
    val rawInput: String,
    val title: String,
    val dueAtEpochMs: Long?,
    val recurrence: RecurrenceRule,
    val urgency: UrgencyLevel?,
    val strictDismiss: StrictDismissMode?,
    val detectedTimeLabel: String?,
    val detectedRecurrenceLabel: String?,
)

data class IcsFeedConfig(
    val id: String,
    val name: String,
    val url: String,
    val defaultUrgency: UrgencyLevel = UrgencyLevel.GENTLE,
    val defaultStrictDismiss: StrictDismissMode = StrictDismissMode.None,
    val leadMinutes: Int = 5,
    val enabled: Boolean = true,
    val lastSyncedEpochMs: Long? = null,
)

data class DeviceCalendarConfig(
    val calendarId: String,
    val displayName: String,
    val accountName: String,
    val enabled: Boolean = false,
    val defaultUrgency: UrgencyLevel = UrgencyLevel.GENTLE,
    val defaultStrictDismiss: StrictDismissMode = StrictDismissMode.None,
    val leadMinutes: Int = 5,
)

data class DeviceCalendarEvent(
    val calendarId: String,
    val calendarName: String,
    val eventId: String,
    val title: String,
    val description: String,
    val startEpochMs: Long,
    val timezone: String,
    val urgency: UrgencyLevel,
    val strictDismiss: StrictDismissMode,
    val leadMinutes: Int,
)

data class SyncSummary(
    val createdCount: Int = 0,
    val updatedCount: Int = 0,
    val removedCount: Int = 0,
)

val DEFAULT_SNOOZE_PRESETS = listOf(5, 15, 60, 1440)
