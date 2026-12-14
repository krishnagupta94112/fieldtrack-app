package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("My Team", style = MaterialTheme.typography.headlineLarge, color = glass.textPrimary)
                    Text("${counts.present} present · ${counts.absent} absent today", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
                IconButton(onClick = { onSearch(search) }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh team", tint = glass.textPrimary)
                }
            }
        }

        dashboard?.let { dash ->
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricGlassTile("Present", "${dash.attendance.present}", Icons.Filled.Groups, StatusWorkingGreen, Modifier.weight(1f))
                    MetricGlassTile("Visits", "${dash.visits.total}", Icons.Filled.Storefront, AuroraViolet, Modifier.weight(1f))
                    MetricGlassTile("Team KM", String.format("%.1f", dash.totalDistanceKm), Icons.Filled.Route, AuroraCyan, Modifier.weight(1f))
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = {
                    search = it
                    onSearch(it)
                },
                placeholder = { Text("Search team member...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("team_search_input")
            )
        }

        items(roster, key = { it.userId }) { row ->
            val statusColor = when {
                row.mockLocationCount > 0 || row.locationGapMinutes > 15 -> StatusDangerRed
                row.isLive -> StatusWorkingGreen
                row.isPresent -> AuroraBlue
                else -> StatusNeutralGrey
            }
            GlassCard(
                cornerRadius = 22.dp,
                accentColor = statusColor,
                onClick = { onSelectEmployee(row.userId) }
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(row.name, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                        Text("${row.employeeCode} · ${row.jobTitle.ifBlank { row.role }}", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    }
                    StatusPill(
                        label = when {
                            row.isLive -> "LIVE"
                            row.isPresent -> "PRESENT"
                            else -> row.attendanceStatus.uppercase()
                        },
                        color = statusColor
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Dist: ${String.format("%.1f", row.totalDistanceKm)} km",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuroraCyan
                    )
                    Text(
                        "Visits: ${row.checkinCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuroraViolet
                    )
                    Text(
                        "Last: ${TimeAndGeoUtils.formatIsoToDisplayTime(row.lastLocationAt, timezone)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary
                    )
                    Text(
                        "Bat: ${row.lastBatteryLevel?.let { "$it%" } ?: "--"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if ((row.lastBatteryLevel ?: 100) <= 20) StatusDangerRed else StatusWorkingGreen
                    )
                }
                if (row.mockLocationCount > 0 || row.locationGapMinutes > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Alerts: ${row.locationGapMinutes}m gap · ${row.mockLocationCount} mock pts",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusDangerRed
                    )
                }
            }
        }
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
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = glass.textPrimary) }
                Column {
                    Text(detail.user.name, style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
                    Text("${detail.user.employeeCode} · ${detail.date}", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
            }
        }

        item {
            GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(6.dp), modifier = Modifier.height(260.dp)) {
                OsmRouteMapView(
                    solidSegments = solidSegs,
                    gapSegments = gapSegs,
                    visits = detail.visits,
                    currentLatLng = lastPoint,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                )
            }
        }

        item {
            GlassCard(elevated = true) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Work", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                        Text(TimeAndGeoUtils.formatDurationMinutes(detail.summary.totalWorkMinutes), style = TabularMetricStyle.copy(fontSize = 18.sp), color = AuroraBlue)
                    }
                    Column {
                        Text("Distance", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                        Text("${String.format("%.2f", detail.summary.totalDistanceKm)} km", style = TabularMetricStyle.copy(fontSize = 18.sp), color = AuroraCyan)
                    }
                    Column {
                        Text("Gaps / Mock", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                        Text("${detail.summary.locationGapMinutes}m / ${detail.summary.mockLocationCount}", style = TabularMetricStyle.copy(fontSize = 18.sp), color = if (detail.summary.mockLocationCount > 0) StatusDangerRed else StatusWorkingGreen)
                    }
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
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = glass.textPrimary) }
                    Text("Notifications", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
                }
                TextButton(onClick = onMarkAllRead) { Text("Mark All Read", color = AuroraBlue) }
            }
        }

        items(notifications, key = { it.id }) { item ->
            val accent = when {
                item.type.contains("mock") || item.type.contains("gap") || item.type.contains("geofence") -> StatusDangerRed
                !item.isRead -> AuroraBlue
                else -> StatusNeutralGrey
            }
            GlassCard(
                cornerRadius = 20.dp,
                accentColor = if (!item.isRead) accent else null,
                onClick = { if (!item.isRead) onMarkRead(item.id) }
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, fontWeight = if (item.isRead) FontWeight.Normal else FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(TimeAndGeoUtils.formatIsoToDisplayTime(item.createdAt, timezone), style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                }
                Spacer(Modifier.height(4.dp))
                Text(item.body, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
            }
        }

        if (notifications.isEmpty()) {
            item {
                GlassCard {
                    Text("No notifications yet", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text("Attendance, visit approvals, GPS alerts, and tasks will appear here.", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
            }
        }
    }
}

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
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = glass.textPrimary) }
                Text("Settings & Profile", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
            }
        }

        // Profile Details
        item {
            GlassCard(elevated = true) {
                Text(user?.name ?: "Employee", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
                Text("${user?.employeeCode ?: ""} · ${user?.jobTitle?.ifBlank { user.role } ?: ""}", style = MaterialTheme.typography.bodyMedium, color = AuroraCyan)
                Spacer(Modifier.height(10.dp))
                InfoRow("Phone", user?.phone ?: "--")
                InfoRow("Email", user?.email ?: "--")
                InfoRow("Role", user?.role?.uppercase() ?: "--")
                InfoRow("Branch", uiState.branch?.name ?: "Default")
                InfoRow("Device ID", "${uiState.deviceId} (${user?.deviceSetupStatus ?: "--"})")
            }
        }

        // Read-only Work & Tracking Config from Backend
        item {
            GlassCard {
                Text("Work & Tracking Policy (Read-Only)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Spacer(Modifier.height(8.dp))
                InfoRow("Attendance Mode", config.attendanceMethod)
                InfoRow("Work Timings", "${config.workStartTime} – ${config.workEndTime} (${uiState.timezone})")
                InfoRow("Route Tracking", if (config.trackingEnabled) "Enabled (${config.trackingStartTime} – ${config.trackingEndTime})" else "Disabled")
                InfoRow("Interval", "${config.trackingIntervalSeconds}s or 50m (5m stationary cap)")
                InfoRow("Offline Tracking", if (config.offlineTrackingAllowed) "Allowed" else "Online Only")
            }
        }

        // Permission Health Checklist
        item {
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Permission Health", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    TextButton(onClick = { refreshTick++ }) { Text("Re-check") }
                }
                PermissionHealthRow("Fine Location", fineOk) {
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
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { showOemGuide = !showOemGuide }) {
                    Text(if (showOemGuide) "Hide Xiaomi/Oppo/Vivo/Realme Guide" else "Xiaomi/Oppo/Vivo/Realme Background Guide")
                }
                if (showOemGuide) {
                    OemBatteryGuidanceCard()
                }
            }
        }

        // Appearance, Server URL & Sync
        item {
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Dark Liquid Glass Theme", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text("Switch between Dark default and Light mode", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    }
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_switch")
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = glass.glassBorderBottom)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Server URL", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text(baseUrl, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    }
                    TextButton(onClick = { showServerDialog = true }) { Text("Edit") }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = glass.glassBorderBottom)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Offline Sync ($pendingSyncCount pending)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text(lastSyncSummary.lastMessage ?: "Ready", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    }
                    FilledTonalButton(onClick = onSyncNow, enabled = !isSyncing) {
                        Text(if (isSyncing) "Syncing..." else "Sync Now")
                    }
                }
            }
        }

        // Security, Version & Logout
        item {
            GlassCard {
                InfoRow("App Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showPasswordDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Change Password")
                }
                Spacer(Modifier.height(10.dp))
                val isClockedIn = uiState.today?.isActivelyClockedIn == true
                Button(
                    onClick = onLogout,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDangerRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("logout_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(if (isClockedIn) "Logout Blocked (Clock OUT First)" else "Log Out", fontWeight = FontWeight.Bold)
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
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (granted) StatusWorkingGreen else StatusAmber,
                modifier = Modifier.size(18.dp)
            )
            Text(label, style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
        }
        if (!granted) {
            TextButton(onClick = onFix) { Text("Fix", color = AuroraBlue) }
        } else {
            Text("OK", style = MaterialTheme.typography.labelMedium, color = StatusWorkingGreen)
        }
    }
}
