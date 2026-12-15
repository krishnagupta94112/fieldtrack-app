package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.AppUiState
import com.example.ui.viewmodel.FeedbackTone
import com.example.util.TimeAndGeoUtils

/**
 * 14-splash: Cosmic aurora canvas, luminous 3D-style Liquid Glass location pin,
 * bold FieldTrack wordmark, cyan subtitle, and 3 animated bottom dots.
 */
@Composable
fun SplashScreen() {
    val glass = LocalGlassColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "splash_dots")
    val dot1 by infiniteTransition.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "d1"
    )
    val dot2 by infiniteTransition.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700, delayMillis = 200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "d2"
    )
    val dot3 by infiniteTransition.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700, delayMillis = 400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "d3"
    )

    AuroraBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(32.dp)
        ) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FieldTrackBrandEmblem(size = 136.dp)
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "FieldTrack",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 42.sp, lineHeight = 46.sp),
                    color = glass.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Field team tracking made simple",
                    style = MaterialTheme.typography.bodyLarge,
                    color = AuroraCyan
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .alpha(dot1)
                        .clip(CircleShape)
                        .background(AuroraTeal)
                )
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .alpha(dot2)
                        .clip(CircleShape)
                        .background(AuroraBlue)
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .alpha(dot3)
                        .clip(CircleShape)
                        .background(AuroraViolet)
                )
            }
        }
    }
}

