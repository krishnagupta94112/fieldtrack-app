package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.QueuedEventEntity
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.TimeAndGeoUtils
import org.json.JSONArray
import org.json.JSONObject

enum class MoreSubScreen {
    HUB, LEAVE, REIMBURSEMENT, FORMS, NOTIFICATIONS, SETTINGS
}

@Composable
fun MoreHubScreen(
    unreadNotifications: Int,
    pendingEvents: List<QueuedEventEntity>,
    pendingPointsCount: Int,
    onNavigate: (MoreSubScreen) -> Unit,
    onSyncNow: () -> Unit
) {
    val glass = LocalGlassColors.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("More", style = MaterialTheme.typography.headlineLarge, color = glass.textPrimary)
            Text("Leave, Claims, Forms, Alerts & Device Settings", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
        }

        item {
            MoreMenuRow("Leave & Permission", "Balances, apply leave & cancel requests", Icons.Filled.EventBusy, AuroraViolet, "more_leave_btn") {
                onNavigate(MoreSubScreen.LEAVE)
            }
        }
        item {
            MoreMenuRow("Reimbursement & KM Claims", "Travel KM claims, receipts & tracked check", Icons.Filled.ReceiptLong, AuroraTeal, "more_reimbursement_btn") {
                onNavigate(MoreSubScreen.REIMBURSEMENT)
            }
        }
        item {
            MoreMenuRow("Field Forms", "Audit checklists, photos & signature pad", Icons.Filled.Assignment, AuroraBlue, "more_forms_btn") {
                onNavigate(MoreSubScreen.FORMS)
            }
        }
        item {
            MoreMenuRow(
                title = "Notifications",
                subtitle = if (unreadNotifications > 0) "$unreadNotifications unread alerts" else "All caught up",
                icon = Icons.Filled.Notifications,
                accent = if (unreadNotifications > 0) StatusDangerRed else AuroraCyan,
                tag = "more_notifications_btn"
            ) {
                onNavigate(MoreSubScreen.NOTIFICATIONS)
            }
        }
        item {
            MoreMenuRow("Settings & Profile", "Work hours, tracking config, permissions, theme & logout", Icons.Filled.Settings, StatusNeutralGrey, "more_settings_btn") {
                onNavigate(MoreSubScreen.SETTINGS)
            }
        }

        if (pendingEvents.isNotEmpty() || pendingPointsCount > 0) {
            item {
                GlassCard(accentColor = StatusAmber) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Offline Queue (Not Yet Submitted)", style = MaterialTheme.typography.titleMedium, color = StatusAmber)
                        TextButton(onClick = onSyncNow) { Text("Retry Sync") }
                    }
                    if (pendingPointsCount > 0) {
                        Text("• $pendingPointsCount GPS route point(s) queued", style = MaterialTheme.typography.bodySmall, color = glass.textPrimary)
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
private fun MoreMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    val glass = LocalGlassColors.current
    GlassCard(
        cornerRadius = 22.dp,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(28.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = glass.textSecondary)
        }
    }
}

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

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = glass.textPrimary) }
                    Text("Leave & Permission", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary, modifier = Modifier.weight(1f))
                    IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = glass.textPrimary) }
                }
            }

            if (balances.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(balances, key = { it.id }) { bal ->
                            GlassCard(cornerRadius = 20.dp, modifier = Modifier.width(160.dp), contentPadding = PaddingValues(14.dp)) {
                                Text(bal.leaveTypeCode, style = MaterialTheme.typography.labelLarge, color = AuroraViolet)
                                Text(bal.leaveTypeName, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                                Spacer(Modifier.height(8.dp))
                                Text("${bal.available}", style = TabularMetricStyle.copy(fontSize = 26.sp), color = glass.textPrimary)
                                Text("Avail · Used ${bal.used} · Pend ${bal.pending}", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                            }
                        }
                    }
                }
            }

            item { Text("My Requests", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary) }

            items(requests, key = { it.id }) { req ->
                val color = when (req.status) {
                    "approved" -> StatusWorkingGreen
                    "rejected" -> StatusDangerRed
                    "cancelled" -> StatusNeutralGrey
                    else -> StatusAmber
                }
                GlassCard(cornerRadius = 20.dp, accentColor = color) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${req.leaveTypeName ?: req.kind.uppercase()} (${req.daysCount}d)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        StatusPill(req.status.uppercase(), color)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("${req.fromDate} → ${req.toDate} · ${req.kind} · half-day: ${req.halfDay}", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    Text(req.reason, style = MaterialTheme.typography.bodyMedium, color = glass.textPrimary)
                    if (req.decisionNote.isNotBlank()) {
                        Text("Note: ${req.decisionNote}", style = MaterialTheme.typography.labelMedium, color = color)
                    }
                    if (req.status == "pending") {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = { onCancel(req.id) }, shape = RoundedCornerShape(14.dp)) {
                            Text("Cancel Pending Request", color = StatusDangerRed)
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showApplySheet = true },
            containerColor = AuroraViolet,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 92.dp)
                .testTag("apply_leave_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Apply leave")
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
                            FilterChip(selected = selectedTypeId == lt.id, onClick = { selectedTypeId = lt.id }, label = { Text("${lt.code} · ${lt.name}") })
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
                    icon = Icons.Filled.Send,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    var showNewClaim by remember { mutableStateOf(false) }
    val currency = rates?.currency ?: "INR"

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = glass.textPrimary) }
                    Text("Reimbursement", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary, modifier = Modifier.weight(1f))
                    IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = glass.textPrimary) }
                }
            }

            rates?.let { r ->
                item {
                    GlassCard(cornerRadius = 20.dp, accentColor = AuroraTeal) {
                        Text("Company Per-KM Rates ($currency)", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Bike: ${r.perKmRateByVehicle.bike} · Car: ${r.perKmRateByVehicle.car} · Bus: ${r.perKmRateByVehicle.bus} · Train: ${r.perKmRateByVehicle.train} · Flight: ${r.perKmRateByVehicle.flight}",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                        if (r.receiptRequired) {
                            Spacer(Modifier.height(6.dp))
                            StatusPill("Receipt Required by Policy", StatusAmber)
                        }
                    }
                }
            }

            items(claims, key = { it.id }) { claim ->
                val color = when (claim.status) {
                    "approved", "paid" -> StatusWorkingGreen
                    "rejected" -> StatusDangerRed
                    else -> StatusAmber
                }
                GlassCard(cornerRadius = 20.dp, accentColor = color) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${claim.type.uppercase()} · $currency ${String.format("%.2f", claim.amount)}", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        StatusPill(claim.status.uppercase(), color)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("${claim.date} · ${claim.fromPlace} → ${claim.toPlace}", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    if (claim.distanceKm > 0.0) {
                        Text(
                            "Claimed: ${claim.distanceKm} km · Tracked: ${claim.trackedDistanceKm ?: 0.0} km",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (claim.exceedsTrackedFlag) StatusDangerRed else AuroraCyan
                        )
                    }
                    if (claim.exceedsTrackedFlag) {
                        Spacer(Modifier.height(6.dp))
                        StatusPill("Exceeds Tracked Distance (>120%)", StatusDangerRed)
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showNewClaim = true },
            containerColor = AuroraTeal,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 92.dp)
                .testTag("new_claim_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "New claim")
        }
    }

    if (showNewClaim) {
        val todayKey = remember(timezone) { TimeAndGeoUtils.todayDateKey(timezone) }
        var type by remember { mutableStateOf("travel") }
        var vehicle by remember { mutableStateOf("bike") }
        var date by remember { mutableStateOf(todayKey) }
        var kmText by remember { mutableStateOf(if ((today?.totalDistanceKm ?: 0.0) > 0.0) String.format("%.1f", today!!.totalDistanceKm) else "") }
        var amountText by remember { mutableStateOf("") }
        var fromPlace by remember { mutableStateOf("") }
        var toPlace by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var receiptPath by remember { mutableStateOf<String?>(null) }

        val claimedKm = kmText.toDoubleOrNull() ?: 0.0
        val trackedKm = today?.totalDistanceKm ?: 0.0
        val perKmRate = rates?.perKmRateByVehicle?.rateFor(vehicle) ?: 0.0
        val estimatedServerAmt = if (type == "travel" && claimedKm > 0.0) claimedKm * perKmRate else (amountText.toDoubleOrNull() ?: 0.0)
        val willFlag = type == "travel" && claimedKm > 0.0 && (trackedKm == 0.0 || claimedKm > trackedKm * 1.2)
        val receiptRequired = rates?.receiptRequired == true
        val receiptSatisfied = !receiptRequired || !receiptPath.isNullOrBlank()

        ModalBottomSheet(onDismissRequest = { showNewClaim = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("New Reimbursement Claim", style = MaterialTheme.typography.headlineMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("travel", "food", "stay", "other")) { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.uppercase()) })
                    }
                }
                if (type == "travel") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("bike", "car", "bus", "train", "flight")) { v ->
                            FilterChip(selected = vehicle == v, onClick = { vehicle = v }, label = { Text(v.uppercase()) })
                        }
                    }
                    // Claimed vs Tracked comparison card shown before submit
                    GlassCard(cornerRadius = 16.dp, accentColor = if (willFlag) StatusDangerRed else AuroraCyan) {
                        Text("Claimed vs Today's Tracked KM", style = MaterialTheme.typography.labelLarge, color = LocalGlassColors.current.textPrimary)
                        Text(
                            "Claimed: ${String.format("%.1f", claimedKm)} km · Tracked Today: ${String.format("%.2f", trackedKm)} km · Est. $currency ${String.format("%.2f", estimatedServerAmt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (willFlag) StatusDangerRed else AuroraTeal
                        )
                        if (willFlag) {
                            Text("Warning: exceeds 120% of tracked route — will be flagged for manager review.", style = MaterialTheme.typography.labelSmall, color = StatusDangerRed)
                        }
                    }
                    OutlinedTextField(
                        value = kmText,
                        onValueChange = { kmText = it },
                        label = { Text("Distance (km) — server computes amount") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = fromPlace, onValueChange = { fromPlace = it }, label = { Text("From") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = toPlace, onValueChange = { toPlace = it }, label = { Text("To") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())

                PhotoProofPickerCard(
                    label = if (receiptRequired) "Receipt Photo / PDF (Required)" else "Receipt Photo / PDF (optional)",
                    photoPath = receiptPath,
                    geoTagLat = geoLat,
                    geoTagLng = geoLng,
                    timezone = timezone,
                    allowPdf = true,
                    onPhotoSelected = { receiptPath = it }
                )

                val validAmt = if (type == "travel") claimedKm > 0.0 else (amountText.toDoubleOrNull() ?: 0.0) > 0.0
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
                        ) { showNewClaim = false }
                    },
                    enabled = validAmt && receiptSatisfied,
                    loading = isBusy,
                    icon = Icons.Filled.Send,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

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
    var activeForm by remember { mutableStateOf<FormTemplateDoc?>(null) }
    var tabIndex by remember { mutableIntStateOf(0) }

    if (activeForm != null) {
        DynamicFormFillerScreen(
            form = activeForm!!,
            timezone = timezone,
            geoLat = geoLat,
            geoLng = geoLng,
            isBusy = isBusy,
            onSubmit = { answersJson, files, onMissing ->
                onSubmitForm(activeForm!!, answersJson, files, onMissing) { activeForm = null }
            },
            onBack = { activeForm = null }
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = glass.textPrimary) }
                Text("Field Forms", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary, modifier = Modifier.weight(1f))
                IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = glass.textPrimary) }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tabIndex == 0, onClick = { tabIndex = 0 }, label = { Text("Assigned (${forms.size})") })
                FilterChip(selected = tabIndex == 1, onClick = { tabIndex = 1 }, label = { Text("My Submissions (${submissions.size})") })
            }
        }

        if (tabIndex == 0) {
            items(forms, key = { it.id }) { form ->
                GlassCard(cornerRadius = 22.dp, onClick = { activeForm = form }) {
                    Text(form.name, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                    if (form.description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(form.description, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        StatusPill("${form.fields.size} fields", AuroraBlue)
                        Text("Fill Form →", style = MaterialTheme.typography.labelLarge, color = AuroraCyan)
                    }
                }
            }
        } else {
            items(submissions, key = { it.id }) { sub ->
                GlassCard(cornerRadius = 20.dp) {
                    Text(sub.formName ?: "Form Submission", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Text("Submitted ${TimeAndGeoUtils.formatIsoToDisplayTime(sub.submittedAt, timezone)}", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    sub.answers.entries.take(5).forEach { (k, v) ->
                        Text("$k: ${v ?: ""}", style = MaterialTheme.typography.bodySmall, color = glass.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun DynamicFormFillerScreen(
    form: FormTemplateDoc,
    timezone: String,
    geoLat: Double?,
    geoLng: Double?,
    isBusy: Boolean,
    onSubmit: (String, Map<String, String>, (List<String>) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val glass = LocalGlassColors.current
    val textValues = remember { mutableStateMapOf<String, String>() }
    val multiValues = remember { mutableStateMapOf<String, Set<String>>() }
    val ratingValues = remember { mutableStateMapOf<String, Int>() }
    val fileValues = remember { mutableStateMapOf<String, String>() }
    var missingLabels by remember { mutableStateOf<List<String>>(emptyList()) }
    var signingFieldId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = glass.textPrimary) }
            Text(form.name, style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
        }

        if (missingLabels.isNotEmpty()) {
            BannerAlertCard(
                title = "Missing Required Fields",
                body = missingLabels.joinToString(", "),
                color = StatusDangerRed,
                icon = Icons.Filled.ErrorOutline
            )
        }

        form.fields.forEach { field ->
            val isMissing = missingLabels.contains(field.label)
            val labelText = if (field.required) "${field.label} *" else field.label
            GlassCard(
                cornerRadius = 20.dp,
                accentColor = if (isMissing) StatusDangerRed else null,
                contentPadding = PaddingValues(16.dp)
            ) {
                Text(labelText, style = MaterialTheme.typography.titleMedium, color = if (isMissing) StatusDangerRed else glass.textPrimary)
                Spacer(Modifier.height(8.dp))
                when (field.type) {
                    "text", "date" -> {
                        OutlinedTextField(
                            value = textValues[field.id] ?: "",
                            onValueChange = { textValues[field.id] = it },
                            placeholder = { Text(field.placeholder ?: if (field.type == "date") "YYYY-MM-DD" else "Enter text") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                    "number" -> {
                        OutlinedTextField(
                            value = textValues[field.id] ?: "",
                            onValueChange = { textValues[field.id] = it },
                            placeholder = { Text(field.placeholder ?: "0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                    "dropdown", "radio" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            field.options.orEmpty().forEach { opt ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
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
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            (1..5).forEach { star ->
                                IconButton(onClick = { ratingValues[field.id] = star }) {
                                    Icon(
                                        imageVector = if (star <= r) Icons.Filled.Star else Icons.Filled.StarBorder,
                                        contentDescription = "$star stars",
                                        tint = if (star <= r) StatusAmber else glass.textSecondary,
                                        modifier = Modifier.size(32.dp)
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
                        Spacer(Modifier.height(6.dp))
                        FilledTonalButton(
                            onClick = {
                                if (geoLat != null && geoLng != null) {
                                    textValues[field.id] = "${String.format("%.6f", geoLat)},${String.format("%.6f", geoLng)}"
                                }
                            }
                        ) {
                            Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Capture Current GPS")
                        }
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
                        if (!sigPath.isNullOrBlank()) {
                            StatusPill("Signature Captured", StatusWorkingGreen)
                            Spacer(Modifier.height(8.dp))
                        }
                        FilledTonalButton(onClick = { signingFieldId = field.id }) {
                            Icon(Icons.Filled.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (sigPath == null) "Open Signature Pad" else "Re-Sign")
                        }
                    }
                }
            }
        }

        GradientActionButton(
            text = "Submit Form",
            onClick = {
                val jsonObj = JSONObject()
                form.fields.forEach { f ->
                    when (f.type) {
                        "checkbox" -> {
                            val arr = JSONArray()
                            multiValues[f.id].orEmpty().forEach { arr.put(it) }
                            if (arr.length() > 0) jsonObj.put(f.id, arr)
                        }
                        "rating" -> {
                            ratingValues[f.id]?.let { jsonObj.put(f.id, it) }
                        }
                        "number" -> {
                            textValues[f.id]?.toDoubleOrNull()?.let { jsonObj.put(f.id, it) }
                        }
                        "photo", "signature" -> {
                            // Sent as multipart file part named field.id
                        }
                        else -> {
                            textValues[f.id]?.takeIf { it.isNotBlank() }?.let { jsonObj.put(f.id, it) }
                        }
                    }
                }
                missingLabels = emptyList()
                onSubmit(jsonObj.toString(), fileValues.toMap()) { missing -> missingLabels = missing }
            },
            loading = isBusy,
            icon = Icons.Filled.Send,
            modifier = Modifier.fillMaxWidth(),
            tag = "submit_dynamic_form_button"
        )
        Spacer(Modifier.height(88.dp))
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
