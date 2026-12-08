package com.fullscreenreminders.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.fullscreenreminders.data.AppThemeId

@Immutable
data class AppThemeTokens(
    val themeId: AppThemeId,
    val isDark: Boolean,
    val liquidGlassEnabled: Boolean,
    val colorScheme: ColorScheme,
    val urgentAccent: Color,
    val overdueSurface: Color,
    val meshOrbPrimary: Color,
    val meshOrbSecondary: Color,
    val meshOrbTertiary: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val alertGradientColors: List<Color>,
    val alertSolidBg: Color,
    val alertDateInk: Color,
    val alertClockBloomColor: Color,
    val alertClockPrimaryColors: List<Color>,
    val alertClockAltColors: List<Color>,
    val alertCardBg: Color,
    val alertCardBorderTop: Color,
    val alertCardBorderBottom: Color,
    val alertUrgentBg: Color,
    val alertUrgentFg: Color,
    val alertDismissBg: Color,
    val alertDismissAccent: Color,
)

val LocalAppThemeTokens = staticCompositionLocalOf {
    buildAppThemeTokens(
        themeId = AppThemeId.EMERALD_MINT,
        isDark = true,
        liquidGlassEnabled = true,
    )
}

fun buildAppThemeTokens(
    themeId: AppThemeId,
    isDark: Boolean,
    liquidGlassEnabled: Boolean,
): AppThemeTokens {
    return when (themeId) {
        AppThemeId.EMERALD_MINT -> emeraldMintTokens(isDark, liquidGlassEnabled)
        AppThemeId.ROYAL_INDIGO -> royalIndigoTokens(isDark, liquidGlassEnabled)
        AppThemeId.CYBER_VOLT -> cyberVoltTokens(isDark, liquidGlassEnabled)
        AppThemeId.ARCTIC_POP -> arcticPopTokens(isDark, liquidGlassEnabled)
    }
}

private fun emeraldMintTokens(isDark: Boolean, glass: Boolean): AppThemeTokens {
    val primary = if (isDark) Color(0xFF00E699) else Color(0xFF008F5D)
    val primaryContainer = if (isDark) Color(0xFF00B8D9) else Color(0xFF00E699)
    val urgent = if (isDark) Color(0xFFFF6B6B) else Color(0xFFDC2626)

    val scheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF002B1B),
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color(0xFF001E26),
            secondary = Color(0xFF2DD4BF),
            secondaryContainer = Color(0xFF133E31),
            onSecondaryContainer = Color(0xFFBDFFE6),
            background = Color(0xFF051410),
            onBackground = Color(0xFFECFFF8),
            surface = Color(0xFF0B221B),
            onSurface = Color(0xFFECFFF8),
            surfaceVariant = Color(0xFF123228),
            onSurfaceVariant = Color(0xFF8AC4B0),
            surfaceContainerLow = Color(0xFF0B221B),
            surfaceContainerHigh = Color(0xFF123228),
            outline = Color(0xFF215746),
            error = urgent,
            errorContainer = Color(0xFF4F181D),
            onErrorContainer = Color(0xFFFFD8D8),
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color(0xFF002919),
            secondary = Color(0xFF0D9488),
            secondaryContainer = Color(0xFFD1FAE5),
            onSecondaryContainer = Color(0xFF064E3B),
            background = Color(0xFFF2FDF9),
            onBackground = Color(0xFF06241B),
            surface = Color.White,
            onSurface = Color(0xFF06241B),
            surfaceVariant = Color(0xFFDCF9EE),
            onSurfaceVariant = Color(0xFF3D6E5E),
            surfaceContainerLow = Color.White,
            surfaceContainerHigh = Color(0xFFDCF9EE),
            outline = Color(0xFFAEEAD4),
            error = urgent,
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF7F1D1D),
        )
    }

    return makeTokens(
        id = AppThemeId.EMERALD_MINT,
        isDark = isDark,
        glass = glass,
        scheme = scheme,
        urgentAccent = urgent,
        alertGradient = listOf(Color(0xFF041812), Color(0xFF0B3A2C), Color(0xFF07221B)),
        alertSolidBg = Color(0xFF061E17),
        alertDateInk = Color(0xE6EBFFCD),
        alertClockBloomColor = Color(0x80BEFFA0),
        alertClockPrimaryColors = if (glass) {
            listOf(Color(0xB8FFFFEB), Color(0x57D7F8B9), Color(0x8578EBA5))
        } else {
            listOf(Color(0xFFF7FFD8), Color(0xFF9EE8B5))
        },
        alertClockAltColors = if (glass) {
            listOf(Color(0x8FF5FFEB), Color(0x42AFE6C3), Color(0x7055D79B))
        } else {
            listOf(Color(0xFFE2F7DC), Color(0xFF6DD99F))
        },
        alertUrgentBg = Color(0x47FF6B6B),
        alertUrgentFg = Color(0xFFFFA8A8),
        alertDismissBg = Color(0xFF009966),
        alertDismissAccent = Color(0xFF00E699),
    )
}

