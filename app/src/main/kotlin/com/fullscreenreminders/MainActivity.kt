package com.fullscreenreminders

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fullscreenreminders.data.AppearanceMode
import com.fullscreenreminders.ui.theme.FullScreenRemindersTheme
import com.fullscreenreminders.ui.theme.LiquidGlassBackdrop

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val themePrefs = remember { AppContainer.themePreferences(this) }
            val themeSettings by themePrefs.settings.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeSettings.appearance) {
                AppearanceMode.SYSTEM -> systemDark
                AppearanceMode.DARK -> true
                AppearanceMode.LIGHT -> false
            }

            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            FullScreenRemindersTheme(settings = themeSettings) {
                LiquidGlassBackdrop {
                    MainNavigation()
                }
            }
        }
    }
}
