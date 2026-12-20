package com.jarvis.assistant.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class JarvisPalette(
    val void: Color,
    val surfaceDark: Color,
    val surfaceElevated: Color,
    val surfaceGlass: Color,
    val purpleDeep: Color,
    val purple: Color,
    val purpleGlow: Color,
    val lavender: Color,
    val blueDeep: Color,
    val blueElectric: Color,
    val cyanGlow: Color,
    val ice: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val borderSubtle: Color
)

val JarvisDefaultPalette = JarvisPalette(
    void = Color(0xFF07060F),
    surfaceDark = Color(0xFF0F0D1E),
    surfaceElevated = Color(0xFF17132E),
    surfaceGlass = Color(0xD9120E24),
    purpleDeep = Color(0xFF4C1D95),
    purple = Color(0xFF7C3AED),
    purpleGlow = Color(0xFFA855F7),
    lavender = Color(0xFFD8B4FE),
    blueDeep = Color(0xFF1E3A8A),
    blueElectric = Color(0xFF2563EB),
    cyanGlow = Color(0xFF38BDF8),
    ice = Color(0xFFBAE6FD),
    textPrimary = Color(0xFFF5F3FF),
    textSecondary = Color(0xFFA8A2C6),
    success = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    error = Color(0xFFF87171),
    borderSubtle = Color(0x33A855F7)
)

val LocalJarvisPalette = staticCompositionLocalOf { JarvisDefaultPalette }
val LocalJarvisGlassOpacity = staticCompositionLocalOf { 0.88f }

val JarvisVoid: Color @Composable get() = LocalJarvisPalette.current.void
val JarvisSurfaceDark: Color @Composable get() =
    LocalJarvisPalette.current.surfaceDark.copy(alpha = LocalJarvisGlassOpacity.current)
val JarvisSurfaceElevated: Color @Composable get() = LocalJarvisPalette.current.surfaceElevated
val JarvisSurfaceGlass: Color @Composable get() =
    LocalJarvisPalette.current.surfaceGlass.copy(alpha = LocalJarvisGlassOpacity.current)
val JarvisPurpleDeep: Color @Composable get() = LocalJarvisPalette.current.purpleDeep
val JarvisPurple: Color @Composable get() = LocalJarvisPalette.current.purple
val JarvisPurpleGlow: Color @Composable get() = LocalJarvisPalette.current.purpleGlow
val JarvisLavender: Color @Composable get() = LocalJarvisPalette.current.lavender
val JarvisBlueDeep: Color @Composable get() = LocalJarvisPalette.current.blueDeep
val JarvisBlueElectric: Color @Composable get() = LocalJarvisPalette.current.blueElectric
val JarvisCyanGlow: Color @Composable get() = LocalJarvisPalette.current.cyanGlow
val JarvisIce: Color @Composable get() = LocalJarvisPalette.current.ice
val JarvisTextPrimary: Color @Composable get() = LocalJarvisPalette.current.textPrimary
val JarvisTextSecondary: Color @Composable get() = LocalJarvisPalette.current.textSecondary
val JarvisSuccess: Color @Composable get() = LocalJarvisPalette.current.success
val JarvisWarning: Color @Composable get() = LocalJarvisPalette.current.warning
val JarvisError: Color @Composable get() = LocalJarvisPalette.current.error

@Composable
fun Modifier.jarvisGlassSurface(
    shape: Shape,
    borderColor: Color? = null,
    borderBrush: Brush? = null,
    borderWidth: Dp = 1.dp
): Modifier {
    val palette = LocalJarvisPalette.current
    val opacity = LocalJarvisGlassOpacity.current
    val fill = Brush.verticalGradient(
        listOf(
            palette.surfaceElevated.copy(alpha = opacity * 0.88f),
            palette.surfaceGlass.copy(alpha = opacity),
            palette.surfaceDark.copy(alpha = opacity * 0.94f)
        )
    )
    val edge = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.38f),
            palette.cyanGlow.copy(alpha = 0.30f),
            palette.borderSubtle.copy(alpha = 0.85f),
            Color.White.copy(alpha = 0.16f)
        )
    )
    val reflection = Brush.horizontalGradient(
        listOf(
            Color.Transparent,
            Color.White.copy(alpha = 0.28f),
            palette.cyanGlow.copy(alpha = 0.17f),
            Color.Transparent
        )
    )
    return this
        .clip(shape)
        .background(fill)
        .border(
            borderWidth,
            borderBrush ?: borderColor?.let { Brush.linearGradient(listOf(it, it)) } ?: edge,
            shape
        )
        .drawWithContent {
            drawContent()
            val inset = 22.dp.toPx()
            drawLine(
                brush = reflection,
                start = Offset(inset, 1.dp.toPx()),
                end = Offset(size.width - inset, 1.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
        }
}
val JarvisBorderSubtle: Color @Composable get() = LocalJarvisPalette.current.borderSubtle
