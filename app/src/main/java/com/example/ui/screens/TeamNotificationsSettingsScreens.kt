package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.model.*
import com.example.sync.SyncSummary
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppUiState
import com.example.util.TimeAndGeoUtils
import org.osmdroid.util.GeoPoint

/**
 * 11-manager-team: Strictly gated to Managers & Admins.
 * Features Team Manager header + Manager View badge, 3-column frosted Hero KPI card,
 * Team Members list with circular initials avatars, status pills, and 3 compact
 * telemetry pills (km, last check-in/fix, battery), plus EmployeeDayDetail drill-down.
 */
@Composable
fun TeamScreen(
    dashboard: DashboardResponse?,
    roster: List<TrackingRosterRow>,
    counts: TrackingRosterCounts,
    selectedEmployeeDay: TrackingDayDetailResponse?,
    timezone: String,
    resolvePhotoUrl: (String?) -> String?,
    onSearch: (String) -> Unit,
    onSelectEmployee: (String) -> Unit,
    onCloseEmployee: () -> Unit,
    onApproveVisit: (String, Boolean, String) -> Unit
) {
    val glass = LocalGlassColors.current
    var search by remember { mutableStateOf("") }
    var showFilter by remember { mutableStateOf(false) }

    if (selectedEmployeeDay != null) {
        EmployeeDayDetailScreen(
            detail = selectedEmployeeDay,
            resolvePhotoUrl = resolvePhotoUrl,
            onApprove = { visitId -> onApproveVisit(visitId, true, selectedEmployeeDay.user.id) },
            onReject = { visitId -> onApproveVisit(visitId, false, selectedEmployeeDay.user.id) },
            onBack = onCloseEmployee
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Team Manager", style = MaterialTheme.typography.displayLarge.copy(fontSize = 32.sp), color = glass.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    StatusPill(
                        label = "FieldTrack • Manager View",
                        color = AuroraCyan,
                        icon = Icons.Filled.LocationOn
                    )
                }
                IconButton(
                    onClick = { onSearch(search) },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(glass.glassPill)
                        .border(1.dp, glass.glassBorderTop.copy(alpha = 0.55f), CircleShape)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh team", tint = glass.textPrimary)
                }
            }
        }

        // 3-Column Frosted Hero KPI Card matching 11-manager-team
        item {
            val totalTeam = dashboard?.attendance?.let { it.present + it.absent + it.halfDay + it.leave }
                ?: (counts.present + counts.absent)
            val presentCount = dashboard?.attendance?.present ?: counts.present
            val visitsTotal = dashboard?.visits?.total ?: roster.sumOf { it.checkinCount }
            val teamKm = dashboard?.totalDistanceKm ?: roster.sumOf { it.totalDistanceKm }

            GlassCard(
                elevated = true,
                cornerRadius = 26.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TeamHeroKpi("Total Team", "$totalTeam", glass.textPrimary, Modifier.weight(1f))
                    TeamHeroKpi("Present", "$presentCount", StatusWorkingGreen, Modifier.weight(1f))
                    TeamHeroKpi("Visits", "$visitsTotal", AuroraCyan, Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = glass.glassBorderBottom)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${counts.absent} absent • ${roster.count { it.isLive }} live on route",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary
                    )
                    Text(
                        text = "${String.format("%.1f", teamKm)} km total",
                        style = TabularMetricStyle.copy(fontSize = 14.sp),
                        color = AuroraCyan
                    )
                }
            }
        }

        // Team Members header + Filter pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Team Members", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                StatusPill(
                    label = if (showFilter) "Hide Filter" else "Filter",
                    color = AuroraBlue,
                    icon = Icons.Filled.Tune,
                    modifier = Modifier.clickable { showFilter = !showFilter }
                )
            }
        }

        if (showFilter) {
            item {
                GlassSearchBar(
                    value = search,
                    onValueChange = {
                        search = it
                        onSearch(it)
                    },
                    placeholder = "Search team member...",
                    tag = "team_search_input"
                )
            }
        }

        items(roster, key = { it.userId }) { row ->
            val statusColor = when {
                row.mockLocationCount > 0 || row.locationGapMinutes > 15 -> StatusDangerRed
                row.isLive -> StatusWorkingGreen
                row.isPresent -> AuroraBlue
                else -> StatusNeutralGrey
            }
            val statusLabel = when {
                row.mockLocationCount > 0 -> "Mock Flag"
                row.isLive -> "Working"
                row.isPresent -> "Present"
                else -> row.attendanceStatus.replaceFirstChar { it.uppercase() }
            }

            GlassCard(
                cornerRadius = 24.dp,
                accentColor = statusColor,
                onClick = { onSelectEmployee(row.userId) },
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UserInitialsAvatar(
                        name = row.name,
                        size = 48.dp,
                        colors = listOf(statusColor, AuroraIndigo)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = row.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${row.employeeCode} • ${row.jobTitle.ifBlank { row.role }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusPill(label = statusLabel, color = statusColor)
                }

                Spacer(Modifier.height(12.dp))

                // 3 compact telemetry pills matching 11-manager-team
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryMiniPill(
                        icon = Icons.Filled.Route,
                        text = "${String.format("%.1f", row.totalDistanceKm)} km",
                        tint = AuroraCyan,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMiniPill(
                        icon = Icons.Filled.Schedule,
                        text = TimeAndGeoUtils.formatIsoToDisplayTime(row.lastLocationAt, timezone),
                        tint = AuroraBlue,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMiniPill(
                        icon = Icons.Filled.BatteryStd,
                        text = row.lastBatteryLevel?.let { "$it%" } ?: "--",
                        tint = if ((row.lastBatteryLevel ?: 100) <= 20) StatusDangerRed else StatusWorkingGreen,
                        modifier = Modifier.weight(0.85f)
                    )
                }

                if (row.mockLocationCount > 0 || row.locationGapMinutes > 0) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Alerts: ${row.locationGapMinutes}m gap • ${row.mockLocationCount} mock pts • Tap to review",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusDangerRed
                    )
                }
            }
        }

        if (roster.isEmpty()) {
            item {
                GlassCard(cornerRadius = 24.dp) {
                    Text("No team members found", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text("Tap refresh or adjust your search filter.", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun TeamHeroKpi(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val glass = LocalGlassColors.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = TabularHeroStyle.copy(fontSize = 30.sp, lineHeight = 34.sp), color = color)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
    }
}

@Composable
private fun TelemetryMiniPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(glass.glassInput)
            .border(1.dp, glass.glassBorderTop.copy(alpha = 0.35f), shape)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = glass.textPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmployeeDayDetailScreen(
    detail: TrackingDayDetailResponse,
    resolvePhotoUrl: (String?) -> String?,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalGlassColors.current
    val solidSegs = remember(detail.segments) {
        detail.segments.filter { it.type == "solid" }.map { seg -> seg.points.map { GeoPoint(it.lat, it.lng) } }
    }
    val gapSegs = remember(detail.segments) {
        detail.segments.filter { it.type == "gap" }.map { seg -> seg.points.map { GeoPoint(it.lat, it.lng) } }
    }
    val lastPoint = detail.points.lastOrNull()?.let { it.latitude to it.longitude }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassFloatingHeader(
                title = detail.user.name,
                subtitle = "${detail.user.employeeCode} • ${detail.date}",
                onBack = onBack
            )
        }

        item {
            GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(6.dp), modifier = Modifier.height(250.dp)) {
                OsmRouteMapView(
                    solidSegments = solidSegs,
                    gapSegments = gapSegs,
                    visits = detail.visits,
                    currentLatLng = lastPoint,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(20.dp))
                )
            }
        }

        item {
            GlassCard(elevated = true, cornerRadius = 24.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TeamHeroKpi("Work", TimeAndGeoUtils.formatDurationMinutes(detail.summary.totalWorkMinutes), AuroraBlue, Modifier.weight(1f))
                    TeamHeroKpi("Distance", "${String.format("%.1f", detail.summary.totalDistanceKm)} km", AuroraCyan, Modifier.weight(1f))
                    TeamHeroKpi("Gaps/Mock", "${detail.summary.locationGapMinutes}m/${detail.summary.mockLocationCount}", if (detail.summary.mockLocationCount > 0) StatusDangerRed else StatusWorkingGreen, Modifier.weight(1f))
                }
            }
        }

        if (detail.visits.isNotEmpty()) {
            item { Text("Visits & Approvals", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary) }
            items(detail.visits, key = { it.id }) { visit ->
                VisitTimelineCard(
                    visit = visit,
                    timezone = detail.timezone,
                    resolvePhotoUrl = resolvePhotoUrl,
                    onApprove = { onApprove(visit.id) },
                    onReject = { onReject(visit.id) }
                )
            }
        }

        if (detail.timeline.isNotEmpty()) {
            item { Text("Timeline", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary) }
            items(detail.timeline, key = { it.id }) { entry ->
                val color = when (entry.type) {
                    "in" -> StatusWorkingGreen
                    "gap", "mock" -> StatusDangerRed
                    "waiting" -> StatusAmber
                    "out" -> StatusNeutralGrey
                    else -> AuroraBlue
                }
                TimelineRowCard(
                    title = entry.title,
                    time = TimeAndGeoUtils.formatIsoToDisplayTime(entry.timestamp, detail.timezone),
                    subtitle = entry.subtitle,
                    color = color,
                    icon = Icons.Filled.History
                )
            }
        }
    }
}

