package com.fullscreenreminders.alert

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fullscreenreminders.AppContainer
import com.fullscreenreminders.R
import com.fullscreenreminders.alarm.AlarmAudioService
import com.fullscreenreminders.alarm.AlarmScheduler
import com.fullscreenreminders.data.AlertClockStyle
import com.fullscreenreminders.domain.DEFAULT_SNOOZE_PRESETS
import com.fullscreenreminders.domain.Reminder
import com.fullscreenreminders.domain.StrictDismissMode
import com.fullscreenreminders.ui.theme.AppThemeTokens
import com.fullscreenreminders.ui.theme.FullScreenRemindersTheme
import com.fullscreenreminders.ui.theme.LocalAppThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

class FullScreenAlertActivity : ComponentActivity() {
    private var currentReminderId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        configureLockScreenWindow()

        currentReminderId = intent.getStringExtra(AlarmScheduler.EXTRA_REMINDER_ID)
        val previewMode = intent.getBooleanExtra(EXTRA_PREVIEW_MODE, false)

        setContent {
            val themePrefs = remember { AppContainer.themePreferences(this) }
            val themeSettings by themePrefs.settings.collectAsStateWithLifecycle()

            FullScreenRemindersTheme(settings = themeSettings, forceDark = true) {
                val repo = remember { AppContainer.repository(this) }
                val reminder = remember(currentReminderId) {
                    currentReminderId?.let { repo.getReminder(it) }
                        ?: if (previewMode) {
                            Reminder(
                                id = "preview",
                                title = "Stand up & drink water",
                                notes = "Full-screen takeover preview",
                                dueAtEpochMs = System.currentTimeMillis(),
                                timezone = ZoneId.systemDefault().id,
                                strictDismiss = StrictDismissMode.Hold(3),
                                createdAtEpochMs = System.currentTimeMillis(),
                                updatedAtEpochMs = System.currentTimeMillis(),
                            )
                        } else {
                            null
                        }
                }

                if (reminder == null) {
                    LaunchedEffect(Unit) { finish() }
                } else {
                    FullScreenAlertContent(
                        reminder = reminder,
                        clockStyle = themeSettings.clockStyle,
                        onSnooze = { minutes ->
                            if (!previewMode) {
                                repo.snoozeReminder(reminder.id, minutes)
                                AppContainer.alarmScheduler(this).syncAlarms(repo.listReminders())
                            }
                            stopAudioAndFinish(reminder.id)
                        },
                        onDismiss = {
                            if (!previewMode) {
                                repo.dismissReminder(reminder.id)
                                AppContainer.alarmScheduler(this).syncAlarms(repo.listReminders())
                            }
                            stopAudioAndFinish(reminder.id)
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        currentReminderId = intent.getStringExtra(AlarmScheduler.EXTRA_REMINDER_ID)
    }

    private fun configureLockScreenWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun stopAudioAndFinish(reminderId: String) {
        AlarmAudioService.stop(this)
        getSystemService(NotificationManager::class.java)?.cancel(reminderId.hashCode())
        finish()
    }

    companion object {
        const val EXTRA_PREVIEW_MODE = "extra_preview_mode"
    }
}

private val SixCapsFontFamily = FontFamily(Font(R.font.six_caps, FontWeight.Normal))
private val PlusJakartaFontFamily = FontFamily(Font(R.font.plus_jakarta_extrabold, FontWeight.ExtraBold))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FullScreenAlertContent(
    reminder: Reminder,
    clockStyle: AlertClockStyle = AlertClockStyle.TALL_FLUID,
    onSnooze: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val zonedNow = remember(nowMs) {
        Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault())
    }
    val clockDigits = remember(zonedNow) {
        zonedNow.format(DateTimeFormatter.ofPattern("HHmm"))
    }
    val dateLeftText = remember(zonedNow) {
        zonedNow.format(DateTimeFormatter.ofPattern("d MMM"))
    }
    val dayRightText = remember(zonedNow) {
        zonedNow.format(DateTimeFormatter.ofPattern("EEE"))
    }

    val overdueMinutes = ((nowMs - (reminder.snoozedUntilEpochMs ?: reminder.dueAtEpochMs)) / 60_000L)
        .coerceAtLeast(0L)
    val statusBadgeText = if (overdueMinutes == 0L) "DUE NOW" else "OVERDUE BY ${overdueMinutes}M"

    val tokens = LocalAppThemeTokens.current
    val glassBorder = if (tokens.liquidGlassEnabled) {
        BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
    } else {
        BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .let { base ->
                if (tokens.liquidGlassEnabled) {
                    base.background(Brush.verticalGradient(colors = tokens.alertGradientColors))
                } else {
                    base.background(tokens.alertSolidBg)
                }
            },
    ) {
        if (tokens.liquidGlassEnabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.meshOrbPrimary.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(w * 0.22f, h * 0.28f),
                        radius = w * 0.72f,
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.22f, h * 0.28f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.meshOrbSecondary.copy(alpha = 0.32f), Color.Transparent),
                        center = Offset(w * 0.80f, h * 0.44f),
                        radius = w * 0.70f,
                    ),
                    radius = w * 0.70f,
                    center = Offset(w * 0.80f, h * 0.44f),
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            val usableHeightDp = maxHeight.value
            val usableWidthDp = maxWidth.value
            // 107% Flux free-resize scale relative to standard proportions
            val tallFontSize = remember(usableWidthDp, usableHeightDp) {
                min(usableWidthDp * 0.92f, usableHeightDp * 0.45f).coerceIn(150f, 368f).sp
            }
            val capsuleTallFontSize = remember(usableWidthDp, usableHeightDp) {
                min(usableWidthDp * 0.76f, usableHeightDp * 0.36f).coerceIn(132f, 308f).sp
            }
            val livingFontSize = remember(usableWidthDp, usableHeightDp) {
                min(usableWidthDp * 0.255f, usableHeightDp * 0.14f).coerceIn(58f, 106f).sp
            }
            val overlapPx = with(LocalDensity.current) { (tallFontSize.value * 0.23f).dp.roundToPx() }

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top: lock indicator + active Flux Clock style + Clean Focus reminder card
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    when (clockStyle) {
                        AlertClockStyle.TALL_FLUID -> {
                            DateSplitRow(
                                dateLeftText = dateLeftText,
                                dayRightText = dayRightText,
                                color = tokens.alertDateInk,
                            )
                            DepthOverlapClockSection(
                                overlapPx = overlapPx,
                                clock = {
                                    EditorialTallClock(
                                        digits = clockDigits,
                                        fontSize = tallFontSize,
                                        liquidGlass = tokens.liquidGlassEnabled,
                                        bloomColor = tokens.alertClockBloomColor,
                                        primaryColors = tokens.alertClockPrimaryColors,
                                        altColors = tokens.alertClockAltColors,
                                    )
                                },
                                card = {
                                    AlertReminderCard(
                                        reminder = reminder,
                                        statusBadgeText = statusBadgeText,
                                        glassBorder = glassBorder,
                                        tokens = tokens,
                                    )
                                },
                            )
                        }

                        AlertClockStyle.LIVING_CAPSULE -> {
                            Spacer(modifier = Modifier.height(10.dp))
                            LivingFlowCapsuleBox(
                                tokens = tokens,
                                verticalPadding = 22.dp,
                            ) {
                                LivingFlowCapsuleClock(
                                    digits = clockDigits,
                                    fontSize = livingFontSize,
                                    dateLine = "${dayRightText.uppercase()} • ${dateLeftText.uppercase()}",
                                    tokens = tokens,
                                )
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                            AlertReminderCard(
                                reminder = reminder,
                                statusBadgeText = statusBadgeText,
                                glassBorder = glassBorder,
                                tokens = tokens,
                            )
                        }

                        AlertClockStyle.TALL_CAPSULE -> {
                            Spacer(modifier = Modifier.height(6.dp))
                            LivingFlowCapsuleBox(
                                tokens = tokens,
                                verticalPadding = 16.dp,
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    DateSplitRow(
                                        dateLeftText = dateLeftText,
                                        dayRightText = dayRightText,
                                        color = tokens.alertDateInk,
                                    )
                                    EditorialTallClock(
                                        digits = clockDigits,
                                        fontSize = capsuleTallFontSize,
                                        liquidGlass = tokens.liquidGlassEnabled,
                                        bloomColor = tokens.alertClockBloomColor,
                                        primaryColors = tokens.alertClockPrimaryColors,
                                        altColors = tokens.alertClockAltColors,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            AlertReminderCard(
                                reminder = reminder,
                                statusBadgeText = statusBadgeText,
                                glassBorder = glassBorder,
                                tokens = tokens,
                            )
                        }
                    }
                }

                // Bottom Dock: Compact snooze pills + Strict Dismiss control
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val presets = reminder.snoozePresetsMinutes.ifEmpty { DEFAULT_SNOOZE_PRESETS }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        presets.forEach { mins ->
                            Surface(
                                onClick = { onSnooze(mins) },
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = if (tokens.liquidGlassEnabled) 0.14f else 0.10f),
                                border = glassBorder,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Snooze,
                                        contentDescription = null,
                                        tint = tokens.alertDismissAccent,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = formatSnoozeLabel(mins),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    StrictDismissControl(
                        mode = reminder.strictDismiss,
                        onDismissUnlocked = onDismiss,
                    )
                }
            }
        }
    }
}

@Composable
private fun DateSplitRow(
    dateLeftText: String,
    dayRightText: String,
    color: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = dateLeftText,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
        Text(
            text = dayRightText,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

@Composable
private fun AlertReminderCard(
    reminder: Reminder,
    statusBadgeText: String,
    glassBorder: BorderStroke,
    tokens: AppThemeTokens,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = tokens.alertCardBg,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                listOf(tokens.alertCardBorderTop, tokens.alertCardBorderBottom),
            ),
        ),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = tokens.alertUrgentBg,
                    border = glassBorder,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = tokens.alertUrgentFg,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = statusBadgeText,
                            color = tokens.alertUrgentFg,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }

                Surface(
                    color = Color.White.copy(alpha = if (tokens.liquidGlassEnabled) 0.14f else 0.10f),
                    border = glassBorder,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = reminder.sourceLabel().uppercase(),
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = reminder.title,
                fontSize = 23.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                textAlign = TextAlign.Center,
            )

            if (reminder.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = reminder.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.82f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun LivingFlowCapsuleBox(
    tokens: AppThemeTokens,
    verticalPadding: Dp,
    content: @Composable () -> Unit,
) {
    val containerColor = if (tokens.liquidGlassEnabled) {
        Color.White.copy(alpha = 0.09f)
    } else {
        tokens.alertCardBg
    }
    val border = BorderStroke(
        width = if (tokens.liquidGlassEnabled) 1.2.dp else 1.dp,
        brush = Brush.verticalGradient(
            listOf(tokens.alertCardBorderTop, tokens.alertCardBorderBottom),
        ),
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = containerColor,
        border = border,
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = verticalPadding),
            contentAlignment = Alignment.Center,
        ) {
            if (tokens.liquidGlassEnabled) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(tokens.alertClockBloomColor.copy(alpha = 0.34f), Color.Transparent),
                            center = center,
                            radius = size.maxDimension * 0.65f,
                        ),
                        radius = size.maxDimension * 0.65f,
                        center = center,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun LivingFlowCapsuleClock(
    digits: String,
    fontSize: TextUnit,
    dateLine: String,
    tokens: AppThemeTokens,
) {
    val safeDigits = digits.padStart(4, '0').take(4)
    val rimStrokePx = with(LocalDensity.current) { 1.15.dp.toPx() }
    val lineHeight = fontSize * 1.0f

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FluxDigitGlyph(
                glyph = safeDigits[0].toString(),
                fontFamily = PlusJakartaFontFamily,
                fontSize = fontSize,
                lineHeight = lineHeight,
                colors = tokens.alertClockPrimaryColors,
                rimAlpha = 0.56f,
                liquidGlass = tokens.liquidGlassEnabled,
                rimStrokePx = rimStrokePx,
            )
            FluxDigitGlyph(
                glyph = safeDigits[1].toString(),
                fontFamily = PlusJakartaFontFamily,
                fontSize = fontSize,
                lineHeight = lineHeight,
                colors = tokens.alertClockPrimaryColors,
                rimAlpha = 0.56f,
                liquidGlass = tokens.liquidGlassEnabled,
                rimStrokePx = rimStrokePx,
            )
            Text(
                text = ":",
                style = TextStyle(
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = fontSize * 0.80f,
                    lineHeight = lineHeight,
                    color = tokens.alertDateInk.copy(alpha = 0.72f),
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                modifier = Modifier.padding(horizontal = 3.dp),
            )
            FluxDigitGlyph(
                glyph = safeDigits[2].toString(),
                fontFamily = PlusJakartaFontFamily,
                fontSize = fontSize,
                lineHeight = lineHeight,
                colors = tokens.alertClockAltColors,
                rimAlpha = 0.44f,
                liquidGlass = tokens.liquidGlassEnabled,
                rimStrokePx = rimStrokePx,
            )
            FluxDigitGlyph(
                glyph = safeDigits[3].toString(),
                fontFamily = PlusJakartaFontFamily,
                fontSize = fontSize,
                lineHeight = lineHeight,
                colors = tokens.alertClockAltColors,
                rimAlpha = 0.44f,
                liquidGlass = tokens.liquidGlassEnabled,
                rimStrokePx = rimStrokePx,
            )
        }

        Text(
            text = dateLine,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            color = tokens.alertDateInk.copy(alpha = 0.90f),
        )
    }
}

@Composable
private fun DepthOverlapClockSection(
    overlapPx: Int,
    clock: @Composable () -> Unit,
    card: @Composable () -> Unit,
) {
    Layout(
        content = {
            clock()
            card()
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val clockPlaceable = measurables[0].measure(constraints.copy(minHeight = 0))
        val cardPlaceable = measurables[1].measure(constraints.copy(minHeight = 0))
        val clampedOverlap = overlapPx.coerceIn(0, (clockPlaceable.height / 3).coerceAtLeast(0))
        val totalHeight = (clockPlaceable.height + cardPlaceable.height - clampedOverlap)
            .coerceAtLeast(cardPlaceable.height)
        val width = constraints.maxWidth
        layout(width, totalHeight) {
            clockPlaceable.placeRelative(
                x = (width - clockPlaceable.width) / 2,
                y = 0,
                zIndex = 1f,
            )
            cardPlaceable.placeRelative(
                x = (width - cardPlaceable.width) / 2,
                y = (clockPlaceable.height - clampedOverlap).coerceAtLeast(0),
                zIndex = 2f,
            )
        }
    }
}

@Composable
private fun EditorialTallClock(
    digits: String,
    fontSize: TextUnit,
    liquidGlass: Boolean,
    bloomColor: Color,
    primaryColors: List<Color>,
    altColors: List<Color>,
) {
    val safeDigits = digits.padStart(4, '0').take(4)
    val rimStrokePx = with(LocalDensity.current) { 2.4.dp.toPx() }
    val lineHeight = fontSize * 1.04f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (liquidGlass) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(bloomColor, Color.Transparent),
                        center = center,
                        radius = size.minDimension * 0.72f,
                    ),
                    radius = size.minDimension * 0.72f,
                    center = center,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 4.dp),
        ) {
            safeDigits.forEachIndexed { index, ch ->
                val isInner = index == 1 || index == 2
                FluxDigitGlyph(
                    glyph = ch.toString(),
                    fontFamily = SixCapsFontFamily,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    colors = if (isInner) altColors else primaryColors,
                    rimAlpha = if (isInner) 0.44f else 0.56f,
                    liquidGlass = liquidGlass,
                    rimStrokePx = rimStrokePx,
                )
            }
        }
    }
}

