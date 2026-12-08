package com.fullscreenreminders.ui.sync

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fullscreenreminders.alarm.NotificationChannels
import com.fullscreenreminders.domain.StrictDismissMode
import com.fullscreenreminders.domain.UrgencyLevel
import com.fullscreenreminders.ui.theme.ThemedCard
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CalendarSyncScreen(
    onBack: () -> Unit,
    viewModel: CalendarSyncViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var hasCalendarPerm by remember {
        mutableStateOf(NotificationChannels.hasReadCalendarPermission(context))
    }
    var showAddUrlDialog by remember { mutableStateOf(false) }

    val calendarPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCalendarPerm = granted
        if (granted) viewModel.refreshDeviceCalendars()
    }

    val openIcsFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importLocalIcsFile(uri)
    }

    LaunchedEffect(hasCalendarPerm) {
        if (hasCalendarPerm) viewModel.refreshDeviceCalendars()
    }

    LaunchedEffect(statusMsg) {
        val msg = statusMsg ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Calendar & ICS Sync", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.syncAllNow() }, enabled = !state.isSyncing) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Sync All Now")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.isSyncing) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            // Device Calendars Section
            item {
                Text(
                    "Device Calendars",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (!hasCalendarPerm) {
                item {
                    ThemedCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Allow calendar read access to trigger full-screen alerts for events on your phone's calendars.")
                            Button(onClick = { calendarPermLauncher.launch(Manifest.permission.READ_CALENDAR) }) {
                                Text("Grant Calendar Permission")
                            }
                        }
                    }
                }
            } else if (state.deviceCalendars.isEmpty()) {
                item {
                    ThemedCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("No visible device calendars found.")
                            TextButton(onClick = { viewModel.refreshDeviceCalendars() }) {
                                Text("Refresh")
                            }
                        }
                    }
                }
            } else {
                items(state.deviceCalendars, key = { it.calendarId }) { cal ->
                    ThemedCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cal.displayName, fontWeight = FontWeight.SemiBold)
                                    if (cal.accountName.isNotBlank()) {
                                        Text(
                                            cal.accountName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = cal.enabled,
                                    onCheckedChange = { enabled ->
                                        viewModel.updateDeviceCalendar(cal.copy(enabled = enabled))
                                    },
                                )
                            }
                            if (cal.enabled) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = cal.defaultUrgency == UrgencyLevel.FULL_SCREEN,
                                        onClick = {
                                            val next = if (cal.defaultUrgency == UrgencyLevel.FULL_SCREEN) {
                                                UrgencyLevel.GENTLE
                                            } else {
                                                UrgencyLevel.FULL_SCREEN
                                            }
                                            viewModel.updateDeviceCalendar(cal.copy(defaultUrgency = next))
                                        },
                                        label = {
                                            Text(
                                                if (cal.defaultUrgency == UrgencyLevel.FULL_SCREEN) {
                                                    "Urgency: Full-Screen"
                                                } else {
                                                    "Urgency: Gentle"
                                                },
                                            )
                                        },
                                    )
                                    listOf(0, 5, 15).forEach { lead ->
                                        FilterChip(
                                            selected = cal.leadMinutes == lead,
                                            onClick = {
                                                viewModel.updateDeviceCalendar(cal.copy(leadMinutes = lead))
                                            },
                                            label = { Text(if (lead == 0) "At start" else "${lead}m before") },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ICS Subscription Feeds Section
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    ".ics Calendar Feeds & Files",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { showAddUrlDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.AddLink, contentDescription = null)
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                        Text("Add .ics URL")
                    }
                    OutlinedButton(
                        onClick = { openIcsFileLauncher.launch(arrayOf("text/calendar", "text/*", "*/*")) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = null)
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                        Text("Import File")
                    }
                }
            }

            items(state.icsFeeds, key = { it.id }) { feed ->
                ThemedCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(feed.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                feed.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                            val lastSync = feed.lastSyncedEpochMs?.let {
                                Instant.ofEpochMilli(it)
                                    .atZone(ZoneId.systemDefault())
                                    .format(DateTimeFormatter.ofPattern("MMM d, h:mm a"))
                            } ?: "Never synced"
                            Text(
                                "${feed.defaultUrgency.name} • ${feed.leadMinutes}m before • $lastSync",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        IconButton(onClick = { viewModel.deleteIcsFeed(feed.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete Feed")
                        }
                    }
                }
            }
        }
    }

    if (showAddUrlDialog) {
        AddIcsFeedDialog(
            onDismiss = { showAddUrlDialog = false },
            onAdd = { name, url, urgency, lead ->
                viewModel.addIcsFeed(
                    name = name,
                    url = url,
                    urgency = urgency,
                    strictDismiss = if (urgency == UrgencyLevel.FULL_SCREEN) StrictDismissMode.Hold(3) else StrictDismissMode.None,
                    leadMinutes = lead,
                )
                showAddUrlDialog = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddIcsFeedDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, url: String, urgency: UrgencyLevel, leadMinutes: Int) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var urgency by remember { mutableStateOf(UrgencyLevel.FULL_SCREEN) }
    var leadMinutes by remember { mutableIntStateOf(5) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Subscribe to .ics Feed") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Feed Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("https:// or webcal:// URL") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = urgency == UrgencyLevel.FULL_SCREEN,
                        onClick = { urgency = UrgencyLevel.FULL_SCREEN },
                        label = { Text("Full-Screen") },
                    )
                    FilterChip(
                        selected = urgency == UrgencyLevel.GENTLE,
                        onClick = { urgency = UrgencyLevel.GENTLE },
                        label = { Text("Gentle") },
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 5, 15).forEach { mins ->
                        FilterChip(
                            selected = leadMinutes == mins,
                            onClick = { leadMinutes = mins },
                            label = { Text(if (mins == 0) "At start" else "${mins}m before") },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, url, urgency, leadMinutes) },
                enabled = url.isNotBlank(),
            ) {
                Text("Add & Sync")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
