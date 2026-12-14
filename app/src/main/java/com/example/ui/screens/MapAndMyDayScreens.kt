package com.example.ui.screens

import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.local.LocalGapEventEntity
import com.example.data.local.QueuedLocationPointEntity
import com.example.data.model.*
import com.example.tracking.TrackingRuntimeState
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.TimeAndGeoUtils
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/**
 * Reusable OpenStreetMap route map (osmdroid, zero paid API keys).
 * Draws solid blue tracked route segments, dashed red/amber GPS gap segments,
 * visit markers, and live position marker.
 */
@Composable
fun OsmRouteMapView(
    solidSegments: List<List<GeoPoint>>,
    gapSegments: List<List<GeoPoint>>,
    visits: List<VisitDoc>,
    currentLatLng: Pair<Double, Double>?,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx ->
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                controller.setZoom(14.5)
            }
        },
        update = { mapView ->
            mapView.overlays.clear()

            solidSegments.forEach { pts ->
                if (pts.size >= 2) {
                    val poly = Polyline(mapView).apply {
                        setPoints(pts)
                        outlinePaint.color = AndroidColor.parseColor("#3B82F6")
                        outlinePaint.strokeWidth = 10f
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
        modifier = modifier
    )
}

@Composable
fun RouteMapScreen(
    localPoints: List<QueuedLocationPointEntity>,
    today: TodayResponse?,
    trackingRuntime: TrackingRuntimeState,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalGlassColors.current

    // Partition local points into solid vs dashed gap segments (> 15 min gap per contract)
    val (solidSegs, gapSegs) = remember(localPoints) {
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
        solids to gaps
    }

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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("map_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = glass.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Today's Route Map", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
                Text("OpenStreetMap · ${localPoints.size} recorded points", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
            }
        }

        GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(6.dp), modifier = Modifier.weight(1f)) {
            OsmRouteMapView(
                solidSegments = solidSegs,
                gapSegments = gapSegs,
                visits = today?.visits.orEmpty(),
                currentLatLng = livePos,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(20.dp))
            )
        }

        GlassCard(cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusPill("Solid = Tracked", AuroraBlue)
                StatusPill("Dashed = Gap", StatusDangerRed)
                StatusPill("${today?.visits?.size ?: 0} Visits", AuroraViolet)
            }
        }
        Spacer(Modifier.height(74.dp))
    }
}

