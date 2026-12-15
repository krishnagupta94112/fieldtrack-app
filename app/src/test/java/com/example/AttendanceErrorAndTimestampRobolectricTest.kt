package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FieldTrackDatabase
import com.example.data.local.QueuedLocationPointEntity
import com.example.data.local.SecureSessionStore
import com.example.data.model.FeatureSwitches
import com.example.data.model.GeoPointInput
import com.example.data.model.SanitizedUser
import com.example.data.model.UserConfig
import com.example.data.network.ApiClientFactory
import com.example.data.repository.FieldTrackRepository
import com.example.data.repository.RepoResult
import com.example.sync.SyncEngine
import com.example.sync.SyncSummary
import com.example.tracking.TrackingRuntimeState
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.FieldTrackTheme
import com.example.ui.viewmodel.AppGate
import com.example.ui.viewmodel.AppUiState
import com.example.ui.viewmodel.FeedbackBanner
import com.example.ui.viewmodel.FeedbackTone
import com.example.util.TimeAndGeoUtils
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Types
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AttendanceErrorAndTimestampRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: FieldTrackDatabase
    private lateinit var sessionStore: SecureSessionStore
    private lateinit var apiFactory: ApiClientFactory
    private lateinit var syncEngine: SyncEngine
    private lateinit var repository: FieldTrackRepository
    private lateinit var server: HttpServer
    private lateinit var mapAdapter: JsonAdapter<Map<String, Any?>>

    private val capturedBodies = CopyOnWriteArrayList<Pair<String, String>>()
    @Volatile
    private var simulateAttendanceIn400 = false
    @Volatile
    private var simulateAttendanceOut400 = false
    @Volatile
    private var simulateVisitCheckIn400 = false
    @Volatile
    private var simulateVisitCheckOut400 = false
    @Volatile
    private var simulateLeave400 = false
    @Volatile
    private var simulateOutsideGeofence = false

    private val utcZRegex = Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z$")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FieldTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        sessionStore = SecureSessionStore(context)
        sessionStore.clearSession()
        sessionStore.saveUserSession(
            token = "test.jwt.token",
            user = SanitizedUser(
                id = "u1",
                companyId = "c1",
                name = "Ravi Kumar",
                phone = "9410460640",
                role = "employee",
                deviceId = "AND-TEST-01",
                deviceSetupStatus = "active",
                config = UserConfig(trackingEnabled = false)
            ),
            config = UserConfig(trackingEnabled = false),
            switches = FeatureSwitches(),
            timezone = "Asia/Kolkata",
            branch = null
        )

        val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        mapAdapter = sessionStore.moshi.adapter(mapType)

        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newCachedThreadPool()

        server.createContext("/api/mobile/attendance/in") { ex ->
            val body = ex.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            capturedBodies.add("/api/mobile/attendance/in" to body)
            if (simulateOutsideGeofence) {
                respond(
                    ex, 400,
                    """{"error":"Outside allowed branch geofence","code":"OUTSIDE_GEOFENCE","distanceMeters":485,"allowedRadiusMeters":150}"""
                )
            } else if (simulateAttendanceIn400) {
                respond(
                    ex, 400,
                    """{"error":"Invalid attendance IN payload","details":{"formErrors":[],"fieldErrors":{"time":["Invalid datetime"]}}}"""
                )
            } else {
                respond(
                    ex, 201,
                    """{"attendanceDay":{"_id":"day1","date":"2026-12-15","inTime":"2026-12-15T04:00:00.000Z","status":"present"}}"""
                )
            }
        }

        server.createContext("/api/mobile/attendance/out") { ex ->
            val body = ex.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            capturedBodies.add("/api/mobile/attendance/out" to body)
            if (simulateAttendanceOut400) {
                respond(
                    ex, 400,
                    """{"error":"Invalid attendance OUT payload","details":{"formErrors":[],"fieldErrors":{"time":["Invalid datetime"],"location":["Required"]}}}"""
                )
            } else {
                respond(
                    ex, 200,
                    """{"attendanceDay":{"_id":"day1","date":"2026-12-15","inTime":"2026-12-15T04:00:00.000Z","outTime":"2026-12-15T12:00:00.000Z","status":"present","totalDistanceKm":12.5}}"""
                )
            }
        }

        server.createContext("/api/mobile/visits/checkin") { ex ->
            val body = ex.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            capturedBodies.add("/api/mobile/visits/checkin" to body)
            if (simulateVisitCheckIn400) {
                respond(
                    ex, 400,
                    """{"error":"Invalid visit check-in payload","details":{"formErrors":[],"fieldErrors":{"time":["Invalid datetime"]}}}"""
                )
            } else {
                respond(
                    ex, 201,
                    """{"visit":{"_id":"v1","customerName":"Apex Mart","checkinTime":"2026-12-15T05:00:00.000Z"}}"""
                )
            }
        }

        server.createContext("/api/mobile/visits/v1/checkout") { ex ->
            val body = ex.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            capturedBodies.add("/api/mobile/visits/v1/checkout" to body)
            if (simulateVisitCheckOut400) {
                respond(
                    ex, 400,
                    """{"error":"Invalid visit check-out payload","details":{"formErrors":[],"fieldErrors":{"peopleMetCount":["Expected number, received nan"]}}}"""
                )
            } else {
                respond(
                    ex, 200,
                    """{"visit":{"_id":"v1","customerName":"Apex Mart","durationMinutes":25}}"""
                )
            }
        }

        server.createContext("/api/mobile/locations/batch") { ex ->
            val body = ex.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            capturedBodies.add("/api/mobile/locations/batch" to body)
            respond(ex, 200, """{"accepted":1,"duplicates":0,"totalDistanceKm":1.2}""")
        }

        server.createContext("/api/mobile/leave/apply") { ex ->
            val body = ex.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            capturedBodies.add("/api/mobile/leave/apply" to body)
            if (simulateLeave400) {
                respond(
                    ex, 400,
                    """{"error":"Invalid leave request","details":{"formErrors":["End date must be on or after start date"],"fieldErrors":{"fromDate":["Expected YYYY-MM-DD"]}}}"""
                )
            } else {
                respond(ex, 201, """{"request":{"_id":"lr1"}}""")
            }
        }

        server.start()
        sessionStore.setBaseUrlOverride("http://127.0.0.1:${server.address.port}")
        apiFactory = ApiClientFactory(sessionStore)
        syncEngine = SyncEngine(context, db, sessionStore, apiFactory)
        repository = FieldTrackRepository(context, db, sessionStore, apiFactory, syncEngine)
    }

    @After
    fun tearDown() {
        server.stop(0)
        db.close()
    }

    @Test
    fun `simulated 400 with details fieldErrors shows exact field in Cannot Clock IN banner`(): Unit = runBlocking {
        simulateAttendanceIn400 = true
        val res = repository.markAttendanceIn("Morning route", GeoPointInput(12.9716, 77.5946))

        assertTrue(res is RepoResult.Error)
        val err = (res as RepoResult.Error).error
        assertEquals(400, err.httpCode)
        assertEquals(mapOf("time" to listOf("Invalid datetime")), err.fieldErrors)
        assertTrue(err.message.contains("Invalid attendance IN payload"))
        assertTrue(err.message.contains("time: Invalid datetime"))

        val banner = FeedbackBanner("Cannot Clock IN", err.message, FeedbackTone.ERROR)
        composeRule.setContent {
            FieldTrackTheme(darkTheme = true) {
                HomeScreen(
                    uiState = AppUiState(
                        gate = AppGate.MAIN,
                        user = sessionStore.getUser(),
                        timezone = "Asia/Kolkata",
                        feedback = banner
                    ),
                    trackingRuntime = TrackingRuntimeState(),
                    localPoints = emptyList(),
                    pendingSyncCount = 0,
                    pendingPointsCount = 0,
                    isSyncing = false,
                    lastSyncSummary = SyncSummary(),
                    localActiveInTimeIso = null,
                    onClockIn = {},
                    onClockOut = {},
                    onOpenCheckIn = {},
                    onOpenCheckOut = {},
                    onOpenMap = {},
                    onOpenMyDay = {},
                    onOpenNotifications = {},
                    onSyncNow = {},
                    onRefresh = {},
                    onDismissFeedback = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Cannot Clock IN").assertIsDisplayed()
        composeRule.onNodeWithText("time: Invalid datetime", substring = true).assertIsDisplayed()
        Unit
    }

    @Test
    fun `OUTSIDE_GEOFENCE attendance IN error preserves distance and allowed radius`(): Unit = runBlocking {
        simulateOutsideGeofence = true
        val res = repository.markAttendanceIn("Morning route", GeoPointInput(12.9716, 77.5946))

        assertTrue(res is RepoResult.Error)
        val err = (res as RepoResult.Error).error
        assertEquals(400, err.httpCode)
        assertEquals("OUTSIDE_GEOFENCE", err.code)
        assertEquals(485.0, err.distanceMeters!!, 0.01)
        assertEquals(150.0, err.allowedRadiusMeters!!, 0.01)

        val detail = "Outside allowed radius: you are ${err.distanceMeters!!.toInt()}m away (allowed: ${err.allowedRadiusMeters!!.toInt()}m)."
        val banner = FeedbackBanner("Cannot Clock IN", detail, FeedbackTone.ERROR)
        composeRule.setContent {
            FieldTrackTheme(darkTheme = true) {
                HomeScreen(
                    uiState = AppUiState(
                        gate = AppGate.MAIN,
                        user = sessionStore.getUser(),
                        timezone = "Asia/Kolkata",
                        feedback = banner
                    ),
                    trackingRuntime = TrackingRuntimeState(),
                    localPoints = emptyList(),
                    pendingSyncCount = 0,
                    pendingPointsCount = 0,
                    isSyncing = false,
                    lastSyncSummary = SyncSummary(),
                    localActiveInTimeIso = null,
                    onClockIn = {},
                    onClockOut = {},
                    onOpenCheckIn = {},
                    onOpenCheckOut = {},
                    onOpenMap = {},
                    onOpenMyDay = {},
                    onOpenNotifications = {},
                    onSyncNow = {},
                    onRefresh = {},
                    onDismissFeedback = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Cannot Clock IN").assertIsDisplayed()
        composeRule.onNodeWithText("485m away (allowed: 150m)", substring = true).assertIsDisplayed()
        Unit
    }

    @Test
    fun `details fieldErrors and formErrors also propagate to OUT, visit check-in, visit check-out, and leave errors`(): Unit = runBlocking {
        simulateAttendanceOut400 = true
        simulateVisitCheckIn400 = true
        simulateVisitCheckOut400 = true
        simulateLeave400 = true

        val outRes = repository.markAttendanceOut("Done", GeoPointInput(12.9716, 77.5946)) as RepoResult.Error
        assertTrue(outRes.error.message.contains("time: Invalid datetime"))
        assertTrue(outRes.error.message.contains("location: Required"))

        val ciRes = repository.visitCheckIn(
            customerName = "Apex Mart", customerId = null, locationId = null, taskId = null,
            eventType = "visit", peopleMetCount = 1, notes = "", requiresApproval = false,
            location = GeoPointInput(12.9716, 77.5946), photoPath = null
        ) as RepoResult.Error
        assertTrue(ciRes.error.message.contains("time: Invalid datetime"))

        val coRes = repository.visitCheckOut(
            visitId = "v1", eventType = "visit", peopleMetCount = 1, notes = "Met manager",
            location = GeoPointInput(12.9716, 77.5946), photoPath = null
        ) as RepoResult.Error
        assertTrue(coRes.error.message.contains("peopleMetCount: Expected number, received nan"))

        val leaveRes = repository.applyLeave(
            leaveTypeId = "lt1",
            kind = "full",
            fromDate = "bad",
            toDate = "bad",
            halfDay = "first",
            permissionFromTime = "",
            permissionToTime = "",
            reason = "Sick",
            attachmentPath = null
        ) as RepoResult.Error
        assertTrue(leaveRes.error.message.contains("fromDate: Expected YYYY-MM-DD"))
        assertTrue(leaveRes.error.message.contains("End date must be on or after start date"))
        Unit
    }

    @Test
    fun `attendance IN request sends strict UTC Z timestamp format`(): Unit = runBlocking {
        val res = repository.markAttendanceIn("Start shift", GeoPointInput(12.9716, 77.5946))
        assertTrue(res is RepoResult.Success)

        val (_, rawBody) = capturedBodies.last { it.first == "/api/mobile/attendance/in" }
        val json = mapAdapter.fromJson(rawBody)!!
        val time = json["time"] as? String
        assertNotNull("Expected time field in IN payload: $rawBody", time)
        assertTrue("Expected UTC Z timestamp, got: $time", utcZRegex.matches(time!!))
        assertFalse("Must not send +05:30 offset: $time", time.contains("+05:30"))
        Instant.parse(time)
        Unit
    }

    @Test
    fun `OUT, visit check-in, visit check-out, and location batch all send the same UTC Z timestamp format`(): Unit = runBlocking {
        // 1. Attendance OUT
        val outRes = repository.markAttendanceOut("End shift", GeoPointInput(12.9716, 77.5946))
        assertTrue(outRes is RepoResult.Success)
        val outBody = capturedBodies.last { it.first == "/api/mobile/attendance/out" }.second
        val outTime = mapAdapter.fromJson(outBody)!!["time"] as String
        assertTrue("OUT time not UTC Z: $outTime", utcZRegex.matches(outTime))
        Instant.parse(outTime)

        // 2. Visit Check-In (multipart)
        val ciRes = repository.visitCheckIn(
            customerName = "Apex Mart", customerId = null, locationId = null, taskId = null,
            eventType = "visit", peopleMetCount = 2, notes = "Audit", requiresApproval = false,
            location = GeoPointInput(12.9716, 77.5946), photoPath = null
        )
        assertTrue(ciRes is RepoResult.Success)
        val ciBody = capturedBodies.last { it.first == "/api/mobile/visits/checkin" }.second
        val ciTime = extractMultipartField(ciBody, "time")
        assertNotNull("Missing multipart time in visit check-in: $ciBody", ciTime)
        assertTrue("Visit check-in time not UTC Z: $ciTime", utcZRegex.matches(ciTime!!))
        Instant.parse(ciTime)

        // 3. Visit Check-Out (multipart)
        val coRes = repository.visitCheckOut(
            visitId = "v1", eventType = "visit", peopleMetCount = 2, notes = "Done",
            location = GeoPointInput(12.9716, 77.5946), photoPath = null
        )
        assertTrue(coRes is RepoResult.Success)
        val coBody = capturedBodies.last { it.first == "/api/mobile/visits/v1/checkout" }.second
        val coTime = extractMultipartField(coBody, "time")
        assertNotNull("Missing multipart time in visit check-out: $coBody", coTime)
        assertTrue("Visit check-out time not UTC Z: $coTime", utcZRegex.matches(coTime!!))
        Instant.parse(coTime)

        // 4. Location batch (uses TimeAndGeoUtils.nowUtcIso() as recorded by LocationTrackingService)
        val pointTs = TimeAndGeoUtils.nowUtcIso()
        db.locationPointDao().insert(
            QueuedLocationPointEntity(
                clientPointId = "pt-utc-1",
                timestamp = pointTs,
                latitude = 12.9716,
                longitude = 77.5946,
                accuracyMeters = 8.0,
                speedKmh = 10.0,
                batteryLevel = 80,
                isMock = false,
                dateKey = TimeAndGeoUtils.todayDateKey("Asia/Kolkata")
            )
        )
        val syncSummary = syncEngine.syncAllNow()
        assertEquals(1, syncSummary.syncedPoints)
        val batchBody = capturedBodies.last { it.first == "/api/mobile/locations/batch" }.second
        val batchJson = mapAdapter.fromJson(batchBody)!!
        @Suppress("UNCHECKED_CAST")
        val points = batchJson["points"] as List<Map<String, Any?>>
        val sentPointTs = points.first()["timestamp"] as String
        assertTrue("Location batch timestamp not UTC Z: $sentPointTs", utcZRegex.matches(sentPointTs))
        Instant.parse(sentPointTs)

        // 5. Verify local company-timezone display formatting still converts UTC Z to Asia/Kolkata
        assertEquals("09:30 AM", TimeAndGeoUtils.formatIsoToDisplayTime("2026-12-15T04:00:00.000Z", "Asia/Kolkata"))
        Unit
    }

    private fun extractMultipartField(rawMultipart: String, fieldName: String): String? {
        val marker = "name=\"$fieldName\""
        val idx = rawMultipart.indexOf(marker)
        if (idx < 0) return null
        val afterHeader = rawMultipart.indexOf("\r\n\r\n", idx)
        if (afterHeader < 0) return null
        val start = afterHeader + 4
        val end = rawMultipart.indexOf("\r\n--", start)
        if (end < 0) return null
        return rawMultipart.substring(start, end).trim()
    }

    private fun respond(exchange: com.sun.net.httpserver.HttpExchange, status: Int, json: String) {
        val bytes = json.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }
}
