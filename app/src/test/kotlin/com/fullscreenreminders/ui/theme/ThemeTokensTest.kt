package com.fullscreenreminders.ui.theme

import com.fullscreenreminders.data.AlertClockStyle
import com.fullscreenreminders.data.AppThemeId
import com.fullscreenreminders.data.ThemeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTokensTest {
    @Test
    fun allFourThemesHaveDistinctPrimaryColors() {
        val primaries = AppThemeId.entries.map { id ->
            buildAppThemeTokens(id, isDark = true, liquidGlassEnabled = true).colorScheme.primary
        }.toSet()
        assertEquals(4, primaries.size)
        assertEquals(
            listOf(
                AppThemeId.EMERALD_MINT,
                AppThemeId.ROYAL_INDIGO,
                AppThemeId.CYBER_VOLT,
                AppThemeId.ARCTIC_POP,
            ),
            AppThemeId.entries,
        )
    }

    @Test
    fun liquidGlassTogglePropagatesToTokens() {
        val on = buildAppThemeTokens(AppThemeId.CYBER_VOLT, isDark = true, liquidGlassEnabled = true)
        val off = buildAppThemeTokens(AppThemeId.CYBER_VOLT, isDark = true, liquidGlassEnabled = false)
        assertTrue(on.liquidGlassEnabled)
        assertFalse(off.liquidGlassEnabled)
        assertNotEquals(on.overdueSurface, off.overdueSurface)
        assertNotEquals(on.alertClockPrimaryColors, off.alertClockPrimaryColors)
        assertNotEquals(on.alertCardBg, off.alertCardBg)
    }

    @Test
    fun clockStyleDefaultsAndHiddenEasterEggCount() {
        val defaults = ThemeSettings()
        assertEquals(AlertClockStyle.TALL_FLUID, defaults.clockStyle)
        assertFalse(defaults.tallCapsuleUnlocked)
        assertEquals(3, AlertClockStyle.entries.size)
    }
}