private fun royalIndigoTokens(isDark: Boolean, glass: Boolean): AppThemeTokens {
    val primary = if (isDark) Color(0xFF38BDF8) else Color(0xFF5B21B6)
    val primaryContainer = if (isDark) Color(0xFF7C3AED) else Color(0xFF38BDF8)
    val urgent = if (isDark) Color(0xFFFB7185) else Color(0xFFE11D48)

    val scheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF00263A),
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color.White,
            secondary = Color(0xFFA78BFA),
            secondaryContainer = Color(0xFF27235C),
            onSecondaryContainer = Color(0xFFE0E7FF),
            background = Color(0xFF0B0A1F),
            onBackground = Color(0xFFF3F4FF),
            surface = Color(0xFF141233),
            onSurface = Color(0xFFF3F4FF),
            surfaceVariant = Color(0xFF1E1B4B),
            onSurfaceVariant = Color(0xFFA5A9E0),
            surfaceContainerLow = Color(0xFF141233),
            surfaceContainerHigh = Color(0xFF1E1B4B),
            outline = Color(0xFF3B3680),
            error = urgent,
            errorContainer = Color(0xFF4E1428),
            onErrorContainer = Color(0xFFFFD9E2),
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color(0xFF002238),
            secondary = Color(0xFF0284C7),
            secondaryContainer = Color(0xFFE0E7FF),
            onSecondaryContainer = Color(0xFF1E1B4B),
            background = Color(0xFFF5F6FF),
            onBackground = Color(0xFF121038),
            surface = Color.White,
            onSurface = Color(0xFF121038),
            surfaceVariant = Color(0xFFE6E8FF),
            onSurfaceVariant = Color(0xFF54528A),
            surfaceContainerLow = Color.White,
            surfaceContainerHigh = Color(0xFFE6E8FF),
            outline = Color(0xFFC7CBFA),
            error = urgent,
            errorContainer = Color(0xFFFFE4EB),
            onErrorContainer = Color(0xFF881337),
        )
    }

    return makeTokens(
        id = AppThemeId.ROYAL_INDIGO,
        isDark = isDark,
        glass = glass,
        scheme = scheme,
        urgentAccent = urgent,
        alertGradient = listOf(Color(0xFF07051C), Color(0xFF2B1368), Color(0xFF0B3563)),
        alertSolidBg = Color(0xFF110B33),
        alertDateInk = Color(0xE0E0E7FF),
        alertClockBloomColor = Color(0x7AA78BFA),
        alertClockPrimaryColors = if (glass) {
            listOf(Color(0xB8FFFFFF), Color(0x57C7D2FE), Color(0x8C38BDF8))
        } else {
            listOf(Color(0xFFF8FAFF), Color(0xFF38BDF8))
        },
        alertClockAltColors = if (glass) {
            listOf(Color(0x8FE6E8FF), Color(0x42C4B5FD), Color(0x7A7C3AED))
        } else {
            listOf(Color(0xFFE6E8FF), Color(0xFFA78BFA))
        },
        alertUrgentBg = Color(0x4DFB7185),
        alertUrgentFg = Color(0xFFFDA4AF),
        alertDismissBg = Color(0xFF6D28D9),
        alertDismissAccent = Color(0xFF38BDF8),
    )
}

