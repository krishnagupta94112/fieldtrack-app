package com.example.ui.screens

import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.local.LocalGapEventEntity
import com.example.data.local.QueuedLocationPointEntity
import com.example.data.model.*
import com.example.tracking.TrackingRuntimeState
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.FeedbackBanner
import com.example.ui.viewmodel.FeedbackTone
import com.example.util.TimeAndGeoUtils
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/**
 * Reusable OpenStreetMap route map (osmdroid, zero paid API keys).
 * Draws solid blue-violet tracked route segments, dashed red GPS gap segments,
 * visit markers, live position marker, and optional Liquid Glass zoom buttons.
 */
@Composable
fun OsmRouteMapView(
    solidSegments: List<List<GeoPoint>>,
    gapSegments: List<List<GeoPoint>>,
    visits: List<VisitDoc>,
    currentLatLng: Pair<Double, Double>?,
    modifier: Modifier = Modifier,
    showZoomControls: Boolean = true
) {
    val glass = LocalGlassColors.current
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }

    Box(modifier = modifier) {
        AndroidView(
            factory = { ctx ->
                MapView(ctx).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
                    controller.setZoom(14.5)
                    mapViewRef = this
                }
            },
            update = { mapView ->
                mapViewRef = mapView
                mapView.overlays.clear()

                solidSegments.forEach { pts ->
                    if (pts.size >= 2) {
                        val poly = Polyline(mapView).apply {
                            setPoints(pts)
                            outlinePaint.color = AndroidColor.parseColor("#4F6CF7")
                            outlinePaint.strokeWidth = 11f
                        }
                        mapView.overlays.add(poly)
                    }
                }

                gapSegments.forEach { pts ->
                    if (pts.size >= 2) {
                        val gapPoly = Polyline(mapView).apply {
                            setPoints(pts)
                            outlinePaint.color = AndroidColor.parseColor("#EF4444")
                            outlinePaint.strokeWidth = 8f
                            outlinePaint.pathEffect = DashPathEffect(floatArrayOf(22f, 16f), 0f)
                        }
                        mapView.overlays.add(gapPoly)
                    }
                }

                visits.forEach { visit ->
                    val loc = visit.checkinLocation ?: return@forEach
                    val marker = Marker(mapView).apply {
                        position = GeoPoint(loc.lat, loc.lng)
                        title = visit.customerName
                        snippet = "${visit.eventType.uppercase()} · ${visit.status}"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    }
                    mapView.overlays.add(marker)
                }

                currentLatLng?.let { (lat, lng) ->
                    val liveMarker = Marker(mapView).apply {
                        position = GeoPoint(lat, lng)
                        title = "Current Location"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    }
                    mapView.overlays.add(liveMarker)
                }

                val focus = currentLatLng?.let { GeoPoint(it.first, it.second) }
                    ?: solidSegments.lastOrNull()?.lastOrNull()
                    ?: visits.lastOrNull()?.checkinLocation?.let { GeoPoint(it.lat, it.lng) }
                    ?: GeoPoint(12.9716, 77.5946)
                mapView.controller.setCenter(focus)
                mapView.invalidate()
            },
            modifier = Modifier.fillMaxSize()
        )

        // Floating Liquid Glass + / - Zoom Controls matching 03-my-day
        if (showZoomControls) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { mapViewRef?.controller?.zoomIn() },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(glass.glassFillElevated)
                        .border(1.dp, glass.glassBorderTop, CircleShape)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Zoom in", tint = glass.textPrimary)
                }
                IconButton(
                    onClick = { mapViewRef?.controller?.zoomOut() },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(glass.glassFillElevated)
                        .border(1.dp, glass.glassBorderTop, CircleShape)
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Zoom out", tint = glass.textPrimary)
                }
            }
        }
    }
}

private fun partitionPointsToSegments(localPoints: List<QueuedLocationPointEntity>): Pair<List<List<GeoPoint>>, List<List<GeoPoint>>> {
    val valid = localPoints.filter { !it.isMock }
    val solids = mutableListOf<List<GeoPoint>>()
    val gaps = mutableListOf<List<GeoPoint>>()
    var current = mutableListOf<GeoPoint>()
    for (i in valid.indices) {
        val pt = GeoPoint(valid[i].latitude, valid[i].longitude)
        if (i > 0) {
            val deltaMin = (valid[i].createdAtMillis - valid[i - 1].createdAtMillis) / 60_000L
            if (deltaMin >= 5L) {
                if (current.size >= 2) solids.add(current.toList())
                gaps.add(listOf(GeoPoint(valid[i - 1].latitude, valid[i - 1].longitude), pt))
                current = mutableListOf(pt)
                continue
            }
        }
        current.add(pt)
    }
    if (current.size >= 2) solids.add(current.toList())
    return solids to gaps
}

