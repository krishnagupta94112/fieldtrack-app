package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class GlassColors(
    val isDark: Boolean,
    val canvas: Color,
    val glassFill: Color,
    val glassFillElevated: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

val LocalGlassColors = staticCompositionLocalOf {
    GlassColors(
        isDark = true,
        canvas = MidnightCanvas,
        glassFill = GlassDarkFill,
        glassFillElevated = GlassDarkFillElevated,
        glassBorderTop = GlassDarkBorderTop,
        glassBorderBottom = GlassDarkBorderBottom,
        textPrimary = DarkTextPrimary,
        textSecondary = DarkTextSecondary
    )
}

private val FieldTrackDarkColorScheme = darkColorScheme(
    primary = AuroraBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E3266),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = AuroraViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2E1E5B),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = AuroraTeal,
    onTertiary = Color.White,
    background = MidnightCanvas,
    onBackground = DarkTextPrimary,
    surface = DeepNavySurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = Color(0xFF16203E),
    onSurfaceVariant = DarkTextSecondary,
    error = StatusDangerRed,
    onError = Color.White,
    outline = Color(0x3DFFFFFF)
)

private val FieldTrackLightColorScheme = lightColorScheme(
    primary = AuroraBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = AuroraViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = AuroraTeal,
    onTertiary = Color.White,
    background = LightCanvas,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = Color(0xFFE2EAFA),
    onSurfaceVariant = LightTextSecondary,
    error = StatusDangerRed,
    onError = Color.White,
    outline = Color(0x331E293B)
)

val FieldTrackShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FieldTrackTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val glassColors = if (darkTheme) {
        GlassColors(
            isDark = true,
            canvas = MidnightCanvas,
            glassFill = GlassDarkFill,
            glassFillElevated = GlassDarkFillElevated,
            glassBorderTop = GlassDarkBorderTop,
            glassBorderBottom = GlassDarkBorderBottom,
            textPrimary = DarkTextPrimary,
            textSecondary = DarkTextSecondary
        )
    } else {
        GlassColors(
            isDark = false,
            canvas = LightCanvas,
            glassFill = GlassLightFill,
            glassFillElevated = GlassLightFillElevated,
            glassBorderTop = GlassLightBorderTop,
            glassBorderBottom = GlassLightBorderBottom,
            textPrimary = LightTextPrimary,
            textSecondary = LightTextSecondary
        )
    }

    CompositionLocalProvider(LocalGlassColors provides glassColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) FieldTrackDarkColorScheme else FieldTrackLightColorScheme,
            typography = FieldTrackTypography,
            shapes = FieldTrackShapes,
            content = content
        )
    }
}
