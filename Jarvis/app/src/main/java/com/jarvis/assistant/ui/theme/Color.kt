package com.jarvis.assistant.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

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
val LocalJarvisGlassOpacity = androidx.compose.runtime.staticCompositionLocalOf { 0.88f }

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
val JarvisBorderSubtle: Color @Composable get() = LocalJarvisPalette.current.borderSubtle
