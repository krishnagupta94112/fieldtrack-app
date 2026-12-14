package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.TimeAndGeoUtils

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

    val overdue = remember(tasks, todayKey) {
        tasks.filter { it.status !in listOf("completed", "cancelled") && it.dueDate.isNotBlank() && it.dueDate < todayKey }
    }
    val todayTasks = remember(tasks, todayKey) {
        tasks.filter { it.status !in listOf("completed", "cancelled") && it.dueDate == todayKey }
    }
    val upcoming = remember(tasks, todayKey) {
        tasks.filter { it.status !in listOf("completed", "cancelled") && it.dueDate > todayKey }
    }
    val completed = remember(tasks) {
        tasks.filter { it.status == "completed" }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("My Tasks", style = MaterialTheme.typography.headlineLarge, color = glass.textPrimary)
                        Text("${overdue.size} overdue · ${todayTasks.size} today · ${upcoming.size} upcoming", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh tasks", tint = glass.textPrimary)
                    }
                }
            }

            if (overdue.isNotEmpty()) {
                item { SectionHeader("Overdue", StatusDangerRed) }
                items(overdue, key = { it.id }) { task ->
                    TaskCard(task, true, onStart = { onStartTask(task) }, onComplete = { completingTask = task })
                }
            }

            if (todayTasks.isNotEmpty()) {
                item { SectionHeader("Today", AuroraBlue) }
                items(todayTasks, key = { it.id }) { task ->
                    TaskCard(task, false, onStart = { onStartTask(task) }, onComplete = { completingTask = task })
                }
            }

            if (upcoming.isNotEmpty()) {
                item { SectionHeader("Upcoming", AuroraViolet) }
                items(upcoming, key = { it.id }) { task ->
                    TaskCard(task, false, onStart = { onStartTask(task) }, onComplete = { completingTask = task })
                }
            }

            if (completed.isNotEmpty()) {
                item { SectionHeader("Completed", StatusWorkingGreen) }
                items(completed, key = { it.id }) { task ->
                    TaskCard(task, false, onStart = {}, onComplete = {})
                }
            }

            if (tasks.isEmpty()) {
                item {
                    GlassCard {
                        Text("No assigned tasks", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text("Pull refresh or create a field task when enabled.", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    }
                }
            }
        }

        if (canCreateTasks) {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = AuroraBlue,
                contentColor = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 92.dp)
                    .testTag("create_task_fab")
            ) {
                Icon(Icons.Filled.AddTask, contentDescription = "Create task")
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
                    colors = listOf(StatusWorkingGreen, AuroraTeal),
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
private fun SectionHeader(title: String, color: androidx.compose.ui.graphics.Color) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = color,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@Composable
private fun TaskCard(
    task: TaskDoc,
    isOverdue: Boolean,
    onStart: () -> Unit,
    onComplete: () -> Unit
) {
    val glass = LocalGlassColors.current
    val accent = when {
        task.status == "completed" -> StatusWorkingGreen
        isOverdue -> StatusDangerRed
        task.status == "in-progress" -> StatusAmber
        else -> AuroraBlue
    }
    GlassCard(cornerRadius = 22.dp, accentColor = accent) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            StatusPill(
                label = if (isOverdue) "OVERDUE" else task.status.uppercase(),
                color = accent
            )
            StatusPill(
                label = task.priority.uppercase(),
                color = when (task.priority) {
                    "high" -> StatusDangerRed
                    "low" -> StatusNeutralGrey
                    else -> AuroraViolet
                }
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(task.title, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
        if (task.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(task.description, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Due ${task.dueDate} at ${task.dueTime}" +
                (task.customerName?.let { " · $it" } ?: "") +
                (if (task.repeat != "none") " · Repeats ${task.repeat}" else ""),
            style = MaterialTheme.typography.labelMedium,
            color = glass.textSecondary
        )
        if (task.status == "pending" || task.status == "in-progress") {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (task.status == "pending") {
                    OutlinedButton(
                        onClick = onStart,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Start")
                    }
                }
                Button(
                    onClick = onComplete,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Complete")
                }
            }
        }
    }
}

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
    onCreateCustomer: (CreateCustomerRequest, () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val glass = LocalGlassColors.current
    var search by remember { mutableStateOf("") }
    var mineOnly by remember { mutableStateOf(true) }
    var showAddSheet by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Customers", style = MaterialTheme.typography.headlineLarge, color = glass.textPrimary)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = {
                        search = it
                        onSearch(mineOnly, it)
                    },
                    placeholder = { Text("Search name, code, phone, address...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_search_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mineOnly,
                        onClick = { mineOnly = true; onSearch(true, search) },
                        label = { Text("Mine & Unassigned") }
                    )
                    FilterChip(
                        selected = !mineOnly,
                        onClick = { mineOnly = false; onSearch(false, search) },
                        label = { Text("All Company") }
                    )
                }
            }

            items(customers, key = { it.id }) { customer ->
                GlassCard(cornerRadius = 22.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(customer.name, style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                            Text(
                                "${customer.code} · ${customer.contactPerson.ifBlank { customer.phone }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                        // Contract: GET /api/mobile/customers?mine=true also includes unassigned customers -> label "Unassigned"
                        if (customer.assignedTo == null) {
                            StatusPill("Unassigned", StatusAmber)
                        } else {
                            StatusPill("${customer.totalVisits} visits", AuroraCyan)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(customer.address, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalIconButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${customer.phone}"))
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = "Call ${customer.name}")
                        }
                        FilledTonalIconButton(
                            onClick = {
                                val geoUri = if (customer.latitude != null && customer.longitude != null) {
                                    Uri.parse("geo:${customer.latitude},${customer.longitude}?q=${customer.latitude},${customer.longitude}(${Uri.encode(customer.name)})")
                                } else {
                                    Uri.parse("geo:0,0?q=${Uri.encode(customer.address)}")
                                }
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, geoUri)) }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Directions, contentDescription = "Navigate to ${customer.name}")
                        }
                        OutlinedButton(
                            onClick = { onOpenHistory(customer.id) },
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("History")
                        }
                        Button(
                            onClick = { onCheckInCustomer(customer) },
                            enabled = isClockedIn,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Check In")
                        }
                    }
                }
            }

            if (customers.isEmpty()) {
                item {
                    GlassCard {
                        Text("No customers found", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text("Try clearing search or switch to All Company.", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    }
                }
            }
        }

        if (canAddCustomer) {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = AuroraTeal,
                contentColor = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 92.dp)
                    .testTag("add_customer_fab")
            ) {
                Icon(Icons.Filled.AddBusiness, contentDescription = "Add customer")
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
                    "${hist.customer.code} · Total Visits (server): ${hist.customer.totalVisits}",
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
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Business / Customer Name*") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = contactPerson, onValueChange = { contactPerson = it }, label = { Text("Contact Person") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number*") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address*") }, minLines = 2, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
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
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}
