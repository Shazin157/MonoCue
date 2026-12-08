package com.fullscreenreminders.ui.main

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.fullscreenreminders.domain.DEFAULT_SNOOZE_PRESETS
import com.fullscreenreminders.domain.ParsedReminderDraft
import com.fullscreenreminders.domain.RecurrenceRule
import com.fullscreenreminders.domain.Reminder
import com.fullscreenreminders.domain.StrictDismissMode
import com.fullscreenreminders.domain.UrgencyLevel
import com.fullscreenreminders.ui.theme.LocalAppThemeTokens
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderEditorSheet(
    existing: Reminder?,
    draft: ParsedReminderDraft?,
    defaultUrgency: UrgencyLevel = UrgencyLevel.FULL_SCREEN,
    defaultStrictDismiss: StrictDismissMode = StrictDismissMode.Hold(3),
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        notes: String,
        dueAtEpochMs: Long,
        recurrence: RecurrenceRule,
        urgency: UrgencyLevel,
        strictDismiss: StrictDismissMode,
        snoozePresetsMinutes: List<Int>,
        soundUri: String?,
    ) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialDue = existing?.dueAtEpochMs
        ?: draft?.dueAtEpochMs
        ?: (System.currentTimeMillis() + 30 * 60_000L)

    var title by remember { mutableStateOf(existing?.title ?: draft?.title ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var dueAtMs by remember { mutableLongStateOf(initialDue) }
    var recurrence by remember {
        mutableStateOf(existing?.recurrence ?: draft?.recurrence ?: RecurrenceRule.None)
    }
    var urgency by remember {
        mutableStateOf(existing?.urgency ?: draft?.urgency ?: defaultUrgency)
    }
    var strictDismiss by remember {
        mutableStateOf(existing?.strictDismiss ?: draft?.strictDismiss ?: defaultStrictDismiss)
    }
    var snoozePresets by remember {
        mutableStateOf(existing?.snoozePresetsMinutes ?: DEFAULT_SNOOZE_PRESETS)
    }
    var soundUri by remember { mutableStateOf(existing?.soundUri) }
    var intervalMinutesText by remember {
        mutableStateOf(
            (recurrence as? RecurrenceRule.IntervalMinutes)?.minutes?.toString() ?: "30",
        )
    }
    var customPhrase by remember {
        mutableStateOf((strictDismiss as? StrictDismissMode.TypePhrase)?.phrase ?: "DONE")
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val picked: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            soundUri = picked?.toString()
        }
    }

    val dueZoned = remember(dueAtMs) {
        ZonedDateTime.ofInstant(Instant.ofEpochMilli(dueAtMs), ZoneId.systemDefault())
    }

    val tokens = LocalAppThemeTokens.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (existing == null) "New Reminder" else "Edit Reminder",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            // Date & Time
            Text("When", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(dueZoned.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")))
                }
                OutlinedButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(dueZoned.format(DateTimeFormatter.ofPattern("h:mm a")))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5 to "+5m", 15 to "+15m", 60 to "+1h", 1440 to "Tomorrow").forEach { (mins, label) ->
                    FilterChip(
                        selected = false,
                        onClick = { dueAtMs = System.currentTimeMillis() + mins * 60_000L },
                        label = { Text(label) },
                    )
                }
            }

            // Urgency
            Text("Urgency", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = urgency == UrgencyLevel.FULL_SCREEN,
                    onClick = { urgency = UrgencyLevel.FULL_SCREEN },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                ) { Text("Full-Screen") }
                SegmentedButton(
                    selected = urgency == UrgencyLevel.GENTLE,
                    onClick = { urgency = UrgencyLevel.GENTLE },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                ) { Text("Gentle") }
            }

            // Recurrence
            Text("Repeat", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            val recOptions = listOf(
                "Once" to RecurrenceRule.None,
                "Interval" to RecurrenceRule.IntervalMinutes(intervalMinutesText.toIntOrNull()?.coerceAtLeast(1) ?: 30),
                "Daily" to RecurrenceRule.Daily(1),
                "Weekdays" to RecurrenceRule.Weekly(1, listOf(1, 2, 3, 4, 5)),
                "Weekly" to RecurrenceRule.Weekly(1, emptyList()),
                "Monthly" to RecurrenceRule.Monthly(1, null),
            )
            val selectedRecIdx = when (recurrence) {
                RecurrenceRule.None -> 0
                is RecurrenceRule.IntervalMinutes -> 1
                is RecurrenceRule.Daily -> 2
                is RecurrenceRule.Weekly -> if ((recurrence as RecurrenceRule.Weekly).weekdays == listOf(1, 2, 3, 4, 5)) 3 else 4
                is RecurrenceRule.Monthly -> 5
                is RecurrenceRule.RRule -> 0
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                recOptions.forEachIndexed { idx, (label, rule) ->
                    FilterChip(
                        selected = selectedRecIdx == idx,
                        onClick = { recurrence = rule },
                        label = { Text(label) },
                    )
                }
            }
            if (recurrence is RecurrenceRule.IntervalMinutes) {
                OutlinedTextField(
                    value = intervalMinutesText,
                    onValueChange = { txt ->
                        intervalMinutesText = txt.filter { it.isDigit() }
                        val mins = intervalMinutesText.toIntOrNull()?.coerceAtLeast(1) ?: 30
                        recurrence = RecurrenceRule.IntervalMinutes(mins)
                    },
                    label = { Text("Repeat every (minutes)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Strict Dismiss Mode (when Full-Screen)
            if (urgency == UrgencyLevel.FULL_SCREEN) {
                Text("Dismiss Mode", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                val modes = listOf(
                    "Tap" to StrictDismissMode.None,
                    "Hold 3s" to StrictDismissMode.Hold(3),
                    "Slide" to StrictDismissMode.Slide,
                    "Type Phrase" to StrictDismissMode.TypePhrase(customPhrase),
                )
                val selectedStrictIdx = when (strictDismiss) {
                    StrictDismissMode.None -> 0
                    is StrictDismissMode.Hold -> 1
                    StrictDismissMode.Slide -> 2
                    StrictDismissMode.MathChallenge -> -1
                    is StrictDismissMode.TypePhrase -> 3
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    modes.forEachIndexed { idx, (label, mode) ->
                        FilterChip(
                            selected = selectedStrictIdx == idx,
                            onClick = { strictDismiss = mode },
                            label = { Text(label) },
                        )
                    }
                }
                if (strictDismiss is StrictDismissMode.TypePhrase) {
                    OutlinedTextField(
                        value = customPhrase,
                        onValueChange = {
                            customPhrase = it
                            strictDismiss = StrictDismissMode.TypePhrase(it)
                        },
                        label = { Text("Phrase to type on dismiss") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Sound picker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val soundTitle = remember(soundUri) {
                        soundUri?.let {
                            runCatching {
                                RingtoneManager.getRingtone(context, Uri.parse(it))?.getTitle(context)
                            }.getOrNull()
                        } ?: "Default Alarm Sound"
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Alarm Sound")
                                putExtra(
                                    RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                    soundUri?.let { Uri.parse(it) }
                                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                                )
                            }
                            ringtoneLauncher.launch(intent)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Alarm Sound: $soundTitle")
                    }
                }
            }

            // Snooze presets
            Text("Snooze Presets", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5 to "5m", 10 to "10m", 15 to "15m", 30 to "30m", 60 to "1h", 1440 to "1d").forEach { (mins, label) ->
                    val active = snoozePresets.contains(mins)
                    FilterChip(
                        selected = active,
                        onClick = {
                            snoozePresets = if (active && snoozePresets.size > 1) {
                                snoozePresets - mins
                            } else if (!active) {
                                (snoozePresets + mins).sorted()
                            } else {
                                snoozePresets
                            }
                        },
                        label = { Text(label) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSave(
                            title.ifBlank { "Untitled Reminder" },
                            notes,
                            dueAtMs,
                            recurrence,
                            urgency,
                            strictDismiss,
                            snoozePresets,
                            soundUri,
                        )
                    },
                ) {
                    Text(if (existing == null) "Create" else "Save")
                }
            }
        }
    }

    if (showDatePicker) {
        val initialUtcMillis = dueZoned.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val dateState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val pickedMillis = dateState.selectedDateMillis
                    if (pickedMillis != null) {
                        val pickedDate = Instant.ofEpochMilli(pickedMillis).atZone(ZoneOffset.UTC).toLocalDate()
                        dueAtMs = ZonedDateTime.of(pickedDate, dueZoned.toLocalTime(), ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = dueZoned.hour,
            initialMinute = dueZoned.minute,
            is24Hour = false,
        )
        Dialog(onDismissRequest = { showTimePicker = false }) {
            androidx.compose.material3.Surface(
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    TimePicker(state = timeState)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
                        TextButton(onClick = {
                            val newTime = LocalTime.of(timeState.hour, timeState.minute)
                            dueAtMs = ZonedDateTime.of(dueZoned.toLocalDate(), newTime, ZoneId.systemDefault())
                                .toInstant()
                                .toEpochMilli()
                            showTimePicker = false
                        }) { Text("OK") }
                    }
                }
            }
        }
    }
}
