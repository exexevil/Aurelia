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
    backdropTop = Color(0xFF060A17),
    backdropBottom = Color(0xFF0D1528),
    orbPrimary = Color(0xFF0891B2),
    orbSecondary = Color(0xFF4F46E5),
    orbAccent = Color(0xFF0EA5E9),
    glassFillTop = Color(0x28FFFFFF),
    glassFillBottom = Color(0x12FFFFFF),
    glassElevatedTop = Color(0x3CFFFFFF),
    glassElevatedBottom = Color(0x1CFFFFFF),
    glassBorderHighlight = Color(0x5CE0F2FE),
    glassBorderSubtle = Color(0x1CFFFFFF),
    innerSheen = Color(0x20FFFFFF),
    activePillTop = Color(0x4C67E8F9),
    activePillBottom = Color(0x26818CF8),
    activePillGlow = Color(0x3D67E8F9),
)

private val LightGlassPalette = LiquidGlassPalette(
    isDark = false,
    backdropTop = Color(0xFFEAF2FC),
    backdropBottom = Color(0xFFD6E5F8),
    orbPrimary = Color(0xFF38BDF8),
    orbSecondary = Color(0xFF818CF8),
    orbAccent = Color(0xFF67E8F9),
    glassFillTop = Color(0xCCFFFFFF),
    glassFillBottom = Color(0x88F8FAFC),
    glassElevatedTop = Color(0xEBFFFFFF),
    glassElevatedBottom = Color(0xB8F1F5F9),
    glassBorderHighlight = Color(0xFFFFFFFF),
    glassBorderSubtle = Color(0x3D94A3B8),
    innerSheen = Color(0x66FFFFFF),
    activePillTop = Color(0x4D38BDF8),
    activePillBottom = Color(0x2B4F46E5),
    activePillGlow = Color(0x330284C7),
)

val LocalLiquidGlassPalette = staticCompositionLocalOf { DarkGlassPalette }

private val DarkColorScheme = darkColorScheme(
    primary = IceCyan,
    onPrimary = ObsidianDeep,
    primaryContainer = Color(0xFF134E6F),
    onPrimaryContainer = PearlWhite,
    secondary = IridescentIndigo,
    onSecondary = ObsidianDeep,
    secondaryContainer = Color(0xFF1E2949),
    onSecondaryContainer = PearlWhite,
    tertiary = GlacialBlue,
    background = ObsidianDeep,
    onBackground = PearlWhite,
    surface = ObsidianSurface,
    onSurface = PearlWhite,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = MistSlate,
    outline = Color(0x33FFFFFF),
    error = SoftErrorDark,
)

private val LightColorScheme = lightColorScheme(
    primary = OceanCyan,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8F0FE),
    onPrimaryContainer = InkDark,
    secondary = PrismViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E7FF),
    onSecondaryContainer = InkDark,
    tertiary = DeepSapphire,
    background = PearlBackground,
    onBackground = InkDark,
    surface = PearlSurface,
    onSurface = InkDark,
    surfaceVariant = PearlElevated,
    onSurfaceVariant = SlateMuted,
    outline = Color(0x3364748B),
    error = SoftErrorLight,
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val glassPalette = if (darkTheme) DarkGlassPalette else LightGlassPalette

    CompositionLocalProvider(LocalLiquidGlassPalette provides glassPalette) {
        MaterialTheme(
            colorScheme = baseScheme,
            typography = Typography,
            content = content
        )
    }
}