private fun cyberVoltTokens(isDark: Boolean, glass: Boolean): AppThemeTokens {
    val primary = if (isDark) Color(0xFFC8FF2E) else Color(0xFF008B8B)
    val primaryContainer = if (isDark) Color(0xFF00D4FF) else Color(0xFFC8FF2E)
    val urgent = if (isDark) Color(0xFFFF3B7F) else Color(0xFFE11D48)

    val scheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF111A00),
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color(0xFF001F29),
            secondary = Color(0xFF00E5FF),
            secondaryContainer = Color(0xFF172D2B),
            onSecondaryContainer = Color(0xFFB8FFE0),
            background = Color(0xFF070B10),
            onBackground = Color(0xFFF2FFE8),
            surface = Color(0xFF0F1722),
            onSurface = Color(0xFFF2FFE8),
            surfaceVariant = Color(0xFF162333),
            onSurfaceVariant = Color(0xFF8EB4B8),
            surfaceContainerLow = Color(0xFF0F1722),
            surfaceContainerHigh = Color(0xFF162333),
            outline = Color(0xFF274154),
            error = urgent,
            errorContainer = Color(0xFF52122A),
            onErrorContainer = Color(0xFFFFD6E5),
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color(0xFF101E00),
            secondary = Color(0xFF0284C7),
            secondaryContainer = Color(0xFFD8F6FF),
            onSecondaryContainer = Color(0xFF003647),
            background = Color(0xFFF4FBF8),
            onBackground = Color(0xFF091A16),
            surface = Color.White,
            onSurface = Color(0xFF091A16),
            surfaceVariant = Color(0xFFE2F6EE),
            onSurfaceVariant = Color(0xFF446B62),
            surfaceContainerLow = Color.White,
            surfaceContainerHigh = Color(0xFFE2F6EE),
            outline = Color(0xFFB6DFD3),
            error = urgent,
            errorContainer = Color(0xFFFFE0EB),
            onErrorContainer = Color(0xFF881337),
        )
    }

    return makeTokens(
        id = AppThemeId.CYBER_VOLT,
        isDark = isDark,
        glass = glass,
        scheme = scheme,
        urgentAccent = urgent,
        alertGradient = listOf(Color(0xFF040914), Color(0xFF0A2738), Color(0xFF0C4026)),
        alertSolidBg = Color(0xFF07131D),
        alertDateInk = Color(0xE6E0FFBE),
        alertClockBloomColor = Color(0x70C8FF2E),
        alertClockPrimaryColors = if (glass) {
            listOf(Color(0xB8F8FFE1), Color(0x57C8FF2E), Color(0x8500E5FF))
        } else {
            listOf(Color(0xFFF6FFE0), Color(0xFF00E5FF))
        },
        alertClockAltColors = if (glass) {
            listOf(Color(0x8FEBFFF5), Color(0x40A0FFBE), Color(0x7000D4FF))
        } else {
            listOf(Color(0xFFDCFFBA), Color(0xFFC8FF2E))
        },
        alertUrgentBg = Color(0x4DFF3B7F),
        alertUrgentFg = Color(0xFFFF85B0),
        alertDismissBg = Color(0xFF0097A7),
        alertDismissAccent = Color(0xFFC8FF2E),
    )
}

