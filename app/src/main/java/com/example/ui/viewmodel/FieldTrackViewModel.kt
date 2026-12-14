package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalGapEventEntity
import com.example.data.local.QueuedEventEntity
import com.example.data.local.QueuedLocationPointEntity
import com.example.data.model.*
import com.example.data.repository.FieldTrackRepository
import com.example.data.repository.RepoResult
import com.example.sync.SyncSummary
import com.example.tracking.LocationTrackingService
import com.example.tracking.TrackingRuntimeState
import com.example.tracking.TrackingStateHolder
import com.example.util.TimeAndGeoUtils
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class AppGate {
    SPLASH,
    LOGIN,
    DEVICE_BINDING,
    PERMISSION_ONBOARDING,
    MAIN
}

enum class FeedbackTone { SUCCESS, QUEUED, ERROR, INFO }

data class FeedbackBanner(
    val title: String,
    val message: String,
    val tone: FeedbackTone
)

data class AppUiState(
    val gate: AppGate = AppGate.SPLASH,
    val isBusy: Boolean = false,
    val user: SanitizedUser? = null,
    val config: UserConfig = UserConfig(),
    val featureSwitches: FeatureSwitches = FeatureSwitches(),
    val timezone: String = "Asia/Kolkata",
    val branch: BranchDoc? = null,
    val deviceId: String = "",
    val today: TodayResponse? = null,
    val tasks: List<TaskDoc> = emptyList(),
    val customers: List<CustomerDoc> = emptyList(),
    val locations: List<LocationDoc> = emptyList(),
    val selectedCustomerHistory: CustomerHistoryResponse? = null,
    val leaveBalances: List<LeaveBalanceDoc> = emptyList(),
    val leaveTypes: List<LeaveTypeDoc> = emptyList(),
    val leaveRequests: List<LeaveRequestDoc> = emptyList(),
    val reimbursementRates: ReimbursementSettingsDoc? = null,
    val reimbursements: List<ReimbursementClaimDoc> = emptyList(),
    val forms: List<FormTemplateDoc> = emptyList(),
    val formSubmissions: List<FormSubmissionDoc> = emptyList(),
    val notifications: List<NotificationDoc> = emptyList(),
    val unreadNotifications: Int = 0,
    val managerDashboard: DashboardResponse? = null,
    val teamRoster: List<TrackingRosterRow> = emptyList(),
    val teamCounts: TrackingRosterCounts = TrackingRosterCounts(),
    val selectedEmployeeDay: TrackingDayDetailResponse? = null,
    val healthStatusText: String? = null,
    val feedback: FeedbackBanner? = null
)

