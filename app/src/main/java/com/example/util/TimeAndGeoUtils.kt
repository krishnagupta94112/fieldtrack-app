package com.example.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import com.example.data.model.UserConfig
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.*

object TimeAndGeoUtils {

    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val TIME_HHMM_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val DISPLAY_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a")

    fun zoneOrDefault(timezone: String?): ZoneId {
        return runCatching {
            if (!timezone.isNullOrBlank()) ZoneId.of(timezone) else ZoneId.of("Asia/Kolkata")
        }.getOrElse { ZoneId.of("Asia/Kolkata") }
    }

    fun nowIsoInTimezone(timezone: String?): String {
        return ZonedDateTime.now(zoneOrDefault(timezone)).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
    }

    fun todayDateKey(timezone: String?): String {
        return LocalDate.now(zoneOrDefault(timezone)).format(DATE_FORMATTER)
    }

    fun formatIsoToDisplayTime(iso: String?, timezone: String?): String {
        if (iso.isNullOrBlank()) return "--:--"
        return runCatching {
            val instant = Instant.parse(iso)
            instant.atZone(zoneOrDefault(timezone)).format(DISPLAY_TIME_FORMATTER)
        }.recoverCatching {
            ZonedDateTime.parse(iso).withZoneSameInstant(zoneOrDefault(timezone)).format(DISPLAY_TIME_FORMATTER)
        }.getOrDefault(iso.take(16))
    }

    fun formatDurationMinutes(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hrs = safe / 60
        val mins = safe % 60
        return String.format("%02dh %02dm", hrs, mins)
    }

    fun formatElapsedSeconds(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hrs = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return String.format("%02d:%02d:%02d", hrs, mins, secs)
    }

    fun elapsedSecondsSince(iso: String?): Long {
        if (iso.isNullOrBlank()) return 0L
        return runCatching {
            val start = runCatching { Instant.parse(iso) }.getOrElse { ZonedDateTime.parse(iso).toInstant() }
            (Instant.now().epochSecond - start.epochSecond).coerceAtLeast(0L)
        }.getOrDefault(0L)
    }

    /**
     * Checks whether current time in company timezone falls inside the configured tracking window.
     */
    fun isWithinTrackingWindow(config: UserConfig, timezone: String?): Boolean {
        if (!config.trackingEnabled) return false
        return runCatching {
            val now = ZonedDateTime.now(zoneOrDefault(timezone)).toLocalTime()
            val start = LocalTime.parse(config.trackingStartTime, TIME_HHMM_FORMATTER)
            val end = LocalTime.parse(config.trackingEndTime, TIME_HHMM_FORMATTER)
            if (!end.isBefore(start)) {
                !now.isBefore(start) && !now.isAfter(end)
            } else {
                // Overnight shift support
                !now.isBefore(start) || !now.isAfter(end)
            }
        }.getOrDefault(true)
    }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    /**
     * Client-side local distance estimate (explicitly labeled as Estimate in UI;
     * official totals always come from the server).
     */
    fun estimatePathKm(points: List<Pair<Double, Double>>): Double {
        if (points.size < 2) return 0.0
        var meters = 0.0
        for (i in 1 until points.size) {
            val d = haversineMeters(points[i - 1].first, points[i - 1].second, points[i].first, points[i].second)
            if (d >= 8.0 && d < 15000.0) {
                meters += d
            }
        }
        return (meters / 1000.0)
    }

    fun getBatteryLevel(context: Context): Int? {
        return runCatching {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else null
        }.getOrNull()
    }

    fun isGpsEnabled(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return runCatching {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(false)
    }

    fun isLocationMock(location: Location): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            location.isMock
        } else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }
    }

    fun isDeveloperOptionsEnabled(context: Context): Boolean {
        return runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        }.getOrDefault(false)
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
    }

    fun hasPermission(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun hasFineLocation(context: Context): Boolean =
        hasPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)

    fun hasBackgroundLocation(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            hasPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else {
            hasFineLocation(context)
        }
    }

    fun hasNotificationsPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
    }

    fun hasCameraPermission(context: Context): Boolean =
        hasPermission(context, Manifest.permission.CAMERA)

    fun hasActivityRecognition(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            hasPermission(context, Manifest.permission.ACTIVITY_RECOGNITION)
        } else {
            true
        }
    }

    fun copyUriToAppUploads(context: Context, uri: Uri, prefix: String = "media"): File? {
        return runCatching {
            val dir = File(context.filesDir, "uploads").apply { mkdirs() }
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            val ext = when {
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                mime.contains("pdf") -> "pdf"
                else -> "jpg"
            }
            val dest = File(dir, "${prefix}-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(8)}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
            if (dest.exists() && dest.length() > 0L) dest else null
        }.getOrNull()
    }

    fun writeGeoExif(file: File, lat: Double?, lng: Double?, capturedIso: String) {
        if (lat == null || lng == null) return
        if (!file.name.endsWith(".jpg", ignoreCase = true) && !file.name.endsWith(".jpeg", ignoreCase = true)) return
        runCatching {
            val exif = ExifInterface(file.absolutePath)
            val loc = Location("fieldtrack").apply {
                latitude = lat
                longitude = lng
            }
            exif.setGpsInfo(loc)
            exif.setAttribute(ExifInterface.TAG_USER_COMMENT, "FieldTrack GeoTag: $lat,$lng @ $capturedIso")
            exif.saveAttributes()
        }
    }
}
