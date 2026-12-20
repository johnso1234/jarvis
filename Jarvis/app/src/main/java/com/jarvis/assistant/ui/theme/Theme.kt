package com.jarvis.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.jarvis.assistant.core.JarvisThemeStyle

private val DarkPalette = JarvisDefaultPalette

private val ForestPalette = DarkPalette.copy(
    void = androidx.compose.ui.graphics.Color(0xFF07100D),
    surfaceDark = androidx.compose.ui.graphics.Color(0xFF0D1914),
    surfaceElevated = androidx.compose.ui.graphics.Color(0xFF14251C),
    surfaceGlass = androidx.compose.ui.graphics.Color(0xD90B1912),
    purpleDeep = androidx.compose.ui.graphics.Color(0xFF14532D),
    purple = androidx.compose.ui.graphics.Color(0xFF15803D),
    purpleGlow = androidx.compose.ui.graphics.Color(0xFF4ADE80),
    lavender = androidx.compose.ui.graphics.Color(0xFFBBF7D0),
    blueDeep = androidx.compose.ui.graphics.Color(0xFF14532D),
    blueElectric = androidx.compose.ui.graphics.Color(0xFF22C55E),
    cyanGlow = androidx.compose.ui.graphics.Color(0xFF86EFAC),
    ice = androidx.compose.ui.graphics.Color(0xFFDCFCE7),
    textPrimary = androidx.compose.ui.graphics.Color(0xFFF0FDF4),
    textSecondary = androidx.compose.ui.graphics.Color(0xFFA7C8B2),
    borderSubtle = androidx.compose.ui.graphics.Color(0x334ADE80)
)

private val NeonPalette = DarkPalette.copy(
    void = androidx.compose.ui.graphics.Color(0xFF070811),
    surfaceDark = androidx.compose.ui.graphics.Color(0xFF101222),
    surfaceElevated = androidx.compose.ui.graphics.Color(0xFF191B31),
    surfaceGlass = androidx.compose.ui.graphics.Color(0xD9101126),
    purpleDeep = androidx.compose.ui.graphics.Color(0xFF581C87),
    purple = androidx.compose.ui.graphics.Color(0xFF9333EA),
    purpleGlow = androidx.compose.ui.graphics.Color(0xFFE879F9),
    lavender = androidx.compose.ui.graphics.Color(0xFFF5D0FE),
    blueDeep = androidx.compose.ui.graphics.Color(0xFF164E63),
    blueElectric = androidx.compose.ui.graphics.Color(0xFF06B6D4),
    cyanGlow = androidx.compose.ui.graphics.Color(0xFF22D3EE),
    ice = androidx.compose.ui.graphics.Color(0xFFCFFAFE),
    borderSubtle = androidx.compose.ui.graphics.Color(0x55E879F9)
)

private val OceanPalette = DarkPalette.copy(
    void = androidx.compose.ui.graphics.Color(0xFF061019),
    surfaceDark = androidx.compose.ui.graphics.Color(0xFF0B1B28),
    surfaceElevated = androidx.compose.ui.graphics.Color(0xFF10283A),
    surfaceGlass = androidx.compose.ui.graphics.Color(0xD9081D2B),
    purpleDeep = androidx.compose.ui.graphics.Color(0xFF0C4A6E),
    purple = androidx.compose.ui.graphics.Color(0xFF0369A1),
    purpleGlow = androidx.compose.ui.graphics.Color(0xFF38BDF8),
    lavender = androidx.compose.ui.graphics.Color(0xFFBAE6FD),
    blueDeep = androidx.compose.ui.graphics.Color(0xFF164E63),
    blueElectric = androidx.compose.ui.graphics.Color(0xFF0284C7),
    cyanGlow = androidx.compose.ui.graphics.Color(0xFF2DD4BF),
    ice = androidx.compose.ui.graphics.Color(0xFFCCFBF1),
    textPrimary = androidx.compose.ui.graphics.Color(0xFFF0F9FF),
    textSecondary = androidx.compose.ui.graphics.Color(0xFFA8C5D8),
    borderSubtle = androidx.compose.ui.graphics.Color(0x3338BDF8)
)

private val SunsetPalette = DarkPalette.copy(
    void = androidx.compose.ui.graphics.Color(0xFF140B12),
    surfaceDark = androidx.compose.ui.graphics.Color(0xFF21111A),
    surfaceElevated = androidx.compose.ui.graphics.Color(0xFF301923),
    surfaceGlass = androidx.compose.ui.graphics.Color(0xD91F1018),
    purpleDeep = androidx.compose.ui.graphics.Color(0xFF7C2D12),
    purple = androidx.compose.ui.graphics.Color(0xFFC2410C),
    purpleGlow = androidx.compose.ui.graphics.Color(0xFFFB7185),
    lavender = androidx.compose.ui.graphics.Color(0xFFFFD1C1),
    blueDeep = androidx.compose.ui.graphics.Color(0xFF7C2D12),
    blueElectric = androidx.compose.ui.graphics.Color(0xFFF97316),
    cyanGlow = androidx.compose.ui.graphics.Color(0xFFFBBF24),
    ice = androidx.compose.ui.graphics.Color(0xFFFFEDD5),
    textPrimary = androidx.compose.ui.graphics.Color(0xFFFFF7ED),
    textSecondary = androidx.compose.ui.graphics.Color(0xFFD8B8A7),
    borderSubtle = androidx.compose.ui.graphics.Color(0x33FB7185)
)

@Composable
fun JarvisTheme(
    style: JarvisThemeStyle = JarvisThemeStyle.DARK,
    glassOpacity: Float = 0.88f,
    content: @Composable () -> Unit
) {
    val palette = when (style) {
        JarvisThemeStyle.DARK -> DarkPalette
        JarvisThemeStyle.FOREST -> ForestPalette
        JarvisThemeStyle.NEON -> NeonPalette
        JarvisThemeStyle.OCEAN -> OceanPalette
        JarvisThemeStyle.SUNSET -> SunsetPalette
    }

    CompositionLocalProvider(
        LocalJarvisPalette provides palette,
        LocalJarvisGlassOpacity provides glassOpacity.coerceIn(0.55f, 0.98f)
    ) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = palette.purpleGlow,
                onPrimary = palette.void,
                primaryContainer = palette.purpleDeep,
                onPrimaryContainer = palette.lavender,
                secondary = palette.cyanGlow,
                onSecondary = palette.void,
                secondaryContainer = palette.blueDeep,
                onSecondaryContainer = palette.ice,
                tertiary = palette.blueElectric,
                background = palette.void,
                onBackground = palette.textPrimary,
                surface = palette.surfaceDark,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.borderSubtle,
                error = palette.error
            ),
            typography = JarvisTypography,
            content = content
        )
    }
}
