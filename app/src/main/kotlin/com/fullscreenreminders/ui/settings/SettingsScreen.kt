package com.fullscreenreminders.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fullscreenreminders.AppContainer
import com.fullscreenreminders.alarm.NotificationChannels
import com.fullscreenreminders.alert.FullScreenAlertActivity
import com.fullscreenreminders.data.AlertClockStyle
import com.fullscreenreminders.data.AppThemeId
import com.fullscreenreminders.data.AppearanceMode
import com.fullscreenreminders.ui.theme.LocalAppThemeTokens
import com.fullscreenreminders.ui.theme.ThemedCard
import com.fullscreenreminders.ui.theme.buildAppThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val AVAILABLE_THEMES = listOf(
    AppThemeId.EMERALD_MINT,
    AppThemeId.ROYAL_INDIGO,
    AppThemeId.CYBER_VOLT,
    AppThemeId.ARCTIC_POP,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val themePrefs = remember { AppContainer.themePreferences(context) }
    val settings by themePrefs.settings.collectAsStateWithLifecycle()
    val tokens = LocalAppThemeTokens.current
    val systemDark = isSystemInDarkTheme()
    val isDarkPreview = when (settings.appearance) {
        AppearanceMode.SYSTEM -> systemDark
        AppearanceMode.DARK -> true
        AppearanceMode.LIGHT -> false
    }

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

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var holdingTallFluid by remember { mutableStateOf(false) }
    var unlockedDuringPress by remember { mutableStateOf(false) }
    var tallHoldProgress by remember { mutableFloatStateOf(0f) }
    val animatedHoldProgress by animateFloatAsState(targetValue = tallHoldProgress, label = "easterEggHold")

    LaunchedEffect(holdingTallFluid) {
        if (holdingTallFluid && !settings.tallCapsuleUnlocked) {
            val totalSteps = 70 // 70 * 100ms = 7.0 seconds
            for (step in 1..totalSteps) {
                if (!holdingTallFluid) break
                tallHoldProgress = step.toFloat() / totalSteps.toFloat()
                delay(100L)
            }
            if (holdingTallFluid && tallHoldProgress >= 1f && !settings.tallCapsuleUnlocked) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                unlockedDuringPress = true
                themePrefs.unlockTallCapsule()
                holdingTallFluid = false
                tallHoldProgress = 0f
                scope.launch {
                    snackbarHostState.showSnackbar("Unlocked secret style: Tall Fluid Capsule")
                }
            }
        } else {
            tallHoldProgress = 0f
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    "Visual Style",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            // Liquid Glass toggle
            item {
                ThemedCard(elevated = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Liquid Glass Effect",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Translucent surfaces, specular rims & ambient glow",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = settings.liquidGlassEnabled,
                            onCheckedChange = { themePrefs.setLiquidGlassEnabled(it) },
                        )
                    }
                }
            }

            // Appearance mode (System / Dark / Light)
            item {
                ThemedCard {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AppearanceMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = settings.appearance == mode,
                                onClick = { themePrefs.setAppearance(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, AppearanceMode.entries.size),
                            ) {
                                Text(mode.label)
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Clock Style",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ClockStyleCard(
                        style = AlertClockStyle.TALL_FLUID,
                        selected = settings.clockStyle == AlertClockStyle.TALL_FLUID,
                        liquidGlass = tokens.liquidGlassEnabled,
                        holdProgress = if (animatedHoldProgress > 0.18f) animatedHoldProgress else 0f,
                        onClick = {
                            if (unlockedDuringPress) {
                                unlockedDuringPress = false
                            } else {
                                themePrefs.setClockStyle(AlertClockStyle.TALL_FLUID)
                            }
                        },
                        onPressHoldChanged = { pressed ->
                            if (pressed) unlockedDuringPress = false
                            holdingTallFluid = pressed
                        },
                    )

                    ClockStyleCard(
                        style = AlertClockStyle.LIVING_CAPSULE,
                        selected = settings.clockStyle == AlertClockStyle.LIVING_CAPSULE,
                        liquidGlass = tokens.liquidGlassEnabled,
                        onClick = { themePrefs.setClockStyle(AlertClockStyle.LIVING_CAPSULE) },
                    )

                    AnimatedVisibility(visible = settings.tallCapsuleUnlocked) {
                        ClockStyleCard(
                            style = AlertClockStyle.TALL_CAPSULE,
                            selected = settings.clockStyle == AlertClockStyle.TALL_CAPSULE,
                            liquidGlass = tokens.liquidGlassEnabled,
                            onClick = { themePrefs.setClockStyle(AlertClockStyle.TALL_CAPSULE) },
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Theme",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            items(AVAILABLE_THEMES, key = { it.name }) { themeId ->
                val selected = settings.themeId == themeId
                val previewTokens = remember(themeId, isDarkPreview) {
                    buildAppThemeTokens(themeId, isDarkPreview, settings.liquidGlassEnabled)
                }

                val cardBg = if (tokens.liquidGlassEnabled) {
                    if (selected) tokens.glassSurfaceElevated else tokens.glassSurface
                } else {
                    if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = if (selected) {
                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    } else if (tokens.liquidGlassEnabled) {
                        BorderStroke(1.dp, tokens.glassBorderTop.copy(alpha = 0.4f))
                    } else {
                        null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { themePrefs.setThemeId(themeId) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = themeId.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (selected) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Text(
                                text = themeId.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ColorSwatchDot(previewTokens.colorScheme.background)
                            ColorSwatchDot(previewTokens.colorScheme.primary)
                            ColorSwatchDot(previewTokens.colorScheme.primaryContainer)
                            ColorSwatchDot(previewTokens.urgentAccent)
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Permissions",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            item {
                ThemedCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PermissionStatusRow(
                            title = "Notifications",
                            granted = hasNotifications,
                            onAllowClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    NotificationChannels.openNotificationSettings(context)
                                }
                            },
                        )
                        PermissionStatusRow(
                            title = "Exact Alarms",
                            granted = canExactAlarms,
                            onAllowClick = { NotificationChannels.openExactAlarmSettings(context) },
                        )
                        PermissionStatusRow(
                            title = "Full-Screen Alerts",
                            granted = canFullScreen,
                            onAllowClick = { NotificationChannels.openFullScreenIntentSettings(context) },
                        )
                        PermissionStatusRow(
                            title = "Overlay While Unlocked (Optional)",
                            granted = canOverlay,
                            onAllowClick = { NotificationChannels.openOverlaySettings(context) },
                        )
                        if (settings.permissionsBannerDismissed) {
                            TextButton(
                                onClick = { themePrefs.setPermissionsBannerDismissed(false) },
                                modifier = Modifier.align(Alignment.End),
                            ) {
                                Text("Show Home Banner Again")
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = {
                        context.startActivity(
                            Intent(context, FullScreenAlertActivity::class.java).apply {
                                putExtra(FullScreenAlertActivity.EXTRA_PREVIEW_MODE, true)
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Preview Full-Screen Alert with Theme")
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusRow(
    title: String,
    granted: Boolean,
    onAllowClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = if (granted) "Allowed" else "Not granted",
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }
        if (!granted) {
            TextButton(onClick = onAllowClick) {
                Text("Allow")
            }
        }
    }
}

@Composable
private fun ClockStyleCard(
    style: AlertClockStyle,
    selected: Boolean,
    liquidGlass: Boolean,
    holdProgress: Float = 0f,
    onClick: () -> Unit,
    onPressHoldChanged: ((Boolean) -> Unit)? = null,
) {
    val tokens = LocalAppThemeTokens.current
    val cardBg = if (liquidGlass) {
        if (selected) tokens.glassSurfaceElevated else tokens.glassSurface
    } else {
        if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = if (selected) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else if (liquidGlass) {
            BorderStroke(1.dp, tokens.glassBorderTop.copy(alpha = 0.4f))
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .then(
                if (onPressHoldChanged != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { onClick() },
                            onPress = {
                                onPressHoldChanged(true)
                                tryAwaitRelease()
                                onPressHoldChanged(false)
                            },
                        )
                    }
                } else {
                    Modifier.clickable(onClick = onClick)
                },
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = style.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (selected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Text(
                        text = style.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = when (style) {
                            AlertClockStyle.TALL_FLUID -> "1221"
                            AlertClockStyle.LIVING_CAPSULE -> "[12:21]"
                            AlertClockStyle.TALL_CAPSULE -> "[1221]"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (holdProgress > 0f) {
                LinearProgressIndicator(
                    progress = { holdProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.Transparent,
                )
            }
        }
    }
}

@Composable
private fun ColorSwatchDot(color: Color) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
    )
}
