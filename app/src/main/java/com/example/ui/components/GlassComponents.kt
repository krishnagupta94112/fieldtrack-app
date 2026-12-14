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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Full-bleed Liquid Glass cosmic aurora canvas with soft blurred blue, violet,
 * indigo, and cyan-teal nebula glows matching the 16 FieldTrack reference screens.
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
            val blueA = if (glass.isDark) 0.36f else 0.20f
            val violetA = if (glass.isDark) 0.34f else 0.16f
            val tealA = if (glass.isDark) 0.26f else 0.16f
            val cyanA = if (glass.isDark) 0.20f else 0.12f

            // Top-left deep electric blue glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AuroraBlue.copy(alpha = blueA), Color.Transparent),
                    center = Offset(w * 0.10f, h * 0.14f),
                    radius = w * 0.88f
                ),
                radius = w * 0.88f,
                center = Offset(w * 0.10f, h * 0.14f)
            )
            // Mid-right luminous violet/purple nebula
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AuroraViolet.copy(alpha = violetA), AuroraPurple.copy(alpha = violetA * 0.45f), Color.Transparent),
                    center = Offset(w * 0.92f, h * 0.36f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.92f, h * 0.36f)
            )
            // Center-left cyan-teal silk aurora wisp
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AuroraTeal.copy(alpha = tealA), AuroraCyan.copy(alpha = cyanA * 0.5f), Color.Transparent),
                    center = Offset(w * 0.16f, h * 0.62f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.16f, h * 0.62f)
            )
            // Bottom-right indigo/violet depth glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AuroraIndigo.copy(alpha = blueA * 0.85f), Color.Transparent),
                    center = Offset(w * 0.80f, h * 0.88f),
                    radius = w * 0.82f
                ),
                radius = w * 0.82f,
                center = Offset(w * 0.80f, h * 0.88f)
            )
        }
        content()
    }
}

/**
 * Frosted Apple-like Liquid Glass card with translucent gradient sheen,
 * bright specular edge highlight, and soft deep shadow.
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
    val fillBrush = if (elevated) {
        Brush.verticalGradient(
            colors = listOf(
                glass.glassFillElevated,
                glass.glassFillBottom
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                glass.glassFillTop,
                glass.glassFillBottom
            )
        )
    }
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            accentColor?.copy(alpha = 0.65f) ?: glass.glassBorderTop,
            accentColor?.copy(alpha = 0.28f) ?: glass.glassBorderMid,
            glass.glassBorderBottom
        )
    )

    val baseMod = modifier
        .shadow(
            elevation = if (glass.isDark) 20.dp else 12.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (glass.isDark) 0.60f else 0.12f),
            spotColor = (accentColor ?: AuroraIndigo).copy(alpha = if (glass.isDark) 0.28f else 0.12f)
        )
        .clip(shape)
        .background(fillBrush)
        .border(width = 1.1.dp, brush = borderBrush, shape = shape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Column(
        modifier = baseMod.padding(contentPadding),
        content = content
    )
}

/**
 * Floating frosted glass top header pill seen across My Day, Tasks, Leave,
 * KM Claim, Forms, Notifications, and More reference screens.
 */
@Composable
fun GlassFloatingHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backTag: String = "header_back_button",
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (glass.isDark) 14.dp else 8.dp,
                shape = shape,
                spotColor = AuroraBlue.copy(alpha = 0.22f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(glass.glassFillTop, glass.glassPill))
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(glass.glassBorderTop, glass.glassBorderBottom)),
                shape = shape
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag(backTag)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = glass.textPrimary
                )
            }
        } else if (leadingContent != null) {
            leadingContent()
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (trailingContent != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = trailingContent
            )
        }
    }
}

/**
 * Custom Canvas Liquid Glass location-pin/shield brand emblem matching Splash,
 * Login, Device PIN, Permissions, Customers, and More screenshots.
 */