@Composable
fun RouteMapScreen(
    localPoints: List<QueuedLocationPointEntity>,
    today: TodayResponse?,
    trackingRuntime: TrackingRuntimeState,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val (solidSegs, gapSegs) = remember(localPoints) { partitionPointsToSegments(localPoints) }

    val livePos = if (trackingRuntime.lastLat != null && trackingRuntime.lastLng != null) {
        trackingRuntime.lastLat to trackingRuntime.lastLng
    } else {
        today?.attendanceDay?.lastLocation?.let { it.lat to it.lng }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassFloatingHeader(
            title = "ROUTE MAP",
            subtitle = "OpenStreetMap • ${localPoints.size} recorded points",
            onBack = onBack,
            backTag = "map_back_button"
        )

        GlassCard(cornerRadius = 26.dp, contentPadding = PaddingValues(6.dp), modifier = Modifier.weight(1f)) {
            OsmRouteMapView(
                solidSegments = solidSegs,
                gapSegments = gapSegs,
                visits = today?.visits.orEmpty(),
                currentLatLng = livePos,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(22.dp))
            )
        }

        GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusPill("Solid = Tracked", AuroraBlue)
                StatusPill("Dashed = Gap", StatusDangerRed)
                StatusPill("${today?.visits?.size ?: 0} Visits", AuroraViolet)
            }
        }
        Spacer(Modifier.height(82.dp))
    }
}

/**
 * 03-my-day: Floating frosted MY DAY header, embedded OpenStreetMap route with
 * floating zoom buttons, 4-column frosted summary strip (Hours, Distance, Check-ins, Battery),
 * and vertical dashed timeline with status icons and rounded-square photo thumbnails.
 */
