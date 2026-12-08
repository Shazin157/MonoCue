package com.fullscreenreminders.ui.sync

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fullscreenreminders.AppContainer
import com.fullscreenreminders.domain.DeviceCalendarConfig
import com.fullscreenreminders.domain.IcsFeedConfig
import com.fullscreenreminders.domain.StrictDismissMode
import com.fullscreenreminders.domain.UrgencyLevel
import com.fullscreenreminders.sync.DeviceCalendarReader
import com.fullscreenreminders.sync.IcsSyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class CalendarSyncUiState(
    val deviceCalendars: List<DeviceCalendarConfig> = emptyList(),
    val icsFeeds: List<IcsFeedConfig> = emptyList(),
    val isSyncing: Boolean = false,
)

class CalendarSyncViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = AppContainer.repository(application)
    private val alarmScheduler = AppContainer.alarmScheduler(application)
    private val _isSyncing = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val uiState: StateFlow<CalendarSyncUiState> = combine(
        repo.deviceCalendarsFlow,
        repo.icsFeedsFlow,
        _isSyncing,
    ) { cals, feeds, syncing ->
        CalendarSyncUiState(cals, feeds, syncing)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarSyncUiState(),
    )

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun refreshDeviceCalendars() {
        viewModelScope.launch {
            val discovered = withContext(Dispatchers.IO) {
                DeviceCalendarReader.discoverCalendars(getApplication())
            }
            repo.mergeDiscoveredDeviceCalendars(discovered)
        }
    }

    fun updateDeviceCalendar(config: DeviceCalendarConfig) {
        viewModelScope.launch {
            repo.updateDeviceCalendarConfig(config)
            syncAllNow()
        }
    }

    fun addIcsFeed(
        name: String,
        url: String,
        urgency: UrgencyLevel,
        strictDismiss: StrictDismissMode,
        leadMinutes: Int,
    ) {
        viewModelScope.launch {
            val feed = repo.upsertIcsFeed(
                IcsFeedConfig(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    url = url,
                    defaultUrgency = urgency,
                    defaultStrictDismiss = strictDismiss,
                    leadMinutes = leadMinutes,
                    enabled = true,
                ),
            )
            _isSyncing.value = true
            val res = IcsSyncWorker.syncSingleFeed(getApplication(), feed.id)
            _isSyncing.value = false
            _statusMessage.value = res.fold(
                onSuccess = { "Synced ${feed.name}: +${it.createdCount} created, ${it.updatedCount} updated" },
                onFailure = { "Added feed; sync failed: ${it.message}" },
            )
        }
    }

    fun importLocalIcsFile(uri: Uri) {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                        ?: error("Could not read file")
                    val feed = repo.upsertIcsFeed(
                        IcsFeedConfig(
                            id = UUID.randomUUID().toString(),
                            name = "Imported ICS",
                            url = uri.toString(),
                            defaultUrgency = UrgencyLevel.FULL_SCREEN,
                            defaultStrictDismiss = StrictDismissMode.Hold(3),
                            leadMinutes = 5,
                            enabled = true,
                        ),
                    )
                    val summary = repo.importIcsContent(feed.id, text)
                    alarmScheduler.syncAlarms(repo.listReminders())
                    summary
                }
            }
            _isSyncing.value = false
            _statusMessage.value = result.fold(
                onSuccess = { "Imported .ics: +${it.createdCount} reminders added" },
                onFailure = { "Import failed: ${it.message}" },
            )
        }
    }

    fun deleteIcsFeed(feedId: String) {
        viewModelScope.launch {
            repo.deleteIcsFeed(feedId)
            alarmScheduler.syncAlarms(repo.listReminders())
        }
    }

    fun syncAllNow() {
        viewModelScope.launch {
            _isSyncing.value = true
            val summary = IcsSyncWorker.syncAllFeedsAndCalendars(getApplication())
            _isSyncing.value = false
            _statusMessage.value = "Sync done: +${summary.createdCount} created, ${summary.updatedCount} updated, ${summary.removedCount} removed"
        }
    }
}