class FieldTrackViewModel(
    val repository: FieldTrackRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AppUiState(deviceId = repository.sessionStore.getOrCreateDeviceId())
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    val isDarkTheme: StateFlow<Boolean> = repository.sessionStore.isDarkTheme
    val baseUrl: StateFlow<String> = repository.sessionStore.baseUrl
    val trackingRuntime: StateFlow<TrackingRuntimeState> = TrackingStateHolder.state
    val isSyncing: StateFlow<Boolean> = repository.syncEngine.isSyncing
    val lastSyncSummary: StateFlow<SyncSummary> = repository.syncEngine.lastSyncSummary

    val pendingSyncCount: StateFlow<Int> = repository.totalPendingSyncCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val pendingPointsCount: StateFlow<Int> = repository.pendingPointsCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val pendingEvents: StateFlow<List<QueuedEventEntity>> = repository.pendingEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayLocalPoints: StateFlow<List<QueuedLocationPointEntity>> = repository.observeTodayLocalPoints()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayLocalGaps: StateFlow<List<LocalGapEventEntity>> = repository.observeTodayLocalGaps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.sessionStore.sessionExpiredEvent.collect { reason ->
                if (reason != null) {
                    _uiState.update {
                        it.copy(
                            gate = AppGate.LOGIN,
                            user = null,
                            today = null,
                            feedback = FeedbackBanner("Session Expired", reason, FeedbackTone.ERROR)
                        )
                    }
                    repository.sessionStore.consumeSessionExpiredEvent()
                }
            }
        }
        bootstrapSession()
    }

    fun bootstrapSession() {
        viewModelScope.launch {
            val store = repository.sessionStore
            val token = store.getToken()
            val cachedUser = store.getUser()
            if (token.isNullOrBlank() || cachedUser == null) {
                _uiState.update { it.copy(gate = AppGate.LOGIN) }
                return@launch
            }
            syncSessionSnapshotFromStore()
            // Refresh config online if reachable
            repository.refreshConfig()
            syncSessionSnapshotFromStore()
            routeAfterAuth()
        }
    }

    private fun syncSessionSnapshotFromStore() {
        val store = repository.sessionStore
        _uiState.update {
            it.copy(
                user = store.getUser(),
                config = store.getConfig(),
                featureSwitches = store.getFeatureSwitches(),
                timezone = store.getTimezone(),
                branch = store.getBranch(),
                deviceId = store.getOrCreateDeviceId()
            )
        }
    }

    private fun routeAfterAuth() {
        val user = repository.sessionStore.getUser()
        val nextGate = when {
            user == null -> AppGate.LOGIN
            user.deviceSetupStatus != "active" -> AppGate.DEVICE_BINDING
            !repository.sessionStore.isPermissionsOnboardingDone() -> AppGate.PERMISSION_ONBOARDING
            else -> AppGate.MAIN
        }
        _uiState.update { it.copy(gate = nextGate) }
        if (nextGate == AppGate.MAIN) {
            refreshAllHomeData()
        }
    }

    fun onAppResume() {
        val currentGate = _uiState.value.gate
        if (currentGate == AppGate.MAIN || currentGate == AppGate.DEVICE_BINDING) {
            viewModelScope.launch {
                val res = repository.refreshConfig()
                if (res is RepoResult.Success) {
                    syncSessionSnapshotFromStore()
                    if (currentGate == AppGate.DEVICE_BINDING && _uiState.value.user?.deviceSetupStatus == "active") {
                        routeAfterAuth()
                    }
                }
                if (_uiState.value.gate == AppGate.MAIN) {
                    refreshTodayAndNotifications()
                }
            }
        }
    }

    fun dismissFeedback() {
        _uiState.update { it.copy(feedback = null) }
    }

    fun showFeedback(title: String, message: String, tone: FeedbackTone) {
        _uiState.update { it.copy(feedback = FeedbackBanner(title, message, tone)) }
    }

    fun toggleDarkTheme(dark: Boolean) {
        repository.sessionStore.setDarkTheme(dark)
    }

    fun updateBaseUrl(url: String?) {
        repository.sessionStore.setBaseUrlOverride(url)
        _uiState.update { it.copy(healthStatusText = null) }
    }

    fun testServerConnection() {
        viewModelScope.launch {
            _uiState.update { it.copy(healthStatusText = "Testing connection...") }
            when (val res = repository.checkHealth()) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(healthStatusText = "Connected · ${res.data.service} (${res.data.storageMode})")
                }
                is RepoResult.Error -> _uiState.update {
                    it.copy(healthStatusText = "Failed: ${res.error.message}")
                }
                is RepoResult.Queued -> Unit
            }
        }
    }

    // --- Auth & Device Binding ---

    fun login(phone: String, password: String) {
        val trimmedIdentifier = phone.trim()
        if (trimmedIdentifier.isEmpty()) {
            showFeedback("Missing Credentials", "Please enter your mobile number or email.", FeedbackTone.ERROR)
            return
        }
        if (password.isBlank()) {
            showFeedback("Missing Credentials", "Please enter your password.", FeedbackTone.ERROR)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, feedback = null) }
            when (val res = repository.login(trimmedIdentifier, password)) {
                is RepoResult.Success -> {
                    syncSessionSnapshotFromStore()
                    _uiState.update { it.copy(isBusy = false) }
                    routeAfterAuth()
                }
                is RepoResult.Error -> {
                    val message = when (res.error.httpCode) {
                        400, 401 -> "Wrong mobile number/email or password"
                        else -> res.error.message
                    }
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            feedback = FeedbackBanner("Sign In Failed", message, FeedbackTone.ERROR)
                        )
                    }
                }
                is RepoResult.Queued -> _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun registerDevice(pin: String) {
        val cleanPin = pin.trim()
        if (!cleanPin.matches(Regex("^\\d{4,6}$"))) {
            showFeedback("Invalid PIN", "Enter the 4–6 digit device PIN provided by your administrator.", FeedbackTone.ERROR)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, feedback = null) }
            val deviceId = repository.sessionStore.getOrCreateDeviceId()
            when (val res = repository.registerDevice(deviceId, cleanPin)) {
                is RepoResult.Success -> {
                    syncSessionSnapshotFromStore()
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            feedback = FeedbackBanner("Device Approved", "This phone is now bound to your FieldTrack account.", FeedbackTone.SUCCESS)
                        )
                    }
                    routeAfterAuth()
                }
                is RepoResult.Error -> {
                    syncSessionSnapshotFromStore()
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            feedback = FeedbackBanner(
                                if (res.error.httpCode == 409) "Approval Required" else "Device Binding Failed",
                                res.error.message,
                                FeedbackTone.ERROR
                            )
                        )
                    }
                }
                is RepoResult.Queued -> _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun checkDeviceApprovalStatus() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            when (val res = repository.refreshConfig()) {
                is RepoResult.Success -> {
                    syncSessionSnapshotFromStore()
                    _uiState.update { it.copy(isBusy = false) }
                    if (res.data.deviceSetupStatus == "active") {
                        showFeedback("Approved", "Your administrator approved this device.", FeedbackTone.SUCCESS)
                        routeAfterAuth()
                    } else {
                        showFeedback("Still Pending", "Status is '${res.data.deviceSetupStatus}'. Waiting for admin approval.", FeedbackTone.INFO)
                    }
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Status Check Failed", res.error.message, FeedbackTone.ERROR)
                }
                is RepoResult.Queued -> _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun completePermissionOnboarding() {
        repository.sessionStore.setPermissionsOnboardingDone(true)
        _uiState.update { it.copy(gate = AppGate.MAIN) }
        refreshAllHomeData()
    }

    fun logout(context: android.content.Context) {
        val today = _uiState.value.today
        val localShiftActive = repository.sessionStore.getActiveShiftDate() ==
            TimeAndGeoUtils.todayDateKey(repository.sessionStore.getTimezone())
        if (today?.isActivelyClockedIn == true || localShiftActive) {
            showFeedback(
                "Clock OUT First",
                "Logout is blocked while you are clocked IN. Hold the OUT button to end your shift first.",
                FeedbackTone.ERROR
            )
            return
        }
        LocationTrackingService.stop(context)
        repository.sessionStore.clearSession()
        _uiState.value = AppUiState(
            gate = AppGate.LOGIN,
            deviceId = repository.sessionStore.getOrCreateDeviceId()
        )
    }

    // --- Home, Attendance & Sync ---

    fun refreshAllHomeData() {
        viewModelScope.launch {
            refreshTodayAndNotifications()
            loadTasks()
            loadCustomers(mine = true)
            if (_uiState.value.user?.isManagerOrAdmin == true) {
                loadTeamRoster()
            }
        }
    }

    fun refreshTodayAndNotifications() {
        viewModelScope.launch {
            when (val todayRes = repository.getMeToday()) {
                is RepoResult.Success -> _uiState.update { it.copy(today = todayRes.data) }
                else -> Unit
            }
            when (val notifRes = repository.getNotifications()) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(notifications = notifRes.data.data, unreadNotifications = notifRes.data.unreadCount)
                }
                else -> Unit
            }
        }
    }

    fun triggerManualSync() {
        viewModelScope.launch {
            val summary = repository.syncEngine.syncAllNow()
            val detail = buildString {
                if (summary.syncedPoints > 0) append("${summary.syncedPoints} points synced. ")
                if (summary.duplicatePoints > 0) append("${summary.duplicatePoints} duplicates skipped. ")
                if (summary.syncedEvents > 0) append("${summary.syncedEvents} events synced. ")
                if (summary.failedEvents > 0) append("${summary.failedEvents} failed. ")
                if (isEmpty()) append(summary.lastMessage ?: "Up to date.")
            }.trim()
            showFeedback(
                if (summary.failedEvents > 0) "Sync Partial" else "Sync Updated",
                detail,
                if (summary.failedEvents > 0) FeedbackTone.ERROR else FeedbackTone.SUCCESS
            )
            refreshTodayAndNotifications()
        }
    }

    fun clockIn(planNote: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, feedback = null) }
            val loc = repository.getFreshLocation()
            if (loc == null) {
                _uiState.update { it.copy(isBusy = false) }
                showFeedback(
                    "Location Unavailable",
                    "Turn on GPS and grant Fine Location permission before clocking IN.",
                    FeedbackTone.ERROR
                )
                return@launch
            }
            when (val res = repository.markAttendanceIn(planNote, loc)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Shift Started", "Attendance IN recorded and tracking is active.", FeedbackTone.SUCCESS)
                    refreshTodayAndNotifications()
                }
                is RepoResult.Queued -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Queued Offline", res.message, FeedbackTone.QUEUED)
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isBusy = false) }
                    val detail = if (res.error.code == "OUTSIDE_GEOFENCE" &&
                        res.error.distanceMeters != null && res.error.allowedRadiusMeters != null
                    ) {
                        "Outside allowed radius: you are ${res.error.distanceMeters.toInt()}m away (allowed: ${res.error.allowedRadiusMeters.toInt()}m)."
                    } else {
                        res.error.message
                    }
                    showFeedback("Cannot Clock IN", detail, FeedbackTone.ERROR)
                }
            }
        }
    }

    fun clockOut(endNote: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, feedback = null) }
            val loc = repository.getFreshLocation() ?: GeoPointInput(0.0, 0.0)
            when (val res = repository.markAttendanceOut(endNote, loc)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isBusy = false) }
                    val km = String.format("%.2f", res.data.attendanceDay.totalDistanceKm)
                    showFeedback("Shift Ended", "Attendance OUT recorded ($km km). Tracking stopped.", FeedbackTone.SUCCESS)
                    refreshTodayAndNotifications()
                }
                is RepoResult.Queued -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Queued Offline", res.message, FeedbackTone.QUEUED)
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Cannot Clock OUT", res.error.message, FeedbackTone.ERROR)
                }
            }
        }
    }

    // --- Visits ---

    fun checkInVisit(
        customerName: String,
        customerId: String? = null,
        locationId: String? = null,
        taskId: String? = null,
        eventType: String = "visit",
        peopleMetCount: Int = 1,
        notes: String = "",
        requiresApproval: Boolean = false,
        photoPath: String? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val loc = repository.getFreshLocation()
            if (loc == null) {
                _uiState.update { it.copy(isBusy = false) }
                showFeedback("Location Required", "Unable to acquire GPS fix for visit check-in.", FeedbackTone.ERROR)
                return@launch
            }
            when (val res = repository.visitCheckIn(
                customerName, customerId, locationId, taskId, eventType, peopleMetCount, notes, requiresApproval, loc, photoPath
            )) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isBusy = false) }
                    val v = res.data.visit
                    val flagNote = if (v.geofenceFlagged) {
                        " Flagged out of geofence (${v.geofenceDistanceMeters?.toInt() ?: 0}m away)."
                    } else ""
                    showFeedback(
                        "Checked In",
                        "Visit started at ${v.customerName}.$flagNote",
                        if (v.geofenceFlagged) FeedbackTone.INFO else FeedbackTone.SUCCESS
                    )
                    refreshTodayAndNotifications()
                    onDone()
                }
                is RepoResult.Queued -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Queued Offline", res.message, FeedbackTone.QUEUED)
                    onDone()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Check-In Failed", res.error.message, FeedbackTone.ERROR)
                }
            }
        }
    }

    fun checkOutVisit(
        visitId: String,
        eventType: String,
        peopleMetCount: Int,
        notes: String,
        photoPath: String?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val loc = repository.getFreshLocation()
            when (val res = repository.visitCheckOut(visitId, eventType, peopleMetCount, notes, loc, photoPath)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Checked Out", "Visit completed (${res.data.visit.durationMinutes} min).", FeedbackTone.SUCCESS)
                    refreshTodayAndNotifications()
                    onDone()
                }
                is RepoResult.Queued -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Queued Offline", res.message, FeedbackTone.QUEUED)
                    onDone()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Check-Out Failed", res.error.message, FeedbackTone.ERROR)
                }
            }
        }
    }

    // --- Phase 2: Tasks ---

    fun loadTasks() {
        viewModelScope.launch {
            when (val res = repository.getTasks()) {
                is RepoResult.Success -> _uiState.update { it.copy(tasks = res.data.data) }
                else -> Unit
            }
        }
    }

    fun createTask(req: CreateTaskRequest, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            when (val res = repository.createTask(req)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Task Created", res.data.task.title, FeedbackTone.SUCCESS)
                    loadTasks()
                    onDone()
                }
                is RepoResult.Queued -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Queued Offline", res.message, FeedbackTone.QUEUED)
                    onDone()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Task Error", res.error.message, FeedbackTone.ERROR)
                }
            }
        }
    }

    fun startTask(task: TaskDoc) {
        viewModelScope.launch {
            when (val res = repository.startTask(task.id, task.title)) {
                is RepoResult.Success -> {
                    showFeedback("Task Started", task.title, FeedbackTone.SUCCESS)
                    loadTasks()
                }
                is RepoResult.Queued -> showFeedback("Queued Offline", res.message, FeedbackTone.QUEUED)
                is RepoResult.Error -> showFeedback("Error", res.error.message, FeedbackTone.ERROR)
            }
        }
    }

    fun completeTask(task: TaskDoc, note: String, photoPath: String?, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val loc = repository.getFreshLocation()
            when (val res = repository.completeTask(task.id, task.title, note, loc, photoPath)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isBusy = false) }
                    val extra = buildString {
                        if (res.data.nextOccurrence != null) append(" Next occurrence scheduled (${res.data.nextOccurrence.dueDate}).")
                        if (res.data.visit != null) append(" Linked visit updated.")
                    }
                    showFeedback("Task Completed", "${task.title}.$extra", FeedbackTone.SUCCESS)
                    loadTasks()
                    refreshTodayAndNotifications()
                    onDone()
                }
                is RepoResult.Queued -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Queued Offline", res.message, FeedbackTone.QUEUED)
                    onDone()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Task Complete Failed", res.error.message, FeedbackTone.ERROR)
                }
            }
        }
    }

    // --- Phase 2: Customers & Locations ---

    fun loadCustomers(mine: Boolean = true, search: String? = null) {
        viewModelScope.launch {
            when (val res = repository.getCustomers(mine = mine, search = search)) {
                is RepoResult.Success -> _uiState.update { it.copy(customers = res.data.data) }
                else -> Unit
            }
            when (val locRes = repository.getLocations()) {
                is RepoResult.Success -> _uiState.update { it.copy(locations = locRes.data.data) }
                else -> Unit
            }
        }
    }

    fun loadCustomerHistory(customerId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(selectedCustomerHistory = null) }
            when (val res = repository.getCustomerHistory(customerId)) {
                is RepoResult.Success -> _uiState.update { it.copy(selectedCustomerHistory = res.data) }
                is RepoResult.Error -> showFeedback("History Error", res.error.message, FeedbackTone.ERROR)
                is RepoResult.Queued -> Unit
            }
        }
    }

    fun clearCustomerHistory() {
        _uiState.update { it.copy(selectedCustomerHistory = null) }
    }

    fun createCustomer(req: CreateCustomerRequest, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            when (val res = repository.createCustomer(req)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Customer Added", res.data.customer.name, FeedbackTone.SUCCESS)
                    loadCustomers(mine = true)
                    onDone()
                }
                is RepoResult.Queued -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Queued Offline", res.message, FeedbackTone.QUEUED)
                    onDone()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Add Customer Failed", res.error.message, FeedbackTone.ERROR)
                }
            }
        }
    }

    // --- Phase 2: Leave ---

    fun loadLeaveData() {
        viewModelScope.launch {
            when (val bal = repository.getLeaveBalance()) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(leaveBalances = bal.data.data, leaveTypes = bal.data.leaveTypes)
                }
                else -> Unit
            }
            when (val reqs = repository.getMyLeaveRequests()) {
                is RepoResult.Success -> _uiState.update { it.copy(leaveRequests = reqs.data.data) }
                else -> Unit
            }
        }
    }

    fun applyLeave(
        leaveTypeId: String,
        kind: String,
        fromDate: String,
        toDate: String,
        halfDay: String,
        permissionFromTime: String,
        permissionToTime: String,
        reason: String,
        attachmentPath: String?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            when (val res = repository.applyLeave(
                leaveTypeId, kind, fromDate, toDate, halfDay, permissionFromTime, permissionToTime, reason, attachmentPath
            )) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Leave Submitted", "Status: ${res.data.request.status}", FeedbackTone.SUCCESS)
                    loadLeaveData()
                    onDone()
                }
                is RepoResult.Queued -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Queued Offline", res.message, FeedbackTone.QUEUED)
                    onDone()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isBusy = false) }
                    val detail = if (res.error.code == "INSUFFICIENT_BALANCE" &&
                        res.error.availableDays != null && res.error.requestedDays != null
                    ) {
                        "Insufficient balance: requested ${res.error.requestedDays} day(s), available ${res.error.availableDays} day(s)."
                    } else {
                        res.error.message
                    }
                    showFeedback("Leave Rejected", detail, FeedbackTone.ERROR)
                }
            }
        }
    }

    fun cancelLeave(requestId: String) {
        viewModelScope.launch {
            when (val res = repository.cancelLeave(requestId)) {
                is RepoResult.Success -> {
                    showFeedback("Cancelled", "Leave request cancelled.", FeedbackTone.SUCCESS)
                    loadLeaveData()
                }
                is RepoResult.Queued -> showFeedback("Queued Offline", res.message, FeedbackTone.QUEUED)
                is RepoResult.Error -> showFeedback("Cancel Failed", res.error.message, FeedbackTone.ERROR)
            }
        }
    }

    // --- Phase 2: Reimbursement ---

    fun loadReimbursementData() {
        viewModelScope.launch {
            when (val rates = repository.getReimbursementRates()) {
                is RepoResult.Success -> _uiState.update { it.copy(reimbursementRates = rates.data) }
                else -> Unit
            }
            when (val mine = repository.getMyReimbursements()) {
                is RepoResult.Success -> _uiState.update { it.copy(reimbursements = mine.data.data) }
                else -> Unit
            }
        }
    }

    fun submitReimbursement(
        type: String,
        vehicleType: String?,
        date: String,
        distanceKm: Double,
        amount: Double,
        fromPlace: String,
        toPlace: String,
        description: String,
        attendanceDayId: String?,
        receiptPath: String?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            when (val res = repository.submitReimbursement(
                type, vehicleType, date, distanceKm, amount, fromPlace, toPlace, description, attendanceDayId, receiptPath
            )) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isBusy = false) }
                    val c = res.data.claim
                    val flag = if (c.exceedsTrackedFlag) " Flagged: claimed KM exceeds tracked distance (${c.trackedDistanceKm ?: 0.0} km)." else ""
                    showFeedback(
                        "Claim Submitted",
                        "Amount: ${c.amount}.$flag",
                        if (c.exceedsTrackedFlag) FeedbackTone.INFO else FeedbackTone.SUCCESS
                    )
                    loadReimbursementData()
                    onDone()
                }
                is RepoResult.Queued -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Queued Offline", res.message, FeedbackTone.QUEUED)
                    onDone()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Claim Failed", res.error.message, FeedbackTone.ERROR)
                }
            }
        }
    }

    // --- Phase 2: Forms ---

    fun loadFormsData() {
        viewModelScope.launch {
            when (val list = repository.getForms()) {
                is RepoResult.Success -> _uiState.update { it.copy(forms = list.data.data) }
                else -> Unit
            }
            when (val subs = repository.getMyFormSubmissions()) {
                is RepoResult.Success -> _uiState.update { it.copy(formSubmissions = subs.data.data) }
                else -> Unit
            }
        }
    }

    fun submitForm(
        form: FormTemplateDoc,
        answersJson: String,
        filePathsByFieldId: Map<String, String>,
        onMissingFields: (List<String>) -> Unit,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val loc = repository.getFreshLocation()
            when (val res = repository.submitForm(form.id, form.name, answersJson, loc, filePathsByFieldId)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Form Submitted", "${form.name} accepted by server.", FeedbackTone.SUCCESS)
                    loadFormsData()
                    onDone()
                }
                is RepoResult.Queued -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Queued Offline", res.message, FeedbackTone.QUEUED)
                    onDone()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isBusy = false) }
                    if (res.error.missingFields.isNotEmpty()) {
                        onMissingFields(res.error.missingFields)
                    }
                    showFeedback("Form Error", res.error.message, FeedbackTone.ERROR)
                }
            }
        }
    }

    // --- Notifications ---

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationRead(id)
            refreshTodayAndNotifications()
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsRead()
            refreshTodayAndNotifications()
        }
    }

    // --- Change Password ---

    fun changePassword(current: String, newPass: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            when (val res = repository.changePassword(current, newPass)) {
                is RepoResult.Success -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Password Updated", res.data.message, FeedbackTone.SUCCESS)
                    onDone()
                }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Password Error", res.error.message, FeedbackTone.ERROR)
                }
                is RepoResult.Queued -> _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    // --- Manager Team ---

    fun loadTeamRoster(date: String? = null, search: String? = null) {
        if (_uiState.value.user?.isManagerOrAdmin != true) return
        viewModelScope.launch {
            when (val dash = repository.getManagerDashboard(date)) {
                is RepoResult.Success -> _uiState.update { it.copy(managerDashboard = dash.data) }
                else -> Unit
            }
            when (val roster = repository.getTeamRoster(date, search)) {
                is RepoResult.Success -> _uiState.update {
                    it.copy(teamRoster = roster.data.data, teamCounts = roster.data.counts)
                }
                is RepoResult.Error -> showFeedback("Team Load Error", roster.error.message, FeedbackTone.ERROR)
                is RepoResult.Queued -> Unit
            }
        }
    }

    fun loadEmployeeDay(userId: String, date: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, selectedEmployeeDay = null) }
            when (val res = repository.getEmployeeDayDetail(userId, date)) {
                is RepoResult.Success -> _uiState.update { it.copy(isBusy = false, selectedEmployeeDay = res.data) }
                is RepoResult.Error -> {
                    _uiState.update { it.copy(isBusy = false) }
                    showFeedback("Employee Detail Error", res.error.message, FeedbackTone.ERROR)
                }
                is RepoResult.Queued -> _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun clearEmployeeDay() {
        _uiState.update { it.copy(selectedEmployeeDay = null) }
    }

    fun approveOrRejectVisit(visitId: String, approve: Boolean, employeeId: String) {
        viewModelScope.launch {
            val res = if (approve) repository.approveVisit(visitId) else repository.rejectVisit(visitId)
            when (res) {
                is RepoResult.Success -> {
                    showFeedback(
                        if (approve) "Visit Approved" else "Visit Rejected",
                        "Updated approval status for ${res.data.visit.customerName}.",
                        FeedbackTone.SUCCESS
                    )
                    loadEmployeeDay(employeeId)
                }
                is RepoResult.Error -> showFeedback("Action Failed", res.error.message, FeedbackTone.ERROR)
                is RepoResult.Queued -> Unit
            }
        }
    }

    class Factory(private val repo: FieldTrackRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = FieldTrackViewModel(repo) as T
    }
}
