package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.CustomerDoc
import com.example.data.model.VisitDoc
import com.example.ui.components.AuroraBackground
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppGate
import com.example.ui.viewmodel.FieldTrackViewModel

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    TEAM("Team", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_team"),
    TASKS("Tasks", Icons.Filled.TaskAlt, Icons.Outlined.TaskAlt, "nav_tasks"),
    CUSTOMERS("Customers", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_customers"),
    MORE("More", Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz, "nav_more")
}

private enum class HomeSubScreen { ROOT, MAP, MY_DAY }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FieldTrackApplication
        setContent {
            val vm: FieldTrackViewModel = viewModel(factory = FieldTrackViewModel.Factory(app.container.repository))
            val isDark by vm.isDarkTheme.collectAsStateWithLifecycle()

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                )
            }

            FieldTrackTheme(darkTheme = isDark) {
                FieldTrackRoot(vm = vm, isDarkTheme = isDark)
            }
        }
    }
}

@Composable
private fun FieldTrackRoot(
    vm: FieldTrackViewModel,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val baseUrl by vm.baseUrl.collectAsStateWithLifecycle()
    val trackingRuntime by vm.trackingRuntime.collectAsStateWithLifecycle()
    val isSyncing by vm.isSyncing.collectAsStateWithLifecycle()
    val lastSyncSummary by vm.lastSyncSummary.collectAsStateWithLifecycle()
    val pendingSyncCount by vm.pendingSyncCount.collectAsStateWithLifecycle()
    val pendingPointsCount by vm.pendingPointsCount.collectAsStateWithLifecycle()
    val pendingEvents by vm.pendingEvents.collectAsStateWithLifecycle()
    val localPoints by vm.todayLocalPoints.collectAsStateWithLifecycle()
    val localGaps by vm.todayLocalGaps.collectAsStateWithLifecycle()

    // Contract: refresh GET /api/mobile/config on app resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.onAppResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    when (uiState.gate) {
        AppGate.SPLASH -> SplashScreen()

        AppGate.LOGIN -> LoginScreen(
            uiState = uiState,
            baseUrl = baseUrl,
            onLogin = vm::login,
            onUpdateBaseUrl = vm::updateBaseUrl,
            onTestHealth = vm::testServerConnection,
            onDismissFeedback = vm::dismissFeedback
        )

        AppGate.DEVICE_BINDING -> DeviceBindingScreen(
            uiState = uiState,
            onBindDevice = vm::registerDevice,
            onCheckStatus = vm::checkDeviceApprovalStatus,
            onSignOut = { vm.logout(context) },
            onDismissFeedback = vm::dismissFeedback
        )

        AppGate.PERMISSION_ONBOARDING -> PermissionOnboardingScreen(
            onFinished = vm::completePermissionOnboarding
        )

        AppGate.MAIN -> MainAppShell(
            vm = vm,
            uiState = uiState,
            isDarkTheme = isDarkTheme,
            baseUrl = baseUrl,
            trackingRuntime = trackingRuntime,
            isSyncing = isSyncing,
            lastSyncSummary = lastSyncSummary,
            pendingSyncCount = pendingSyncCount,
            pendingPointsCount = pendingPointsCount,
            pendingEvents = pendingEvents,
            localPoints = localPoints,
            localGaps = localGaps
        )
    }
}