@Composable
fun MyDayScreen(
    today: TodayResponse?,
    localGaps: List<LocalGapEventEntity>,
    timezone: String,
    resolvePhotoUrl: (String?) -> String?,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalGlassColors.current
    val day = today?.attendanceDay

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("myday_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = glass.textPrimary)
                }
                Column {
                    Text("My Day", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
                    Text(today?.date?.ifBlank { TimeAndGeoUtils.todayDateKey(timezone) } ?: "Today", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
            }
        }

        // Official Summary Card
        item {
            GlassCard(elevated = true, contentPadding = PaddingValues(18.dp)) {
                Text("Official Day Summary", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SummaryStat("Hours", TimeAndGeoUtils.formatDurationMinutes(day?.totalWorkMinutes ?: today?.elapsedMinutes ?: 0), AuroraBlue)
                    SummaryStat("Distance", String.format("%.2f km", today?.totalDistanceKm ?: 0.0), AuroraCyan)
                    SummaryStat("Visits", "${today?.visits?.size ?: 0}", AuroraViolet)
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SummaryStat("Waiting", "${day?.waitingMinutes ?: 0}m", StatusAmber)
                    SummaryStat("GPS Gaps", "${day?.locationGapMinutes ?: 0}m", StatusDangerRed)
                    SummaryStat("Mock Flags", "${day?.mockLocationCount ?: 0}", if ((day?.mockLocationCount ?: 0) > 0) StatusDangerRed else StatusWorkingGreen)
                }
            }
        }

        // Timeline Events
        if (day?.inTime != null) {
            item {
                TimelineRowCard(
                    title = "Attendance IN",
                    time = TimeAndGeoUtils.formatIsoToDisplayTime(day.inTime, timezone),
                    subtitle = day.planNote.ifBlank { "Shift started" },
                    color = StatusWorkingGreen,
                    icon = Icons.Filled.Login
                )
            }
        }

        items(today?.visits.orEmpty(), key = { it.id }) { visit ->
            VisitTimelineCard(visit = visit, timezone = timezone, resolvePhotoUrl = resolvePhotoUrl)
        }

        items(localGaps, key = { it.id }) { gap ->
            TimelineRowCard(
                title = "Location Gap (${gap.durationMinutes}m)",
                time = TimeAndGeoUtils.formatIsoToDisplayTime(gap.startTimeIso, timezone),
                subtitle = gap.reason,
                color = StatusDangerRed,
                icon = Icons.Filled.LocationOff
            )
        }

        if ((day?.mockLocationCount ?: 0) > 0) {
            item {
                TimelineRowCard(
                    title = "Mock Location Flagged (${day?.mockLocationCount} pts)",
                    time = "Today",
                    subtitle = "Excluded from official distance and reported to manager.",
                    color = StatusDangerRed,
                    icon = Icons.Filled.GppBad
                )
            }
        }

        if (day?.outTime != null) {
            item {
                TimelineRowCard(
                    title = "Attendance OUT",
                    time = TimeAndGeoUtils.formatIsoToDisplayTime(day.outTime, timezone),
                    subtitle = day.endNote.ifBlank { "Shift completed" },
                    color = StatusNeutralGrey,
                    icon = Icons.Filled.Logout
                )
            }
        }

        if (day == null && localGaps.isEmpty()) {
            item {
                GlassCard {
                    Text("No timeline events yet today.", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text("Hold the IN button on Home to start your shift.", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, accent: Color) {
    val glass = LocalGlassColors.current
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
        Text(value, style = TabularMetricStyle.copy(fontSize = 18.sp, lineHeight = 22.sp), color = accent)
    }
}

@Composable
fun TimelineRowCard(
    title: String,
    time: String,
    subtitle: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    val glass = LocalGlassColors.current
    GlassCard(cornerRadius = 20.dp, accentColor = color, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color)
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text(time, style = MaterialTheme.typography.labelMedium, color = color)
                }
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
    GlassCard(cornerRadius = 22.dp, accentColor = if (visit.status == "ongoing") StatusAmber else AuroraBlue) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(visit.customerName, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                Text(
                    "${visit.eventType.replaceFirstChar { it.uppercase() }} · ${visit.peopleMetCount} met · ${TimeAndGeoUtils.formatIsoToDisplayTime(visit.checkinTime, timezone)}" +
                        if (visit.checkoutTime != null) " – ${TimeAndGeoUtils.formatIsoToDisplayTime(visit.checkoutTime, timezone)} (${visit.durationMinutes}m)" else " (Ongoing)",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
            StatusPill(
                label = visit.status.replaceFirstChar { it.uppercase() },
                color = if (visit.status == "ongoing") StatusAmber else StatusWorkingGreen
            )
        }
        if (visit.geofenceFlagged) {
            Spacer(Modifier.height(8.dp))
            StatusPill("Out of geofence (${visit.geofenceDistanceMeters?.toInt() ?: 0}m)", StatusDangerRed)
        }
        if (visit.notes.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(visit.notes, style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
        }
        if (resolvedPhoto != null) {
            Spacer(Modifier.height(10.dp))
            AsyncImage(
                model = resolvedPhoto,
                contentDescription = "Visit photo proof for ${visit.customerName}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
        }
        if (visit.approvalStatus == "pending" && onApprove != null && onReject != null) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onApprove,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusWorkingGreen),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Approve")
                }
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Reject", color = StatusDangerRed)
                }
            }
        } else if (visit.approvalStatus != "not-required") {
            Spacer(Modifier.height(8.dp))
            StatusPill(
                label = "Approval: ${visit.approvalStatus}",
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisitCheckInModal(
    customers: List<CustomerDoc>,
    initialCustomer: CustomerDoc? = null,
    geoLat: Double?,
    geoLng: Double?,
    timezone: String,
    photoProofEnabled: Boolean,
    isBusy: Boolean,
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

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Visit Check-In", style = MaterialTheme.typography.headlineMedium)

            OutlinedTextField(
                value = customerName,
                onValueChange = {
                    customerName = it
                    if (initialCustomer?.name != it) selectedCustomerId = null
                },
                label = { Text("Customer / Site Name") },
                placeholder = { Text("Enter name or tap customer below") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("visit_customer_input")
            )

            if (customers.isNotEmpty() && initialCustomer == null) {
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

            Text("Event Type", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VISIT_EVENT_TYPES) { type ->
                    FilterChip(
                        selected = eventType == type,
                        onClick = { eventType = type },
                        label = { Text(type.replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("People Met", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalIconButton(onClick = { if (peopleMet > 0) peopleMet-- }) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease")
                    }
                    Text("$peopleMet", style = TabularMetricStyle.copy(fontSize = 20.sp))
                    FilledTonalIconButton(onClick = { peopleMet++ }) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase")
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Visit Notes (optional)") },
                minLines = 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Request Manager Approval", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = requiresApproval, onCheckedChange = { requiresApproval = it })
            }

            if (photoProofEnabled) {
                PhotoProofPickerCard(
                    label = "Check-In Photo (optional)",
                    photoPath = photoPath,
                    geoTagLat = geoLat,
                    geoTagLng = geoLng,
                    timezone = timezone,
                    onPhotoSelected = { photoPath = it }
                )
            }

            GradientActionButton(
                text = "Start Visit Check-In",
                onClick = {
                    onSubmit(customerName, selectedCustomerId, eventType, peopleMet, notes, requiresApproval, photoPath)
                },
                enabled = customerName.trim().length >= 2 || selectedCustomerId != null,
                loading = isBusy,
                icon = Icons.Filled.AddLocationAlt,
                modifier = Modifier.fillMaxWidth(),
                tag = "submit_visit_checkin_button"
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisitCheckOutModal(
    visit: VisitDoc,
    geoLat: Double?,
    geoLng: Double?,
    timezone: String,
    photoProofEnabled: Boolean,
    isBusy: Boolean,
    onSubmit: (eventType: String, peopleMet: Int, notes: String, photoPath: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var eventType by remember { mutableStateOf(visit.eventType.ifBlank { "visit" }) }
    var peopleMet by remember { mutableIntStateOf(visit.peopleMetCount.coerceAtLeast(1)) }
    var notes by remember { mutableStateOf(visit.notes) }
    var photoPath by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Check Out · ${visit.customerName}", style = MaterialTheme.typography.headlineMedium)

            Text("Event Type", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VISIT_EVENT_TYPES) { type ->
                    FilterChip(
                        selected = eventType == type,
                        onClick = { eventType = type },
                        label = { Text(type.replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("People Met", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalIconButton(onClick = { if (peopleMet > 0) peopleMet-- }) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease")
                    }
                    Text("$peopleMet", style = TabularMetricStyle.copy(fontSize = 20.sp))
                    FilledTonalIconButton(onClick = { peopleMet++ }) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase")
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Visit Outcome & Notes") },
                minLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_notes_input")
            )

            if (photoProofEnabled) {
                PhotoProofPickerCard(
                    label = "Geo-Tagged Photo Proof",
                    photoPath = photoPath,
                    geoTagLat = geoLat,
                    geoTagLng = geoLng,
                    timezone = timezone,
                    onPhotoSelected = { photoPath = it }
                )
            }

            GradientActionButton(
                text = "Complete Check-Out",
                onClick = { onSubmit(eventType, peopleMet, notes, photoPath) },
                loading = isBusy,
                icon = Icons.Filled.CheckCircle,
                colors = listOf(StatusWorkingGreen, AuroraTeal),
                modifier = Modifier.fillMaxWidth(),
                tag = "submit_visit_checkout_button"
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}
