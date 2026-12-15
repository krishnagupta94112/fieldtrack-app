package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.QueuedLocationPointEntity
import com.example.data.model.VisitDoc
import com.example.sync.SyncSummary
import com.example.tracking.TrackingRuntimeState
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppUiState
import com.example.ui.viewmodel.FeedbackTone
import com.example.util.TimeAndGeoUtils
import kotlinx.coroutines.delay

/**
 * 02-home: Apple-like Liquid Glass employee dashboard featuring greeting + status pill,
 * Live Elapsed Time glass card, centerpiece 192dp circular press-and-hold IN/OUT orb,
 * 3-column Today's Stats tiles, frosted PLAN/END NOTE bar, Visit Check-In/Check-Out CTA,
 * honest sync & GPS telemetry strip, and Route Map / My Day shortcuts.
 */
@Composable
fun HomeScreen(
    uiState: AppUiState,
    trackingRuntime: TrackingRuntimeState,
    localPoints: List<QueuedLocationPointEntity>,
    pendingSyncCount: Int,
    pendingPointsCount: Int,
    isSyncing: Boolean,
    lastSyncSummary: SyncSummary,
    localActiveInTimeIso: String?,
    onClockIn: (String) -> Unit,
    onClockOut: (String) -> Unit,
    onOpenCheckIn: () -> Unit,
    onOpenCheckOut: (VisitDoc) -> Unit,
    onOpenMap: () -> Unit,
    onOpenMyDay: () -> Unit,
    onOpenNotifications: () -> Unit,
    onSyncNow: () -> Unit,
    onRefresh: () -> Unit,
    onDismissFeedback: () -> Unit
) {
    val context = LocalContext.current
    val glass = LocalGlassColors.current
    val user = uiState.user
    val today = uiState.today
    val switches = uiState.featureSwitches

    val isActivelyIn = today?.isActivelyClockedIn == true || (today == null && localActiveInTimeIso != null)
    val isClockedOut = today?.isClockedOut == true
    val isApprovedLeave = today?.isApprovedLeaveDay == true
    val ongoingVisit = today?.visits?.firstOrNull { it.status == "ongoing" }

    var planNote by remember { mutableStateOf("") }
    var endNote by remember { mutableStateOf("") }

    // Live ticking elapsed clock while clocked IN
    var liveElapsedSec by remember(today?.attendanceDay?.inTime, localActiveInTimeIso, isActivelyIn) {
        mutableLongStateOf(
            TimeAndGeoUtils.elapsedSecondsSince(today?.attendanceDay?.inTime ?: localActiveInTimeIso)
        )
    }
    LaunchedEffect(isActivelyIn, today?.attendanceDay?.inTime, localActiveInTimeIso) {
        while (isActivelyIn) {
            liveElapsedSec = TimeAndGeoUtils.elapsedSecondsSince(today?.attendanceDay?.inTime ?: localActiveInTimeIso)
            delay(1000L)
        }
    }

    val statusLabel: String
    val statusColor: Color
    when {
        isApprovedLeave -> {
            statusLabel = "On Leave"
            statusColor = AuroraViolet
        }
        ongoingVisit != null -> {
            statusLabel = "Checked In"
            statusColor = StatusAmber
        }
        isActivelyIn -> {
            statusLabel = "Working"
            statusColor = StatusWorkingGreen
        }
        isClockedOut -> {
            statusLabel = "Logged Out"
            statusColor = StatusNeutralGrey
        }
        else -> {
            statusLabel = "Not Started"
            statusColor = StatusNeutralGrey
        }
    }

    val battery = trackingRuntime.lastBatteryLevel ?: TimeAndGeoUtils.getBatteryLevel(context)
    val gpsOk = trackingRuntime.gpsEnabled && TimeAndGeoUtils.isGpsEnabled(context)

    // Official server distance; show honest local estimate suffix when pending unsynced points exist
    val serverKm = today?.totalDistanceKm ?: 0.0
    val localEstKm = remember(localPoints) {
        TimeAndGeoUtils.estimatePathKm(localPoints.filter { !it.isMock }.map { it.latitude to it.longitude })
    }
    val distanceDisplay = if (pendingPointsCount > 0 && localEstKm > serverKm) {
        String.format("%.1f km", localEstKm)
    } else {
        String.format("%.1f km", serverKm)
    }
    val distanceSublabel = if (pendingPointsCount > 0 && localEstKm > serverKm) "Local est." else "Tracked"
    val waitingMinutes = today?.attendanceDay?.waitingMinutes ?: 0

    val greeting = remember {
        val hour = java.time.LocalTime.now().hour
        when {
            hour < 12 -> "Good morning,"
            hour < 17 -> "Good afternoon,"
            else -> "Good evening,"
        }
    }
    val displayName = remember(user?.name) {
        user?.name?.trim()?.ifBlank { "Field Executive" } ?: "Field Executive"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header: Greeting + Huge Bold Name + Semantic Status Pill + Utility Icons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(greeting, style = MaterialTheme.typography.titleMedium, color = glass.textSecondary)
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 34.sp, lineHeight = 38.sp),
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(label = statusLabel, color = statusColor)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(glass.glassPill)
                            .border(1.dp, glass.glassBorderTop.copy(alpha = 0.6f), CircleShape)
                            .testTag("home_refresh_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = glass.textPrimary, modifier = Modifier.size(20.dp))
                    }
                    Box {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(glass.glassPill)
                                .border(1.dp, glass.glassBorderTop.copy(alpha = 0.6f), CircleShape)
                                .testTag("home_notifications_button")
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = "Notifications", tint = glass.textPrimary, modifier = Modifier.size(20.dp))
                        }
                        if (uiState.unreadNotifications > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(StatusDangerRed),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = uiState.unreadNotifications.coerceAtMost(99).toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Honest Feedback Banner
        uiState.feedback?.let { fb ->
            val toneColor = when (fb.tone) {
                FeedbackTone.SUCCESS -> StatusWorkingGreen
                FeedbackTone.QUEUED -> StatusAmber
                FeedbackTone.ERROR -> StatusDangerRed
                FeedbackTone.INFO -> AuroraBlue
            }
            BannerAlertCard(
                title = fb.title,
                body = fb.message,
                color = toneColor,
                icon = when (fb.tone) {
                    FeedbackTone.SUCCESS -> Icons.Filled.CheckCircle
                    FeedbackTone.QUEUED -> Icons.Filled.CloudQueue
                    FeedbackTone.ERROR -> Icons.Filled.ErrorOutline
                    FeedbackTone.INFO -> Icons.Filled.Info
                },
                modifier = Modifier.testTag("feedback_banner"),
                actionLabel = "Dismiss",
                onAction = onDismissFeedback
            )
        }

        // Mock / GPS Gap Warnings (never hidden)
        if (trackingRuntime.mockLocationDetected) {
            BannerAlertCard(
                title = "Mock Location Flagged",
                body = "Simulated GPS was detected and flagged on your route. Disable mock location apps immediately; your manager is notified.",
                color = StatusDangerRed,
                icon = Icons.Filled.GppBad
            )
        }
        if (trackingRuntime.gpsGapActive || (isActivelyIn && !gpsOk)) {
            BannerAlertCard(
                title = "GPS Signal Problem",
                body = trackingRuntime.gpsGapReason ?: "Device GPS is off while clocked IN. FieldTrack logs this as a gap and never invents points.",
                color = StatusDangerRed,
                icon = Icons.Filled.LocationOff
            )
        }

        // Live Elapsed Time Frosted Glass Card (matching 02-home)
        GlassCard(
            elevated = true,
            cornerRadius = 26.dp,
            accentColor = if (isActivelyIn) AuroraCyan else null,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = if (isActivelyIn) AuroraCyan else glass.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = when {
                            isActivelyIn -> "LIVE • ELAPSED TIME"
                            isClockedOut -> "SHIFT COMPLETED • TOTAL TIME"
                            isApprovedLeave -> "APPROVED LEAVE TODAY"
                            else -> "READY • SHIFT TIMER"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isActivelyIn) AuroraCyan else glass.textSecondary,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if ((today?.attendanceDay?.lateByMinutes ?: 0) > 0) {
                        StatusPill(label = "Late ${today?.attendanceDay?.lateByMinutes}m", color = StatusAmber)
                    }
                }

                Spacer(Modifier.height(8.dp))

                val elapsedText = when {
                    isActivelyIn -> TimeAndGeoUtils.formatElapsedSeconds(liveElapsedSec)
                    isClockedOut -> TimeAndGeoUtils.formatDurationMinutes(today?.attendanceDay?.totalWorkMinutes ?: 0)
                    else -> "00:00:00"
                }

                Text(
                    text = elapsedText,
                    style = TabularHeroStyle.copy(fontSize = 44.sp, lineHeight = 50.sp),
                    color = glass.textPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = when {
                        isActivelyIn -> "Started today at ${TimeAndGeoUtils.formatIsoToDisplayTime(today?.attendanceDay?.inTime ?: localActiveInTimeIso, uiState.timezone)} • ${if (gpsOk) "Tracking live" else "GPS off"}"
                        isClockedOut -> "IN ${TimeAndGeoUtils.formatIsoToDisplayTime(today?.attendanceDay?.inTime, uiState.timezone)} • OUT ${TimeAndGeoUtils.formatIsoToDisplayTime(today?.attendanceDay?.outTime, uiState.timezone)}"
                        isApprovedLeave -> "Approved leave scheduled for today"
                        else -> "Shift ${uiState.config.workStartTime} – ${uiState.config.workEndTime} • ${uiState.branch?.name ?: uiState.timezone}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Signature Centerpiece Circular Press-and-Hold IN / OUT Orb (matching 02-home)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                !isActivelyIn && !isClockedOut -> {
                    CircularHoldOrbButton(
                        primaryLabel = "IN",
                        helperLabel = "Press & hold to IN",
                        ringColors = listOf(AuroraCyan, AuroraBlue, AuroraViolet),
                        enabled = !uiState.isBusy && user?.deviceSetupStatus == "active",
                        isLoading = uiState.isBusy,
                        tag = "hold_clock_in_button",
                        onCompleted = { onClockIn(planNote) }
                    )
                }
                isActivelyIn -> {
                    CircularHoldOrbButton(
                        primaryLabel = "OUT",
                        helperLabel = "Press & hold to OUT",
                        ringColors = listOf(AuroraBlue, AuroraViolet, StatusDangerRed),
                        enabled = !uiState.isBusy,
                        isLoading = uiState.isBusy,
                        tag = "hold_clock_out_button",
                        onCompleted = { onClockOut(endNote) }
                    )
                }
                else -> {
                    GlassCard(
                        cornerRadius = 24.dp,
                        accentColor = StatusWorkingGreen,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GlassIconBadge(
                                icon = Icons.Filled.CheckCircle,
                                contentDescription = "Shift Done",
                                colors = listOf(StatusWorkingGreen, AuroraTeal),
                                size = 44.dp
                            )
                            Column {
                                Text("Shift Completed Today", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, fontWeight = FontWeight.Bold)
                                Text("Tracking stopped automatically on Attendance OUT.", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                            }
                        }
                    }
                }
            }
        }

        // Ongoing Visit or Check-In CTA (when clocked IN & visits enabled)
        if (switches.visits && isActivelyIn) {
            if (ongoingVisit != null) {
                GlassCard(accentColor = StatusAmber, cornerRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ONGOING VISIT", style = MaterialTheme.typography.labelSmall, color = StatusAmber, fontWeight = FontWeight.Bold)
                            Text(ongoingVisit.customerName, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                            Text(
                                "Checked in ${TimeAndGeoUtils.formatIsoToDisplayTime(ongoingVisit.checkinTime, uiState.timezone)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                        if (ongoingVisit.geofenceFlagged) {
                            StatusPill("Out of Geofence", StatusDangerRed)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    GradientActionButton(
                        text = "Check Out & Photo Proof",
                        onClick = { onOpenCheckOut(ongoingVisit) },
                        icon = Icons.Filled.CheckCircle,
                        colors = listOf(StatusAmber, Color(0xFFEA580C)),
                        modifier = Modifier.fillMaxWidth(),
                        tag = "home_visit_checkout_button"
                    )
                }
            } else {
                GradientActionButton(
                    text = "Check In at Customer / Site",
                    onClick = onOpenCheckIn,
                    icon = Icons.Filled.AddLocationAlt,
                    colors = listOf(AuroraBlue, AuroraIndigo, AuroraViolet),
                    modifier = Modifier.fillMaxWidth(),
                    tag = "home_visit_checkin_button"
                )
            }
        }

        // Today's Stats — 3-Column Frosted Glass Tiles (matching 02-home)
        Text(
            text = "Today's Stats",
            style = MaterialTheme.typography.titleLarge,
            color = glass.textPrimary,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HomeStatGlassCard(
                label = "Distance",
                value = distanceDisplay,
                sublabel = distanceSublabel,
                icon = Icons.Filled.Route,
                accent = AuroraCyan,
                modifier = Modifier.weight(1f)
            )
            HomeStatGlassCard(
                label = "Check-ins",
                value = "${today?.visits?.size ?: 0}",
                sublabel = if (ongoingVisit != null) "1 ongoing" else "Visits",
                icon = Icons.Filled.LocationOn,
                accent = AuroraViolet,
                modifier = Modifier.weight(1f)
            )
            HomeStatGlassCard(
                label = "Waiting",
                value = "${waitingMinutes}m",
                sublabel = "Idle stops",
                icon = Icons.Filled.HourglassBottom,
                accent = StatusAmber,
                modifier = Modifier.weight(1f)
            )
        }

        // Frosted PLAN / END NOTE Bar (matching bottom card in 02-home)
        if (!isClockedOut) {
            val isPlanMode = !isActivelyIn
            GlassCard(
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.horizontalGradient(listOf(AuroraBlue, AuroraViolet)))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isPlanMode) "PLAN" else "NOTE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedTextField(
                        value = if (isPlanMode) planNote else endNote,
                        onValueChange = { if (isPlanMode) planNote = it else endNote = it },
                        placeholder = {
                            Text(
                                if (isPlanMode) "Start-of-day plan note (optional)" else "End-of-day summary note before OUT",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedTextColor = glass.textPrimary,
                            unfocusedTextColor = glass.textPrimary,
                            focusedPlaceholderColor = glass.textSecondary,
                            unfocusedPlaceholderColor = glass.textSecondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag(if (isPlanMode) "plan_note_input" else "end_note_input")
                    )
                }
            }
        } else if (!today?.attendanceDay?.planNote.isNullOrBlank()) {
            GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatusPill("PLAN", AuroraBlue)
                    Text(today?.attendanceDay?.planNote.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
                }
            }
        }

        // Compact Telemetry & Honest Sync Strip (GPS, Battery, Offline Queue)
        GlassCard(
            cornerRadius = 22.dp,
            accentColor = if (pendingSyncCount > 0) StatusAmber else StatusWorkingGreen,
            onClick = onSyncNow,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp), color = AuroraCyan)
                    } else {
                        Icon(
                            imageVector = if (pendingSyncCount > 0) Icons.Filled.CloudQueue else Icons.Filled.CloudDone,
                            contentDescription = "Sync status",
                            tint = if (pendingSyncCount > 0) StatusAmber else StatusWorkingGreen
                        )
                    }
                    Column {
                        Text(
                            text = if (pendingSyncCount > 0) "$pendingSyncCount Queued (Offline)" else "Synced • GPS ${if (gpsOk) "OK" else "Off"} • ${battery ?: "--"}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = glass.textPrimary
                        )
                        Text(
                            text = lastSyncSummary.lastMessage ?: "Last fix: ${TimeAndGeoUtils.formatIsoToDisplayTime(trackingRuntime.lastFixTimeIso ?: today?.syncState?.lastLocationAt, uiState.timezone)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = if (isSyncing) "Syncing" else "Sync",
                    style = MaterialTheme.typography.labelLarge,
                    color = AuroraCyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Quick Shortcuts: My Day Timeline & Live Route Map
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(
                modifier = Modifier
                    .weight(1f)
                    .testTag("open_myday_card"),
                cornerRadius = 22.dp,
                onClick = onOpenMyDay,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassIconBadge(
                        icon = Icons.Filled.Timeline,
                        contentDescription = "My Day",
                        colors = listOf(AuroraBlue, AuroraViolet),
                        size = 40.dp,
                        iconSize = 20.dp,
                        cornerRadius = 12.dp
                    )
                    Column {
                        Text("My Day", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text("Route & timeline", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                    }
                }
            }
            if (switches.tracking) {
                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_map_card"),
                    cornerRadius = 22.dp,
                    onClick = onOpenMap,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassIconBadge(
                            icon = Icons.Filled.Map,
                            contentDescription = "Route Map",
                            colors = listOf(AuroraTeal, AuroraBlue),
                            size = 40.dp,
                            iconSize = 20.dp,
                            cornerRadius = 12.dp
                        )
                        Column {
                            Text("Route Map", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                            Text("Full OSM map", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(92.dp))
    }
}

@Composable
private fun HomeStatGlassCard(
    label: String,
    value: String,
    sublabel: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassColors.current
    GlassCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = glass.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = TabularMetricStyle.copy(fontSize = 18.sp, lineHeight = 22.sp),
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = sublabel,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