/**
 * 09-notifications: Floating frosted pill header with "Mark all read" pill,
 * Today / Earlier grouped sections, glowing blue unread indicator dots, and
 * rounded-square tinted category icon badges.
 */
@Composable
fun NotificationsScreen(
    notifications: List<NotificationDoc>,
    timezone: String,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalGlassColors.current
    val todayKey = remember(timezone) { TimeAndGeoUtils.todayDateKey(timezone) }
    val todayList = remember(notifications, todayKey) {
        notifications.filter { it.createdAt.startsWith(todayKey) }
    }
    val earlierList = remember(notifications, todayKey) {
        notifications.filterNot { it.createdAt.startsWith(todayKey) }
    }
    val unreadToday = todayList.count { !it.isRead }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassFloatingHeader(
                title = "Notifications",
                onBack = onBack,
                backTag = "notifications_back_button",
                trailingContent = {
                    StatusPill(
                        label = "Mark all read",
                        color = AuroraCyan,
                        modifier = Modifier.clickable(onClick = onMarkAllRead)
                    )
                }
            )
        }

        if (todayList.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Today", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                    if (unreadToday > 0) {
                        StatusPill("$unreadToday unread", AuroraBlue)
                    }
                }
            }
            items(todayList, key = { it.id }) { item ->
                NotificationGlassRow(item, timezone) { if (!item.isRead) onMarkRead(item.id) }
            }
        }

        if (earlierList.isNotEmpty()) {
            item {
                Text(
                    text = "Earlier",
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(earlierList, key = { it.id }) { item ->
                NotificationGlassRow(item, timezone) { if (!item.isRead) onMarkRead(item.id) }
            }
        }

        if (notifications.isEmpty()) {
            item {
                GlassCard(cornerRadius = 24.dp) {
                    Text("No notifications yet", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("Attendance, visit approvals, GPS alerts, and task reminders appear here.", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun NotificationGlassRow(
    item: NotificationDoc,
    timezone: String,
    onClick: () -> Unit
) {
    val glass = LocalGlassColors.current
    val (colors, icon, accent) = when {
        item.type.contains("mock") || item.type.contains("gap") || item.type.contains("geofence") ->
            Triple(listOf(StatusDangerRed, Color(0xFFDC2626)), Icons.Filled.Warning, StatusDangerRed)
        item.type.contains("approve") || item.type.contains("leave") ->
            Triple(listOf(StatusEmerald, AuroraTeal), Icons.Filled.CheckCircle, StatusWorkingGreen)
        item.type.contains("task") ->
            Triple(listOf(StatusAmber, Color(0xFFEA580C)), Icons.Filled.TaskAlt, StatusAmber)
        else ->
            Triple(listOf(AuroraBlue, AuroraViolet), Icons.Filled.Notifications, AuroraBlue)
    }

    GlassCard(
        cornerRadius = 24.dp,
        accentColor = if (!item.isRead) accent else null,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box {
                GlassIconBadge(
                    icon = icon,
                    contentDescription = item.title,
                    colors = colors,
                    size = 46.dp,
                    iconSize = 22.dp,
                    cornerRadius = 15.dp
                )
                if (!item.isRead) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(AuroraCyan)
                            .border(1.5.dp, glass.canvas, CircleShape)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary,
                        fontWeight = if (item.isRead) FontWeight.Medium else FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = TimeAndGeoUtils.formatIsoToDisplayTime(item.createdAt, timezone),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(item.body, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
            }
        }
    }
}

/**
 * 10-settings: Top bar with quick theme toggle icon, frosted Profile avatar card,
 * read-only Work & Tracking policy card, grouped Permission Health Checklist card,
 * Appearance Dark Mode pill switch, Backend URL + Sync + Change Password controls,
 * and full-width translucent crimson Log Out button (blocked while clocked IN).
 */
@Composable
fun SettingsProfileScreen(
    uiState: AppUiState,
    isDarkTheme: Boolean,
    baseUrl: String,
    pendingSyncCount: Int,
    isSyncing: Boolean,
    lastSyncSummary: SyncSummary,
    onToggleTheme: (Boolean) -> Unit,
    onUpdateBaseUrl: (String?) -> Unit,
    onTestHealth: () -> Unit,
    onSyncNow: () -> Unit,
    onChangePassword: (String, String, () -> Unit) -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val glass = LocalGlassColors.current
    val user = uiState.user
    val config = uiState.config

    var refreshTick by remember { mutableIntStateOf(0) }
    var showServerDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showOemGuide by remember { mutableStateOf(false) }

    val fineOk = remember(refreshTick) { TimeAndGeoUtils.hasFineLocation(context) }
    val bgOk = remember(refreshTick) { TimeAndGeoUtils.hasBackgroundLocation(context) }
    val notifOk = remember(refreshTick) { TimeAndGeoUtils.hasNotificationsPermission(context) }
    val camOk = remember(refreshTick) { TimeAndGeoUtils.hasCameraPermission(context) }
    val batOk = remember(refreshTick) { TimeAndGeoUtils.isIgnoringBatteryOptimizations(context) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshTick++ }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassFloatingHeader(
                title = "Settings",
                onBack = onBack,
                backTag = "settings_back_button",
                trailingContent = {
                    IconButton(
                        onClick = { onToggleTheme(!isDarkTheme) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                            contentDescription = "Toggle theme",
                            tint = AuroraCyan
                        )
                    }
                }
            )
        }

        // Frosted Profile Card with large circular initials avatar matching 10-settings
        item {
            GlassCard(elevated = true, cornerRadius = 26.dp, contentPadding = PaddingValues(18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    UserInitialsAvatar(name = user?.name ?: "FT", size = 64.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user?.name ?: "Employee", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
                        Text(
                            text = "${user?.jobTitle?.ifBlank { user.role.replaceFirstChar { it.uppercase() } } ?: ""} • ${user?.employeeCode ?: ""}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AuroraCyan,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = uiState.branch?.name ?: "Default Branch",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = glass.glassBorderBottom)
                Spacer(Modifier.height(10.dp))
                InfoRow("Phone", user?.phone ?: "--")
                InfoRow("Email", user?.email ?: "--")
                InfoRow("Device ID", "${uiState.deviceId} (${user?.deviceSetupStatus ?: "--"})")
            }
        }

        // Grouped Permission Health Checklist matching 10-settings
        item {
            GlassCard(cornerRadius = 26.dp, contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Permission Health Checklist", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { refreshTick++ }) { Text("Re-check", color = AuroraCyan) }
                }
                PermissionHealthRow("Location", fineOk) {
                    permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
                PermissionHealthRow("Background Location", bgOk) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        permLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    }
                }
                PermissionHealthRow("Notifications", notifOk) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                PermissionHealthRow("Camera", camOk) {
                    permLauncher.launch(Manifest.permission.CAMERA)
                }
                PermissionHealthRow("Battery Exemption", batOk) {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    runCatching { context.startActivity(intent) }.onFailure {
                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                    refreshTick++
                }
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = { showOemGuide = !showOemGuide }) {
                    Text(
                        if (showOemGuide) "Hide Xiaomi / Oppo / Vivo / Realme Guide" else "Xiaomi / Oppo / Vivo / Realme Background Guide",
                        color = AuroraCyan
                    )
                }
                if (showOemGuide) {
                    OemBatteryGuidanceCard()
                }
            }
        }

        // Read-only Work & Tracking Config from Backend
        item {
            GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(18.dp)) {
                Text("Work & Tracking Policy (Read-Only)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                InfoRow("Attendance Mode", config.attendanceMethod)
                InfoRow("Work Timings", "${config.workStartTime} – ${config.workEndTime} (${uiState.timezone})")
                InfoRow("Route Tracking", if (config.trackingEnabled) "Enabled (${config.trackingStartTime} – ${config.trackingEndTime})" else "Disabled")
                InfoRow("Interval", "${config.trackingIntervalSeconds}s or 50m (5m stationary cap)")
                InfoRow("Offline Tracking", if (config.offlineTrackingAllowed) "Allowed" else "Online Only")
            }
        }

        // Appearance, Backend URL & Sync matching 10-settings
        item {
            GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(if (isDarkTheme) Icons.Filled.DarkMode else Icons.Filled.LightMode, contentDescription = null, tint = AuroraCyan)
                        Column {
                            Text("Dark Mode", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                            Text("Liquid Glass Dark / Light toggle", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                        }
                    }
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_switch")
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = glass.glassBorderBottom)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showServerDialog = true }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Backend Server URL", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text(baseUrl, style = MaterialTheme.typography.bodySmall, color = AuroraCyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = "Edit URL", tint = glass.textSecondary)
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = glass.glassBorderBottom)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Offline Sync ($pendingSyncCount queued)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text(lastSyncSummary.lastMessage ?: "Ready", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    }
                    CompactGradientPillButton(
                        text = if (isSyncing) "Syncing" else "Sync",
                        enabled = !isSyncing,
                        onClick = onSyncNow
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = glass.glassBorderBottom)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showPasswordDialog = true }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Change Password", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = glass.textSecondary)
                }
                Spacer(Modifier.height(6.dp))
                InfoRow("App Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            }
        }

        // Translucent Crimson Glass Log Out Button matching 10-settings (blocked while IN)
        item {
            val isClockedIn = uiState.today?.isActivelyClockedIn == true
            val shape = RoundedCornerShape(24.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(shape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(StatusDangerRed.copy(alpha = 0.28f), Color(0xFF991B1B).copy(alpha = 0.42f))
                        )
                    )
                    .border(1.2.dp, StatusDangerRed.copy(alpha = 0.72f), shape)
                    .clickable(onClick = onLogout)
                    .testTag("logout_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Logout, contentDescription = null, tint = Color(0xFFFCA5A5))
                    Text(
                        text = if (isClockedIn) "Logout Blocked (Clock OUT First)" else "Log Out",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFFEE2E2),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showServerDialog) {
        ServerUrlDialog(
            currentUrl = baseUrl,
            healthStatus = uiState.healthStatusText,
            onSave = { onUpdateBaseUrl(it); showServerDialog = false },
            onTest = onTestHealth,
            onDismiss = { showServerDialog = false }
        )
    }

    if (showPasswordDialog) {
        var current by remember { mutableStateOf("") }
        var newPass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            title = { Text("Change Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = current, onValueChange = { current = it }, label = { Text("Current Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                    OutlinedTextField(value = newPass, onValueChange = { newPass = it }, label = { Text("New Password (min 8 chars)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = { onChangePassword(current, newPass) { showPasswordDialog = false } },
                    enabled = current.isNotBlank() && newPass.length >= 8
                ) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { showPasswordDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val glass = LocalGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
        Text(value, style = MaterialTheme.typography.bodySmall, color = glass.textPrimary, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PermissionHealthRow(label: String, granted: Boolean, onFix: () -> Unit) {
    val glass = LocalGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (granted) StatusWorkingGreen else StatusAmber,
                modifier = Modifier.size(20.dp)
            )
            Text(label, style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
        }
        if (!granted) {
            StatusPill(
                label = "Fix",
                color = StatusAmber,
                modifier = Modifier.clickable(onClick = onFix)
            )
        } else {
            StatusPill(label = "OK", color = StatusWorkingGreen)
        }
    }
}
