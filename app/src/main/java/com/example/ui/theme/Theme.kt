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
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassFillElevated: Color,
    val glassPill: Color,
    val glassInput: Color,
    val glassBorderTop: Color,
    val glassBorderMid: Color,
    val glassBorderBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color
)

val LocalGlassColors = staticCompositionLocalOf {
    GlassColors(
        isDark = true,
        canvas = MidnightCanvas,
        glassFill = GlassDarkFill,
        glassFillTop = GlassDarkFillTop,
        glassFillBottom = GlassDarkFillBottom,
        glassFillElevated = GlassDarkFillElevated,
        glassPill = GlassDarkPill,
        glassInput = GlassDarkInput,
        glassBorderTop = GlassDarkBorderTop,
        glassBorderMid = GlassDarkBorderMid,
        glassBorderBottom = GlassDarkBorderBottom,
        textPrimary = DarkTextPrimary,
        textSecondary = DarkTextSecondary,
        textMuted = DarkTextMuted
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
    surfaceVariant = Color(0xFF182342),
    onSurfaceVariant = DarkTextSecondary,
    error = StatusDangerRed,
    onError = Color.White,
    outline = Color(0x47FFFFFF)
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
    outline = Color(0x381E293B)
)

val FieldTrackShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp)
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
            glassFillTop = GlassDarkFillTop,
            glassFillBottom = GlassDarkFillBottom,
            glassFillElevated = GlassDarkFillElevated,
            glassPill = GlassDarkPill,
            glassInput = GlassDarkInput,
            glassBorderTop = GlassDarkBorderTop,
            glassBorderMid = GlassDarkBorderMid,
            glassBorderBottom = GlassDarkBorderBottom,
            textPrimary = DarkTextPrimary,
            textSecondary = DarkTextSecondary,
            textMuted = DarkTextMuted
        )
    } else {
        GlassColors(
            isDark = false,
            canvas = LightCanvas,
            glassFill = GlassLightFill,
            glassFillTop = GlassLightFillTop,
            glassFillBottom = GlassLightFillBottom,
            glassFillElevated = GlassLightFillElevated,
            glassPill = GlassLightPill,
            glassInput = GlassLightInput,
            glassBorderTop = GlassLightBorderTop,
            glassBorderMid = GlassLightBorderMid,
            glassBorderBottom = GlassLightBorderBottom,
            textPrimary = LightTextPrimary,
            textSecondary = LightTextSecondary,
            textMuted = LightTextMuted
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
