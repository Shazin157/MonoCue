package com.fullscreenreminders.ui.main

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fullscreenreminders.AppContainer
import com.fullscreenreminders.alarm.NotificationChannels
import com.fullscreenreminders.domain.RecurrenceRule
import com.fullscreenreminders.domain.Reminder
import com.fullscreenreminders.domain.ReminderStatus
import com.fullscreenreminders.domain.StrictDismissMode
import com.fullscreenreminders.domain.UrgencyLevel
import com.fullscreenreminders.ui.theme.AppBrandMark
import com.fullscreenreminders.ui.theme.LocalAppThemeTokens
import com.fullscreenreminders.ui.theme.ThemedCard
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MainScreen(
    onOpenCalendarSync: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: MainScreenViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val themePrefs = remember { AppContainer.themePreferences(context) }
    val themeSettings by themePrefs.settings.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showEditor by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }
    var permissionTick by remember { mutableIntStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { permissionTick++ }

    val hasNotifications = remember(permissionTick) {
        NotificationChannels.hasPostNotificationsPermission(context)
    }
    val canExactAlarms = remember(permissionTick) {
        NotificationChannels.canScheduleExactAlarms(context)
    }
    val canFullScreen = remember(permissionTick) {
        NotificationChannels.canUseFullScreenIntent(context)
    }
    val canOverlay = remember(permissionTick) {
        NotificationChannels.canDrawOverlays(context)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppBrandMark(size = 32.dp)
                        Column {
                            Text(
                                text = "MonoCue",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Never miss what matters",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onOpenCalendarSync) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = "Calendar & ICS Sync")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingReminder = null
                    showEditor = true
                },
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "New Reminder")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!themeSettings.permissionsBannerDismissed &&
                (!hasNotifications || !canExactAlarms || !canFullScreen || !canOverlay)
            ) {
                item(key = "permissions_card") {
                    PermissionsCard(
                        hasNotifications = hasNotifications,
                        canExactAlarms = canExactAlarms,
                        canFullScreen = canFullScreen,
                        canOverlay = canOverlay,
                        onRequestNotifications = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onOpenExactAlarms = { NotificationChannels.openExactAlarmSettings(context) },
                        onOpenFullScreenIntent = { NotificationChannels.openFullScreenIntentSettings(context) },
                        onOpenOverlaySettings = { NotificationChannels.openOverlaySettings(context) },
                        onDismissBanner = { themePrefs.setPermissionsBannerDismissed(true) },
                    )
                }
            }

            // Quick Natural-Language Entry
            item(key = "quick_add") {
                ThemedCard(elevated = true) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = state.quickInput,
                            onValueChange = viewModel::onQuickInputChange,
                            placeholder = {
                                Text("e.g. Drink water in 30m")
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { viewModel.submitQuickInput() }),
                            modifier = Modifier.weight(1f),
                        )
                        FilledIconButton(
                            onClick = { viewModel.submitQuickInput() },
                            enabled = state.quickInput.isNotBlank(),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Quick Add")
                        }
                    }

                    val draft = state.parsedDraft
                    if (draft != null && (draft.detectedTimeLabel != null || draft.detectedRecurrenceLabel != null)) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            draft.detectedTimeLabel?.let { lbl ->
                                SuggestionChip(
                                    onClick = {
                                        editingReminder = null
                                        showEditor = true
                                    },
                                    label = { Text(lbl) },
                                    icon = {
                                        Icon(
                                            Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }
                            draft.detectedRecurrenceLabel?.let { lbl ->
                                SuggestionChip(
                                    onClick = {
                                        editingReminder = null
                                        showEditor = true
                                    },
                                    label = { Text(lbl) },
                                    icon = {
                                        Icon(
                                            Icons.Rounded.Repeat,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Interactive Quick-Add Toggles (replacing !tags)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FilterChip(
                            selected = state.quickUrgency == UrgencyLevel.FULL_SCREEN,
                            onClick = { viewModel.setQuickUrgency(UrgencyLevel.FULL_SCREEN) },
                            label = { Text("Full-Screen") },
                        )
                        FilterChip(
                            selected = state.quickUrgency == UrgencyLevel.GENTLE,
                            onClick = { viewModel.setQuickUrgency(UrgencyLevel.GENTLE) },
                            label = { Text("Gentle") },
                        )
                    }

                    if (state.quickUrgency == UrgencyLevel.FULL_SCREEN) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(
                                "Tap" to StrictDismissMode.None,
                                "Hold 3s" to StrictDismissMode.Hold(3),
                                "Slide" to StrictDismissMode.Slide,
                            ).forEach { (label, mode) ->
                                FilterChip(
                                    selected = state.quickStrictDismiss == mode,
                                    onClick = { viewModel.setQuickStrictDismiss(mode) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }
            }

            if (state.overdueReminders.isNotEmpty()) {
                item(key = "hdr_overdue") {
                    SectionTitle("Due / Overdue (${state.overdueReminders.size})")
                }
                items(state.overdueReminders, key = { it.id }) { reminder ->
                    ReminderCard(
                        reminder = reminder,
                        isOverdue = true,
                        onToggleEnabled = { viewModel.toggleEnabled(reminder, it) },
                        onSnooze = { viewModel.snoozeReminder(reminder.id, it) },
                        onDismiss = { viewModel.dismissReminder(reminder.id) },
                        onEdit = {
                            editingReminder = reminder
                            showEditor = true
                        },
                        onDelete = { viewModel.deleteReminder(reminder.id) },
                    )
                }
            }

            if (state.snoozedReminders.isNotEmpty()) {
                item(key = "hdr_snoozed") {
                    SectionTitle("Snoozed (${state.snoozedReminders.size})")
                }
                items(state.snoozedReminders, key = { it.id }) { reminder ->
                    ReminderCard(
                        reminder = reminder,
                        isOverdue = false,
                        onToggleEnabled = { viewModel.toggleEnabled(reminder, it) },
                        onSnooze = { viewModel.snoozeReminder(reminder.id, it) },
                        onDismiss = { viewModel.dismissReminder(reminder.id) },
                        onEdit = {
                            editingReminder = reminder
                            showEditor = true
                        },
                        onDelete = { viewModel.deleteReminder(reminder.id) },
                    )
                }
            }

            item(key = "hdr_upcoming") {
                SectionTitle("Upcoming (${state.upcomingReminders.size})")
            }
            if (state.upcomingReminders.isEmpty() && state.overdueReminders.isEmpty() && state.snoozedReminders.isEmpty()) {
                item(key = "empty_state") {
                    ThemedCard(modifier = Modifier.fillMaxWidth(), contentPadding = 24.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(36.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "No reminders scheduled",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Type above like \"Standup every weekday 9:30am\" or tap + to add one.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(state.upcomingReminders, key = { it.id }) { reminder ->
                    ReminderCard(
                        reminder = reminder,
                        isOverdue = false,
                        onToggleEnabled = { viewModel.toggleEnabled(reminder, it) },
                        onSnooze = { viewModel.snoozeReminder(reminder.id, it) },
                        onDismiss = { viewModel.dismissReminder(reminder.id) },
                        onEdit = {
                            editingReminder = reminder
                            showEditor = true
                        },
                        onDelete = { viewModel.deleteReminder(reminder.id) },
                    )
                }
            }

            if (state.completedReminders.isNotEmpty()) {
                item(key = "hdr_completed") {
                    SectionTitle("Completed (${state.completedReminders.size})")
                }
                items(state.completedReminders, key = { it.id }) { reminder ->
                    ReminderCard(
                        reminder = reminder,
                        isOverdue = false,
                        onToggleEnabled = { viewModel.toggleEnabled(reminder, it) },
                        onSnooze = { viewModel.snoozeReminder(reminder.id, it) },
                        onDismiss = { viewModel.dismissReminder(reminder.id) },
                        onEdit = {
                            editingReminder = reminder
                            showEditor = true
                        },
                        onDelete = { viewModel.deleteReminder(reminder.id) },
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        ReminderEditorSheet(
            existing = editingReminder,
            draft = if (editingReminder == null) state.parsedDraft else null,
            defaultUrgency = state.quickUrgency,
            defaultStrictDismiss = state.quickStrictDismiss,
            onDismiss = { showEditor = false },
            onSave = { title, notes, dueMs, rec, urg, strict, presets, soundUri ->
                viewModel.saveReminder(
                    existing = editingReminder,
                    title = title,
                    notes = notes,
                    dueAtEpochMs = dueMs,
                    recurrence = rec,
                    urgency = urg,
                    strictDismiss = strict,
                    snoozePresetsMinutes = presets,
                    soundUri = soundUri,
                )
                showEditor = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionsCard(
    hasNotifications: Boolean,
    canExactAlarms: Boolean,
    canFullScreen: Boolean,
    canOverlay: Boolean,
    onRequestNotifications: () -> Unit,
    onOpenExactAlarms: () -> Unit,
    onOpenFullScreenIntent: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onDismissBanner: () -> Unit,
) {
    ThemedCard(overdue = true) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Grant alarm permissions for reliable full-screen takeovers",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismissBanner,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss permissions banner",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!hasNotifications) {
                    AssistChip(onClick = onRequestNotifications, label = { Text("Allow Notifications") })
                }
                if (!canExactAlarms) {
                    AssistChip(onClick = onOpenExactAlarms, label = { Text("Allow Exact Alarms") })
                }
                if (!canFullScreen) {
                    AssistChip(onClick = onOpenFullScreenIntent, label = { Text("Allow Full-Screen Alerts") })
                }
                if (!canOverlay) {
                    AssistChip(onClick = onOpenOverlaySettings, label = { Text("Overlay While Unlocked (Optional)") })
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderCard(
    reminder: Reminder,
    isOverdue: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onSnooze: (Int) -> Unit,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val triggerMs = reminder.snoozedUntilEpochMs ?: reminder.dueAtEpochMs
    val formattedDue = remember(triggerMs) {
        Instant.ofEpochMilli(triggerMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("EEE, MMM d • h:mm a"))
    }
    val completed = reminder.status == ReminderStatus.COMPLETED

    ThemedCard(overdue = isOverdue, shape = RoundedCornerShape(18.dp)) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (completed) TextDecoration.LineThrough else null,
                    )
                    if (reminder.notes.isNotBlank()) {
                        Text(
                            text = reminder.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (reminder.status == ReminderStatus.SNOOZED) {
                            "Snoozed until $formattedDue"
                        } else {
                            formattedDue
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Switch(
                    checked = reminder.enabled && !completed,
                    onCheckedChange = onToggleEnabled,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BadgePill(
                    text = if (reminder.urgency == UrgencyLevel.FULL_SCREEN) "Full-Screen" else "Gentle",
                    icon = Icons.Rounded.Alarm,
                )
                if (reminder.recurrence != RecurrenceRule.None) {
                    BadgePill(text = describeRecurrence(reminder.recurrence), icon = Icons.Rounded.Repeat)
                }
                if (reminder.urgency == UrgencyLevel.FULL_SCREEN && reminder.strictDismiss != StrictDismissMode.None) {
                    BadgePill(text = describeStrict(reminder.strictDismiss), icon = Icons.Rounded.Lock)
                }
                if (reminder.sourceLabel() != "Reminder") {
                    BadgePill(text = reminder.sourceLabel(), icon = Icons.Rounded.CalendarMonth)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!completed) {
                    TextButton(onClick = { onSnooze(reminder.snoozePresetsMinutes.firstOrNull() ?: 15) }) {
                        Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Snooze ${reminder.snoozePresetsMinutes.firstOrNull() ?: 15}m")
                    }
                    TextButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Done")
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete")
                }
            }
        }
    }
}

@Composable
private fun BadgePill(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    val tokens = LocalAppThemeTokens.current
    Surface(
        color = if (tokens.liquidGlassEnabled) {
            tokens.glassSurfaceElevated
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        contentColor = if (tokens.liquidGlassEnabled) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
        border = if (tokens.liquidGlassEnabled) {
            BorderStroke(1.dp, Brush.verticalGradient(listOf(tokens.glassBorderTop, tokens.glassBorderBottom)))
        } else {
            null
        },
        shape = RoundedCornerShape(999.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text, style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun describeRecurrence(rule: RecurrenceRule): String = when (rule) {
    RecurrenceRule.None -> "Once"
    is RecurrenceRule.IntervalMinutes -> "Every ${rule.minutes}m"
    is RecurrenceRule.Daily -> if (rule.interval == 1) "Daily" else "Every ${rule.interval}d"
    is RecurrenceRule.Weekly -> if (rule.weekdays == listOf(1, 2, 3, 4, 5)) "Weekdays" else "Weekly"
    is RecurrenceRule.Monthly -> "Monthly"
    is RecurrenceRule.RRule -> "Recurring"
}

private fun describeStrict(mode: StrictDismissMode): String = when (mode) {
    StrictDismissMode.None -> "Tap"
    is StrictDismissMode.Hold -> "Hold ${mode.seconds}s"
    StrictDismissMode.Slide -> "Slide"
    StrictDismissMode.MathChallenge -> "Math"
    is StrictDismissMode.TypePhrase -> "Type"
}