@Composable
fun MyDayScreen(
    today: TodayResponse?,
    localGaps: List<LocalGapEventEntity>,
    timezone: String,
    resolvePhotoUrl: (String?) -> String?,
    onBack: () -> Unit,
    localPoints: List<QueuedLocationPointEntity> = emptyList(),
    trackingRuntime: TrackingRuntimeState = TrackingRuntimeState()
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val glass = LocalGlassColors.current
    val day = today?.attendanceDay
    val (solidSegs, gapSegs) = remember(localPoints) { partitionPointsToSegments(localPoints) }
    val livePos = if (trackingRuntime.lastLat != null && trackingRuntime.lastLng != null) {
        trackingRuntime.lastLat to trackingRuntime.lastLng
    } else {
        day?.lastLocation?.let { it.lat to it.lng }
    }
    val battery = trackingRuntime.lastBatteryLevel ?: TimeAndGeoUtils.getBatteryLevel(context)
    val totalEventCount = (if (day?.inTime != null) 1 else 0) +
        (today?.visits?.size ?: 0) +
        localGaps.size +
        (if ((day?.mockLocationCount ?: 0) > 0) 1 else 0) +
        (if (day?.outTime != null) 1 else 0)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassFloatingHeader(
                title = "MY DAY",
                subtitle = "FieldTrack • ${today?.date?.ifBlank { TimeAndGeoUtils.todayDateKey(timezone) } ?: TimeAndGeoUtils.todayDateKey(timezone)}",
                onBack = onBack,
                backTag = "myday_back_button"
            )
        }

        // Embedded OSM Route Map Card (~250dp) matching 03-my-day
        item {
            GlassCard(
                cornerRadius = 26.dp,
                contentPadding = PaddingValues(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(248.dp)
            ) {
                OsmRouteMapView(
                    solidSegments = solidSegs,
                    gapSegments = gapSegs,
                    visits = today?.visits.orEmpty(),
                    currentLatLng = livePos,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(21.dp))
                )
            }
        }

        // 4-Column Frosted Summary Bar: Hours, Distance, Check-ins, Battery
        item {
            GlassCard(
                elevated = true,
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SummaryStat(
                        label = "Hours",
                        value = TimeAndGeoUtils.formatDurationMinutes(day?.totalWorkMinutes ?: today?.elapsedMinutes ?: 0),
                        accent = AuroraCyan,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStat(
                        label = "Distance",
                        value = String.format("%.1f km", today?.totalDistanceKm ?: 0.0),
                        accent = AuroraBlue,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStat(
                        label = "Check-ins",
                        value = "${today?.visits?.size ?: 0}",
                        accent = AuroraViolet,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStat(
                        label = "Battery",
                        value = battery?.let { "$it%" } ?: "--",
                        accent = if ((battery ?: 100) <= 20) StatusDangerRed else StatusWorkingGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
                if ((day?.waitingMinutes ?: 0) > 0 || (day?.locationGapMinutes ?: 0) > 0 || (day?.mockLocationCount ?: 0) > 0) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = glass.glassBorderBottom)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Waiting: ${day?.waitingMinutes ?: 0}m", style = MaterialTheme.typography.labelSmall, color = StatusAmber)
                        Text("GPS Gaps: ${day?.locationGapMinutes ?: 0}m", style = MaterialTheme.typography.labelSmall, color = if ((day?.locationGapMinutes ?: 0) > 0) StatusDangerRed else glass.textSecondary)
                        Text("Mock: ${day?.mockLocationCount ?: 0}", style = MaterialTheme.typography.labelSmall, color = if ((day?.mockLocationCount ?: 0) > 0) StatusDangerRed else StatusWorkingGreen)
                    }
                }
            }
        }

        // Timeline Header + Live Event Count Pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Timeline", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
                StatusPill(
                    label = "$totalEventCount events • ${if (today?.isActivelyClockedIn == true) "Live" else "Log"}",
                    color = AuroraIndigo
                )
            }
        }

        if (day?.inTime != null) {
            item {
                TimelineRailItem(
                    color = StatusWorkingGreen,
                    icon = Icons.Filled.LocationOn,
                    showLineBelow = totalEventCount > 1
                ) {
                    TimelineRowCard(
                        title = "Attendance IN",
                        time = TimeAndGeoUtils.formatIsoToDisplayTime(day.inTime, timezone),
                        subtitle = day.planNote.ifBlank { "Shift started" },
                        color = StatusWorkingGreen,
                        icon = Icons.Filled.Login
                    )
                }
            }
        }

        items(today?.visits.orEmpty(), key = { it.id }) { visit ->
            val color = if (visit.status == "ongoing") StatusAmber else AuroraBlue
            TimelineRailItem(
                color = color,
                icon = if (visit.status == "ongoing") Icons.Filled.Storefront else Icons.Filled.CheckCircle,
                showLineBelow = true
            ) {
                VisitTimelineCard(visit = visit, timezone = timezone, resolvePhotoUrl = resolvePhotoUrl)
            }
        }

        items(localGaps, key = { it.id }) { gap ->
            TimelineRailItem(
                color = StatusDangerRed,
                icon = Icons.Filled.PauseCircle,
                showLineBelow = true
            ) {
                TimelineRowCard(
                    title = "Location Gap (${gap.durationMinutes}m)",
                    time = TimeAndGeoUtils.formatIsoToDisplayTime(gap.startTimeIso, timezone),
                    subtitle = gap.reason,
                    color = StatusDangerRed,
                    icon = Icons.Filled.LocationOff
                )
            }
        }

        if ((day?.mockLocationCount ?: 0) > 0) {
            item {
                TimelineRailItem(
                    color = StatusDangerRed,
                    icon = Icons.Filled.GppBad,
                    showLineBelow = day?.outTime != null
                ) {
                    TimelineRowCard(
                        title = "Mock Location Flagged (${day?.mockLocationCount} pts)",
                        time = "Today",
                        subtitle = "Excluded from official distance and reported to manager.",
                        color = StatusDangerRed,
                        icon = Icons.Filled.GppBad
                    )
                }
            }
        }

        if (day?.outTime != null) {
            item {
                TimelineRailItem(
                    color = StatusNeutralGrey,
                    icon = Icons.Filled.PowerSettingsNew,
                    showLineBelow = false
                ) {
                    TimelineRowCard(
                        title = "Attendance OUT",
                        time = TimeAndGeoUtils.formatIsoToDisplayTime(day.outTime, timezone),
                        subtitle = day.endNote.ifBlank { "Shift completed" },
                        color = StatusNeutralGrey,
                        icon = Icons.Filled.Logout
                    )
                }
            }
        }

        if (day == null && localGaps.isEmpty()) {
            item {
                GlassCard {
                    Text("No timeline events yet today.", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("Press and hold the IN orb on Home to start your shift.", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun TimelineRailItem(
    color: Color,
    icon: ImageVector,
    showLineBelow: Boolean,
    content: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(34.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.22f))
                    .border(1.2.dp, color.copy(alpha = 0.75f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            }
            if (showLineBelow) {
                Canvas(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .padding(vertical = 4.dp)
                ) {
                    drawLine(
                        color = color.copy(alpha = 0.45f),
                        start = Offset(size.width / 2f, 0f),
                        end = Offset(size.width / 2f, size.height),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

@Composable
private fun SummaryStat(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassColors.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = TabularMetricStyle.copy(fontSize = 17.sp, lineHeight = 20.sp),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TimelineRowCard(
    title: String,
    time: String,
    subtitle: String,
    color: Color,
    icon: ImageVector
) {
    val glass = LocalGlassColors.current
    GlassCard(cornerRadius = 22.dp, accentColor = color, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, fontWeight = FontWeight.Bold)
                    Text(time, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(3.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
            }
        }
    }
}

@Composable
fun VisitTimelineCard(
    visit: VisitDoc,
    timezone: String,
    resolvePhotoUrl: (String?) -> String?,
    onApprove: (() -> Unit)? = null,
    onReject: (() -> Unit)? = null
) {
    val glass = LocalGlassColors.current
    val resolvedPhoto = resolvePhotoUrl(visit.photoUrl)
    val accent = if (visit.status == "ongoing") StatusAmber else AuroraBlue

    GlassCard(cornerRadius = 22.dp, accentColor = accent, contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = visit.customerName,
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    StatusPill(
                        label = visit.status.replaceFirstChar { it.uppercase() },
                        color = if (visit.status == "ongoing") StatusAmber else StatusWorkingGreen
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${visit.eventType.replaceFirstChar { it.uppercase() }} • ${visit.peopleMetCount} met • ${TimeAndGeoUtils.formatIsoToDisplayTime(visit.checkinTime, timezone)}" +
                        if (visit.checkoutTime != null) " – ${TimeAndGeoUtils.formatIsoToDisplayTime(visit.checkoutTime, timezone)} (${visit.durationMinutes}m)" else " (Ongoing)",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                if (visit.notes.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(visit.notes, style = MaterialTheme.typography.bodySmall, color = glass.textPrimary)
                }
            }

            // Rounded-square right thumbnail matching 03-my-day
            if (resolvedPhoto != null) {
                AsyncImage(
                    model = resolvedPhoto,
                    contentDescription = "Visit photo proof for ${visit.customerName}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, glass.glassBorderTop.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                )
            }
        }

        if (visit.geofenceFlagged) {
            Spacer(Modifier.height(8.dp))
            StatusPill("Out of geofence (${visit.geofenceDistanceMeters?.toInt() ?: 0}m)", StatusDangerRed)
        }

        if (visit.approvalStatus == "pending" && onApprove != null && onReject != null) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Reject", color = StatusDangerRed, fontWeight = FontWeight.Bold)
                }
                CompactGradientPillButton(
                    text = "Approve",
                    icon = Icons.Filled.Check,
                    colors = listOf(StatusEmerald, AuroraTeal),
                    onClick = onApprove,
                    modifier = Modifier.weight(1f)
                )
            }
        } else if (visit.approvalStatus != "not-required") {
            Spacer(Modifier.height(8.dp))
            StatusPill(
                label = "Approval: ${visit.approvalStatus.replaceFirstChar { it.uppercase() }}",
                color = when (visit.approvalStatus) {
                    "approved" -> StatusWorkingGreen
                    "rejected" -> StatusDangerRed
                    else -> StatusAmber
                }
            )
        }
    }
}

private val VISIT_EVENT_TYPES = listOf("visit", "meeting", "campaign", "delivery", "service", "other")

/**
 * 13-checkin-checkout (Check-In Mode): Full-screen Liquid Glass Visit form with
 * segmented CHECK-IN | CHECK-OUT indicator, Customer Name card, Event Type selector,
 * Participant Count (- / +), Geo-Tagged Photo Proof card, Note card, and gradient CTA.
 */
@Composable
fun VisitCheckInModal(
    customers: List<CustomerDoc>,
    initialCustomer: CustomerDoc? = null,
    geoLat: Double?,
    geoLng: Double?,
    timezone: String,
    photoProofEnabled: Boolean,
    isBusy: Boolean,
    errorBanner: FeedbackBanner? = null,
    onDismissError: () -> Unit = {},
    onSubmit: (
        customerName: String,
        customerId: String?,
        eventType: String,
        peopleMet: Int,
        notes: String,
        requiresApproval: Boolean,
        photoPath: String?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var customerName by remember { mutableStateOf(initialCustomer?.name ?: "") }
    var selectedCustomerId by remember { mutableStateOf(initialCustomer?.id) }
    var eventType by remember { mutableStateOf("visit") }
    var peopleMet by remember { mutableIntStateOf(1) }
    var notes by remember { mutableStateOf("") }
    var requiresApproval by remember { mutableStateOf(false) }
    var photoPath by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val glass = LocalGlassColors.current
        AuroraBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GlassFloatingHeader(
                    title = "Visit",
                    subtitle = "Geo-tagged field visit check-in",
                    onBack = onDismiss,
                    backTag = "visit_checkin_back_button"
                )

                if (errorBanner != null && errorBanner.tone == FeedbackTone.ERROR) {
                    BannerAlertCard(
                        title = errorBanner.title,
                        body = errorBanner.message,
                        color = StatusDangerRed,
                        icon = Icons.Filled.ErrorOutline,
                        modifier = Modifier.testTag("visit_checkin_error_banner"),
                        actionLabel = "Dismiss",
                        onAction = onDismissError
                    )
                }

                VisitModeSegmentHeader(
                    isCheckOut = false,
                    statusSubtitle = if (geoLat != null && geoLng != null) {
                        "GPS locked • ${String.format("%.4f, %.4f", geoLat, geoLng)}"
                    } else {
                        "Acquiring GPS on submit"
                    }
                )

                // Customer Name Glass Card
                GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                    Text("Customer Name", style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = {
                            customerName = it
                            if (initialCustomer?.name != it) selectedCustomerId = null
                        },
                        placeholder = { Text("Enter site name or pick below") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = glassOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("visit_customer_input")
                    )
                    if (customers.isNotEmpty() && initialCustomer == null) {
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(customers.take(8)) { c ->
                                FilterChip(
                                    selected = selectedCustomerId == c.id,
                                    onClick = {
                                        selectedCustomerId = c.id
                                        customerName = c.name
                                    },
                                    label = { Text(c.name) }
                                )
                            }
                        }
                    }
                }

                // Event Type Glass Card
                GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                    Text("Event Type", style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VISIT_EVENT_TYPES) { type ->
                            FilterChip(
                                selected = eventType == type,
                                onClick = { eventType = type },
                                label = { Text(type.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }

                // Participant Count Glass Card matching 13-checkin-checkout
                ParticipantCountCard(
                    count = peopleMet,
                    onDecrement = { if (peopleMet > 0) peopleMet-- },
                    onIncrement = { peopleMet++ }
                )

                if (photoProofEnabled) {
                    PhotoProofPickerCard(
                        label = "Photo Proof (Geo-Tagged)",
                        photoPath = photoPath,
                        geoTagLat = geoLat,
                        geoTagLng = geoLng,
                        timezone = timezone,
                        onPhotoSelected = { photoPath = it }
                    )
                }

                // Note + Approval Toggle Glass Card
                GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                    Text("Note", style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        placeholder = { Text("Agenda or initial observation (optional)") },
                        minLines = 2,
                        shape = RoundedCornerShape(16.dp),
                        colors = glassOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Request Manager Approval", style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
                        Switch(checked = requiresApproval, onCheckedChange = { requiresApproval = it })
                    }
                }

                GradientActionButton(
                    text = "Check In",
                    onClick = {
                        onSubmit(customerName, selectedCustomerId, eventType, peopleMet, notes, requiresApproval, photoPath)
                    },
                    enabled = customerName.trim().length >= 2 || selectedCustomerId != null,
                    loading = isBusy,
                    icon = Icons.Filled.AddLocationAlt,
                    modifier = Modifier.fillMaxWidth(),
                    tag = "submit_visit_checkin_button"
                )
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

/**
 * 13-checkin-checkout (Check-Out Mode): Full-screen Liquid Glass Visit Check-Out overlay.
 */
@Composable
fun VisitCheckOutModal(
    visit: VisitDoc,
    geoLat: Double?,
    geoLng: Double?,
    timezone: String,
    photoProofEnabled: Boolean,
    isBusy: Boolean,
    errorBanner: FeedbackBanner? = null,
    onDismissError: () -> Unit = {},
    onSubmit: (eventType: String, peopleMet: Int, notes: String, photoPath: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var eventType by remember { mutableStateOf(visit.eventType.ifBlank { "visit" }) }
    var peopleMet by remember { mutableIntStateOf(visit.peopleMetCount.coerceAtLeast(1)) }
    var notes by remember { mutableStateOf(visit.notes) }
    var photoPath by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val glass = LocalGlassColors.current
        AuroraBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GlassFloatingHeader(
                    title = "Visit",
                    subtitle = visit.customerName,
                    onBack = onDismiss,
                    backTag = "visit_checkout_back_button"
                )

                if (errorBanner != null && errorBanner.tone == FeedbackTone.ERROR) {
                    BannerAlertCard(
                        title = errorBanner.title,
                        body = errorBanner.message,
                        color = StatusDangerRed,
                        icon = Icons.Filled.ErrorOutline,
                        modifier = Modifier.testTag("visit_checkout_error_banner"),
                        actionLabel = "Dismiss",
                        onAction = onDismissError
                    )
                }

                VisitModeSegmentHeader(
                    isCheckOut = true,
                    statusSubtitle = "Checked in ${TimeAndGeoUtils.formatIsoToDisplayTime(visit.checkinTime, timezone)}"
                )

                // Customer Summary Glass Card
                GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                    Text("Customer Name", style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text(visit.customerName, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                }

                // Event Type Glass Card
                GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                    Text("Event Type", style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VISIT_EVENT_TYPES) { type ->
                            FilterChip(
                                selected = eventType == type,
                                onClick = { eventType = type },
                                label = { Text(type.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }

                ParticipantCountCard(
                    count = peopleMet,
                    onDecrement = { if (peopleMet > 0) peopleMet-- },
                    onIncrement = { peopleMet++ }
                )

                if (photoProofEnabled) {
                    PhotoProofPickerCard(
                        label = "Photo Proof (Geo-Tagged)",
                        photoPath = photoPath,
                        geoTagLat = geoLat,
                        geoTagLng = geoLng,
                        timezone = timezone,
                        onPhotoSelected = { photoPath = it }
                    )
                }

                GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                    Text("Note", style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        placeholder = { Text("Visit outcome, order summary, follow-up notes...") },
                        minLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        colors = glassOutlinedFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_notes_input")
                    )
                }

                GradientActionButton(
                    text = "Check Out",
                    onClick = { onSubmit(eventType, peopleMet, notes, photoPath) },
                    loading = isBusy,
                    icon = Icons.Filled.CheckCircle,
                    colors = listOf(AuroraBlue, AuroraIndigo, AuroraViolet),
                    modifier = Modifier.fillMaxWidth(),
                    tag = "submit_visit_checkout_button"
                )
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun VisitModeSegmentHeader(isCheckOut: Boolean, statusSubtitle: String) {
    val glass = LocalGlassColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val pillShape = RoundedCornerShape(24.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(pillShape)
                .background(glass.glassPill)
                .border(1.dp, glass.glassBorderTop.copy(alpha = 0.5f), pillShape)
                .padding(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (!isCheckOut) Brush.horizontalGradient(listOf(AuroraBlue, AuroraViolet))
                        else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "CHECK-IN",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (!isCheckOut) Color.White else glass.textSecondary,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isCheckOut) Brush.horizontalGradient(listOf(AuroraBlue, AuroraViolet))
                        else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "CHECK-OUT",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isCheckOut) Color.White else glass.textSecondary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(statusSubtitle, style = MaterialTheme.typography.labelMedium, color = AuroraTeal)
    }
}

@Composable
private fun ParticipantCountCard(
    count: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val glass = LocalGlassColors.current
    GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
        Text("Participant Count", style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onDecrement,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(glass.glassInput)
                    .border(1.dp, glass.glassBorderTop.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(Icons.Filled.Remove, contentDescription = "Decrease participants", tint = glass.textPrimary)
            }
            Text(
                text = "$count ${if (count == 1) "participant" else "participants"}",
                style = TabularMetricStyle.copy(fontSize = 18.sp),
                color = glass.textPrimary
            )
            IconButton(
                onClick = onIncrement,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(AuroraBlue, AuroraViolet)))
                    .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Increase participants", tint = Color.White)
            }
        }
    }
}
