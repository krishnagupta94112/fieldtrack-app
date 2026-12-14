package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppUiState
import com.example.ui.viewmodel.FeedbackTone
import com.example.util.TimeAndGeoUtils

@Composable
fun SplashScreen() {
    AuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(AuroraCyan, AuroraBlue, AuroraViolet))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = "FieldTrack Logo",
                    tint = Color.White,
                    modifier = Modifier.size(48.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "FieldTrack",
                style = MaterialTheme.typography.displayLarge,
                color = LocalGlassColors.current.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Field Operations & Route Telemetry",
                style = MaterialTheme.typography.bodyMedium,
                color = LocalGlassColors.current.textSecondary
            )
            Spacer(Modifier.height(32.dp))
            CircularProgressIndicator(color = AuroraBlue, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
fun LoginScreen(
    uiState: AppUiState,
    baseUrl: String,
    onLogin: (String, String) -> Unit,
    onUpdateBaseUrl: (String?) -> Unit,
    onTestHealth: () -> Unit,
    onDismissFeedback: () -> Unit
) {
    val glass = LocalGlassColors.current
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }

    AuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            verticalArrangement = Arrangement.Center
        ) {
            // Brand header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(listOf(AuroraCyan, AuroraBlue, AuroraViolet))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.MyLocation, contentDescription = "FieldTrack", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Column {
                    Text("FieldTrack", style = MaterialTheme.typography.headlineLarge, color = glass.textPrimary)
                    Text("Employee & Manager Mobile App", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                }
            }

            Spacer(Modifier.height(28.dp))

            uiState.feedback?.let { banner ->
                BannerAlertCard(
                    title = banner.title,
                    body = banner.message,
                    color = if (banner.tone == FeedbackTone.ERROR) StatusDangerRed else AuroraBlue,
                    icon = if (banner.tone == FeedbackTone.ERROR) Icons.Filled.ErrorOutline else Icons.Filled.Info,
                    actionLabel = "Dismiss",
                    onAction = onDismissFeedback
                )
                Spacer(Modifier.height(16.dp))
            }

            GlassCard(elevated = true, contentPadding = PaddingValues(22.dp)) {
                Text("Sign In", style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Use your registered phone number or work email.",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Spacer(Modifier.height(20.dp))

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone or Email") },
                    placeholder = { Text("+919800000011 or email") },
                    leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_phone_input")
                )

                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password"
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_password_input")
                )

                Spacer(Modifier.height(22.dp))

                GradientActionButton(
                    text = "Sign In",
                    onClick = { onLogin(phone, password) },
                    loading = uiState.isBusy,
                    icon = Icons.Filled.Login,
                    modifier = Modifier.fillMaxWidth(),
                    tag = "login_submit_button"
                )
            }

            Spacer(Modifier.height(18.dp))

            // Server endpoint bar for LAN phone testing
            GlassCard(
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                onClick = { showServerDialog = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Dns, contentDescription = "Server URL", tint = AuroraTeal)
                        Column {
                            Text("Backend Server URL", style = MaterialTheme.typography.labelMedium, color = glass.textSecondary)
                            Text(baseUrl, style = MaterialTheme.typography.bodySmall, color = glass.textPrimary)
                        }
                    }
                    Text("Change", style = MaterialTheme.typography.labelLarge, color = AuroraBlue)
                }
            }
        }

        if (showServerDialog) {
            ServerUrlDialog(
                currentUrl = baseUrl,
                healthStatus = uiState.healthStatusText,
                onSave = {
                    onUpdateBaseUrl(it)
                    showServerDialog = false
                },
                onTest = onTestHealth,
                onDismiss = { showServerDialog = false }
            )
        }
    }
}

