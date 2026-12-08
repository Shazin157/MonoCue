package com.fullscreenreminders.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Renders the themed background, adding luminous multi-orb mesh gradients when Liquid Glass is enabled.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = LocalAppThemeTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.colorScheme.background),
    ) {
        if (tokens.liquidGlassEnabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.meshOrbPrimary, Color.Transparent),
                        center = Offset(w * 0.16f, h * 0.14f),
                        radius = w * 0.72f,
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.16f, h * 0.14f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.meshOrbSecondary, Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.36f),
                        radius = w * 0.68f,
                    ),
                    radius = w * 0.68f,
                    center = Offset(w * 0.88f, h * 0.36f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tokens.meshOrbTertiary, Color.Transparent),
                        center = Offset(w * 0.28f, h * 0.84f),
                        radius = w * 0.65f,
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.28f, h * 0.84f),
                )
            }
        }
        CompositionLocalProvider(LocalContentColor provides tokens.colorScheme.onBackground) {
            content()
        }
    }
}

/**
 * A themed surface card that switches seamlessly between translucent Liquid Glass (with specular
 * top-edge bevel border) and solid Material 3 containers when Liquid Glass is disabled.
 */
@Composable
fun ThemedCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    overdue: Boolean = false,
    shape: Shape = RoundedCornerShape(20.dp),
    contentPadding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LocalAppThemeTokens.current
    val containerColor = when {
        overdue -> tokens.overdueSurface
        tokens.liquidGlassEnabled && elevated -> tokens.glassSurfaceElevated
        tokens.liquidGlassEnabled -> tokens.glassSurface
        elevated -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    val border = if (tokens.liquidGlassEnabled) {
        val borderTop = if (overdue) tokens.urgentAccent.copy(alpha = 0.55f) else tokens.glassBorderTop
        val borderBottom = if (overdue) tokens.urgentAccent.copy(alpha = 0.22f) else tokens.glassBorderBottom
        BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(listOf(borderTop, borderBottom)),
        )
    } else {
        null
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = border,
    ) {
        Column(modifier = Modifier.padding(contentPadding)) {
            CompositionLocalProvider(LocalContentColor provides tokens.colorScheme.onBackground) {
            content()
        }
        }
    }
}

/**
 * Vector Option 3 (Liquid Glass Dial) brand badge matching the adaptive launcher icon and website logo.
 */
@Composable
fun AppBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    val cornerRadius = size * (26f / 108f)
    Canvas(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius)),
    ) {
        val s = this.size.minDimension / 108f
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF03120E), Color(0xFF092E24), Color(0xFF07313D)),
                start = Offset(10f * s, 10f * s),
                end = Offset(98f * s, 98f * s),
            ),
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFD4FF6E), Color(0xFF00E699), Color(0xFF00B8D9)),
                start = Offset(22f * s, 24f * s),
                end = Offset(72f * s, 74f * s),
            ),
            topLeft = Offset(23f * s, 23f * s),
            size = Size(44f * s, 44f * s),
            cornerRadius = CornerRadius(14f * s, 14f * s),
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0x57FFFFFF), Color(0xB80D3D30)),
                start = Offset(34f * s, 32f * s),
                end = Offset(84f * s, 82f * s),
            ),
            topLeft = Offset(33f * s, 33f * s),
            size = Size(52f * s, 52f * s),
            cornerRadius = CornerRadius(16f * s, 16f * s),
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xE6FFFFFF), Color(0x6600E699)),
                start = Offset(34f * s, 32f * s),
                end = Offset(84f * s, 82f * s),
            ),
            topLeft = Offset(33f * s, 33f * s),
            size = Size(52f * s, 52f * s),
            cornerRadius = CornerRadius(16f * s, 16f * s),
            style = Stroke(width = 2.4f * s),
        )
        val hands = Path().apply {
            moveTo(59f * s, 45f * s)
            lineTo(59f * s, 59f * s)
            lineTo(70f * s, 65f * s)
        }
        drawPath(
            path = hands,
            color = Color.White,
            style = Stroke(width = 5.2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(
            color = Color(0xFFD4FF6E),
            radius = 4f * s,
            center = Offset(59f * s, 59f * s),
        )
    }
}