@Composable
fun FieldTrackBrandEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val topY = h * 0.08f
        val pinPath = Path().apply {
            moveTo(cx, h * 0.94f)
            cubicTo(w * 0.14f, h * 0.62f, w * 0.12f, h * 0.36f, w * 0.16f, h * 0.25f)
            cubicTo(w * 0.24f, topY, w * 0.76f, topY, w * 0.84f, h * 0.25f)
            cubicTo(w * 0.88f, h * 0.36f, w * 0.86f, h * 0.62f, cx, h * 0.94f)
            close()
        }
        // Soft outer luminous glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(AuroraCyan.copy(alpha = 0.38f), AuroraViolet.copy(alpha = 0.22f), Color.Transparent),
                center = Offset(cx, h * 0.45f),
                radius = w * 0.62f
            ),
            radius = w * 0.62f,
            center = Offset(cx, h * 0.45f)
        )
        // Frosted pin fill
        drawPath(
            path = pinPath,
            brush = Brush.linearGradient(
                colors = listOf(AuroraCyan.copy(alpha = 0.90f), AuroraBlue.copy(alpha = 0.92f), AuroraViolet.copy(alpha = 0.95f)),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )
        // Specular rim
        drawPath(
            path = pinPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.88f), AuroraCyan.copy(alpha = 0.45f), AuroraViolet.copy(alpha = 0.60f))
            ),
            style = Stroke(width = (w * 0.045f).coerceAtLeast(1.8f))
        )
        // Inner hollow compass ring
        drawCircle(
            color = Color.White.copy(alpha = 0.95f),
            radius = w * 0.16f,
            center = Offset(cx, h * 0.38f),
            style = Stroke(width = (w * 0.065f).coerceAtLeast(2.2f))
        )
    }
}

/**
 * Rounded-square frosted gradient icon badge matching Customers, Notifications,
 * Permissions, and More grid cards.
 */
@Composable
fun GlassIconBadge(
    icon: ImageVector,
    contentDescription: String?,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 24.dp,
    cornerRadius: Dp = 16.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .shadow(8.dp, shape, spotColor = colors.first().copy(alpha = 0.40f))
            .clip(shape)
            .background(Brush.linearGradient(colors))
            .border(1.dp, Color.White.copy(alpha = 0.42f), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Circular gradient user initials avatar (seen in Customers, Settings, Team, More).
 */
@Composable
fun UserInitialsAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    colors: List<Color> = listOf(AuroraBlue, AuroraViolet)
) {
    val initials = remember(name) {
        name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .map { it.first().uppercaseChar() }
            .joinToString("")
            .ifBlank { "FT" }
    }
    Box(
        modifier = modifier
            .size(size)
            .shadow(10.dp, CircleShape, spotColor = colors.first().copy(alpha = 0.45f))
            .clip(CircleShape)
            .background(Brush.linearGradient(colors))
            .border(1.2.dp, Color.White.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = (size.value * 0.36f).sp,
                fontWeight = FontWeight.Bold
            ),
            color = Color.White
        )
    }
}

/**
 * Frosted pill search bar with optional trailing filter toggle button.
 */
@Composable
fun GlassSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    tag: String = "glass_search_input",
    onFilterClick: (() -> Unit)? = null,
    filterActive: Boolean = false
) {
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(glass.glassFillTop, glass.glassPill)))
            .border(1.dp, Brush.verticalGradient(listOf(glass.glassBorderTop, glass.glassBorderBottom)), shape)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(placeholder, color = glass.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null, tint = glass.textSecondary)
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedTextColor = glass.textPrimary,
                unfocusedTextColor = glass.textPrimary,
                cursorColor = AuroraCyan
            ),
            modifier = Modifier
                .weight(1f)
                .testTag(tag)
        )
        if (onFilterClick != null) {
            IconButton(
                onClick = onFilterClick,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (filterActive) AuroraBlue.copy(alpha = 0.25f) else Color.Transparent)
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = "Filter",
                    tint = if (filterActive) AuroraCyan else glass.textSecondary
                )
            }
        }
    }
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
            .border(1.dp, color.copy(alpha = 0.52f), shape)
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
    colors: List<Color> = listOf(AuroraBlue, AuroraIndigo, AuroraViolet),
    cornerRadius: Dp = 26.dp,
    tag: String = "gradient_button"
) {
    val shape = RoundedCornerShape(cornerRadius)
    val gradient = Brush.horizontalGradient(
        if (enabled) colors else listOf(StatusNeutralGrey.copy(alpha = 0.42f), StatusNeutralGrey.copy(alpha = 0.30f))
    )
    Box(
        modifier = modifier
            .heightIn(min = 54.dp)
            .shadow(
                elevation = if (enabled) 16.dp else 0.dp,
                shape = shape,
                spotColor = colors.first().copy(alpha = 0.55f)
            )
            .clip(shape)
            .background(gradient)
            .border(
                width = 1.1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (enabled) 0.55f else 0.15f), Color.White.copy(alpha = 0.12f))
                ),
                shape = shape
            )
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Compact 48dp-tall luminous blue-to-violet pill button used for Tasks (Start/Complete)
 * and Customers (Call / Navigate / Check-in) cards.
 */