@Composable
fun ServerUrlDialog(
    currentUrl: String,
    healthStatus: String?,
    onSave: (String?) -> Unit,
    onTest: () -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(currentUrl) { mutableStateOf(currentUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Backend Server URL") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Emulator: http://10.0.2.2:3000\nSame Wi-Fi phone: http://<laptop-LAN-IP>:3000\nProduction: https://your-domain.com",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Base URL") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("server_url_input")
                )
                if (!healthStatus.isNullOrBlank()) {
                    Text(healthStatus, style = MaterialTheme.typography.labelMedium, color = AuroraTeal)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onSave(draft); onTest() }) {
                        Text("Save & Test")
                    }
                    TextButton(onClick = { onSave(null) }) {
                        Text("Reset Default")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(draft) }, modifier = Modifier.testTag("server_url_save_button")) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun DeviceBindingScreen(
    uiState: AppUiState,
    onBindDevice: (String) -> Unit,
    onCheckStatus: () -> Unit,
    onSignOut: () -> Unit,
    onDismissFeedback: () -> Unit
) {
    val glass = LocalGlassColors.current
    val status = uiState.user?.deviceSetupStatus ?: "pending"
    val isWaitingApproval = status == "reset-requested"
    var pin by remember { mutableStateOf("") }

    AuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            uiState.feedback?.let { banner ->
                BannerAlertCard(
                    title = banner.title,
                    body = banner.message,
                    color = when (banner.tone) {
                        FeedbackTone.ERROR -> StatusDangerRed
                        FeedbackTone.SUCCESS -> StatusWorkingGreen
                        else -> StatusAmber
                    },
                    icon = Icons.Filled.Security,
                    actionLabel = "Dismiss",
                    onAction = onDismissFeedback
                )
                Spacer(Modifier.height(16.dp))
            }

            GlassCard(elevated = true, contentPadding = PaddingValues(24.dp)) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background((if (isWaitingApproval) StatusAmber else AuroraBlue).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isWaitingApproval) Icons.Filled.HourglassTop else Icons.Filled.PhonelinkLock,
                        contentDescription = null,
                        tint = if (isWaitingApproval) StatusAmber else AuroraBlue,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = if (isWaitingApproval) "Waiting for Admin Approval" else "Bind This Device",
                    style = MaterialTheme.typography.headlineMedium,
                    color = glass.textPrimary
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = if (isWaitingApproval) {
                        "Your account is already bound to another phone. A device-change request has been sent to your administrator. Attendance and route tracking stay locked until your admin approves this device."
                    } else {
                        "Enter the 4–6 digit device PIN provided by your FieldTrack administrator to securely register this phone."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                )

                Spacer(Modifier.height(16.dp))

                GlassCard(cornerRadius = 16.dp, contentPadding = PaddingValues(14.dp)) {
                    Text("Account", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                    Text("${uiState.user?.name ?: ""} (${uiState.user?.employeeCode ?: ""})", style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text("Device ID", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                    Text(uiState.deviceId, style = TabularMetricStyle.copy(fontSize = 15.sp, lineHeight = 20.sp), color = AuroraCyan)
                }

                Spacer(Modifier.height(18.dp))

                if (isWaitingApproval) {
                    StatusPill(label = "Status: Waiting for Approval", color = StatusAmber, icon = Icons.Filled.LockClock)
                    Spacer(Modifier.height(18.dp))
                    GradientActionButton(
                        text = "Check Approval Status",
                        onClick = onCheckStatus,
                        loading = uiState.isBusy,
                        icon = Icons.Filled.Refresh,
                        modifier = Modifier.fillMaxWidth(),
                        tag = "check_approval_button"
                    )
                } else {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
                        label = { Text("Admin Device PIN (4–6 digits)") },
                        leadingIcon = { Icon(Icons.Outlined.Pin, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("device_pin_input")
                    )
                    Spacer(Modifier.height(18.dp))
                    GradientActionButton(
                        text = "Register This Phone",
                        onClick = { onBindDevice(pin) },
                        loading = uiState.isBusy,
                        icon = Icons.Filled.VerifiedUser,
                        modifier = Modifier.fillMaxWidth(),
                        tag = "register_device_button"
                    )
                }

                Spacer(Modifier.height(12.dp))
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Sign Out & Switch Account", color = glass.textSecondary)
                }
            }
        }
    }
}

