package com.fullscreenreminders.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fullscreenreminders.AppContainer
import com.fullscreenreminders.domain.DEFAULT_SNOOZE_PRESETS
import com.fullscreenreminders.domain.NaturalLanguageParser
import com.fullscreenreminders.domain.ParsedReminderDraft
import com.fullscreenreminders.domain.RecurrenceRule
import com.fullscreenreminders.domain.Reminder
import com.fullscreenreminders.domain.ReminderStatus
import com.fullscreenreminders.domain.StrictDismissMode
import com.fullscreenreminders.domain.UrgencyLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId

data class MainUiState(
    val quickInput: String = "",
    val quickUrgency: UrgencyLevel = UrgencyLevel.FULL_SCREEN,
    val quickStrictDismiss: StrictDismissMode = StrictDismissMode.Hold(3),
    val parsedDraft: ParsedReminderDraft? = null,
    val overdueReminders: List<Reminder> = emptyList(),
    val snoozedReminders: List<Reminder> = emptyList(),
    val upcomingReminders: List<Reminder> = emptyList(),
    val completedReminders: List<Reminder> = emptyList(),
)

class MainScreenViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = AppContainer.repository(application)
    private val alarmScheduler = AppContainer.alarmScheduler(application)

    private val _quickInput = MutableStateFlow("")
    private val _quickUrgency = MutableStateFlow(UrgencyLevel.FULL_SCREEN)
    private val _quickStrictDismiss = MutableStateFlow<StrictDismissMode>(StrictDismissMode.Hold(3))
    private val _parsedDraft = MutableStateFlow<ParsedReminderDraft?>(null)
    val quickInput: StateFlow<String> = _quickInput.asStateFlow()

    val uiState: StateFlow<MainUiState> = combine(
        repo.remindersFlow,
        _quickInput,
        _quickUrgency,
        _quickStrictDismiss,
        _parsedDraft,
    ) { reminders, input, urgency, strictDismiss, draft ->
        val now = System.currentTimeMillis()
        val overdue = mutableListOf<Reminder>()
        val snoozed = mutableListOf<Reminder>()
        val upcoming = mutableListOf<Reminder>()
        val completed = mutableListOf<Reminder>()

        for (r in reminders) {
            when (r.status) {
                ReminderStatus.COMPLETED -> completed.add(r)
                ReminderStatus.SNOOZED -> snoozed.add(r)
                ReminderStatus.ACTIVE -> {
                    if (r.enabled && r.dueAtEpochMs <= now) {
                        overdue.add(r)
                    } else {
                        upcoming.add(r)
                    }
                }
            }
        }
        MainUiState(
            quickInput = input,
            quickUrgency = urgency,
            quickStrictDismiss = strictDismiss,
            parsedDraft = draft,
            overdueReminders = overdue,
            snoozedReminders = snoozed,
            upcomingReminders = upcoming,
            completedReminders = completed,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(),
    )

    fun setQuickUrgency(urgency: UrgencyLevel) {
        _quickUrgency.value = urgency
    }

    fun setQuickStrictDismiss(mode: StrictDismissMode) {
        _quickStrictDismiss.value = mode
    }

    fun onQuickInputChange(text: String) {
        _quickInput.value = text
        _parsedDraft.value = if (text.isBlank()) {
            null
        } else {
            NaturalLanguageParser.parse(text, System.currentTimeMillis(), ZoneId.systemDefault().id)
        }
    }

    fun submitQuickInput() {
        val raw = _quickInput.value.trim()
        if (raw.isEmpty()) return
        val now = System.currentTimeMillis()
        val draft = NaturalLanguageParser.parse(raw, now, ZoneId.systemDefault().id)
        val dueAt = draft.dueAtEpochMs ?: (now + 15 * 60_000L)
        val chosenUrgency = _quickUrgency.value
        val chosenStrict = if (chosenUrgency == UrgencyLevel.FULL_SCREEN) {
            _quickStrictDismiss.value
        } else {
            StrictDismissMode.None
        }

        viewModelScope.launch {
            repo.createReminder(
                title = draft.title,
                dueAtEpochMs = dueAt,
                timezone = ZoneId.systemDefault().id,
                recurrence = draft.recurrence,
                urgency = chosenUrgency,
                strictDismiss = chosenStrict,
                snoozePresetsMinutes = DEFAULT_SNOOZE_PRESETS,
                nowEpochMs = now,
            )
            alarmScheduler.syncAlarms(repo.listReminders())
            _quickInput.value = ""
            _parsedDraft.value = null
        }
    }

    fun saveReminder(
        existing: Reminder?,
        title: String,
        notes: String,
        dueAtEpochMs: Long,
        recurrence: RecurrenceRule,
        urgency: UrgencyLevel,
        strictDismiss: StrictDismissMode,
        snoozePresetsMinutes: List<Int>,
        soundUri: String?,
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            if (existing == null) {
                repo.createReminder(
                    title = title,
                    notes = notes,
                    dueAtEpochMs = dueAtEpochMs,
                    timezone = ZoneId.systemDefault().id,
                    recurrence = recurrence,
                    urgency = urgency,
                    strictDismiss = strictDismiss,
                    snoozePresetsMinutes = snoozePresetsMinutes,
                    soundUri = soundUri,
                    nowEpochMs = now,
                )
            } else {
                repo.updateReminder(
                    existing.copy(
                        title = title,
                        notes = notes,
                        dueAtEpochMs = dueAtEpochMs,
                        snoozedUntilEpochMs = null,
                        recurrence = recurrence,
                        urgency = urgency,
                        strictDismiss = strictDismiss,
                        snoozePresetsMinutes = snoozePresetsMinutes,
                        soundUri = soundUri,
                        status = ReminderStatus.ACTIVE,
                        enabled = true,
                    ),
                    nowEpochMs = now,
                )
            }
            alarmScheduler.syncAlarms(repo.listReminders())
        }
    }

    fun toggleEnabled(reminder: Reminder, enabled: Boolean) {
        viewModelScope.launch {
            repo.setReminderEnabled(reminder.id, enabled)
            alarmScheduler.syncAlarms(repo.listReminders())
        }
    }

    fun snoozeReminder(reminderId: String, minutes: Int) {
        viewModelScope.launch {
            repo.snoozeReminder(reminderId, minutes)
            alarmScheduler.syncAlarms(repo.listReminders())
        }
    }

    fun dismissReminder(reminderId: String) {
        viewModelScope.launch {
            repo.dismissReminder(reminderId)
            alarmScheduler.syncAlarms(repo.listReminders())
        }
    }

    fun deleteReminder(reminderId: String) {
        viewModelScope.launch {
            repo.deleteReminder(reminderId)
            alarmScheduler.cancelAlarm(reminderId)
            alarmScheduler.syncAlarms(repo.listReminders())
        }
    }

    fun scheduleTestFiveSecondAlarm() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            repo.createReminder(
                title = "Test Full-Screen Reminder",
                notes = "Scheduled 5 seconds from now to verify lock-screen takeover.",
                dueAtEpochMs = now + 5_000L,
                timezone = ZoneId.systemDefault().id,
                recurrence = RecurrenceRule.None,
                urgency = UrgencyLevel.FULL_SCREEN,
                strictDismiss = StrictDismissMode.Slide,
                snoozePresetsMinutes = listOf(5, 15, 60),
                nowEpochMs = now,
            )
            alarmScheduler.syncAlarms(repo.listReminders())
        }
    }
}