@Composable
private fun FluxDigitGlyph(
    glyph: String,
    fontFamily: FontFamily,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    colors: List<Color>,
    rimAlpha: Float,
    liquidGlass: Boolean,
    rimStrokePx: Float,
) {
    Box(contentAlignment = Alignment.Center) {
        if (liquidGlass) {
            Text(
                text = glyph,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    color = Color.White.copy(alpha = rimAlpha),
                    drawStyle = Stroke(width = rimStrokePx, join = StrokeJoin.Round),
                    platformStyle = PlatformTextStyle(includeFontPadding = true),
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
            )
        }
        Text(
            text = glyph,
            style = TextStyle(
                fontFamily = fontFamily,
                fontSize = fontSize,
                lineHeight = lineHeight,
                brush = Brush.verticalGradient(colors),
                platformStyle = PlatformTextStyle(includeFontPadding = true),
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
        )
    }
}

@Composable
private fun StrictDismissControl(
    mode: StrictDismissMode,
    onDismissUnlocked: () -> Unit,
) {
    val tokens = LocalAppThemeTokens.current
    val glassBorder = if (tokens.liquidGlassEnabled) {
        BorderStroke(1.dp, Color.White.copy(alpha = 0.30f))
    } else {
        null
    }
    when (mode) {
        StrictDismissMode.None -> {
            Button(
                onClick = onDismissUnlocked,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                shape = RoundedCornerShape(18.dp),
                border = glassBorder,
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.alertDismissBg,
                    contentColor = Color.White,
                ),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Dismiss", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }

        is StrictDismissMode.Hold -> {
            val holdSeconds = mode.seconds.coerceIn(1, 10)
            var isHolding by remember { mutableStateOf(false) }
            var progress by remember { mutableFloatStateOf(0f) }
            val animatedProgress by animateFloatAsState(targetValue = progress, label = "holdProgress")

            LaunchedEffect(isHolding) {
                if (isHolding) {
                    val steps = holdSeconds * 20
                    for (i in 1..steps) {
                        if (!isHolding) break
                        progress = i.toFloat() / steps.toFloat()
                        delay(50L)
                    }
                    if (isHolding && progress >= 1f) {
                        onDismissUnlocked()
                    }
                } else {
                    progress = 0f
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.alertDismissBg.copy(alpha = if (tokens.liquidGlassEnabled) 0.72f else 0.90f),
                    border = glassBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    isHolding = true
                                    tryAwaitRelease()
                                    isHolding = false
                                },
                            )
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(tokens.alertDismissAccent.copy(alpha = animatedProgress * 0.75f)),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = Color.White,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isHolding) "Keep holding..." else "Hold ${holdSeconds}s to Dismiss",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = tokens.alertDismissAccent,
                    trackColor = Color.White.copy(alpha = 0.15f),
                )
            }
        }

        StrictDismissMode.Slide -> {
            var trackWidthPx by remember { mutableIntStateOf(1) }
            val thumbSize = 54.dp
            val thumbSizePx = with(LocalDensity.current) { thumbSize.toPx() }
            var offsetPx by remember { mutableFloatStateOf(0f) }
            val maxOffset = (trackWidthPx - thumbSizePx - 12f).coerceAtLeast(1f)
            val scope = rememberCoroutineScope()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .onSizeChanged { trackWidthPx = it.width }
                    .padding(6.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = "Slide to Dismiss →",
                    color = Color.White.copy(alpha = 0.78f),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.Center),
                )
                Box(
                    modifier = Modifier
                        .offset { IntOffset(offsetPx.roundToInt(), 0) }
                        .size(thumbSize)
                        .clip(CircleShape)
                        .background(tokens.alertDismissBg)
                        .pointerInput(maxOffset) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { _, dragAmount ->
                                    offsetPx = (offsetPx + dragAmount).coerceIn(0f, maxOffset)
                                },
                                onDragEnd = {
                                    if (offsetPx >= maxOffset * 0.85f) {
                                        onDismissUnlocked()
                                    } else {
                                        scope.launch { offsetPx = 0f }
                                    }
                                },
                                onDragCancel = { offsetPx = 0f },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Slide",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }

        StrictDismissMode.MathChallenge -> {
            val (a, b) = remember { Random.nextInt(12, 49) to Random.nextInt(3, 19) }
            val expected = a + b
            var answer by remember { mutableStateOf("") }
            val solved = answer.trim().toIntOrNull() == expected

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Solve to dismiss: $a + $b = ?",
                    color = Color(0xFFFFD180),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = answer,
                        onValueChange = { answer = it },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        label = { Text("Answer") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = tokens.alertDismissAccent,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = onDismissUnlocked,
                        enabled = solved,
                        modifier = Modifier.height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.alertDismissBg),
                    ) {
                        Text("Dismiss", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        is StrictDismissMode.TypePhrase -> {
            val target = mode.phrase.ifBlank { "DONE" }
            var typed by remember { mutableStateOf("") }
            val matched = typed.trim().equals(target, ignoreCase = true)

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Type \"$target\" to dismiss",
                    color = Color(0xFFFFD180),
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = tokens.alertDismissAccent,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = onDismissUnlocked,
                        enabled = matched,
                        modifier = Modifier.height(56.dp),
                    ) {
                        Text("Dismiss", color = if (matched) tokens.alertDismissAccent else Color.Gray)
                    }
                }
            }
        }
    }
}

private fun formatSnoozeLabel(minutes: Int): String = when {
    minutes >= 1440 -> "${minutes / 1440}d"
    minutes >= 60 && minutes % 60 == 0 -> "${minutes / 60}h"
    else -> "${minutes}m"
}
