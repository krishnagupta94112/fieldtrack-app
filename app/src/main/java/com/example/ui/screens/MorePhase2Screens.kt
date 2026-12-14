package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.QueuedEventEntity
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.TimeAndGeoUtils
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class MoreSubScreen {
    HUB, LEAVE, REIMBURSEMENT, FORMS, NOTIFICATIONS, SETTINGS
}

/**
 * 16-more: Floating frosted FieldTrack top pill, Profile Summary glass card,
 * spaced uppercase M O R E title, 2x3 Frosted Square Glass Grid Tiles
 * (Leave, Reimbursement, Forms, Notifications with unread badge, Settings, My Day),
 * and honest Offline Queue card below when queued items exist.
 */
@Composable
fun MoreHubScreen(
    unreadNotifications: Int,
    pendingEvents: List<QueuedEventEntity>,
    pendingPointsCount: Int,
    onNavigate: (MoreSubScreen) -> Unit,
    onSyncNow: () -> Unit,
    userName: String = "Field Executive",
    userSubtitle: String = "FieldTrack Member",
    onOpenMyDay: () -> Unit = {}
) {
    val glass = LocalGlassColors.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassFloatingHeader(
                title = "FieldTrack",
                leadingContent = { FieldTrackBrandEmblem(size = 32.dp) },
                trailingContent = {
                    IconButton(
                        onClick = onSyncNow,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Filled.Sync, contentDescription = "Sync now", tint = glass.textPrimary)
                    }
                    Box {
                        IconButton(
                            onClick = { onNavigate(MoreSubScreen.NOTIFICATIONS) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = "Notifications", tint = glass.textPrimary)
                        }
                        if (unreadNotifications > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 8.dp, end = 8.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(StatusDangerRed)
                            )
                        }
                    }
                }
            )
        }

        // Frosted Profile Summary Card (tap to open Settings)
        item {
            GlassCard(
                elevated = true,
                cornerRadius = 24.dp,
                onClick = { onNavigate(MoreSubScreen.SETTINGS) },
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    UserInitialsAvatar(name = userName, size = 54.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(userName, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(userSubtitle, style = MaterialTheme.typography.bodySmall, color = AuroraCyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = "Open settings", tint = glass.textSecondary)
                }
            }
        }

        item {
            Text(
                text = "M O R E",
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 4.sp),
                color = glass.textSecondary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }

        // 2x3 Frosted Square Glass Grid matching 16-more
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MoreSquareGlassTile(
                        title = "Leave",
                        subtitle = "Balances & apply",
                        icon = Icons.Filled.EventBusy,
                        colors = listOf(AuroraBlue, AuroraViolet),
                        tag = "more_leave_btn",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(MoreSubScreen.LEAVE) }
                    )
                    MoreSquareGlassTile(
                        title = "Reimbursement",
                        subtitle = "KM claims & bills",
                        icon = Icons.Filled.ReceiptLong,
                        colors = listOf(AuroraTeal, AuroraBlue),
                        tag = "more_reimbursement_btn",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(MoreSubScreen.REIMBURSEMENT) }
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MoreSquareGlassTile(
                        title = "Forms",
                        subtitle = "Field checklists",
                        icon = Icons.Filled.Assignment,
                        colors = listOf(AuroraCyan, AuroraIndigo),
                        tag = "more_forms_btn",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(MoreSubScreen.FORMS) }
                    )
                    MoreSquareGlassTile(
                        title = "Notifications",
                        subtitle = if (unreadNotifications > 0) "$unreadNotifications unread" else "All caught up",
                        icon = Icons.Filled.NotificationsActive,
                        colors = listOf(AuroraIndigo, AuroraPurple),
                        badgeCount = unreadNotifications,
                        tag = "more_notifications_btn",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(MoreSubScreen.NOTIFICATIONS) }
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MoreSquareGlassTile(
                        title = "Settings",
                        subtitle = "Profile & device",
                        icon = Icons.Filled.Settings,
                        colors = listOf(Color(0xFF64748B), AuroraBlue),
                        tag = "more_settings_btn",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(MoreSubScreen.SETTINGS) }
                    )
                    MoreSquareGlassTile(
                        title = "My Day",
                        subtitle = "Route & timeline",
                        icon = Icons.Filled.Timeline,
                        colors = listOf(AuroraBlue, AuroraTeal),
                        tag = "more_myday_btn",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenMyDay
                    )
                }
            }
        }

        // Honest Offline Queue Card (never calls queued items "submitted")
        if (pendingEvents.isNotEmpty() || pendingPointsCount > 0) {
            item {
                GlassCard(cornerRadius = 24.dp, accentColor = StatusAmber, contentPadding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.CloudQueue, contentDescription = null, tint = StatusAmber)
                            Text("Queued — Not Yet Submitted", style = MaterialTheme.typography.titleMedium, color = StatusAmber, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = onSyncNow) { Text("Retry Sync", color = AuroraCyan) }
                    }
                    if (pendingPointsCount > 0) {
                        Text("• $pendingPointsCount GPS route point(s) queued offline", style = MaterialTheme.typography.bodySmall, color = glass.textPrimary)
                    }
                    pendingEvents.forEach { ev ->
                        Text(
                            "• ${ev.title} (${ev.syncStatus}${ev.lastError?.let { ": $it" } ?: ""})",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ev.syncStatus == QueuedEventEntity.STATUS_FAILED) StatusDangerRed else glass.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreSquareGlassTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    colors: List<Color>,
    tag: String,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    onClick: () -> Unit
) {
    val glass = LocalGlassColors.current
    GlassCard(
        modifier = modifier
            .height(144.dp)
            .testTag(tag),
        cornerRadius = 26.dp,
        onClick = onClick,
        contentPadding = PaddingValues(16.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(StatusDangerRed)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badgeCount.coerceAtMost(99).toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                GlassIconBadge(
                    icon = icon,
                    contentDescription = title,
                    colors = colors,
                    size = 54.dp,
                    iconSize = 26.dp,
                    cornerRadius = 18.dp
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 06-leave: Floating frosted Leave header, 3-column tall frosted balance cards
 * with glowing circular icons and big tabular numbers, full-width "+ Apply Leave"
 * gradient CTA, and My Requests cards with semantic status pills & cancel action.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveScreen(
    balances: List<LeaveBalanceDoc>,
    leaveTypes: List<LeaveTypeDoc>,
    requests: List<LeaveRequestDoc>,
    timezone: String,
    geoLat: Double?,
    geoLng: Double?,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onApply: (String, String, String, String, String, String, String, String, String?, () -> Unit) -> Unit,
    onCancel: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalGlassColors.current
    var showApplySheet by remember { mutableStateOf(false) }

    val balanceStyles = remember {
        listOf(
            Triple(Icons.Filled.BeachAccess, AuroraBlue, listOf(AuroraCyan, AuroraBlue)),
            Triple(Icons.Filled.LocalHospital, StatusAmber, listOf(StatusAmber, Color(0xFFEA580C))),
            Triple(Icons.Filled.Layers, StatusWorkingGreen, listOf(StatusWorkingGreen, AuroraTeal))
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassFloatingHeader(
                title = "Leave",
                onBack = onBack,
                backTag = "leave_back_button",
                trailingContent = {
                    IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = "Refresh leave", tint = glass.textPrimary)
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "FieldTrack • Field Force",
                style = MaterialTheme.typography.labelMedium,
                color = AuroraCyan,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Tall Frosted Balance Cards matching 06-leave
        if (balances.isNotEmpty()) {
            item {
                if (balances.size <= 3) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        balances.forEachIndexed { idx, bal ->
                            val (icon, accent, _) = balanceStyles[idx % balanceStyles.size]
                            LeaveBalanceTallCard(bal, icon, accent, Modifier.weight(1f))
                        }
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(balances.size) { idx ->
                            val bal = balances[idx]
                            val (icon, accent, _) = balanceStyles[idx % balanceStyles.size]
                            LeaveBalanceTallCard(bal, icon, accent, Modifier.width(126.dp))
                        }
                    }
                }
            }
        }

        // Full-width glowing "+ Apply Leave" gradient button matching 06-leave
        item {
            GradientActionButton(
                text = "Apply Leave",
                onClick = { showApplySheet = true },
                icon = Icons.Filled.Add,
                colors = listOf(AuroraBlue, AuroraIndigo, AuroraViolet),
                modifier = Modifier.fillMaxWidth(),
                tag = "apply_leave_fab"
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("My Requests", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
                Text("${requests.size} total", style = MaterialTheme.typography.labelMedium, color = AuroraCyan)
            }
        }

        items(requests, key = { it.id }) { req ->
            val (color, icon) = when (req.status) {
                "approved" -> StatusWorkingGreen to Icons.Filled.CheckCircle
                "rejected" -> StatusDangerRed to Icons.Filled.Cancel
                "cancelled" -> StatusNeutralGrey to Icons.Filled.Block
                else -> StatusAmber to Icons.Filled.Schedule
            }
            GlassCard(cornerRadius = 24.dp, accentColor = color, contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(color.copy(alpha = 0.22f))
                            .border(1.dp, color.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${req.leaveTypeName ?: req.kind.replaceFirstChar { it.uppercase() }} — ${req.daysCount}d",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${req.fromDate} → ${req.toDate} • ${req.kind}",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                    StatusPill(
                        label = req.status.replaceFirstChar { it.uppercase() },
                        color = color,
                        icon = icon
                    )
                }
                if (req.reason.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(req.reason, style = MaterialTheme.typography.bodySmall, color = glass.textPrimary)
                }
                if (req.decisionNote.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Note: ${req.decisionNote}", style = MaterialTheme.typography.labelMedium, color = color)
                }
                if (req.status == "pending") {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onCancel(req.id) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Cancel Pending Request", color = StatusDangerRed, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (requests.isEmpty()) {
            item {
                GlassCard(cornerRadius = 24.dp) {
                    Text("No leave requests yet", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text("Tap Apply Leave above to submit a leave or permission request.", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
            }
        }
    }

    if (showApplySheet) {
        val todayKey = remember(timezone) { TimeAndGeoUtils.todayDateKey(timezone) }
        var kind by remember { mutableStateOf("leave") }
        var selectedTypeId by remember { mutableStateOf(leaveTypes.firstOrNull()?.id ?: balances.firstOrNull()?.leaveTypeId ?: "") }
        var fromDate by remember { mutableStateOf(todayKey) }
        var toDate by remember { mutableStateOf(todayKey) }
        var halfDay by remember { mutableStateOf("none") }
        var permFrom by remember { mutableStateOf("15:00") }
        var permTo by remember { mutableStateOf("17:00") }
        var reason by remember { mutableStateOf("") }
        var attachmentPath by remember { mutableStateOf<String?>(null) }

        val selectedType = leaveTypes.firstOrNull { it.id == selectedTypeId }

        ModalBottomSheet(onDismissRequest = { showApplySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Apply Leave / Permission", style = MaterialTheme.typography.headlineMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = kind == "leave", onClick = { kind = "leave" }, label = { Text("Leave") })
                    FilterChip(selected = kind == "permission", onClick = { kind = "permission" }, label = { Text("Permission") })
                }
                if (leaveTypes.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(leaveTypes) { lt ->
                            FilterChip(selected = selectedTypeId == lt.id, onClick = { selectedTypeId = lt.id }, label = { Text("${lt.code} • ${lt.name}") })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = fromDate, onValueChange = { fromDate = it }, label = { Text("From (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = toDate, onValueChange = { toDate = it }, label = { Text("To (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                if (kind == "leave") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("none", "first", "second").forEach { hd ->
                            FilterChip(selected = halfDay == hd, onClick = { halfDay = hd }, label = { Text("Half: $hd") })
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = permFrom, onValueChange = { permFrom = it }, label = { Text("From HH:mm") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = permTo, onValueChange = { permTo = it }, label = { Text("To HH:mm") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason (min 3 chars)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                PhotoProofPickerCard(
                    label = if (selectedType?.attachmentRequired == true) "Supporting Attachment (Required)" else "Attachment (optional)",
                    photoPath = attachmentPath,
                    geoTagLat = geoLat,
                    geoTagLng = geoLng,
                    timezone = timezone,
                    allowPdf = true,
                    onPhotoSelected = { attachmentPath = it }
                )
                val attachmentOk = selectedType?.attachmentRequired != true || !attachmentPath.isNullOrBlank()
                GradientActionButton(
                    text = "Submit Request",
                    onClick = {
                        onApply(selectedTypeId, kind, fromDate.trim(), toDate.trim(), halfDay, permFrom, permTo, reason, attachmentPath) {
                            showApplySheet = false
                        }
                    },
                    enabled = selectedTypeId.isNotBlank() && reason.trim().length >= 3 && attachmentOk,
                    loading = isBusy,
                    icon = Icons.AutoMirrored.Filled.Send,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun LeaveBalanceTallCard(
    bal: LeaveBalanceDoc,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassColors.current
    GlassCard(
        modifier = modifier,
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.24f))
                    .border(1.dp, accent.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = bal.leaveTypeName, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = bal.leaveTypeName.ifBlank { bal.leaveTypeCode },
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (bal.available == bal.available.toInt().toDouble()) {
                    String.format("%02d", bal.available.toInt())
                } else {
                    String.format("%.1f", bal.available)
                },
                style = TabularHeroStyle.copy(fontSize = 36.sp, lineHeight = 40.sp),
                color = glass.textPrimary
            )
            Text(
                text = "Days available",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary,
                maxLines = 1
            )
        }
    }
}

/**
 * 07-reimbursement: Floating KM Claim header, inline Vehicle Type Bike/Car glowing tiles,
 * Claimed vs Tracked KM frosted comparison card, giant Calculated Amount + dashed Receipt Photo
 * upload card + Submit Claim CTA, followed by Past Claims frosted rows.
 */
@Composable
fun ReimbursementScreen(
    rates: ReimbursementSettingsDoc?,
    claims: List<ReimbursementClaimDoc>,
    today: TodayResponse?,
    timezone: String,
    geoLat: Double?,
    geoLng: Double?,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onSubmitClaim: (String, String?, String, Double, Double, String, String, String, String?, String?, () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalGlassColors.current
    val currency = rates?.currency ?: "INR"
    val currencySymbol = if (currency.equals("INR", ignoreCase = true)) "₹" else "$currency "
    val todayKey = remember(timezone) { TimeAndGeoUtils.todayDateKey(timezone) }

    var type by remember { mutableStateOf("travel") }
    var vehicle by remember { mutableStateOf("bike") }
    var date by remember { mutableStateOf(todayKey) }
    var kmText by remember(today?.totalDistanceKm) {
        mutableStateOf(if ((today?.totalDistanceKm ?: 0.0) > 0.0) String.format("%.1f", today!!.totalDistanceKm) else "")
    }
    var amountText by remember { mutableStateOf("") }
    var fromPlace by remember { mutableStateOf("") }
    var toPlace by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var receiptPath by remember { mutableStateOf<String?>(null) }
    var showExtraDetails by remember { mutableStateOf(false) }

    val claimedKm = kmText.toDoubleOrNull() ?: 0.0
    val trackedKm = today?.totalDistanceKm ?: 0.0
    val perKmRate = rates?.perKmRateByVehicle?.rateFor(vehicle) ?: 0.0
    val calculatedAmount = if (type == "travel") claimedKm * perKmRate else (amountText.toDoubleOrNull() ?: 0.0)
    val kmDelta = claimedKm - trackedKm
    val willFlag = type == "travel" && claimedKm > 0.0 && (trackedKm == 0.0 || claimedKm > trackedKm * 1.2)
    val receiptRequired = rates?.receiptRequired == true
    val receiptSatisfied = !receiptRequired || !receiptPath.isNullOrBlank()
    val validAmt = if (type == "travel") claimedKm > 0.0 else (amountText.toDoubleOrNull() ?: 0.0) > 0.0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassFloatingHeader(
                title = "KM Claim",
                onBack = onBack,
                backTag = "reimbursement_back_button",
                trailingContent = {
                    IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh claims", tint = glass.textPrimary)
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "✦ FieldTrack • Field-Force",
                style = MaterialTheme.typography.labelMedium,
                color = AuroraCyan,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Claim Category Switcher (defaults to Travel KM matching 07-reimbursement)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("travel" to "KM Travel", "food" to "Food", "stay" to "Stay", "other" to "Other")) { (key, label) ->
                    FilterChip(
                        selected = type == key,
                        onClick = { type = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (type == "travel") {
            // Card 1: Vehicle Type (Large Bike / Car tiles + Bus/Train/Flight chips) matching 07-reimbursement
            item {
                GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                    StatusPill("Vehicle Type", AuroraBlue)
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        VehicleTile(
                            label = "Bike",
                            icon = Icons.Filled.TwoWheeler,
                            selected = vehicle == "bike",
                            onClick = { vehicle = "bike" },
                            modifier = Modifier.weight(1f)
                        )
                        VehicleTile(
                            label = "Car",
                            icon = Icons.Filled.DirectionsCar,
                            selected = vehicle == "car",
                            onClick = { vehicle = "car" },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("bus", "train", "flight").forEach { v ->
                            FilterChip(
                                selected = vehicle == v,
                                onClick = { vehicle = v },
                                label = { Text(v.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }
            }

            // Card 2: Claimed vs Tracked KM matching 07-reimbursement
            item {
                GlassCard(
                    cornerRadius = 24.dp,
                    accentColor = if (willFlag) StatusAmber else AuroraCyan,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    StatusPill("Claimed vs Tracked KM", if (willFlag) StatusAmber else AuroraCyan)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Claimed KM", style = MaterialTheme.typography.labelMedium, color = glass.textSecondary)
                            Spacer(Modifier.height(4.dp))
                            OutlinedTextField(
                                value = kmText,
                                onValueChange = { kmText = it },
                                placeholder = { Text("0.0") },
                                suffix = { Text("km", color = glass.textSecondary) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = glassOutlinedFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("claim_km_input")
                            )
                        }
                        Column(modifier = Modifier.weight(0.9f), horizontalAlignment = Alignment.Start) {
                            Text("Tracked KM", style = MaterialTheme.typography.labelMedium, color = glass.textSecondary)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${String.format("%.1f", trackedKm)} km",
                                style = TabularMetricStyle.copy(fontSize = 22.sp),
                                color = glass.textPrimary
                            )
                            Text("Auto-tracked GPS", style = MaterialTheme.typography.labelSmall, color = AuroraCyan)
                        }
                    }

                    if (claimedKm > 0.0 && kmDelta > 0.05) {
                        Spacer(Modifier.height(10.dp))
                        StatusPill(
                            label = if (willFlag) {
                                "+${String.format("%.1f", kmDelta)} km • Exceeds 120% tracked"
                            } else {
                                "+${String.format("%.1f", kmDelta)} km adjustment"
                            },
                            color = if (willFlag) StatusDangerRed else StatusAmber,
                            icon = Icons.Filled.Warning
                        )
                    }
                }
            }
        } else {
            item {
                GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(16.dp)) {
                    Text("Expense Amount ($currency)", style = MaterialTheme.typography.labelLarge, color = glass.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        placeholder = { Text("0.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = glassOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Card 3: Calculated Amount + Receipt Photo + Submit Claim CTA matching 07-reimbursement
        item {
            GlassCard(
                elevated = true,
                cornerRadius = 26.dp,
                accentColor = AuroraIndigo,
                contentPadding = PaddingValues(18.dp)
            ) {
                StatusPill("Calculated Amount", AuroraViolet)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "$currencySymbol${String.format("%.2f", calculatedAmount)}",
                    style = TabularHeroStyle.copy(fontSize = 42.sp, lineHeight = 46.sp),
                    color = AuroraCyan
                )
                Text(
                    text = if (type == "travel") {
                        "${String.format("%.1f", claimedKm)} km × $currencySymbol${String.format("%.2f", perKmRate)}/km server rate"
                    } else {
                        "Submitted for manager review"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )

                Spacer(Modifier.height(10.dp))
                TextButton(
                    onClick = { showExtraDetails = !showExtraDetails },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        if (showExtraDetails) "Hide Date, Route & Description" else "+ Add Date, From/To & Description",
                        color = AuroraCyan
                    )
                }

                if (showExtraDetails) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = fromPlace, onValueChange = { fromPlace = it }, label = { Text("From") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.weight(1f))
                            OutlinedTextField(value = toPlace, onValueChange = { toPlace = it }, label = { Text("To") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(10.dp))
                }

                Spacer(Modifier.height(10.dp))
                PhotoProofPickerCard(
                    label = if (receiptRequired) "* Receipt Photo (Required)" else "Receipt Photo (Optional)",
                    photoPath = receiptPath,
                    geoTagLat = geoLat,
                    geoTagLng = geoLng,
                    timezone = timezone,
                    allowPdf = true,
                    onPhotoSelected = { receiptPath = it }
                )

                Spacer(Modifier.height(16.dp))

                GradientActionButton(
                    text = "Submit Claim",
                    onClick = {
                        onSubmitClaim(
                            type,
                            if (type == "travel") vehicle else null,
                            date.trim(),
                            if (type == "travel") claimedKm else 0.0,
                            if (type == "travel") 0.0 else (amountText.toDoubleOrNull() ?: 0.0),
                            fromPlace,
                            toPlace,
                            description,
                            today?.attendanceDay?.id?.takeIf { date.trim() == todayKey },
                            receiptPath
                        ) {
                            receiptPath = null
                            description = ""
                        }
                    },
                    enabled = validAmt && receiptSatisfied,
                    loading = isBusy,
                    colors = listOf(AuroraBlue, AuroraIndigo, AuroraViolet),
                    modifier = Modifier.fillMaxWidth(),
                    tag = "new_claim_fab"
                )
            }
        }

        // Past Claims section matching bottom of 07-reimbursement
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.History, contentDescription = null, tint = glass.textPrimary)
                Text("Past Claims", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
            }
        }

        items(claims, key = { it.id }) { claim ->
            val (color, icon) = when (claim.status) {
                "approved", "paid" -> StatusWorkingGreen to Icons.Filled.CheckCircle
                "rejected" -> StatusDangerRed to Icons.Filled.Cancel
                else -> StatusAmber to Icons.Filled.HourglassBottom
            }
            GlassCard(cornerRadius = 22.dp, accentColor = color, contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(color.copy(alpha = 0.22f))
                            .border(1.dp, color.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${claim.type.replaceFirstChar { it.uppercase() }} • ${claim.status.replaceFirstChar { it.uppercase() }}",
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = buildString {
                                append(claim.date)
                                if (claim.distanceKm > 0.0) append(" • ${String.format("%.1f", claim.distanceKm)} km")
                                claim.vehicleType?.takeIf { it.isNotBlank() }?.let { append(" • ${it.replaceFirstChar { c -> c.uppercase() }}") }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        if (claim.exceedsTrackedFlag) {
                            Text("Flagged: exceeds tracked KM", style = MaterialTheme.typography.labelSmall, color = StatusDangerRed)
                        }
                    }
                    Text(
                        text = "$currencySymbol${String.format("%.0f", claim.amount)}",
                        style = TabularMetricStyle.copy(fontSize = 20.sp),
                        color = color
                    )
                }
            }
        }

        if (claims.isEmpty()) {
            item {
                GlassCard(cornerRadius = 22.dp) {
                    Text("No past claims yet", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text("Your submitted reimbursement claims will appear here with server approval status.", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun VehicleTile(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .height(84.dp)
            .clip(shape)
            .background(
                if (selected) Brush.linearGradient(listOf(AuroraBlue, AuroraViolet))
                else Brush.verticalGradient(listOf(glass.glassInput, glass.glassFillBottom))
            )
            .border(
                width = if (selected) 1.4.dp else 1.dp,
                color = if (selected) Color.White.copy(alpha = 0.65f) else glass.glassBorderTop.copy(alpha = 0.35f),
                shape = shape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = label, tint = if (selected) Color.White else glass.textSecondary, modifier = Modifier.size(28.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) Color.White else glass.textSecondary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * 08-forms: Floating frosted pill header, centered bold FORMS title,
 * horizontal square frosted form template tiles, and inline frosted dynamic form
 * supporting all 10 field types (text, number, date, dropdown, radio, checkbox,
 * rating stars, signature pad, photo proof, GPS location) + My Submissions view.
 */
@Composable
fun FormsScreen(
    forms: List<FormTemplateDoc>,
    submissions: List<FormSubmissionDoc>,
    timezone: String,
    geoLat: Double?,
    geoLng: Double?,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onSubmitForm: (FormTemplateDoc, String, Map<String, String>, (List<String>) -> Unit, () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalGlassColors.current
    var showSubmissions by remember { mutableStateOf(false) }
    var selectedFormId by remember(forms) { mutableStateOf(forms.firstOrNull()?.id) }
    val selectedForm = forms.firstOrNull { it.id == selectedFormId } ?: forms.firstOrNull()

    val formIcons = remember {
        listOf(Icons.Filled.AssignmentTurnedIn, Icons.Filled.Inventory2, Icons.Filled.VerifiedUser, Icons.Filled.FactCheck)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlassFloatingHeader(
            title = "FieldTrack",
            onBack = onBack,
            backTag = "forms_back_button",
            trailingContent = {
                TextButton(onClick = { showSubmissions = !showSubmissions }) {
                    Text(
                        if (showSubmissions) "Fill Forms" else "History (${submissions.size})",
                        color = AuroraCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onRefresh, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh forms", tint = glass.textPrimary)
                }
            }
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("FORMS", style = MaterialTheme.typography.displayLarge, color = glass.textPrimary)
            Text(
                text = if (showSubmissions) "Your submitted field reports" else "Select and complete field reports",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
        }

        if (showSubmissions) {
            if (submissions.isEmpty()) {
                GlassCard(cornerRadius = 24.dp) {
                    Text("No submissions yet", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text("Completed field reports will appear here.", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
            } else {
                submissions.forEach { sub ->
                    GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(sub.formName ?: "Field Report", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, fontWeight = FontWeight.Bold)
                            StatusPill("Submitted", StatusWorkingGreen)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Submitted ${TimeAndGeoUtils.formatIsoToDisplayTime(sub.submittedAt, timezone)}", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                        Spacer(Modifier.height(8.dp))
                        sub.answers.entries.take(6).forEach { (k, v) ->
                            Text("$k: ${v ?: ""}", style = MaterialTheme.typography.bodySmall, color = glass.textPrimary)
                        }
                    }
                }
            }
        } else {
            if (forms.isEmpty()) {
                GlassCard(cornerRadius = 24.dp) {
                    Text("No assigned forms", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text("Forms assigned by your administrator will appear here.", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
            } else {
                // Horizontal square template selector tiles matching 08-forms
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(forms.size) { idx ->
                        val form = forms[idx]
                        val isSelected = form.id == selectedForm?.id
                        val shape = RoundedCornerShape(22.dp)
                        Box(
                            modifier = Modifier
                                .width(118.dp)
                                .height(112.dp)
                                .shadow(if (isSelected) 14.dp else 4.dp, shape, spotColor = AuroraBlue.copy(alpha = 0.45f))
                                .clip(shape)
                                .background(
                                    if (isSelected) Brush.linearGradient(listOf(AuroraBlue.copy(alpha = 0.45f), AuroraViolet.copy(alpha = 0.45f)))
                                    else Brush.verticalGradient(listOf(glass.glassFillTop, glass.glassFillBottom))
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) AuroraCyan else glass.glassBorderTop.copy(alpha = 0.4f),
                                    shape = shape
                                )
                                .clickable { selectedFormId = form.id }
                                .padding(10.dp)
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = AuroraCyan,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = formIcons[idx % formIcons.size],
                                    contentDescription = form.name,
                                    tint = if (isSelected) Color.White else AuroraCyan,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = form.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textPrimary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Inline Dynamic Form Card matching 08-forms
                selectedForm?.let { form ->
                    key(form.id) {
                        InlineDynamicFormCard(
                            form = form,
                            timezone = timezone,
                            geoLat = geoLat,
                            geoLng = geoLng,
                            isBusy = isBusy,
                            onSubmit = { answersJson, files, onMissing ->
                                onSubmitForm(form, answersJson, files, onMissing) {}
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(92.dp))
    }
}

@Composable
private fun InlineDynamicFormCard(
    form: FormTemplateDoc,
    timezone: String,
    geoLat: Double?,
    geoLng: Double?,
    isBusy: Boolean,
    onSubmit: (String, Map<String, String>, (List<String>) -> Unit) -> Unit
) {
    val glass = LocalGlassColors.current
    val textValues = remember { mutableStateMapOf<String, String>() }
    val multiValues = remember { mutableStateMapOf<String, Set<String>>() }
    val ratingValues = remember { mutableStateMapOf<String, Int>() }
    val fileValues = remember { mutableStateMapOf<String, String>() }
    var missingLabels by remember { mutableStateOf<List<String>>(emptyList()) }
    var signingFieldId by remember { mutableStateOf<String?>(null) }

    GlassCard(
        elevated = true,
        cornerRadius = 28.dp,
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(form.name, style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
        if (form.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(form.description, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
        }

        if (missingLabels.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            BannerAlertCard(
                title = "Missing Required Fields",
                body = missingLabels.joinToString(", "),
                color = StatusDangerRed,
                icon = Icons.Filled.ErrorOutline
            )
        }

        Spacer(Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            form.fields.forEach { field ->
                val isMissing = missingLabels.contains(field.label)
                val labelText = if (field.required) "${field.label} *" else field.label
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isMissing) StatusDangerRed else glass.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )

                    when (field.type) {
                        "text", "date" -> {
                            OutlinedTextField(
                                value = textValues[field.id] ?: "",
                                onValueChange = { textValues[field.id] = it },
                                placeholder = { Text(field.placeholder ?: if (field.type == "date") "YYYY-MM-DD" else "Enter text") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = glassOutlinedFieldColors()
                            )
                        }
                        "number" -> {
                            OutlinedTextField(
                                value = textValues[field.id] ?: "",
                                onValueChange = { textValues[field.id] = it },
                                placeholder = { Text(field.placeholder ?: "0") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = glassOutlinedFieldColors()
                            )
                        }
                        "dropdown", "radio" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                field.options.orEmpty().forEach { opt ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { textValues[field.id] = opt }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        RadioButton(selected = textValues[field.id] == opt, onClick = { textValues[field.id] = opt })
                                        Text(opt, color = glass.textPrimary)
                                    }
                                }
                            }
                        }
                        "checkbox" -> {
                            val current = multiValues[field.id] ?: emptySet()
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                field.options.orEmpty().forEach { opt ->
                                    val checked = current.contains(opt)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                multiValues[field.id] = if (checked) current - opt else current + opt
                                            }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = {
                                                multiValues[field.id] = if (it) current + opt else current - opt
                                            }
                                        )
                                        Text(opt, color = glass.textPrimary)
                                    }
                                }
                            }
                        }
                        "rating" -> {
                            val r = ratingValues[field.id] ?: 0
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                (1..5).forEach { star ->
                                    IconButton(
                                        onClick = { ratingValues[field.id] = star },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (star <= r) Icons.Filled.Star else Icons.Filled.StarBorder,
                                            contentDescription = "$star stars",
                                            tint = if (star <= r) AuroraCyan else glass.textSecondary,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                            }
                        }
                        "location" -> {
                            val valText = textValues[field.id] ?: ""
                            if (valText.isNotBlank()) {
                                Text(valText, style = MaterialTheme.typography.bodySmall, color = AuroraTeal)
                            }
                            CompactGradientPillButton(
                                text = "Capture Current GPS",
                                icon = Icons.Filled.MyLocation,
                                onClick = {
                                    if (geoLat != null && geoLng != null) {
                                        textValues[field.id] = "${String.format("%.6f", geoLat)},${String.format("%.6f", geoLng)}"
                                    }
                                }
                            )
                        }
                        "photo" -> {
                            PhotoProofPickerCard(
                                label = "Photo for ${field.label}",
                                photoPath = fileValues[field.id],
                                geoTagLat = geoLat,
                                geoTagLng = geoLng,
                                timezone = timezone,
                                onPhotoSelected = { path ->
                                    if (path == null) fileValues.remove(field.id) else fileValues[field.id] = path
                                }
                            )
                        }
                        "signature" -> {
                            val sigPath = fileValues[field.id]
                            DashedUploadBox(
                                accentColor = if (sigPath != null) StatusWorkingGreen else AuroraViolet,
                                onClick = { signingFieldId = field.id }
                            ) {
                                if (!sigPath.isNullOrBlank()) {
                                    AsyncImage(
                                        model = File(sigPath),
                                        contentDescription = "Captured signature",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(92.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.White)
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text("Tap to re-sign", style = MaterialTheme.typography.labelSmall, color = StatusWorkingGreen)
                                } else {
                                    Icon(Icons.Filled.Draw, contentDescription = null, tint = AuroraViolet, modifier = Modifier.size(28.dp))
                                    Spacer(Modifier.height(6.dp))
                                    Text("Tap to sign inside pad", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        GradientActionButton(
            text = "Submit Report",
            onClick = {
                val jsonObj = JSONObject()
                form.fields.forEach { f ->
                    when (f.type) {
                        "checkbox" -> {
                            val arr = JSONArray()
                            multiValues[f.id].orEmpty().forEach { arr.put(it) }
                            if (arr.length() > 0) jsonObj.put(f.id, arr)
                        }
                        "rating" -> ratingValues[f.id]?.let { jsonObj.put(f.id, it) }
                        "number" -> textValues[f.id]?.toDoubleOrNull()?.let { jsonObj.put(f.id, it) }
                        "photo", "signature" -> Unit
                        else -> textValues[f.id]?.takeIf { it.isNotBlank() }?.let { jsonObj.put(f.id, it) }
                    }
                }
                missingLabels = emptyList()
                onSubmit(jsonObj.toString(), fileValues.toMap()) { missing -> missingLabels = missing }
            },
            loading = isBusy,
            icon = Icons.AutoMirrored.Filled.Send,
            modifier = Modifier.fillMaxWidth(),
            tag = "submit_dynamic_form_button"
        )
    }

    signingFieldId?.let { fId ->
        SignaturePadDialog(
            onSigned = { path ->
                fileValues[fId] = path
                signingFieldId = null
            },
            onDismiss = { signingFieldId = null }
        )
    }
}