/**
 * 01-login: Centered tall Liquid Glass sign-in card with luminous emblem,
 * frosted phone & password inputs, remember toggle, gradient Sign In button,
 * and integrated Backend Server URL switcher.
 */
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
    var rememberMe by remember { mutableStateOf(true) }
    var showServerDialog by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }

    AuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 20.dp)
                .widthIn(max = 500.dp)
                .align(Alignment.Center),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            uiState.feedback?.let { banner ->
                BannerAlertCard(
                    title = banner.title,
                    body = banner.message,
                    color = if (banner.tone == FeedbackTone.ERROR) StatusDangerRed else AuroraBlue,
                    icon = if (banner.tone == FeedbackTone.ERROR) Icons.Filled.ErrorOutline else Icons.Filled.Info,
                    actionLabel = "Dismiss",
                    onAction = onDismissFeedback
                )
                Spacer(Modifier.height(14.dp))
            }

            GlassCard(
                elevated = true,
                cornerRadius = 30.dp,
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 26.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Centered emblem + FieldTrack brand header
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GlassIconBadge(
                        icon = Icons.Filled.VerifiedUser,
                        contentDescription = "FieldTrack",
                        colors = listOf(AuroraCyan, AuroraBlue, AuroraViolet),
                        size = 64.dp,
                        iconSize = 32.dp,
                        cornerRadius = 20.dp
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "FieldTrack",
                        style = MaterialTheme.typography.headlineLarge,
                        color = glass.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Welcome back — sign in to continue",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(24.dp))

                Text(
                    text = "Mobile Number or Email",
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    placeholder = { Text("Mobile Number or Email") },
                    leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null, tint = glass.textSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = glassOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_phone_input")
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Password",
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = { Text("Enter your password") },
                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = glass.textSecondary) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                tint = glass.textSecondary
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = glassOutlinedFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_password_input")
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(
                            checked = rememberMe,
                            onCheckedChange = { rememberMe = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AuroraBlue
                            )
                        )
                        Text("Remember me", style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                    }
                    Text(
                        text = "Forgot password?",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuroraCyan,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showForgotDialog = true }
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                }

                Spacer(Modifier.height(18.dp))

                GradientActionButton(
                    text = "Sign In",
                    onClick = { onLogin(phone, password) },
                    loading = uiState.isBusy,
                    icon = Icons.Filled.Login,
                    modifier = Modifier.fillMaxWidth(),
                    tag = "login_submit_button"
                )

                Spacer(Modifier.height(18.dp))
                HorizontalDivider(color = glass.glassBorderBottom)
                Spacer(Modifier.height(14.dp))

                // Backend Server URL footer inside card (matches 01-login)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showServerDialog = true }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Backend Server URL",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = baseUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = "Change",
                            style = MaterialTheme.typography.labelMedium.copy(textDecoration = TextDecoration.Underline),
                            color = AuroraCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "FieldTrack v${BuildConfig.VERSION_NAME} • Encrypted JWT Session",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textMuted
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "Need help? Contact your FieldTrack IT Admin",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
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

        if (showForgotDialog) {
            AlertDialog(
                onDismissRequest = { showForgotDialog = false },
                title = { Text("Password Reset") },
                text = {
                    Text("Passwords are managed by your FieldTrack company administrator. Ask your manager or IT admin to reset your account password.")
                },
                confirmButton = {
                    TextButton(onClick = { showForgotDialog = false }) { Text("OK") }
                }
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
                    "Default: https://fieldtrack-admin-backend.onrender.com\nEmulator: http://10.0.2.2:3000\nSame Wi-Fi phone: http://<laptop-LAN-IP>:3000",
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

/**
 * 15-device-pin: Top-left FieldTrack logo, tall centered Liquid Glass shield card,
 * glowing 4-6 digit PIN indicator dots, admin approval gate, and cyan-violet CTA.
 */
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
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top-left FieldTrack brand strip matching 15-device-pin
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FieldTrackBrandEmblem(size = 36.dp)
                Text("FieldTrack", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
            }

            Spacer(Modifier.height(20.dp))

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
                Spacer(Modifier.height(14.dp))
            }

            GlassCard(
                elevated = true,
                cornerRadius = 30.dp,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Glowing frosted shield-lock emblem
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .shadow(18.dp, RoundedCornerShape(28.dp), spotColor = AuroraBlue.copy(alpha = 0.50f))
                            .clip(RoundedCornerShape(28.dp))
                            .background(
                                Brush.linearGradient(
                                    if (isWaitingApproval) listOf(AuroraCyan, AuroraBlue, AuroraViolet)
                                    else listOf(AuroraBlue, AuroraIndigo, AuroraViolet)
                                )
                            )
                            .border(1.4.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isWaitingApproval) Icons.Filled.VerifiedUser else Icons.Filled.PhonelinkLock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(46.dp)
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    Text(
                        text = if (isWaitingApproval) "Waiting for Admin Approval" else "Bind This Device",
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.textPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = if (isWaitingApproval) "Device Approval Pending" else "Your 4–6 Digit Device PIN",
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textSecondary
                    )

                    Spacer(Modifier.height(12.dp))

                    // 4-6 glowing Liquid Glass PIN indicator dots matching 15-device-pin
                    val dotCount = if (isWaitingApproval) 4 else maxOf(4, pin.length)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(dotCount) { idx ->
                            val filled = isWaitingApproval || idx < pin.length
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (filled) Brush.linearGradient(listOf(AuroraCyan, AuroraBlue, AuroraViolet))
                                        else Brush.linearGradient(listOf(glass.glassInput, glass.glassInput))
                                    )
                                    .border(
                                        1.2.dp,
                                        if (filled) Color.White.copy(alpha = 0.7f) else glass.glassBorderTop.copy(alpha = 0.4f),
                                        CircleShape
                                    )
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = if (isWaitingApproval) {
                            "A device-change request has been sent to your administrator. Attendance and route tracking stay locked until your admin approves this device."
                        } else {
                            "Enter the 4–6 digit device PIN provided by your FieldTrack administrator to bind this phone to your account."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(16.dp))

                    // Compact account + Device ID glass pill
                    GlassCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Account", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                            Text(
                                "${uiState.user?.name ?: ""} (${uiState.user?.employeeCode ?: ""})",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Device ID", style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                            Text(
                                uiState.deviceId,
                                style = TabularMetricStyle.copy(fontSize = 13.sp, lineHeight = 16.sp),
                                color = AuroraCyan
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    if (isWaitingApproval) {
                        StatusPill(label = "Status: Waiting for Approval", color = StatusAmber, icon = Icons.Filled.LockClock)
                        Spacer(Modifier.height(18.dp))
                        GradientActionButton(
                            text = "Check Status",
                            onClick = onCheckStatus,
                            loading = uiState.isBusy,
                            icon = Icons.Filled.Refresh,
                            colors = listOf(AuroraCyan, AuroraBlue, AuroraViolet),
                            modifier = Modifier.fillMaxWidth(),
                            tag = "check_approval_button"
                        )
                    } else {
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
                            placeholder = { Text("Enter 4–6 digit PIN") },
                            leadingIcon = { Icon(Icons.Outlined.Pin, contentDescription = null, tint = AuroraCyan) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            colors = glassOutlinedFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("device_pin_input")
                        )
                        Spacer(Modifier.height(18.dp))
                        GradientActionButton(
                            text = "Register Device",
                            onClick = { onBindDevice(pin) },
                            loading = uiState.isBusy,
                            icon = Icons.Filled.VerifiedUser,
                            colors = listOf(AuroraCyan, AuroraBlue, AuroraViolet),
                            modifier = Modifier.fillMaxWidth(),
                            tag = "register_device_button"
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = onSignOut) {
                        Text("Sign Out & Switch Account", color = glass.textSecondary)
                    }
                    Text(
                        text = "For security, do not share this PIN with anyone.",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * 12-permissions: Top-left FieldTrack header, 3-step horizontal stepper,
 * all permission cards visible together with green Done / blue Allow pills,
 * expandable OEM battery guide, and full-width Continue CTA.
 */
@Composable
fun PermissionOnboardingScreen(
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val glass = LocalGlassColors.current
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

    val locationFullyGranted = fineGranted && bgGranted
    val allGrantedCount = listOf(locationFullyGranted, notifGranted, cameraGranted, batteryExempt).count { it }

    AuroraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Brand Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FieldTrackBrandEmblem(size = 34.dp)
                    Text("FieldTrack", style = MaterialTheme.typography.titleLarge, color = glass.textPrimary)
                }
                TextButton(onClick = { refreshTick++ }) {
                    Text("Re-check", color = AuroraCyan)
                }
            }

            // 3-step horizontal progress indicator matching 12-permissions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StepBadge(number = "1", label = "Permissions", active = true, done = allGrantedCount == 4)
                HorizontalDivider(modifier = Modifier.weight(1f).padding(horizontal = 8.dp), color = AuroraBlue.copy(alpha = 0.45f))
                StepBadge(number = "2", label = "Profile", active = allGrantedCount == 4, done = false)
                HorizontalDivider(modifier = Modifier.weight(1f).padding(horizontal = 8.dp), color = glass.glassBorderBottom)
                StepBadge(number = "3", label = "Finish", active = false, done = false)
            }

            Column {
                Text(
                    text = "Allow FieldTrack access",
                    style = MaterialTheme.typography.headlineLarge,
                    color = glass.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Grant access only for work hours between Attendance IN and OUT.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                )
            }

            // 1. Location • Always (requests Fine first, then Background on Android 10+)
            PermissionGlassRow(
                title = "Location • Always",
                subtitle = if (!fineGranted) {
                    "Step 1: Grant precise GPS for geofence IN/OUT & route tracking."
                } else if (!bgGranted) {
                    "Step 2: Select 'Allow all the time' so tracking continues when locked."
                } else {
                    "Fine & Background location active for work shifts."
                },
                icon = Icons.Filled.LocationOn,
                iconColors = listOf(AuroraCyan, AuroraBlue),
                granted = locationFullyGranted,
                buttonText = if (!fineGranted) "Allow" else "Always",
                tag = "permission_location_btn",
                onAction = {
                    if (!fineGranted) {
                        multiPermLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        )
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        singlePermLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    } else {
                        refreshTick++
                    }
                }
            )

            // 2. Notifications
            PermissionGlassRow(
                title = "Notifications",
                subtitle = "Shows live shift status bar and alerts for tasks or GPS drops.",
                icon = Icons.Filled.NotificationsActive,
                iconColors = listOf(AuroraBlue, AuroraViolet),
                granted = notifGranted,
                tag = "permission_notif_btn",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        singlePermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        refreshTick++
                    }
                }
            )

            // 3. Camera
            PermissionGlassRow(
                title = "Camera",
                subtitle = "Capture geo-tagged visit check-out photos, receipts & audit proofs.",
                icon = Icons.Filled.CameraAlt,
                iconColors = listOf(AuroraTeal, AuroraBlue),
                granted = cameraGranted,
                tag = "permission_camera_btn",
                onAction = { singlePermLauncher.launch(Manifest.permission.CAMERA) }
            )

            // 4. Battery optimization
            PermissionGlassRow(
                title = "Battery optimization",
                subtitle = "Keep background GPS reliable on Xiaomi, Oppo, Vivo & Realme.",
                icon = Icons.Filled.BatteryChargingFull,
                iconColors = listOf(AuroraViolet, AuroraPurple),
                granted = batteryExempt,
                tag = "permission_battery_btn",
                onAction = {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    runCatching { context.startActivity(intent) }.onFailure {
                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                    refreshTick++
                }
            )

            TextButton(
                onClick = { showOemGuide = !showOemGuide },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    if (showOemGuide) "Hide Xiaomi / Oppo / Vivo / Realme Guide" else "Xiaomi / Oppo / Vivo / Realme Battery Guide",
                    color = AuroraCyan
                )
            }
            if (showOemGuide) {
                OemBatteryGuidanceCard()
            }

            Spacer(Modifier.height(4.dp))

            GradientActionButton(
                text = "Continue",
                onClick = onFinished,
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                modifier = Modifier.fillMaxWidth(),
                tag = "permission_next_button"
            )

            Text(
                text = "You can change permissions anytime in Android Settings",
                style = MaterialTheme.typography.labelSmall,
                color = glass.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun StepBadge(number: String, label: String, active: Boolean, done: Boolean) {
    val glass = LocalGlassColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(
                    when {
                        done -> StatusWorkingGreen
                        active -> AuroraBlue
                        else -> glass.glassInput
                    }
                )
                .border(1.dp, if (active || done) Color.White.copy(alpha = 0.6f) else glass.glassBorderBottom, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (done) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            } else {
                Text(number, style = MaterialTheme.typography.labelSmall, color = if (active) Color.White else glass.textSecondary, fontWeight = FontWeight.Bold)
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active || done) glass.textPrimary else glass.textMuted,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun PermissionGlassRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconColors: List<Color>,
    granted: Boolean,
    buttonText: String = "Allow",
    tag: String,
    onAction: () -> Unit
) {
    val glass = LocalGlassColors.current
    GlassCard(
        cornerRadius = 22.dp,
        accentColor = if (granted) StatusWorkingGreen else null,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassIconBadge(
                icon = icon,
                contentDescription = title,
                colors = iconColors,
                size = 46.dp,
                iconSize = 22.dp,
                cornerRadius = 15.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = glass.textPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
            }
            if (granted) {
                StatusPill(label = "Done", color = StatusWorkingGreen, icon = Icons.Filled.CheckCircle)
            } else {
                CompactGradientPillButton(
                    text = buttonText,
                    onClick = onAction,
                    tag = tag
                )
            }
        }
    }
}

@Composable
fun OemBatteryGuidanceCard() {
    val glass = LocalGlassColors.current
    GlassCard(cornerRadius = 18.dp, accentColor = StatusAmber, contentPadding = PaddingValues(14.dp)) {
        Text("OEM Background Restrictions", style = MaterialTheme.typography.titleMedium, color = StatusAmber, fontWeight = FontWeight.Bold)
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
