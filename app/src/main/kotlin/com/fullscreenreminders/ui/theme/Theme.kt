package com.fullscreenreminders.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.fullscreenreminders.data.AppearanceMode
import com.fullscreenreminders.data.ThemeSettings

@Composable
fun FullScreenRemindersTheme(
    settings: ThemeSettings = ThemeSettings(),
    forceDark: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = forceDark ?: when (settings.appearance) {
        AppearanceMode.SYSTEM -> systemDark
        AppearanceMode.DARK -> true
        AppearanceMode.LIGHT -> false
    }

    val tokens = buildAppThemeTokens(
        themeId = settings.themeId,
        isDark = darkTheme,
        liquidGlassEnabled = settings.liquidGlassEnabled,
    )

    CompositionLocalProvider(LocalAppThemeTokens provides tokens) {
        MaterialTheme(
            colorScheme = tokens.colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
