package com.example.tracking

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.FieldTrackApplication
import com.example.MainActivity
import com.example.R
import com.example.data.local.LocalGapEventEntity
import com.example.data.local.QueuedLocationPointEntity
import com.example.util.TimeAndGeoUtils
import com.google.android.gms.location.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.util.UUID

data class TrackingRuntimeState(
    val isServiceRunning: Boolean = false,
    val isStationaryPowerSave: Boolean = false,
    val isOutsideTrackingWindow: Boolean = false,
    val gpsEnabled: Boolean = true,
    val gpsGapActive: Boolean = false,
    val gpsGapReason: String? = null,
    val mockLocationDetected: Boolean = false,
    val developerOptionsEnabled: Boolean = false,
    val lastLat: Double? = null,
    val lastLng: Double? = null,
    val lastAccuracyMeters: Float? = null,
    val lastFixTimeIso: String? = null,
    val lastBatteryLevel: Int? = null
)

object TrackingStateHolder {
    private val _state = MutableStateFlow(TrackingRuntimeState())
    val state: StateFlow<TrackingRuntimeState> = _state.asStateFlow()

    fun update(transform: (TrackingRuntimeState) -> TrackingRuntimeState) {
        _state.value = transform(_state.value)
    }
}

class LocationTrackingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedClient: FusedLocationProviderClient

    private var lastSavedLocation: Location? = null
    private var lastSavedAtMillis: Long = 0L
    private var lastMovedAtMillis: Long = System.currentTimeMillis()
    private var lastAnyFixAtMillis: Long = System.currentTimeMillis()
    private var stationaryMode: Boolean = false
    private var watchdogJob: Job? = null
    private var activeOpenGapId: String? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            handleNewLocation(loc)
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTrackingCleanly()
            return START_NOT_STICKY
        }

        val app = application as FieldTrackApplication
        val session = app.container.sessionStore
        val user = session.getUser()
        val config = session.getConfig()
        val activeDate = session.getActiveShiftDate()
        val today = TimeAndGeoUtils.todayDateKey(session.getTimezone())

        // Strict tracking guard: ONLY track when actively IN today, device approved, and trackingEnabled
        if (activeDate != today || user?.deviceSetupStatus != "active" || !config.trackingEnabled) {
            stopTrackingCleanly()
            return START_NOT_STICKY
        }

        startForegroundSafely()
        TrackingStateHolder.update {
            it.copy(
                isServiceRunning = true,
                gpsEnabled = TimeAndGeoUtils.isGpsEnabled(this),
                developerOptionsEnabled = TimeAndGeoUtils.isDeveloperOptionsEnabled(this),
                lastBatteryLevel = TimeAndGeoUtils.getBatteryLevel(this)
            )
        }

        lastAnyFixAtMillis = System.currentTimeMillis()
        requestLocationUpdates(intervalSeconds = config.trackingIntervalSeconds.coerceIn(10, 300))
        startWatchdog()
        return START_STICKY
    }

    private fun startForegroundSafely() {
        val notification = buildTrackingNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID_TRACKING,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID_TRACKING, notification)
        }
    }

    private fun buildTrackingNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, FieldTrackApplication.CHANNEL_TRACKING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.tracking_notification_title))
            .setContentText(getString(R.string.tracking_notification_body))
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .build()
    }

    @SuppressLint("MissingPermission")
    private fun requestLocationUpdates(intervalSeconds: Int) {
        if (!TimeAndGeoUtils.hasFineLocation(this)) {
            recordOrUpdateGap("Location permission revoked")
            return
        }
        val intervalMs = (intervalSeconds * 1000L).coerceAtLeast(10_000L)
        val request = LocationRequest.Builder(
            if (stationaryMode) Priority.PRIORITY_BALANCED_POWER_ACCURACY else Priority.PRIORITY_HIGH_ACCURACY,
            intervalMs
        )
            .setMinUpdateIntervalMillis((intervalMs / 2).coerceAtLeast(5_000L))
            .setMinUpdateDistanceMeters(0f) // We enforce time OR 50m rule explicitly
            .setWaitForAccurateLocation(false)
            .build()

        runCatching {
            fusedClient.removeLocationUpdates(locationCallback)
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        }
    }

    private fun handleNewLocation(location: Location) {
        val app = application as FieldTrackApplication
        val session = app.container.sessionStore
        val config = session.getConfig()
        val timezone = session.getTimezone()

        // Verify shift is still IN and within configured tracking window
        val today = TimeAndGeoUtils.todayDateKey(timezone)
        if (session.getActiveShiftDate() != today || !config.trackingEnabled) {
            stopTrackingCleanly()
            return
        }
        if (!TimeAndGeoUtils.isWithinTrackingWindow(config, timezone)) {
            TrackingStateHolder.update { it.copy(isOutsideTrackingWindow = true) }
            return
        }

        val nowMs = System.currentTimeMillis()
        lastAnyFixAtMillis = nowMs
        closeOpenGapIfAny(timezone)

        val isMock = TimeAndGeoUtils.isLocationMock(location)
        val battery = TimeAndGeoUtils.getBatteryLevel(this)
        val timestampIso = TimeAndGeoUtils.nowIsoInTimezone(timezone)

        // Motion awareness: detect stationary vs moving
        val prev = lastSavedLocation
        val movedMeters = if (prev != null) {
            TimeAndGeoUtils.haversineMeters(prev.latitude, prev.longitude, location.latitude, location.longitude)
        } else {
            Double.MAX_VALUE
        }
        val speedKmh = (location.speed.coerceAtLeast(0f) * 3.6).toDouble()

        if (movedMeters >= 15.0 || speedKmh >= 2.0) {
            lastMovedAtMillis = nowMs
            if (stationaryMode) {
                stationaryMode = false
                requestLocationUpdates(config.trackingIntervalSeconds.coerceIn(10, 300))
            }
        } else if (!stationaryMode && (nowMs - lastMovedAtMillis) >= STATIONARY_THRESHOLD_MS) {
            // Relax GPS polling to save battery, NEVER dropping below 1 point every 5 minutes (300s)
            stationaryMode = true
            requestLocationUpdates(MAX_STATIONARY_INTERVAL_SECONDS)
        }

        val effectiveIntervalMs = if (stationaryMode) {
            MAX_STATIONARY_INTERVAL_SECONDS * 1000L
        } else {
            (config.trackingIntervalSeconds.coerceIn(10, 300) * 1000L)
        }

        val elapsedSinceLastSaveMs = nowMs - lastSavedAtMillis
        val shouldPersist = lastSavedLocation == null ||
            movedMeters >= MIN_DISPLACEMENT_METERS ||
            elapsedSinceLastSaveMs >= effectiveIntervalMs ||
            isMock

        TrackingStateHolder.update {
            it.copy(
                isServiceRunning = true,
                isStationaryPowerSave = stationaryMode,
                isOutsideTrackingWindow = false,
                gpsEnabled = true,
                gpsGapActive = false,
                gpsGapReason = null,
                mockLocationDetected = it.mockLocationDetected || isMock,
                developerOptionsEnabled = TimeAndGeoUtils.isDeveloperOptionsEnabled(this),
                lastLat = location.latitude,
                lastLng = location.longitude,
                lastAccuracyMeters = location.accuracy,
                lastFixTimeIso = timestampIso,
                lastBatteryLevel = battery
            )
        }

        if (isMock) {
            postAlertNotification(
                NOTIFICATION_ID_MOCK,
                getString(R.string.mock_location_notification_title),
                getString(R.string.mock_location_notification_body)
            )
        }

        if (shouldPersist) {
            lastSavedLocation = location
            lastSavedAtMillis = nowMs
            val point = QueuedLocationPointEntity(
                clientPointId = UUID.randomUUID().toString(),
                timestamp = timestampIso,
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = location.accuracy.toDouble().coerceIn(0.0, 50000.0),
                speedKmh = speedKmh.coerceIn(0.0, 500.0),
                batteryLevel = battery,
                isMock = isMock,
                source = if (location.provider == "network") "network" else "gps",
                dateKey = today
            )
            serviceScope.launch {
                app.container.database.locationPointDao().insert(point)
                app.container.syncEngine.scheduleBackgroundSync()
            }
        }
    }

    private fun startWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = serviceScope.launch {
            while (isActive) {
                delay(60_000L)
                val app = application as FieldTrackApplication
                val session = app.container.sessionStore
                val config = session.getConfig()
                val timezone = session.getTimezone()
                val today = TimeAndGeoUtils.todayDateKey(timezone)

                if (session.getActiveShiftDate() != today || !config.trackingEnabled) {
                    withContext(Dispatchers.Main) { stopTrackingCleanly() }
                    break
                }

                if (!TimeAndGeoUtils.isWithinTrackingWindow(config, timezone)) {
                    TrackingStateHolder.update { it.copy(isOutsideTrackingWindow = true) }
                    continue
                }

                val gpsOn = TimeAndGeoUtils.isGpsEnabled(this@LocationTrackingService)
                val permOk = TimeAndGeoUtils.hasFineLocation(this@LocationTrackingService)
                val silentMs = System.currentTimeMillis() - lastAnyFixAtMillis

                TrackingStateHolder.update {
                    it.copy(
                        gpsEnabled = gpsOn,
                        lastBatteryLevel = TimeAndGeoUtils.getBatteryLevel(this@LocationTrackingService)
                    )
                }

                if (!gpsOn || !permOk || silentMs >= GAP_WARNING_THRESHOLD_MS) {
                    val reason = when {
                        !permOk -> "Location permission revoked while clocked IN"
                        !gpsOn -> "Device GPS turned off while clocked IN"
                        else -> "No location fix for ${(silentMs / 60_000L)} min"
                    }
                    recordOrUpdateGap(reason)
                }
            }
        }
    }

    private fun recordOrUpdateGap(reason: String) {
        val app = application as FieldTrackApplication
        val timezone = app.container.sessionStore.getTimezone()
        val today = TimeAndGeoUtils.todayDateKey(timezone)
        val nowIso = TimeAndGeoUtils.nowIsoInTimezone(timezone)

        TrackingStateHolder.update {
            it.copy(gpsGapActive = true, gpsGapReason = reason)
        }
        postAlertNotification(
            NOTIFICATION_ID_GAP,
            getString(R.string.gps_gap_notification_title),
            "$reason. FieldTrack never fabricates points."
        )

        serviceScope.launch {
            val dao = app.container.database.localGapDao()
            val existing = dao.getOpenGap(today)
            if (existing == null) {
                val id = UUID.randomUUID().toString()
                activeOpenGapId = id
                dao.upsert(
                    LocalGapEventEntity(
                        id = id,
                        dateKey = today,
                        startTimeIso = nowIso,
                        endTimeIso = null,
                        durationMinutes = 5,
                        reason = reason
                    )
                )
            } else {
                activeOpenGapId = existing.id
                val elapsedMin = (TimeAndGeoUtils.elapsedSecondsSince(existing.startTimeIso) / 60L).toInt().coerceAtLeast(1)
                dao.upsert(existing.copy(durationMinutes = elapsedMin, reason = reason))
            }
        }
    }

    private fun closeOpenGapIfAny(timezone: String) {
        if (activeOpenGapId == null && !TrackingStateHolder.state.value.gpsGapActive) return
        val app = application as FieldTrackApplication
        val today = TimeAndGeoUtils.todayDateKey(timezone)
        val nowIso = TimeAndGeoUtils.nowIsoInTimezone(timezone)
        serviceScope.launch {
            val dao = app.container.database.localGapDao()
            val open = dao.getOpenGap(today)
            if (open != null) {
                val dur = (TimeAndGeoUtils.elapsedSecondsSince(open.startTimeIso) / 60L).toInt().coerceAtLeast(1)
                dao.upsert(open.copy(endTimeIso = nowIso, durationMinutes = dur))
            }
            activeOpenGapId = null
        }
    }

    private fun postAlertNotification(id: Int, title: String, body: String) {
        if (!TimeAndGeoUtils.hasNotificationsPermission(this)) return
        val openIntent = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            this,
            id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, FieldTrackApplication.CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(id, notification)
    }

    private fun stopTrackingCleanly() {
        watchdogJob?.cancel()
        runCatching { fusedClient.removeLocationUpdates(locationCallback) }
        TrackingStateHolder.update {
            it.copy(
                isServiceRunning = false,
                isStationaryPowerSave = false,
                gpsGapActive = false,
                gpsGapReason = null
            )
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        watchdogJob?.cancel()
        runCatching { fusedClient.removeLocationUpdates(locationCallback) }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.fieldtrack.START_TRACKING"
        const val ACTION_STOP = "com.example.fieldtrack.STOP_TRACKING"
        private const val NOTIFICATION_ID_TRACKING = 1001
        private const val NOTIFICATION_ID_GAP = 1002
        private const val NOTIFICATION_ID_MOCK = 1003
        private const val MIN_DISPLACEMENT_METERS = 50.0
        private const val STATIONARY_THRESHOLD_MS = 3 * 60 * 1000L
        private const val MAX_STATIONARY_INTERVAL_SECONDS = 300 // 5 minutes max so waiting stays provable
        private const val GAP_WARNING_THRESHOLD_MS = 5 * 60 * 1000L

        fun start(context: Context) {
            val intent = Intent(context, LocationTrackingService::class.java).apply { action = ACTION_START }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, LocationTrackingService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        val app = context.applicationContext as? FieldTrackApplication ?: return
        val session = app.container.sessionStore
        val today = TimeAndGeoUtils.todayDateKey(session.getTimezone())
        val activeShiftDate = session.getActiveShiftDate()
        val user = session.getUser()
        val config = session.getConfig()

        if (activeShiftDate == today && user?.deviceSetupStatus == "active" && config.trackingEnabled) {
            runCatching { LocationTrackingService.start(context) }
        }
        app.container.syncEngine.scheduleBackgroundSync()
    }
}

class TaskReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!TimeAndGeoUtils.hasNotificationsPermission(context)) return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Task Due Soon"
        val body = intent.getStringExtra(EXTRA_BODY) ?: "Open FieldTrack to view your upcoming task."
        val openIntent = Intent(context, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            context,
            title.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, FieldTrackApplication.CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(2000 + (Instant.now().epochSecond % 500).toInt(), notification)
    }

    companion object {
        const val EXTRA_TITLE = "task_title"
        const val EXTRA_BODY = "task_body"
    }
}
