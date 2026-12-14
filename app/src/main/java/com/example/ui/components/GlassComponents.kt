package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Full-bleed Liquid Glass ambient canvas with soft blurred aurora gradient orbs
 * (blue, violet, teal) matching the FieldTrack admin design family.
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalGlassColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glass.canvas)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val blueAlpha = if (glass.isDark) 0.34f else 0.18f
            val violetAlpha = if (glass.isDark) 0.28f else 0.15f
            val tealAlpha = if (glass.isDark) 0.22f else 0.14f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AuroraBlue.copy(alpha = blueAlpha), Color.Transparent),
                    center = Offset(w * 0.15f, h * 0.10f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.15f, h * 0.10f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AuroraViolet.copy(alpha = violetAlpha), Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.28f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.88f, h * 0.28f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AuroraTeal.copy(alpha = tealAlpha), Color.Transparent),
                    center = Offset(w * 0.30f, h * 0.88f),
                    radius = w * 0.80f
                ),
                radius = w * 0.80f,
                center = Offset(w * 0.30f, h * 0.88f)
            )
        }
        content()
    }
}

/**
 * Translucent frosted glass card with thin bright specular rim and soft deep shadow.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    elevated: Boolean = false,
    accentColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val fill = if (elevated) glass.glassFillElevated else glass.glassFill
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            accentColor?.copy(alpha = 0.55f) ?: glass.glassBorderTop,
            glass.glassBorderBottom
        )
    )

    val baseMod = modifier
        .shadow(
            elevation = if (glass.isDark) 18.dp else 10.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (glass.isDark) 0.55f else 0.14f),
            spotColor = (accentColor ?: AuroraBlue).copy(alpha = if (glass.isDark) 0.22f else 0.10f)
        )
        .clip(shape)
        .background(fill)
        .border(width = 1.dp, brush = borderBrush, shape = shape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Column(
        modifier = baseMod.padding(contentPadding),
        content = content
    )
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clip(shape)
            .background(color.copy(alpha = 0.18f))
            .border(1.dp, color.copy(alpha = 0.45f), shape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GradientActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    colors: List<Color> = listOf(AuroraBlue, AuroraViolet),
    tag: String = "gradient_button"
) {
    val shape = RoundedCornerShape(22.dp)
    val gradient = Brush.horizontalGradient(
        if (enabled) colors else listOf(StatusNeutralGrey.copy(alpha = 0.45f), StatusNeutralGrey.copy(alpha = 0.35f))
    )
    Box(
        modifier = modifier
            .heightIn(min = 54.dp)
            .shadow(
                elevation = if (enabled) 12.dp else 0.dp,
                shape = shape,
                spotColor = colors.first().copy(alpha = 0.45f)
            )
            .clip(shape)
            .background(gradient)
            .border(1.dp, Color.White.copy(alpha = if (enabled) 0.32f else 0.12f), shape)
            .clickable(enabled = enabled && !loading, onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Press-and-hold ~1.5s button with animated radial progress ring and haptic confirmation.
 * Designed for outdoor thumb use to prevent accidental Attendance IN / OUT taps.
 */
@Composable
fun PressAndHoldActionButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradientColors: List<Color>,
    enabled: Boolean,
    isLoading: Boolean,
    holdDurationMs: Long = 1500L,
    tag: String = "hold_action_button",
    onCompleted: () -> Unit
) {
    val view = LocalView.current
    var isHolding by remember { mutableStateOf(false) }
    var rawProgress by remember { mutableFloatStateOf(0f) }
    val smoothProgress by animateFloatAsState(targetValue = rawProgress, label = "hold_ring")

    LaunchedEffect(isHolding, enabled, isLoading) {
        if (isHolding && enabled && !isLoading) {
            val stepMs = 25L
            var elapsed = 0L
            while (isActive && isHolding && elapsed < holdDurationMs) {
                delay(stepMs)
                elapsed += stepMs
                rawProgress = (elapsed.toFloat() / holdDurationMs.toFloat()).coerceIn(0f, 1f)
            }
            if (isHolding && elapsed >= holdDurationMs) {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                isHolding = false
                rawProgress = 0f
                onCompleted()
            }
        } else {
            rawProgress = 0f
        }
    }

    val shape = RoundedCornerShape(28.dp)
    val bgBrush = Brush.horizontalGradient(
        if (enabled) gradientColors else listOf(StatusNeutralGrey.copy(alpha = 0.35f), StatusNeutralGrey.copy(alpha = 0.25f))
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .shadow(
                elevation = if (enabled) 18.dp else 0.dp,
                shape = shape,
                spotColor = gradientColors.first().copy(alpha = 0.50f)
            )
            .clip(shape)
            .background(bgBrush)
            .border(1.2.dp, Color.White.copy(alpha = if (enabled) 0.38f else 0.14f), shape)
            .pointerInput(enabled, isLoading) {
                if (!enabled || isLoading) return@pointerInput
                detectTapGestures(
                    onPress = {
                        isHolding = true
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        tryAwaitRelease()
                        isHolding = false
                    }
                )
            }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        // Horizontal fill sweep behind label while holding
        if (smoothProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(smoothProgress)
                    .align(Alignment.CenterStart)
                    .background(Color.White.copy(alpha = 0.22f))
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(54.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = Color.White.copy(alpha = 0.24f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke
                    )
                    if (smoothProgress > 0f) {
                        drawArc(
                            color = Color.White,
                            startAngle = -90f,
                            sweepAngle = 360f * smoothProgress,
                            useCenter = false,
                            style = stroke
                        )
                    }
                }
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHolding) "Keep holding..." else title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.86f)
                )
            }
        }
    }
}

@Composable
fun MetricGlassTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    sublabel: String? = null,
    onClick: (() -> Unit)? = null
) {
    val glass = LocalGlassColors.current
    GlassCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            style = TabularMetricStyle.copy(fontSize = 21.sp, lineHeight = 26.sp),
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!sublabel.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BannerAlertCard(
    title: String,
    body: String,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val glass = LocalGlassColors.current
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        accentColor = color,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = color,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textPrimary
                )
                if (!actionLabel.isNullOrBlank() && onAction != null) {
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = onAction,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = color.copy(alpha = 0.22f),
                            contentColor = color
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(actionLabel, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
