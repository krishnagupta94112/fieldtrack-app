package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.FeedbackBanner
import com.example.ui.viewmodel.FeedbackTone
import com.example.util.TimeAndGeoUtils

/**
 * 04-tasks: Floating frosted Field Force • TASKS header, bold TASKS display title,
 * grouped Overdue / Today / Upcoming / Completed sections with colored count pills,
 * priority flag chips, dual side-by-side gradient Start & Complete buttons, and gated + FAB.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    tasks: List<TaskDoc>,
    customers: List<CustomerDoc>,
    canCreateTasks: Boolean,
    photoProofEnabled: Boolean,
    timezone: String,
    geoLat: Double?,
    geoLng: Double?,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onStartTask: (TaskDoc) -> Unit,
    onCompleteTask: (TaskDoc, String, String?, () -> Unit) -> Unit,
    onCreateTask: (CreateTaskRequest, () -> Unit) -> Unit
) {
    val glass = LocalGlassColors.current
    val todayKey = remember(timezone) { TimeAndGeoUtils.todayDateKey(timezone) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var completingTask by remember { mutableStateOf<TaskDoc?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredTasks = remember(tasks, searchQuery) {
        if (searchQuery.isBlank()) tasks
        else tasks.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.description.contains(searchQuery, ignoreCase = true) ||
                (it.customerName?.contains(searchQuery, ignoreCase = true) == true)
        }
    }

    val overdue = remember(filteredTasks, todayKey) {
        filteredTasks.filter { it.status !in listOf("completed", "cancelled") && it.dueDate.isNotBlank() && it.dueDate < todayKey }
    }
    val todayTasks = remember(filteredTasks, todayKey) {
        filteredTasks.filter { it.status !in listOf("completed", "cancelled") && it.dueDate == todayKey }
    }
    val upcoming = remember(filteredTasks, todayKey) {
        filteredTasks.filter { it.status !in listOf("completed", "cancelled") && (it.dueDate.isBlank() || it.dueDate > todayKey) }
    }
    val completed = remember(filteredTasks) {
        filteredTasks.filter { it.status == "completed" }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassFloatingHeader(
                    title = "Field Force • TASKS",
                    leadingContent = { FieldTrackBrandEmblem(size = 32.dp) },
                    trailingContent = {
                        IconButton(
                            onClick = { showSearch = !showSearch },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (showSearch) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = "Search tasks",
                                tint = glass.textPrimary
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh tasks", tint = glass.textPrimary)
                        }
                    }
                )
            }

            item {
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    Text("TASKS", style = MaterialTheme.typography.displayLarge, color = glass.textPrimary)
                    Text(
                        text = "Manage your field tasks • ${filteredTasks.size} total",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
            }

            if (showSearch) {
                item {
                    GlassSearchBar(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Filter tasks or customer...",
                        tag = "tasks_search_input"
                    )
                }
            }

            if (overdue.isNotEmpty()) {
                item { TaskSectionHeader("Overdue", overdue.size, StatusDangerRed) }
                items(overdue, key = { it.id }) { task ->
                    TaskCard(task, true, onStart = { onStartTask(task) }, onComplete = { completingTask = task })
                }
            }

            if (todayTasks.isNotEmpty()) {
                item { TaskSectionHeader("Today", todayTasks.size, StatusAmber) }
                items(todayTasks, key = { it.id }) { task ->
                    TaskCard(task, false, onStart = { onStartTask(task) }, onComplete = { completingTask = task })
                }
            }

            if (upcoming.isNotEmpty()) {
                item { TaskSectionHeader("Upcoming", upcoming.size, AuroraBlue) }
                items(upcoming, key = { it.id }) { task ->
                    TaskCard(task, false, onStart = { onStartTask(task) }, onComplete = { completingTask = task })
                }
            }

            if (completed.isNotEmpty()) {
                item { TaskSectionHeader("Completed", completed.size, StatusWorkingGreen) }
                items(completed, key = { it.id }) { task ->
                    TaskCard(task, false, onStart = {}, onComplete = {})
                }
            }

            if (filteredTasks.isEmpty()) {
                item {
                    GlassCard(cornerRadius = 24.dp) {
                        Text("No tasks to display", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text("Tap refresh or add a task if enabled by your company.", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    }
                }
            }
        }

        if (canCreateTasks) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 20.dp, bottom = 92.dp)
                    .size(58.dp)
                    .shadow(16.dp, CircleShape, spotColor = AuroraViolet.copy(alpha = 0.6f))
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(AuroraBlue, AuroraViolet)))
                    .border(1.2.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                    .testTag("create_task_fab"),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = { showCreateSheet = true }, modifier = Modifier.fillMaxSize()) {
                    Icon(Icons.Filled.Add, contentDescription = "Create task", tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
        }
    }

    completingTask?.let { task ->
        var note by remember { mutableStateOf("") }
        var photoPath by remember { mutableStateOf<String?>(null) }
        ModalBottomSheet(onDismissRequest = { completingTask = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Complete Task", style = MaterialTheme.typography.headlineMedium)
                Text(task.title, style = MaterialTheme.typography.titleMedium, color = AuroraBlue)
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Completion Note") },
                    minLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (photoProofEnabled) {
                    PhotoProofPickerCard(
                        label = "Completion Photo (optional)",
                        photoPath = photoPath,
                        geoTagLat = geoLat,
                        geoTagLng = geoLng,
                        timezone = timezone,
                        onPhotoSelected = { photoPath = it }
                    )
                }
                GradientActionButton(
                    text = "Mark Completed",
                    onClick = { onCompleteTask(task, note, photoPath) { completingTask = null } },
                    loading = isBusy,
                    icon = Icons.Filled.DoneAll,
                    colors = listOf(StatusEmerald, AuroraTeal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showCreateSheet) {
        var title by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var dueDate by remember { mutableStateOf(todayKey) }
        var dueTime by remember { mutableStateOf("17:00") }
        var priority by remember { mutableStateOf("medium") }
        var selectedCustomerId by remember { mutableStateOf<String?>(null) }

        ModalBottomSheet(onDismissRequest = { showCreateSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Create Field Task", style = MaterialTheme.typography.headlineMedium)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task Title") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Due Date (YYYY-MM-DD)") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = dueTime, onValueChange = { dueTime = it }, label = { Text("Time (HH:mm)") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(0.75f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("low", "medium", "high").forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.uppercase()) })
                    }
                }
                if (customers.isNotEmpty()) {
                    Text("Link Customer (optional)", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(customers.take(8)) { c ->
                            FilterChip(
                                selected = selectedCustomerId == c.id,
                                onClick = { selectedCustomerId = if (selectedCustomerId == c.id) null else c.id },
                                label = { Text(c.name) }
                            )
                        }
                    }
                }
                GradientActionButton(
                    text = "Save Task",
                    onClick = {
                        onCreateTask(
                            CreateTaskRequest(
                                title = title.trim(),
                                description = description.trim(),
                                customerId = selectedCustomerId,
                                dueDate = dueDate.trim(),
                                dueTime = dueTime.trim(),
                                priority = priority
                            )
                        ) { showCreateSheet = false }
                    },
                    enabled = title.trim().length >= 2 && dueDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")),
                    loading = isBusy,
                    icon = Icons.Filled.Save,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun TaskSectionHeader(title: String, count: Int, color: Color) {
    val glass = LocalGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = glass.textPrimary,
            fontWeight = FontWeight.Bold
        )
        StatusPill(label = "$count", color = color)
    }
}

@Composable
private fun TaskCard(
    task: TaskDoc,
    isOverdue: Boolean,
    onStart: () -> Unit,
    onComplete: () -> Unit
) {
    val glass = LocalGlassColors.current
    val priorityColor = when (task.priority) {
        "high" -> StatusDangerRed
        "low" -> StatusNeutralGrey
        else -> StatusAmber
    }
    val cardAccent = when {
        task.status == "completed" -> StatusWorkingGreen
        isOverdue -> StatusDangerRed
        task.status == "in-progress" -> StatusAmber
        else -> null
    }

    GlassCard(cornerRadius = 24.dp, accentColor = cardAccent, contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                label = task.priority.uppercase(),
                color = priorityColor,
                icon = Icons.Filled.Flag
            )
            Text(
                text = "Due ${task.dueDate} • ${task.dueTime}",
                style = MaterialTheme.typography.labelMedium,
                color = if (isOverdue) StatusDangerRed else AuroraCyan,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(10.dp))
        Text(task.title, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)

        if (task.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(task.description, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
        }

        if (!task.customerName.isNullOrBlank() || task.repeat != "none") {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = AuroraCyan, modifier = Modifier.size(15.dp))
                Text(
                    text = listOfNotNull(
                        task.customerName?.takeIf { it.isNotBlank() },
                        if (task.repeat != "none") "Repeats ${task.repeat}" else null
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary
                )
            }
        }

        if (task.status == "pending" || task.status == "in-progress") {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (task.status == "pending") {
                    CompactGradientPillButton(
                        text = "Start",
                        icon = Icons.Filled.PlayArrow,
                        colors = listOf(AuroraBlue, AuroraIndigo),
                        onClick = onStart,
                        modifier = Modifier.weight(1f)
                    )
                }
                CompactGradientPillButton(
                    text = "Complete",
                    icon = Icons.Filled.Check,
                    colors = listOf(AuroraIndigo, AuroraViolet),
                    onClick = onComplete,
                    modifier = Modifier.weight(1f)
                )
            }
        } else if (task.status == "completed") {
            Spacer(Modifier.height(10.dp))
            StatusPill("Completed", StatusWorkingGreen, icon = Icons.Filled.CheckCircle)
        }
    }
}

/**
 * 05-customers: FieldTrack logo + initials avatar top bar, bold Customers heading,
 * frosted pill search bar with filter toggle, count subtitle, frosted cards with
 * rounded-square gradient icon badges and 3 equal-width gradient Call / Navigate / Check-in pills.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(
    customers: List<CustomerDoc>,
    selectedHistory: CustomerHistoryResponse?,
    canAddCustomer: Boolean,
    isClockedIn: Boolean,
    isBusy: Boolean,
    timezone: String,
    resolvePhotoUrl: (String?) -> String?,
    onSearch: (Boolean, String) -> Unit,
    onOpenHistory: (String) -> Unit,
    onCloseHistory: () -> Unit,
    onCheckInCustomer: (CustomerDoc) -> Unit,
    onCreateCustomer: (CreateCustomerRequest, () -> Unit) -> Unit,
    userName: String = "FT",
    feedback: FeedbackBanner? = null,
    onDismissFeedback: () -> Unit = {},
    onClaimCustomer: (CustomerDoc) -> Unit = {}
) {
    val context = LocalContext.current
    val glass = LocalGlassColors.current
    var search by remember { mutableStateOf("") }
    var mineOnly by remember { mutableStateOf(true) }
    var showAddSheet by remember { mutableStateOf(false) }

    // Always refresh latest assigned/unassigned customers when entering this section
    LaunchedEffect(Unit) {
        onSearch(mineOnly, search)
    }

    val badgePalettes = remember {
        listOf(
            listOf(AuroraBlue, AuroraViolet),
            listOf(AuroraTeal, AuroraBlue),
            listOf(AuroraCyan, AuroraIndigo)
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Row: FieldTrack emblem + name left, refresh + initials avatar right (matching 05-customers)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FieldTrackBrandEmblem(size = 34.dp)
                        Text("FieldTrack", style = MaterialTheme.typography.titleLarge, color = AuroraBlue, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { onSearch(mineOnly, search) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("refresh_customers_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh customers", tint = glass.textPrimary)
                        }
                        UserInitialsAvatar(name = userName, size = 44.dp)
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Customers", style = MaterialTheme.typography.displayLarge, color = glass.textPrimary)

                    GlassSearchBar(
                        value = search,
                        onValueChange = {
                            search = it
                            onSearch(mineOnly, it)
                        },
                        placeholder = "Search customers, address, or ID...",
                        tag = "customer_search_input",
                        filterActive = !mineOnly,
                        onFilterClick = {
                            mineOnly = !mineOnly
                            onSearch(mineOnly, search)
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val unassignedCount = customers.count { it.status != "queued" && it.assignedTo.isNullOrBlank() }
                        Text(
                            text = buildString {
                                append("${customers.size} customers • ")
                                append(if (mineOnly) "Mine & Unassigned" else "All Company")
                                if (unassignedCount > 0) append(" • $unassignedCount unassigned")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = AuroraCyan
                        )
                        Text(
                            text = "Tap unassigned to claim",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textMuted
                        )
                    }
                }
            }

            feedback?.let { fb ->
                item {
                    val toneColor = when (fb.tone) {
                        FeedbackTone.SUCCESS -> StatusWorkingGreen
                        FeedbackTone.QUEUED -> StatusAmber
                        FeedbackTone.ERROR -> StatusDangerRed
                        FeedbackTone.INFO -> AuroraCyan
                    }
                    val toneIcon = when (fb.tone) {
                        FeedbackTone.SUCCESS -> Icons.Filled.CheckCircle
                        FeedbackTone.QUEUED -> Icons.Filled.CloudQueue
                        FeedbackTone.ERROR -> Icons.Filled.ErrorOutline
                        FeedbackTone.INFO -> Icons.Filled.Info
                    }
                    BannerAlertCard(
                        title = fb.title,
                        body = fb.message,
                        color = toneColor,
                        icon = toneIcon,
                        actionLabel = "Dismiss",
                        onAction = onDismissFeedback
                    )
                }
            }

            items(customers, key = { it.id }) { customer ->
                val palette = badgePalettes[kotlin.math.abs(customer.id.hashCode()) % badgePalettes.size]
                val isQueued = customer.status == "queued"
                val isUnassigned = !isQueued && customer.assignedTo.isNullOrBlank()
                GlassCard(
                    modifier = Modifier.testTag("customer_card_${customer.id}"),
                    cornerRadius = 24.dp,
                    accentColor = when {
                        isUnassigned -> StatusAmber
                        isQueued -> StatusAmber
                        else -> null
                    },
                    contentPadding = PaddingValues(16.dp),
                    onClick = when {
                        isUnassigned -> ({ if (!isBusy) onClaimCustomer(customer) })
                        !isQueued -> ({ onOpenHistory(customer.id) })
                        else -> null
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassIconBadge(
                            icon = when {
                                isQueued -> Icons.Filled.CloudQueue
                                isUnassigned -> Icons.Filled.LocationOn
                                else -> Icons.Filled.Storefront
                            },
                            contentDescription = customer.name,
                            colors = palette,
                            size = 54.dp,
                            iconSize = 26.dp,
                            cornerRadius = 18.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = customer.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isUnassigned) {
                                    Spacer(Modifier.width(6.dp))
                                    StatusPill("Unassigned", StatusAmber)
                                } else if (isQueued) {
                                    Spacer(Modifier.width(6.dp))
                                    StatusPill("Queued", StatusAmber)
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = if (isQueued) {
                                    "Queued offline • ${customer.contactPerson.ifBlank { customer.phone }}"
                                } else {
                                    "${customer.code} • ${customer.totalVisits} visits • ${customer.contactPerson.ifBlank { customer.phone }}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = AuroraCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (customer.address.isNotBlank()) {
                                Text(
                                    text = customer.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    if (isQueued) {
                        Text(
                            text = "Saved offline on this device. Will sync when connected.",
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusAmber
                        )
                    } else if (isUnassigned) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CompactGradientPillButton(
                                text = "Claim",
                                icon = Icons.Filled.PersonAddAlt1,
                                colors = listOf(AuroraTeal, AuroraBlue),
                                enabled = !isBusy,
                                tag = "claim_customer_${customer.id}",
                                onClick = { onClaimCustomer(customer) },
                                modifier = Modifier.weight(1.2f)
                            )
                            CompactGradientPillButton(
                                text = "Call",
                                icon = Icons.Filled.Call,
                                colors = listOf(AuroraBlue, AuroraIndigo),
                                onClick = {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${customer.phone}"))
                                    runCatching { context.startActivity(intent) }
                                },
                                modifier = Modifier.weight(0.9f)
                            )
                            CompactGradientPillButton(
                                text = "Navigate",
                                icon = Icons.Filled.LocationOn,
                                colors = listOf(AuroraIndigo, AuroraViolet),
                                onClick = {
                                    val geoUri = if (customer.latitude != null && customer.longitude != null) {
                                        Uri.parse("geo:${customer.latitude},${customer.longitude}?q=${customer.latitude},${customer.longitude}(${Uri.encode(customer.name)})")
                                    } else {
                                        Uri.parse("geo:0,0?q=${Uri.encode(customer.address)}")
                                    }
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, geoUri)) }
                                },
                                modifier = Modifier.weight(0.9f)
                            )
                        }
                    } else {
                        // 3 equal-width blue-to-violet gradient pill buttons matching 05-customers
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CompactGradientPillButton(
                                text = "Call",
                                icon = Icons.Filled.Call,
                                colors = listOf(AuroraBlue, AuroraIndigo),
                                onClick = {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${customer.phone}"))
                                    runCatching { context.startActivity(intent) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            CompactGradientPillButton(
                                text = "Navigate",
                                icon = Icons.Filled.LocationOn,
                                colors = listOf(AuroraBlue, AuroraViolet),
                                onClick = {
                                    val geoUri = if (customer.latitude != null && customer.longitude != null) {
                                        Uri.parse("geo:${customer.latitude},${customer.longitude}?q=${customer.latitude},${customer.longitude}(${Uri.encode(customer.name)})")
                                    } else {
                                        Uri.parse("geo:0,0?q=${Uri.encode(customer.address)}")
                                    }
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, geoUri)) }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            CompactGradientPillButton(
                                text = "Check-in",
                                icon = Icons.Filled.CheckCircle,
                                colors = listOf(AuroraIndigo, AuroraViolet),
                                enabled = isClockedIn,
                                onClick = { onCheckInCustomer(customer) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (customers.isEmpty()) {
                item {
                    GlassCard(cornerRadius = 24.dp) {
                        Text("No customers found", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text("Try clearing search or tapping the filter icon to view All Company.", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    }
                }
            }
        }

        if (canAddCustomer) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 20.dp, bottom = 92.dp)
                    .size(58.dp)
                    .shadow(16.dp, CircleShape, spotColor = AuroraTeal.copy(alpha = 0.55f))
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(AuroraTeal, AuroraBlue)))
                    .border(1.2.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                    .testTag("add_customer_fab"),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = { showAddSheet = true }, modifier = Modifier.fillMaxSize()) {
                    Icon(Icons.Filled.AddBusiness, contentDescription = "Add customer", tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
        }
    }

    selectedHistory?.let { hist ->
        ModalBottomSheet(onDismissRequest = onCloseHistory) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(hist.customer.name, style = MaterialTheme.typography.headlineMedium)
                Text(
                    "${hist.customer.code} • Total Visits (server): ${hist.customer.totalVisits}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (hist.visits.isEmpty()) {
                    Text("No visit history recorded yet.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    hist.visits.forEach { visit ->
                        VisitTimelineCard(visit = visit, timezone = timezone, resolvePhotoUrl = resolvePhotoUrl)
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    if (showAddSheet) {
        var name by remember { mutableStateOf("") }
        var contactPerson by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }

        ModalBottomSheet(onDismissRequest = { showAddSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Add Field Customer", style = MaterialTheme.typography.headlineMedium)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Business / Customer Name*") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().testTag("add_customer_name"))
                OutlinedTextField(value = contactPerson, onValueChange = { contactPerson = it }, label = { Text("Contact Person") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number*") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().testTag("add_customer_phone"))
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address*") }, minLines = 2, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().testTag("add_customer_address"))
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                GradientActionButton(
                    text = "Save Customer",
                    onClick = {
                        onCreateCustomer(
                            CreateCustomerRequest(
                                name = name.trim(),
                                contactPerson = contactPerson.trim(),
                                phone = phone.trim(),
                                address = address.trim(),
                                notes = notes.trim()
                            )
                        ) { showAddSheet = false }
                    },
                    enabled = name.trim().length >= 2 && phone.trim().length >= 7 && address.trim().length >= 3,
                    loading = isBusy,
                    icon = Icons.Filled.Save,
                    modifier = Modifier.fillMaxWidth().testTag("save_customer_button")
                )
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}