@Composable
private fun MainAppShell(
    vm: FieldTrackViewModel,
    uiState: com.example.ui.viewmodel.AppUiState,
    isDarkTheme: Boolean,
    baseUrl: String,
    trackingRuntime: com.example.tracking.TrackingRuntimeState,
    isSyncing: Boolean,
    lastSyncSummary: com.example.sync.SyncSummary,
    pendingSyncCount: Int,
    pendingPointsCount: Int,
    pendingEvents: List<com.example.data.local.QueuedEventEntity>,
    localPoints: List<com.example.data.local.QueuedLocationPointEntity>,
    localGaps: List<com.example.data.local.LocalGapEventEntity>
) {
    val context = LocalContext.current
    val switches = uiState.featureSwitches
    val isManager = uiState.user?.isManagerOrAdmin == true

    // Strictly hide Team tab for employees; respect company feature switches
    val visibleTabs = remember(isManager, switches) {
        buildList {
            add(MainTab.HOME)
            if (isManager) add(MainTab.TEAM)
            if (switches.tasks) add(MainTab.TASKS)
            add(MainTab.CUSTOMERS)
            add(MainTab.MORE)
        }
    }

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var homeSub by remember { mutableStateOf(HomeSubScreen.ROOT) }
    var moreSub by remember { mutableStateOf(MoreSubScreen.HUB) }

    var showCheckInModal by remember { mutableStateOf(false) }
    var checkInPresetCustomer by remember { mutableStateOf<CustomerDoc?>(null) }
    var checkOutVisit by remember { mutableStateOf<VisitDoc?>(null) }

    val resolvePhotoUrl: (String?) -> String? = remember(baseUrl) {
        { path -> vm.repository.apiFactory.resolveUploadUrl(path) }
    }

    val geoLat = trackingRuntime.lastLat ?: uiState.today?.attendanceDay?.lastLocation?.lat
    val geoLng = trackingRuntime.lastLng ?: uiState.today?.attendanceDay?.lastLocation?.lng

    AuroraBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 840.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = LocalGlassColors.current.glassFill,
                        modifier = Modifier.statusBarsPadding().navigationBarsPadding()
                    ) {
                        Spacer(Modifier.height(16.dp))
                        visibleTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = {
                                    currentTab = tab
                                    homeSub = HomeSubScreen.ROOT
                                    moreSub = MoreSubScreen.HUB
                                    if (tab == MainTab.TEAM) vm.loadTeamRoster()
                                    if (tab == MainTab.TASKS) vm.loadTasks()
                                    if (tab == MainTab.CUSTOMERS) vm.loadCustomers()
                                },
                                icon = {
                                    Icon(
                                        if (currentTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                ) {
                    when (currentTab) {
                        MainTab.HOME -> when (homeSub) {
                            HomeSubScreen.ROOT -> HomeScreen(
                                uiState = uiState,
                                trackingRuntime = trackingRuntime,
                                localPoints = localPoints,
                                pendingSyncCount = pendingSyncCount,
                                pendingPointsCount = pendingPointsCount,
                                isSyncing = isSyncing,
                                lastSyncSummary = lastSyncSummary,
                                localActiveInTimeIso = vm.repository.sessionStore.getActiveShiftInTime(),
                                onClockIn = vm::clockIn,
                                onClockOut = vm::clockOut,
                                onOpenCheckIn = {
                                    checkInPresetCustomer = null
                                    showCheckInModal = true
                                },
                                onOpenCheckOut = { checkOutVisit = it },
                                onOpenMap = { homeSub = HomeSubScreen.MAP },
                                onOpenMyDay = { homeSub = HomeSubScreen.MY_DAY },
                                onOpenNotifications = {
                                    currentTab = MainTab.MORE
                                    moreSub = MoreSubScreen.NOTIFICATIONS
                                    vm.refreshTodayAndNotifications()
                                },
                                onSyncNow = vm::triggerManualSync,
                                onRefresh = vm::refreshAllHomeData,
                                onDismissFeedback = vm::dismissFeedback
                            )
                            HomeSubScreen.MAP -> RouteMapScreen(
                                localPoints = localPoints,
                                today = uiState.today,
                                trackingRuntime = trackingRuntime,
                                onBack = { homeSub = HomeSubScreen.ROOT }
                            )
                            HomeSubScreen.MY_DAY -> MyDayScreen(
                                today = uiState.today,
                                localGaps = localGaps,
                                timezone = uiState.timezone,
                                resolvePhotoUrl = resolvePhotoUrl,
                                onBack = { homeSub = HomeSubScreen.ROOT },
                                localPoints = localPoints,
                                trackingRuntime = trackingRuntime
                            )
                        }

                        MainTab.TEAM -> if (isManager) {
                            TeamScreen(
                                dashboard = uiState.managerDashboard,
                                roster = uiState.teamRoster,
                                counts = uiState.teamCounts,
                                selectedEmployeeDay = uiState.selectedEmployeeDay,
                                timezone = uiState.timezone,
                                resolvePhotoUrl = resolvePhotoUrl,
                                onSearch = { q -> vm.loadTeamRoster(search = q) },
                                onSelectEmployee = { uid -> vm.loadEmployeeDay(uid) },
                                onCloseEmployee = vm::clearEmployeeDay,
                                onApproveVisit = vm::approveOrRejectVisit
                            )
                        }

                        MainTab.TASKS -> TasksScreen(
                            tasks = uiState.tasks,
                            customers = uiState.customers,
                            canCreateTasks = switches.employeeCanCreateTasks,
                            photoProofEnabled = switches.photoProof,
                            timezone = uiState.timezone,
                            geoLat = geoLat,
                            geoLng = geoLng,
                            isBusy = uiState.isBusy,
                            onRefresh = vm::loadTasks,
                            onStartTask = vm::startTask,
                            onCompleteTask = vm::completeTask,
                            onCreateTask = vm::createTask
                        )

                        MainTab.CUSTOMERS -> CustomersScreen(
                            customers = uiState.customers,
                            selectedHistory = uiState.selectedCustomerHistory,
                            canAddCustomer = switches.employeeCanAddCustomers,
                            isClockedIn = uiState.today?.isActivelyClockedIn == true,
                            isBusy = uiState.isBusy,
                            timezone = uiState.timezone,
                            resolvePhotoUrl = resolvePhotoUrl,
                            onSearch = { mine, q -> vm.loadCustomers(mine = mine, search = q) },
                            onOpenHistory = vm::loadCustomerHistory,
                            onCloseHistory = vm::clearCustomerHistory,
                            onCheckInCustomer = { customer ->
                                checkInPresetCustomer = customer
                                showCheckInModal = true
                            },
                            onCreateCustomer = vm::createCustomer,
                            userName = uiState.user?.name ?: "FT",
                            feedback = uiState.feedback,
                            onDismissFeedback = vm::dismissFeedback,
                            onClaimCustomer = vm::claimCustomer
                        )

                        MainTab.MORE -> when (moreSub) {
                            MoreSubScreen.HUB -> MoreHubScreen(
                                unreadNotifications = uiState.unreadNotifications,
                                pendingEvents = pendingEvents,
                                pendingPointsCount = pendingPointsCount,
                                onNavigate = { dest ->
                                    moreSub = dest
                                    when (dest) {
                                        MoreSubScreen.LEAVE -> vm.loadLeaveData()
                                        MoreSubScreen.REIMBURSEMENT -> vm.loadReimbursementData()
                                        MoreSubScreen.FORMS -> vm.loadFormsData()
                                        MoreSubScreen.NOTIFICATIONS -> vm.refreshTodayAndNotifications()
                                        else -> Unit
                                    }
                                },
                                onSyncNow = vm::triggerManualSync,
                                userName = uiState.user?.name?.ifBlank { "Field Executive" } ?: "Field Executive",
                                userSubtitle = buildString {
                                    append(uiState.user?.jobTitle?.ifBlank { uiState.user.role.replaceFirstChar { it.uppercase() } } ?: "Field Executive")
                                    uiState.branch?.name?.takeIf { it.isNotBlank() }?.let { append(" • $it") }
                                },
                                onOpenMyDay = {
                                    currentTab = MainTab.HOME
                                    homeSub = HomeSubScreen.MY_DAY
                                }
                            )
                            MoreSubScreen.LEAVE -> LeaveScreen(
                                balances = uiState.leaveBalances,
                                leaveTypes = uiState.leaveTypes,
                                requests = uiState.leaveRequests,
                                timezone = uiState.timezone,
                                geoLat = geoLat,
                                geoLng = geoLng,
                                isBusy = uiState.isBusy,
                                onRefresh = vm::loadLeaveData,
                                onApply = vm::applyLeave,
                                onCancel = vm::cancelLeave,
                                onBack = { moreSub = MoreSubScreen.HUB }
                            )
                            MoreSubScreen.REIMBURSEMENT -> ReimbursementScreen(
                                rates = uiState.reimbursementRates,
                                claims = uiState.reimbursements,
                                today = uiState.today,
                                timezone = uiState.timezone,
                                geoLat = geoLat,
                                geoLng = geoLng,
                                isBusy = uiState.isBusy,
                                onRefresh = vm::loadReimbursementData,
                                onSubmitClaim = vm::submitReimbursement,
                                onBack = { moreSub = MoreSubScreen.HUB }
                            )
                            MoreSubScreen.FORMS -> FormsScreen(
                                forms = uiState.forms,
                                submissions = uiState.formSubmissions,
                                timezone = uiState.timezone,
                                geoLat = geoLat,
                                geoLng = geoLng,
                                isBusy = uiState.isBusy,
                                onRefresh = vm::loadFormsData,
                                onSubmitForm = vm::submitForm,
                                onBack = { moreSub = MoreSubScreen.HUB }
                            )
                            MoreSubScreen.NOTIFICATIONS -> NotificationsScreen(
                                notifications = uiState.notifications,
                                timezone = uiState.timezone,
                                onMarkRead = vm::markNotificationRead,
                                onMarkAllRead = vm::markAllNotificationsRead,
                                onBack = { moreSub = MoreSubScreen.HUB }
                            )
                            MoreSubScreen.SETTINGS -> SettingsProfileScreen(
                                uiState = uiState,
                                isDarkTheme = isDarkTheme,
                                baseUrl = baseUrl,
                                pendingSyncCount = pendingSyncCount,
                                isSyncing = isSyncing,
                                lastSyncSummary = lastSyncSummary,
                                onToggleTheme = vm::toggleDarkTheme,
                                onUpdateBaseUrl = vm::updateBaseUrl,
                                onTestHealth = vm::testServerConnection,
                                onSyncNow = vm::triggerManualSync,
                                onChangePassword = vm::changePassword,
                                onLogout = { vm.logout(context) },
                                onBack = { moreSub = MoreSubScreen.HUB }
                            )
                        }
                    }

                    // Detached Floating Frosted Liquid Glass Bottom Navigation Pill
                    if (!isWideScreen) {
                        GlassBottomNavBar(
                            tabs = visibleTabs,
                            currentTab = currentTab,
                            unreadNotifications = uiState.unreadNotifications,
                            onSelect = { tab ->
                                currentTab = tab
                                homeSub = HomeSubScreen.ROOT
                                moreSub = MoreSubScreen.HUB
                                if (tab == MainTab.TEAM) vm.loadTeamRoster()
                                if (tab == MainTab.TASKS) vm.loadTasks()
                                if (tab == MainTab.CUSTOMERS) vm.loadCustomers()
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }

    if (showCheckInModal) {
        VisitCheckInModal(
            customers = uiState.customers,
            initialCustomer = checkInPresetCustomer,
            geoLat = geoLat,
            geoLng = geoLng,
            timezone = uiState.timezone,
            photoProofEnabled = switches.photoProof,
            isBusy = uiState.isBusy,
            errorBanner = uiState.feedback,
            onDismissError = vm::dismissFeedback,
            onSubmit = { name, custId, eventType, people, notes, reqApp, photo ->
                vm.checkInVisit(
                    customerName = name,
                    customerId = custId,
                    eventType = eventType,
                    peopleMetCount = people,
                    notes = notes,
                    requiresApproval = reqApp,
                    photoPath = photo
                ) {
                    showCheckInModal = false
                    checkInPresetCustomer = null
                }
            },
            onDismiss = {
                showCheckInModal = false
                checkInPresetCustomer = null
            }
        )
    }

    checkOutVisit?.let { visit ->
        VisitCheckOutModal(
            visit = visit,
            geoLat = geoLat,
            geoLng = geoLng,
            timezone = uiState.timezone,
            photoProofEnabled = switches.photoProof,
            isBusy = uiState.isBusy,
            errorBanner = uiState.feedback,
            onDismissError = vm::dismissFeedback,
            onSubmit = { eventType, people, notes, photo ->
                vm.checkOutVisit(visit.id, eventType, people, notes, photo) {
                    checkOutVisit = null
                }
            },
            onDismiss = { checkOutVisit = null }
        )
    }
}

@Composable
private fun GlassBottomNavBar(
    tabs: List<MainTab>,
    currentTab: MainTab,
    unreadNotifications: Int,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(30.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (glass.isDark) 22.dp else 12.dp,
                shape = shape,
                spotColor = AuroraIndigo.copy(alpha = 0.32f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(glass.glassFillElevated, glass.glassPill))
            )
            .border(
                width = 1.1.dp,
                brush = Brush.verticalGradient(listOf(glass.glassBorderTop, glass.glassBorderBottom)),
                shape = shape
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val selected = tab == currentTab
            val tint = if (selected) AuroraCyan else glass.textSecondary
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 54.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        if (selected) Brush.verticalGradient(listOf(AuroraBlue.copy(alpha = 0.22f), AuroraViolet.copy(alpha = 0.16f)))
                        else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                    )
                    .clickable { onSelect(tab) }
                    .testTag(tab.tag)
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    if (tab == MainTab.MORE && unreadNotifications > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(StatusDangerRed)
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .width(if (selected) 26.dp else 0.dp)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(AuroraCyan, AuroraViolet)))
                )
            }
        }
    }
}
