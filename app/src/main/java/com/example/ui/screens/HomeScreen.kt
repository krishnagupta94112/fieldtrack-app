package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
            statusLabel = "On Approved Leave"
            statusColor = AuroraViolet
        }
        ongoingVisit != null -> {
            statusLabel = "Checked In · ${ongoingVisit.customerName}"
            statusColor = StatusAmber
        }
        isActivelyIn -> {
            statusLabel = "Working · Tracking Live"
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
        String.format("%.2f km", localEstKm)
    } else {
        String.format("%.2f km", serverKm)
    }
    val distanceSublabel = if (pendingPointsCount > 0 && localEstKm > serverKm) "Local est. (syncing)" else "Official server"

    val greeting = remember {
        val hour = java.time.LocalTime.now().hour
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header: Greeting + Refresh + Notifications Bell
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(greeting, style = MaterialTheme.typography.bodyMedium, color = glass.textSecondary)
                Text(
                    text = user?.name?.ifBlank { "Field Executive" } ?: "Field Executive",
                    style = MaterialTheme.typography.headlineLarge,
                    color = glass.textPrimary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(glass.glassFill)
                        .border(1.dp, glass.glassBorderTop, CircleShape)
                        .testTag("home_refresh_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = glass.textPrimary)
                }
                Box {
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(glass.glassFill)
                            .border(1.dp, glass.glassBorderTop, CircleShape)
                            .testTag("home_notifications_button")
                    ) {
                        Icon(Icons.Filled.Notifications, contentDescription = "Notifications", tint = glass.textPrimary)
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

        // Feedback Banner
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
                actionLabel = "Dismiss",
                onAction = onDismissFeedback
            )
        }

        // Mock / GPS Gap Warnings
        if (trackingRuntime.mockLocationDetected) {
            BannerAlertCard(
                title = "Mock Location Flagged",
                body = "A simulated GPS reading was detected and flagged on your route. Disable mock location apps immediately; your manager is notified.",
                color = StatusDangerRed,
                icon = Icons.Filled.GppBad
            )
        }
        if (trackingRuntime.gpsGapActive || (isActivelyIn && !gpsOk)) {
            BannerAlertCard(
                title = "GPS Signal Problem",
                body = trackingRuntime.gpsGapReason ?: "Device GPS is disabled while clocked IN. FieldTrack logs this as a gap and never invents points.",
                color = StatusDangerRed,
                icon = Icons.Filled.LocationOff
            )
        }

        // Primary Hero Status & Live Clock Card
        GlassCard(elevated = true, accentColor = statusColor, contentPadding = PaddingValues(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(label = statusLabel, color = statusColor)
                if ((today?.attendanceDay?.lateByMinutes ?: 0) > 0) {
                    StatusPill(label = "Late ${today?.attendanceDay?.lateByMinutes}m", color = StatusAmber)
                }
            }

            Spacer(Modifier.height(16.dp))

            val elapsedText = when {
                isActivelyIn -> TimeAndGeoUtils.formatElapsedSeconds(liveElapsedSec)
                isClockedOut -> TimeAndGeoUtils.formatDurationMinutes(today?.attendanceDay?.totalWorkMinutes ?: 0)
                else -> "00:00:00"
            }

            Text(
                text = elapsedText,
                style = TabularHeroStyle,
                color = glass.textPrimary
            )
            Text(
                text = when {
                    isActivelyIn -> "Clocked IN at ${TimeAndGeoUtils.formatIsoToDisplayTime(today?.attendanceDay?.inTime ?: localActiveInTimeIso, uiState.timezone)}"
                    isClockedOut -> "IN ${TimeAndGeoUtils.formatIsoToDisplayTime(today?.attendanceDay?.inTime, uiState.timezone)} · OUT ${TimeAndGeoUtils.formatIsoToDisplayTime(today?.attendanceDay?.outTime, uiState.timezone)}"
                    isApprovedLeave -> "Approved leave scheduled for today"
                    else -> "Shift hours ${uiState.config.workStartTime} – ${uiState.config.workEndTime} · ${uiState.branch?.name ?: uiState.timezone}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )

            Spacer(Modifier.height(18.dp))

            if (!isActivelyIn && !isClockedOut) {
                OutlinedTextField(
                    value = planNote,
                    onValueChange = { planNote = it },
                    label = { Text("Start-of-day plan note (optional)") },
                    placeholder = { Text("e.g. Indiranagar & Koramangala distributor visits") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plan_note_input")
                )
                Spacer(Modifier.height(14.dp))
                PressAndHoldActionButton(
                    title = "Hold to Clock IN",
                    subtitle = "Hold for 1.5s · Starts shift & route tracking",
                    icon = Icons.Filled.PlayArrow,
                    gradientColors = listOf(AuroraBlue, AuroraViolet),
                    enabled = !uiState.isBusy && user?.deviceSetupStatus == "active",
                    isLoading = uiState.isBusy,
                    tag = "hold_clock_in_button",
                    onCompleted = { onClockIn(planNote) }
                )
            } else if (isActivelyIn) {
                OutlinedTextField(
                    value = endNote,
                    onValueChange = { endNote = it },
                    label = { Text("End-of-day summary note (optional)") },
                    placeholder = { Text("Wrap-up note before clocking OUT") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("end_note_input")
                )
                Spacer(Modifier.height(14.dp))
                PressAndHoldActionButton(
                    title = "Hold to Clock OUT",
                    subtitle = "Hold for 1.5s · Ends shift & stops tracking completely",
                    icon = Icons.Filled.Stop,
                    gradientColors = listOf(Color(0xFFEA580C), StatusDangerRed),
                    enabled = !uiState.isBusy,
                    isLoading = uiState.isBusy,
                    tag = "hold_clock_out_button",
                    onCompleted = { onClockOut(endNote) }
                )
            }
        }

        // Visit Action Card (Check In / Active Visit Check Out)
        if (switches.visits && isActivelyIn) {
            if (ongoingVisit != null) {
                GlassCard(accentColor = StatusAmber, contentPadding = PaddingValues(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ongoing Visit", style = MaterialTheme.typography.labelMedium, color = StatusAmber)
                            Text(ongoingVisit.customerName, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                            Text(
                                "Since ${TimeAndGeoUtils.formatIsoToDisplayTime(ongoingVisit.checkinTime, uiState.timezone)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                        if (ongoingVisit.geofenceFlagged) {
                            StatusPill("Outside Geofence", StatusDangerRed)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    GradientActionButton(
                        text = "Check Out & Add Photo Proof",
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
                    colors = listOf(AuroraTeal, AuroraBlue),
                    modifier = Modifier.fillMaxWidth(),
                    tag = "home_visit_checkin_button"
                )
            }
        }

        // Telemetry Metrics Grid (Tabular Numbers)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricGlassTile(
                label = "Distance",
                value = distanceDisplay,
                sublabel = distanceSublabel,
                icon = Icons.Filled.Route,
                accent = AuroraCyan,
                modifier = Modifier.weight(1f)
            )
            MetricGlassTile(
                label = "Visits",
                value = "${today?.visits?.size ?: 0}",
                sublabel = if (ongoingVisit != null) "1 ongoing" else "Completed today",
                icon = Icons.Filled.Storefront,
                accent = AuroraViolet,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val lastFix = TimeAndGeoUtils.formatIsoToDisplayTime(
                trackingRuntime.lastFixTimeIso ?: today?.syncState?.lastLocationAt,
                uiState.timezone
            )
            MetricGlassTile(
                label = "Last Fix",
                value = lastFix,
                sublabel = when {
                    !gpsOk -> "GPS Off"
                    trackingRuntime.isStationaryPowerSave -> "Stationary 5m mode"
                    trackingRuntime.isServiceRunning -> "GPS Live"
                    else -> "Standby"
                },
                icon = Icons.Filled.GpsFixed,
                accent = if (gpsOk) StatusWorkingGreen else StatusDangerRed,
                modifier = Modifier.weight(1f)
            )
            MetricGlassTile(
                label = "Battery",
                value = if (battery != null) "$battery%" else "--%",
                sublabel = if (trackingRuntime.developerOptionsEnabled) "Dev options ON" else "Healthy",
                icon = Icons.Filled.BatteryStd,
                accent = if ((battery ?: 100) <= 20) StatusDangerRed else AuroraTeal,
                modifier = Modifier.weight(1f)
            )
        }

        // Honest Sync Queue Card
        GlassCard(
            cornerRadius = 22.dp,
            accentColor = if (pendingSyncCount > 0) StatusAmber else StatusWorkingGreen,
            onClick = onSyncNow,
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background((if (pendingSyncCount > 0) StatusAmber else StatusWorkingGreen).copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp), color = AuroraBlue)
                        } else {
                            Icon(
                                imageVector = if (pendingSyncCount > 0) Icons.Filled.CloudUpload else Icons.Filled.CloudDone,
                                contentDescription = "Sync status",
                                tint = if (pendingSyncCount > 0) StatusAmber else StatusWorkingGreen
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (pendingSyncCount > 0) "$pendingSyncCount Pending Sync" else "All Data Synced",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textPrimary
                        )
                        Text(
                            text = lastSyncSummary.lastMessage ?: "Tap to flush offline Room queue now",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                }
                Text(
                    text = if (isSyncing) "Syncing" else "Sync Now",
                    style = MaterialTheme.typography.labelLarge,
                    color = AuroraBlue
                )
            }
        }

        // Quick Links: Route Map & My Day Timeline
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (switches.tracking) {
                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_map_card"),
                    cornerRadius = 22.dp,
                    onClick = onOpenMap,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Icon(Icons.Filled.Map, contentDescription = "Route Map", tint = AuroraBlue, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Route Map", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text("OpenStreetMap route & pins", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
            }
            GlassCard(
                modifier = Modifier
                    .weight(1f)
                    .testTag("open_myday_card"),
                cornerRadius = 22.dp,
                onClick = onOpenMyDay,
                contentPadding = PaddingValues(16.dp)
            ) {
                Icon(Icons.Filled.Timeline, contentDescription = "My Day", tint = AuroraViolet, modifier = Modifier.size(26.dp))
                Spacer(Modifier.height(10.dp))
                Text("My Day", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Text("Timeline, notes & photos", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
            }
        }

        Spacer(Modifier.height(84.dp))
    }
}