private fun arcticPopTokens(isDark: Boolean, glass: Boolean): AppThemeTokens {
    val primary = if (isDark) Color(0xFF00A3FF) else Color(0xFF0077E6)
    val primaryContainer = if (isDark) Color(0xFF00E096) else Color(0xFF00D68F)
    val urgent = if (isDark) Color(0xFFFF5E7E) else Color(0xFFE11D48)

    val scheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF001F33),
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color(0xFF00291B),
            secondary = Color(0xFF38BDF8),
            secondaryContainer = Color(0xFF183759),
            onSecondaryContainer = Color(0xFFCBE8FF),
            background = Color(0xFF07111E),
            onBackground = Color(0xFFF0F8FF),
            surface = Color(0xFF0F1E33),
            onSurface = Color(0xFFF0F8FF),
            surfaceVariant = Color(0xFF172D4A),
            onSurfaceVariant = Color(0xFF8FB6DF),
            surfaceContainerLow = Color(0xFF0F1E33),
            surfaceContainerHigh = Color(0xFF172D4A),
            outline = Color(0xFF284B73),
            error = urgent,
            errorContainer = Color(0xFF4F1527),
            onErrorContainer = Color(0xFFFFD9E3),
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color(0xFF002619),
            secondary = Color(0xFF0EA5E9),
            secondaryContainer = Color(0xFFD6ECFF),
            onSecondaryContainer = Color(0xFF003366),
            background = Color(0xFFF2F8FF),
            onBackground = Color(0xFF071B33),
            surface = Color.White,
            onSurface = Color(0xFF071B33),
            surfaceVariant = Color(0xFFE0EEFF),
            onSurfaceVariant = Color(0xFF44678F),
            surfaceContainerLow = Color.White,
            surfaceContainerHigh = Color(0xFFE0EEFF),
            outline = Color(0xFFBAD8F7),
            error = urgent,
            errorContainer = Color(0xFFFFE2EA),
            onErrorContainer = Color(0xFF881337),
        )
    }

    return makeTokens(
        id = AppThemeId.ARCTIC_POP,
        isDark = isDark,
        glass = glass,
        scheme = scheme,
        urgentAccent = urgent,
        alertGradient = listOf(Color(0xFF041021), Color(0xFF0A3266), Color(0xFF074D5E)),
        alertSolidBg = Color(0xFF081C38),
        alertDateInk = Color(0xE6E0F2FE),
        alertClockBloomColor = Color(0x7A7DD3FC),
        alertClockPrimaryColors = if (glass) {
            listOf(Color(0xBDFFFFFF), Color(0x57BAE6FD), Color(0x8500E096))
        } else {
            listOf(Color(0xFFF5FAFF), Color(0xFF00E096))
        },
        alertClockAltColors = if (glass) {
            listOf(Color(0x8FF0F9FF), Color(0x4293C5FD), Color(0x7500A3FF))
        } else {
            listOf(Color(0xFFDCEEFF), Color(0xFF38BDF8))
        },
        alertUrgentBg = Color(0x47FF5E7E),
        alertUrgentFg = Color(0xFFFFA1B5),
        alertDismissBg = Color(0xFF0275D8),
        alertDismissAccent = Color(0xFF00E096),
    )
}

private fun makeTokens(
    id: AppThemeId,
    isDark: Boolean,
    glass: Boolean,
    scheme: ColorScheme,
    urgentAccent: Color,
    alertGradient: List<Color>,
    alertSolidBg: Color,
    alertDateInk: Color,
    alertClockBloomColor: Color,
    alertClockPrimaryColors: List<Color>,
    alertClockAltColors: List<Color>,
    alertUrgentBg: Color,
    alertUrgentFg: Color,
    alertDismissBg: Color,
    alertDismissAccent: Color,
): AppThemeTokens {
    return AppThemeTokens(
        themeId = id,
        isDark = isDark,
        liquidGlassEnabled = glass,
        colorScheme = scheme,
        urgentAccent = urgentAccent,
        overdueSurface = if (glass) {
            urgentAccent.copy(alpha = if (isDark) 0.20f else 0.16f)
        } else {
            scheme.errorContainer.copy(alpha = 0.55f)
        },
        meshOrbPrimary = scheme.primary.copy(alpha = if (isDark) 0.30f else 0.24f),
        meshOrbSecondary = scheme.primaryContainer.copy(alpha = if (isDark) 0.28f else 0.22f),
        meshOrbTertiary = urgentAccent.copy(alpha = if (isDark) 0.20f else 0.16f),
        glassSurface = if (isDark) Color.White.copy(alpha = 0.085f) else Color.White.copy(alpha = 0.62f),
        glassSurfaceElevated = if (isDark) Color.White.copy(alpha = 0.135f) else Color.White.copy(alpha = 0.78f),
        glassBorderTop = if (isDark) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.92f),
        glassBorderBottom = if (isDark) Color.White.copy(alpha = 0.09f) else scheme.outline.copy(alpha = 0.45f),
        alertGradientColors = alertGradient,
        alertSolidBg = alertSolidBg,
        alertDateInk = alertDateInk,
        alertClockBloomColor = alertClockBloomColor,
        alertClockPrimaryColors = alertClockPrimaryColors,
        alertClockAltColors = alertClockAltColors,
        alertCardBg = if (glass) {
            alertGradient[1].copy(alpha = 0.72f)
        } else {
            alertGradient[1]
        },
        alertCardBorderTop = if (glass) Color.White.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.14f),
        alertCardBorderBottom = if (glass) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.06f),
        alertUrgentBg = alertUrgentBg,
        alertUrgentFg = alertUrgentFg,
        alertDismissBg = alertDismissBg,
        alertDismissAccent = alertDismissAccent,
    )
}
