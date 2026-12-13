package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Immutable
data class LiquidGlassPalette(
    val isDark: Boolean,
    val backdropTop: Color,
    val backdropBottom: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbAccent: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassElevatedTop: Color,
    val glassElevatedBottom: Color,
    val glassBorderHighlight: Color,
    val glassBorderSubtle: Color,
    val innerSheen: Color,
    val activePillTop: Color,
    val activePillBottom: Color,
    val activePillGlow: Color,
)

private val DarkGlassPalette = LiquidGlassPalette(
    isDark = true,
    backdropTop = ObsidianDeep,
    backdropBottom = Color(0xFF141024),
    orbPrimary = Color(0xFF6D4AFF),
    orbSecondary = Color(0xFF38BDF8),
    orbAccent = Color(0xFFB9A4FF),
    glassFillTop = Color(0x28FFFFFF),
    glassFillBottom = Color(0x141A152B),
    glassElevatedTop = Color(0x3B2B2344),
    glassElevatedBottom = Color(0x24161326),
    glassBorderHighlight = Color(0x66D6CBFF),
    glassBorderSubtle = Color(0x24FFFFFF),
    innerSheen = Color(0x28FFFFFF),
    activePillTop = Color(0x5EB9A4FF),
    activePillBottom = Color(0x3867E8F9),
    activePillGlow = Color(0x45B9A4FF),
)

private val LightGlassPalette = LiquidGlassPalette(
    isDark = false,
    backdropTop = PearlBackground,
    backdropBottom = Color(0xFFE4DDF7),
    orbPrimary = Color(0xFF8B5CF6),
    orbSecondary = Color(0xFF38BDF8),
    orbAccent = Color(0xFFC084FC),
    glassFillTop = Color(0xCCFFFFFF),
    glassFillBottom = Color(0x94F4F0FF),
    glassElevatedTop = Color(0xEEFFFFFF),
    glassElevatedBottom = Color(0xC8EEE8FF),
    glassBorderHighlight = Color(0xFFFFFFFF),
    glassBorderSubtle = Color(0x3D6D4AFF),
    innerSheen = Color(0x70FFFFFF),
    activePillTop = Color(0x428B5CF6),
    activePillBottom = Color(0x2B0284C7),
    activePillGlow = Color(0x335B3CE6),
)

val LocalLiquidGlassPalette = staticCompositionLocalOf { DarkGlassPalette }

private val DarkColorScheme = darkColorScheme(
    primary = AureliaViolet,
    onPrimary = ObsidianDeep,
    primaryContainer = AureliaPlum,
    onPrimaryContainer = PearlWhite,
    secondary = AureliaCyan,
    onSecondary = ObsidianDeep,
    secondaryContainer = Color(0xFF1A283A),
    onSecondaryContainer = PearlWhite,
    tertiary = AureliaRose,
    background = ObsidianDeep,
    onBackground = PearlWhite,
    surface = ObsidianSurface,
    onSurface = PearlWhite,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = MistSlate,
    outline = Color(0x38D6CBFF),
    error = SoftErrorDark,
)

private val LightColorScheme = lightColorScheme(
    primary = DeepIris,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5DEFF),
    onPrimaryContainer = InkDark,
    secondary = OceanCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8F0FE),
    onSecondaryContainer = InkDark,
    tertiary = RoyalViolet,
    background = PearlBackground,
    onBackground = InkDark,
    surface = PearlSurface,
    onSurface = InkDark,
    surfaceVariant = PearlElevated,
    onSurfaceVariant = SlateMuted,
    outline = Color(0x385B3CE6),
    error = SoftErrorLight,
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = darkTheme || systemDark
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> DarkColorScheme
        else -> LightColorScheme
    }

    val glassPalette = if (useDark) DarkGlassPalette else LightGlassPalette

    CompositionLocalProvider(LocalLiquidGlassPalette provides glassPalette) {
        MaterialTheme(
            colorScheme = baseScheme,
            typography = Typography,
            content = content
        )
    }
}
