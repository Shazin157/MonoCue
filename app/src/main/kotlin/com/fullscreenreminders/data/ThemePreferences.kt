package com.fullscreenreminders.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeId(val displayName: String, val subtitle: String) {
    EMERALD_MINT("Emerald Mint", "Deep jade & luminous mint"),
    ROYAL_INDIGO("Royal Indigo", "Velvet indigo & electric sky"),
    CYBER_VOLT("Cyber Volt", "Pitch carbon & neon lime"),
    ARCTIC_POP("Arctic Pop", "Crisp slate & vivid azure"),
}

enum class AppearanceMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light"),
}

enum class AlertClockStyle(val displayName: String, val subtitle: String) {
    TALL_FLUID("Tall Fluid", "Giant Six Caps numerals • 107% scale"),
    LIVING_CAPSULE("Living Flow Capsule", "Frosted ColorOS 17 capsule clock • 107%"),
    TALL_CAPSULE("Tall Fluid Capsule", "Tall Six Caps inside Living Flow Capsule"),
}

data class ThemeSettings(
    val themeId: AppThemeId = AppThemeId.EMERALD_MINT,
    val appearance: AppearanceMode = AppearanceMode.DARK,
    val liquidGlassEnabled: Boolean = true,
    val permissionsBannerDismissed: Boolean = false,
    val clockStyle: AlertClockStyle = AlertClockStyle.TALL_FLUID,
    val tallCapsuleUnlocked: Boolean = false,
)

class ThemePreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<ThemeSettings> = _settings.asStateFlow()

    private fun load(): ThemeSettings {
        val themeName = prefs.getString(KEY_THEME_ID, AppThemeId.EMERALD_MINT.name)
        val appearanceName = prefs.getString(KEY_APPEARANCE, AppearanceMode.DARK.name)
        val glass = prefs.getBoolean(KEY_LIQUID_GLASS, true)
        val bannerDismissed = prefs.getBoolean(KEY_PERMISSIONS_BANNER_DISMISSED, false)
        val capsuleUnlocked = prefs.getBoolean(KEY_TALL_CAPSULE_UNLOCKED, false)
        val clockStyleName = prefs.getString(KEY_CLOCK_STYLE, AlertClockStyle.TALL_FLUID.name)
        val themeId = runCatching { AppThemeId.valueOf(themeName ?: "") }
            .getOrDefault(AppThemeId.EMERALD_MINT)
        val appearance = runCatching { AppearanceMode.valueOf(appearanceName ?: "") }
            .getOrDefault(AppearanceMode.DARK)
        val parsedStyle = runCatching { AlertClockStyle.valueOf(clockStyleName ?: "") }
            .getOrDefault(AlertClockStyle.TALL_FLUID)
        val clockStyle = if (parsedStyle == AlertClockStyle.TALL_CAPSULE && !capsuleUnlocked) {
            AlertClockStyle.TALL_FLUID
        } else {
            parsedStyle
        }
        return ThemeSettings(
            themeId = themeId,
            appearance = appearance,
            liquidGlassEnabled = glass,
            permissionsBannerDismissed = bannerDismissed,
            clockStyle = clockStyle,
            tallCapsuleUnlocked = capsuleUnlocked,
        )
    }

    fun setThemeId(themeId: AppThemeId) {
        prefs.edit().putString(KEY_THEME_ID, themeId.name).apply()
        _settings.value = _settings.value.copy(themeId = themeId)
    }

    fun setAppearance(appearance: AppearanceMode) {
        prefs.edit().putString(KEY_APPEARANCE, appearance.name).apply()
        _settings.value = _settings.value.copy(appearance = appearance)
    }

    fun setLiquidGlassEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LIQUID_GLASS, enabled).apply()
        _settings.value = _settings.value.copy(liquidGlassEnabled = enabled)
    }

    fun setPermissionsBannerDismissed(dismissed: Boolean) {
        prefs.edit().putBoolean(KEY_PERMISSIONS_BANNER_DISMISSED, dismissed).apply()
        _settings.value = _settings.value.copy(permissionsBannerDismissed = dismissed)
    }

    fun setClockStyle(style: AlertClockStyle) {
        val unlocked = _settings.value.tallCapsuleUnlocked || style == AlertClockStyle.TALL_CAPSULE
        prefs.edit()
            .putString(KEY_CLOCK_STYLE, style.name)
            .putBoolean(KEY_TALL_CAPSULE_UNLOCKED, unlocked)
            .apply()
        _settings.value = _settings.value.copy(clockStyle = style, tallCapsuleUnlocked = unlocked)
    }

    fun unlockTallCapsule() {
        prefs.edit()
            .putBoolean(KEY_TALL_CAPSULE_UNLOCKED, true)
            .putString(KEY_CLOCK_STYLE, AlertClockStyle.TALL_CAPSULE.name)
            .apply()
        _settings.value = _settings.value.copy(
            tallCapsuleUnlocked = true,
            clockStyle = AlertClockStyle.TALL_CAPSULE,
        )
    }

    companion object {
        private const val PREFS_NAME = "fsr_theme_prefs"
        private const val KEY_THEME_ID = "theme_id"
        private const val KEY_APPEARANCE = "appearance"
        private const val KEY_LIQUID_GLASS = "liquid_glass_enabled"
        private const val KEY_PERMISSIONS_BANNER_DISMISSED = "permissions_banner_dismissed"
        private const val KEY_CLOCK_STYLE = "alert_clock_style"
        private const val KEY_TALL_CAPSULE_UNLOCKED = "tall_capsule_unlocked"
    }
}