@Composable
fun PermissionOnboardingScreen(
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val glass = LocalGlassColors.current
    var step by remember { mutableIntStateOf(0) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var showOemGuide by remember { mutableStateOf(false) }

    val fineGranted = remember(refreshTick) { TimeAndGeoUtils.hasFineLocation(context) }
    val bgGranted = remember(refreshTick) { TimeAndGeoUtils.hasBackgroundLocation(context) }
    val notifGranted = remember(refreshTick) { TimeAndGeoUtils.hasNotificationsPermission(context) }
    val cameraGranted = remember(refreshTick) { TimeAndGeoUtils.hasCameraPermission(context) }
    val batteryExempt = remember(refreshTick) { TimeAndGeoUtils.isIgnoringBatteryOptimizations(context) }

    val singlePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshTick++ }

    val multiPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refreshTick++ }

    data class PermStep(
        val title: String,
        val why: String,
        val granted: Boolean,
        val icon: ImageVector,
        val actionLabel: String,
        val onRequest: () -> Unit
    )

    val steps = listOf(
        PermStep(
            title = "Precise Location",
            why = "FieldTrack needs GPS location to verify Attendance IN/OUT geofences, record your work route, and geo-tag customer visits.",
            granted = fineGranted,
            icon = Icons.Filled.MyLocation,
            actionLabel = "Grant Fine Location",
            onRequest = {
                multiPermLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            }
        ),
        PermStep(
            title = "Background Location",
            why = "Select 'Allow all the time' so your work route continues recording when your screen is locked between IN and OUT. FieldTrack never tracks outside work hours.",
            granted = bgGranted,
            icon = Icons.Filled.Route,
            actionLabel = "Allow All The Time",
            onRequest = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    singlePermLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                } else {
                    refreshTick++
                }
            }
        ),
        PermStep(
            title = "Notifications",
            why = "Shows the live tracking status bar during your shift and alerts you immediately if GPS drops, mock location is detected, or tasks are due.",
            granted = notifGranted,
            icon = Icons.Filled.NotificationsActive,
            actionLabel = "Allow Notifications",
            onRequest = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    singlePermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    refreshTick++
                }
            }
        ),
        PermStep(
            title = "Camera Photo Proof",
            why = "Lets you capture geo-tagged visit photos, task completion proof, receipts, and field audit form images.",
            granted = cameraGranted,
            icon = Icons.Filled.CameraAlt,
            actionLabel = "Allow Camera",
            onRequest = { singlePermLauncher.launch(Manifest.permission.CAMERA) }
        ),
        PermStep(
            title = "Battery Optimization Exemption",
            why = "Prevents Android from pausing route tracking while your phone is in your pocket. Recommended for Xiaomi, Oppo, Vivo, and Realme phones.",
            granted = batteryExempt,
            icon = Icons.Filled.BatteryChargingFull,
            actionLabel = "Open Battery Settings",
            onRequest = {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                runCatching { context.startActivity(intent) }.onFailure {
                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
                refreshTick++
            }
        )
    )

    val current = steps[step.coerceIn(0, steps.lastIndex)]

    AuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Setup ${step + 1} of ${steps.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = AuroraCyan
                )
                TextButton(onClick = onFinished, modifier = Modifier.testTag("permissions_skip_button")) {
                    Text("Continue to App", color = glass.textSecondary)
                }
            }

            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { (step + 1).toFloat() / steps.size.toFloat() },
                color = AuroraBlue,
                trackColor = glass.glassBorderBottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            )

            Spacer(Modifier.height(28.dp))

            GlassCard(elevated = true, contentPadding = PaddingValues(24.dp)) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background((if (current.granted) StatusWorkingGreen else AuroraBlue).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (current.granted) Icons.Filled.CheckCircle else current.icon,
                        contentDescription = current.title,
                        tint = if (current.granted) StatusWorkingGreen else AuroraBlue,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(Modifier.height(18.dp))
                Text(current.title, style = MaterialTheme.typography.headlineMedium, color = glass.textPrimary)
                Spacer(Modifier.height(10.dp))
                Text(current.why, style = MaterialTheme.typography.bodyLarge, color = glass.textSecondary)
                Spacer(Modifier.height(18.dp))

                StatusPill(
                    label = if (current.granted) "Granted & Ready" else "Recommended for Field Tracking",
                    color = if (current.granted) StatusWorkingGreen else StatusAmber
                )

                Spacer(Modifier.height(22.dp))

                GradientActionButton(
                    text = if (current.granted) "Re-Check Status" else current.actionLabel,
                    onClick = {
                        current.onRequest()
                        refreshTick++
                    },
                    icon = current.icon,
                    modifier = Modifier.fillMaxWidth(),
                    tag = "permission_grant_button"
                )

                if (step == 4) {
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = { showOemGuide = !showOemGuide },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(if (showOemGuide) "Hide Xiaomi / Oppo / Vivo / Realme Guide" else "Xiaomi / Oppo / Vivo / Realme Guide")
                    }
                    if (showOemGuide) {
                        Spacer(Modifier.height(10.dp))
                        OemBatteryGuidanceCard()
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step-- },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text("Back")
                    }
                }
                Button(
                    onClick = {
                        refreshTick++
                        if (step < steps.lastIndex) step++ else onFinished()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("permission_next_button"),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(if (step < steps.lastIndex) "Next Step" else "Finish Setup", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun OemBatteryGuidanceCard() {
    val glass = LocalGlassColors.current
    GlassCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
        Text("OEM Background Restrictions", style = MaterialTheme.typography.titleMedium, color = StatusAmber)
        Spacer(Modifier.height(6.dp))
        Text(
            "• Xiaomi / Redmi / POCO (MIUI/HyperOS): Settings → Apps → FieldTrack → Autostart ON, Battery saver → No restrictions.\n" +
                "• Oppo / Realme (ColorOS/Realme UI): App Info → Battery usage → Allow background activity & Allow auto-launch.\n" +
                "• Vivo / iQOO (Funtouch): Battery → Background power consumption management → FieldTrack → Don't restrict.\n" +
                "• Samsung (One UI): Battery → Background usage limits → add FieldTrack to Never sleeping apps.",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
        )
    }
}