@Composable
fun CompactGradientPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    colors: List<Color> = listOf(AuroraBlue, AuroraViolet),
    tag: String? = null
) {
    val shape = RoundedCornerShape(16.dp)
    val brush = Brush.horizontalGradient(
        if (enabled) colors else listOf(StatusNeutralGrey.copy(alpha = 0.35f), StatusNeutralGrey.copy(alpha = 0.25f))
    )
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .shadow(if (enabled) 8.dp else 0.dp, shape, spotColor = colors.first().copy(alpha = 0.35f))
            .clip(shape)
            .background(brush)
            .border(1.dp, Color.White.copy(alpha = if (enabled) 0.40f else 0.14f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .let { if (tag != null) it.testTag(tag) else it }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Signature 192dp Circular Press-and-Hold IN / OUT Liquid Glass Orb matching 02-home.webp.
 * Features double glowing gradient rings, 1.5s animated sweep arc, and haptic confirmation.
 */
@Composable
fun CircularHoldOrbButton(
    primaryLabel: String,
    helperLabel: String,
    ringColors: List<Color>,
    enabled: Boolean,
    isLoading: Boolean,
    holdDurationMs: Long = 1500L,
    tag: String = "circular_hold_orb",
    onCompleted: () -> Unit
) {
    val view = LocalView.current
    val glass = LocalGlassColors.current
    var isHolding by remember { mutableStateOf(false) }
    var rawProgress by remember { mutableFloatStateOf(0f) }
    val smoothProgress by animateFloatAsState(targetValue = rawProgress, label = "orb_hold_ring")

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

    val activeColors = if (enabled) ringColors else listOf(StatusNeutralGrey, StatusNeutralGrey)
    val pct = (smoothProgress * 100).toInt()

    Box(
        modifier = Modifier
            .size(216.dp)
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
        // Outer ambient halo + double neon gradient rings + hold sweep arc
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension / 2f

            // Soft outer neon halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeColors.first().copy(alpha = if (isHolding) 0.42f else 0.28f),
                        activeColors.last().copy(alpha = if (isHolding) 0.25f else 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerR
                ),
                radius = outerR,
                center = center
            )

            // Subtle outer ring track
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(activeColors.first().copy(alpha = 0.45f), activeColors.last().copy(alpha = 0.55f), activeColors.first().copy(alpha = 0.45f))
                ),
                radius = outerR * 0.87f,
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )

            // Main bright glowing gradient ring
            val ringRadius = outerR * 0.78f
            val ringStroke = 5.dp.toPx()
            drawCircle(
                brush = Brush.linearGradient(
                    colors = activeColors,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                ),
                radius = ringRadius,
                center = center,
                style = Stroke(width = ringStroke)
            )

            // Animated bright white/cyan progress sweep while holding
            if (smoothProgress > 0f) {
                val inset = center.x - ringRadius
                drawArc(
                    color = Color.White,
                    startAngle = -90f,
                    sweepAngle = 360f * smoothProgress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(ringRadius * 2f, ringRadius * 2f),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Inner frosted dark/light glass orb disc
        Box(
            modifier = Modifier
                .size(156.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = if (glass.isDark) {
                            listOf(Color(0xE8243359), Color(0xF00F172D))
                        } else {
                            listOf(Color(0xF5FFFFFF), Color(0xE0DCE7FB))
                        }
                    )
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.58f), activeColors.last().copy(alpha = 0.35f))),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = activeColors.first(),
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(34.dp)
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 44.sp,
                            lineHeight = 46.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = glass.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isHolding) "Holding • $pct%" else helperLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isHolding) AuroraCyan else glass.textSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

/**
 * Dashed translucent glass container used for Receipt Photo, Photo Proof, and Signature uploads.
 */
@Composable
fun DashedUploadBox(
    modifier: Modifier = Modifier,
    accentColor: Color = AuroraCyan,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (glass.isDark) Color(0x661C2744) else Color(0x99FFFFFF))
            .drawBehind {
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.55f),
                    cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    )
                )
            }
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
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
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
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
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            style = TabularMetricStyle.copy(fontSize = 20.sp, lineHeight = 24.sp),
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
                    .background(color.copy(alpha = 0.22f)),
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

@Composable
fun glassOutlinedFieldColors(): TextFieldColors {
    val glass = LocalGlassColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = glass.glassInput,
        unfocusedContainerColor = glass.glassInput,
        focusedBorderColor = AuroraCyan.copy(alpha = 0.85f),
        unfocusedBorderColor = glass.glassBorderTop.copy(alpha = 0.45f),
        focusedTextColor = glass.textPrimary,
        unfocusedTextColor = glass.textPrimary,
        focusedLabelColor = AuroraCyan,
        unfocusedLabelColor = glass.textSecondary,
        focusedPlaceholderColor = glass.textMuted,
        unfocusedPlaceholderColor = glass.textMuted,
        cursorColor = AuroraCyan
    )
}
