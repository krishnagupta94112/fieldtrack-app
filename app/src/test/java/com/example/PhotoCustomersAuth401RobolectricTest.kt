package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Looper
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.exifinterface.media.ExifInterface
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FieldTrackDatabase
import com.example.data.local.QueuedEventEntity
import com.example.data.local.SecureSessionStore
import com.example.data.model.CreateCustomerRequest
import com.example.data.model.FeatureSwitches
import com.example.data.model.GeoPointInput
import com.example.data.model.SanitizedUser
import com.example.data.model.UserConfig
import com.example.data.network.ApiClientFactory
import com.example.data.repository.FieldTrackRepository
import com.example.data.repository.RepoResult
import com.example.sync.SyncEngine
import com.example.ui.screens.CustomersScreen
import com.example.ui.theme.FieldTrackTheme
import com.example.ui.viewmodel.AppGate
import com.example.ui.viewmodel.FieldTrackViewModel
import com.example.util.TimeAndGeoUtils
import com.squareup.moshi.Types
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhotoCustomersAuth401RobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: FieldTrackDatabase
    private lateinit var sessionStore: SecureSessionStore
    private lateinit var apiFactory: ApiClientFactory
    private lateinit var syncEngine: SyncEngine
    private lateinit var repository: FieldTrackRepository
    private lateinit var server: HttpServer
    private var serverUrl: String = ""

    private val capturedVisitCheckInRaw = AtomicReference<ByteArray?>(null)
    private val capturedHeaders = CopyOnWriteArrayList<Pair<String, String?>>()

    // Mutable server state for Customers tests
    private data class ServerCustomer(
        val id: String,
        val name: String,
        val code: String,
        val phone: String,
        val address: String,
        var assignedTo: String?
    )

    private val serverCustomers = CopyOnWriteArrayList<ServerCustomer>()
    @Volatile
    private var forceUnauthorized = false
    @Volatile
    private var activeValidToken = "valid.jwt.token"
    @Volatile
    private var todayClockedIn = true

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FieldTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        sessionStore = SecureSessionStore(context)
        sessionStore.clearSession()
        sessionStore.setPermissionsOnboardingDone(true)

        serverCustomers.clear()
        serverCustomers.add(
            ServerCustomer(
                id = "cust-unassigned-1",
                name = "Sunrise Hardware",
                code = "CUST-101",
                phone = "9876543210",
                address = "MG Road, Bengaluru",
                assignedTo = null
            )
        )

        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newCachedThreadPool()

        server.createContext("/api/mobile/login") { ex ->
            activeValidToken = "fresh.valid.jwt.token"
            forceUnauthorized = false
            respond(
                ex, 200,
                """{
                  "token":"$activeValidToken",
                  "user":{"_id":"user-a","companyId":"c1","name":"Asha Rao","phone":"9410460640","role":"employee","deviceId":"AND-TEST-1","deviceSetupStatus":"active"},
                  "config":{"trackingEnabled":false,"offlineTrackingAllowed":true},
                  "companyFeatureSwitches":{"employeeCanAddCustomers":true,"photoProof":true,"tasks":true},
                  "companyTimezone":"Asia/Kolkata"
                }"""
            )
        }

        server.createContext("/api/mobile/config") { ex ->
            if (!checkAuth(ex)) return@createContext
            respond(
                ex, 200,
                """{
                  "config":{"trackingEnabled":false,"offlineTrackingAllowed":true},
                  "deviceSetupStatus":"active",
                  "deviceId":"AND-TEST-1",
                  "companyFeatureSwitches":{"employeeCanAddCustomers":true,"photoProof":true,"tasks":true},
                  "companyTimezone":"Asia/Kolkata"
                }"""
            )
        }

        server.createContext("/api/mobile/me/today") { ex ->
            if (!checkAuth(ex)) return@createContext
            val status = if (todayClockedIn) "present" else "not-started"
            val dayJson = if (todayClockedIn) {
                """{"_id":"day-1","date":"2026-12-15","inTime":"2026-12-15T04:00:00.000Z","status":"present"}"""
            } else "null"
            respond(ex, 200, """{"date":"2026-12-15","status":"$status","attendanceDay":$dayJson,"visits":[]}""")
        }

        server.createContext("/api/notifications") { ex ->
            if (!checkAuth(ex)) return@createContext
            respond(ex, 200, """{"data":[],"unreadCount":0}""")
        }

        server.createContext("/api/mobile/tasks") { ex ->
            if (!checkAuth(ex)) return@createContext
            respond(ex, 200, """{"data":[]}""")
        }

        server.createContext("/api/mobile/locations") { ex ->
            if (!checkAuth(ex)) return@createContext
            respond(ex, 200, """{"data":[]}""")
        }

        server.createContext("/api/mobile/attendance/out") { ex ->
            if (!checkAuth(ex)) return@createContext
            todayClockedIn = false
            respond(
                ex, 200,
                """{"attendanceDay":{"_id":"day-1","date":"2026-12-15","inTime":"2026-12-15T04:00:00.000Z","outTime":"2026-12-15T12:00:00.000Z","status":"present","totalDistanceKm":4.2}}"""
            )
        }

        server.createContext("/api/mobile/visits/checkin") { ex ->
            val rawBytes = ex.requestBody.use { it.readBytes() }
            if (!checkAuth(ex)) return@createContext
            capturedVisitCheckInRaw.set(rawBytes)
            respond(
                ex, 201,
                """{"visit":{"_id":"v-photo-1","customerName":"Apex Mart","checkinTime":"2026-12-15T06:00:00.000Z"}}"""
            )
        }

        server.createContext("/api/mobile/customers") { ex ->
            if (!checkAuth(ex)) return@createContext
            val path = ex.requestURI.path
            val method = ex.requestMethod
            val callerUserId = userIdFromAuth(ex)

            if (method == "POST" && path.endsWith("/claim")) {
                val id = path.removePrefix("/api/mobile/customers/").removeSuffix("/claim")
                val target = serverCustomers.find { it.id == id }
                if (target == null) {
                    respond(ex, 404, """{"error":"Customer not found"}""")
                } else {
                    synchronized(serverCustomers) {
                        if (target.assignedTo != null && target.assignedTo != callerUserId) {
                            respond(ex, 409, """{"error":"Customer already claimed by another user."}""")
                        } else {
                            target.assignedTo = callerUserId
                            respond(ex, 200, """{"customer":${customerToJson(target)}}""")
                        }
                    }
                }
                return@createContext
            }

            if (method == "POST" && path == "/api/mobile/customers") {
                val body = ex.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val mapAdapter = sessionStore.moshi.adapter<Map<String, Any?>>(
                    Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
                )
                val parsed = mapAdapter.fromJson(body).orEmpty()
                val created = ServerCustomer(
                    id = "cust-new-${serverCustomers.size + 1}",
                    name = (parsed["name"] as? String).orEmpty(),
                    code = "CUST-NEW-${serverCustomers.size + 1}",
                    phone = (parsed["phone"] as? String).orEmpty(),
                    address = (parsed["address"] as? String).orEmpty(),
                    assignedTo = callerUserId
                )
                serverCustomers.add(0, created)
                respond(ex, 201, """{"customer":${customerToJson(created)}}""")
                return@createContext
            }

            if (method == "GET" && path == "/api/mobile/customers") {
                val visible = serverCustomers.filter { it.assignedTo == null || it.assignedTo == callerUserId }
                val items = visible.joinToString(",") { customerToJson(it) }
                respond(ex, 200, """{"data":[$items]}""")
                return@createContext
            }

            respond(ex, 404, """{"error":"Not found"}""")
        }

        server.start()
        serverUrl = "http://127.0.0.1:${server.address.port}"
        sessionStore.setBaseUrlOverride(serverUrl)
        seedActiveSession("user-a", "Asha Rao", activeValidToken)

        apiFactory = ApiClientFactory(sessionStore)
        syncEngine = SyncEngine(context, db, sessionStore, apiFactory)
        repository = FieldTrackRepository(context, db, sessionStore, apiFactory, syncEngine)
    }

    @After
    fun tearDown() {
        server.stop(0)
        db.close()
    }

    // -------------------------------------------------------------------------
    // 1. PHOTO COMPRESSION (~4MB -> <= 300KB) + EXIF PRESERVATION + OFFLINE QUEUE
    // -------------------------------------------------------------------------

    @Test
    fun `4MB photo is resized and compressed to under 300KB before upload while preserving GPS EXIF`(): Unit = runBlocking {
        val rawPhoto = createLargeNoisyPhotoFile(
            fileName = "raw-camera-4mb.jpg",
            width = 2400,
            height = 1800,
            lat = 12.9716,
            lng = 77.5946
        )
        val beforeBytes = rawPhoto.length()
        assertTrue("Expected large test photo >= 3.5MB, got $beforeBytes bytes", beforeBytes >= 3_500_000L)

        val res = repository.visitCheckIn(
            customerName = "Apex Mart",
            customerId = null,
            locationId = null,
            taskId = null,
            eventType = "visit",
            peopleMetCount = 1,
            notes = "Photo proof test",
            requiresApproval = false,
            location = GeoPointInput(12.9716, 77.5946),
            photoPath = rawPhoto.absolutePath
        )

        assertTrue("Expected Success, got $res", res is RepoResult.Success)
        val rawMultipart = capturedVisitCheckInRaw.get()
        assertNotNull("Server did not receive multipart body", rawMultipart)

        val uploadedJpeg = extractMultipartFileBytes(rawMultipart!!, "photo")
        assertNotNull("Uploaded multipart missing photo part", uploadedJpeg)
        val afterBytes = uploadedJpeg!!.size.toLong()
        println("PHOTO_UPLOAD_COMPRESSION_EVIDENCE: before=${beforeBytes} bytes (${beforeBytes / 1024} KB), after=${afterBytes} bytes (${afterBytes / 1024} KB)")

        assertTrue("Uploaded photo must be > 0 bytes", afterBytes > 0L)
        assertTrue(
            "Uploaded photo must be <= 300KB (307200 bytes), was $afterBytes bytes",
            afterBytes <= TimeAndGeoUtils.DEFAULT_PHOTO_MAX_BYTES
        )

        // Verify decoded dimensions <= 1280px and GPS EXIF preserved on the actual uploaded bytes
        val uploadedFile = File(context.cacheDir, "server-received-upload.jpg")
        FileOutputStream(uploadedFile).use { it.write(uploadedJpeg) }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(uploadedFile.absolutePath, bounds)
        assertTrue("Expected max dimension <= 1280, got ${bounds.outWidth}x${bounds.outHeight}", maxOf(bounds.outWidth, bounds.outHeight) <= 1280)

        val exif = ExifInterface(uploadedFile.absolutePath)
        val latLong = exif.latLong
        assertNotNull("GPS EXIF latLong was stripped during compression!", latLong)
        assertEquals(12.9716, latLong!![0], 0.01)
        assertEquals(77.5946, latLong[1], 0.01)
        val comment = exif.getAttribute(ExifInterface.TAG_USER_COMMENT).orEmpty()
        assertTrue("Expected FieldTrack GeoTag EXIF comment, got '$comment'", comment.contains("FieldTrack GeoTag"))
        Unit
    }

    @Test
    fun `offline queued visit photo is compressed before queueing and never marked submitted`(): Unit = runBlocking {
        val rawPhoto = createLargeNoisyPhotoFile(
            fileName = "offline-raw-4mb.jpg",
            width = 2400,
            height = 1800,
            lat = 28.6139,
            lng = 77.2090
        )
        val beforeBytes = rawPhoto.length()
        assertTrue("Expected large test photo >= 3.5MB, got $beforeBytes bytes", beforeBytes >= 3_500_000L)

        // Point to an unreachable port so visitCheckIn queues offline
        sessionStore.setBaseUrlOverride("http://127.0.0.1:1")

        val res = repository.visitCheckIn(
            customerName = "Offline Mart",
            customerId = null,
            locationId = null,
            taskId = null,
            eventType = "visit",
            peopleMetCount = 1,
            notes = "Offline photo proof",
            requiresApproval = false,
            location = GeoPointInput(28.6139, 77.2090),
            photoPath = rawPhoto.absolutePath
        )

        assertTrue("Expected Queued offline result, got $res", res is RepoResult.Queued)
        val queuedMsg = (res as RepoResult.Queued).message
        assertTrue("Offline message must clearly say queued: $queuedMsg", queuedMsg.contains("Queued", ignoreCase = true))
        assertFalse("Offline message must never say submitted: $queuedMsg", queuedMsg.contains("Submitted", ignoreCase = true))

        val pending = db.queuedEventDao().getAllPendingOrdered()
        assertEquals(1, pending.size)
        val fileMapAdapter = sessionStore.moshi.adapter<Map<String, String>>(
            Types.newParameterizedType(Map::class.java, String::class.java, String::class.java)
        )
        val queuedPhotoPath = fileMapAdapter.fromJson(pending.first().fileMapJson)?.get("photo")
        assertNotNull(queuedPhotoPath)

        val queuedFile = File(queuedPhotoPath!!)
        assertTrue(queuedFile.exists())
        val queuedBytes = queuedFile.length()
        println("PHOTO_OFFLINE_QUEUE_EVIDENCE: before=${beforeBytes} bytes (${beforeBytes / 1024} KB), queued=${queuedBytes} bytes (${queuedBytes / 1024} KB)")
        assertTrue(
            "Queued photo must be compressed <= 300KB, was $queuedBytes bytes",
            queuedBytes <= TimeAndGeoUtils.DEFAULT_PHOTO_MAX_BYTES
        )

        val exif = ExifInterface(queuedFile.absolutePath)
        val latLong = exif.latLong
        assertNotNull("Queued photo lost GPS EXIF!", latLong)
        assertEquals(28.6139, latLong!![0], 0.01)
        assertEquals(77.2090, latLong[1], 0.01)
        Unit
    }

    // -------------------------------------------------------------------------
    // 2. CUSTOMERS — UNASSIGNED, CLAIM, CONFLICT, ADMIN-ASSIGNED, APP-ADDED
    // -------------------------------------------------------------------------

    @Test
    fun `unassigned customer is visible to two users, first claim succeeds, second gets already-claimed and refreshes out`(): Unit = runBlocking {
        // User A setup
        val vmA = FieldTrackViewModel(repository)
        waitUntil { vmA.uiState.value.gate == AppGate.MAIN && vmA.uiState.value.customers.any { it.id == "cust-unassigned-1" } }
        assertNull(vmA.uiState.value.customers.first { it.id == "cust-unassigned-1" }.assignedTo)

        // Render CustomersScreen for User A -> verify "Unassigned" badge is displayed
        composeRule.setContent {
            FieldTrackTheme(darkTheme = true) {
                CustomersScreen(
                    customers = vmA.uiState.value.customers,
                    selectedHistory = null,
                    canAddCustomer = true,
                    isClockedIn = true,
                    isBusy = false,
                    timezone = "Asia/Kolkata",
                    resolvePhotoUrl = { null },
                    onSearch = { _, _ -> },
                    onOpenHistory = {},
                    onCloseHistory = {},
                    onCheckInCustomer = {},
                    onCreateCustomer = { _, _ -> },
                    userName = "Asha Rao",
                    feedback = vmA.uiState.value.feedback,
                    onDismissFeedback = {},
                    onClaimCustomer = { vmA.claimCustomer(it) }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sunrise Hardware").assertIsDisplayed()
        composeRule.onNodeWithText("Unassigned").assertIsDisplayed()

        // User B (separate token) also fetches customers and sees the same unassigned customer
        val storeB = SecureSessionStore(context)
        val dbB = Room.inMemoryDatabaseBuilder(context, FieldTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            // User A claims first via tap on Claim button
            composeRule.onNodeWithTag("claim_customer_cust-unassigned-1").performClick()
            waitUntil {
                vmA.uiState.value.customers.firstOrNull { it.id == "cust-unassigned-1" }?.assignedTo == "user-a"
            }
            assertEquals("Customer Claimed", vmA.uiState.value.feedback?.title)

            // Now switch session to User B (who still had Sunrise Hardware in their unassigned list)
            seedActiveSession("user-b", "Vikram Singh", "token-user-b")
            val apiFactoryB = ApiClientFactory(storeB)
            val syncB = SyncEngine(context, dbB, storeB, apiFactoryB)
            val repoB = FieldTrackRepository(context, dbB, storeB, apiFactoryB, syncB)
            val vmB = FieldTrackViewModel(repoB)
            waitUntil { vmB.uiState.value.gate == AppGate.MAIN }

            // User B attempts to claim the already-claimed customer
            val staleUnassigned = vmA.uiState.value.customers.first { it.id == "cust-unassigned-1" }.copy(assignedTo = null)
            vmB.claimCustomer(staleUnassigned)
            waitUntil { vmB.uiState.value.feedback?.title == "Already Claimed" }

            assertTrue(
                "Expected already-claimed error message, got ${vmB.uiState.value.feedback?.message}",
                vmB.uiState.value.feedback!!.message.contains("already claimed", ignoreCase = true)
            )
            // After conflict refresh, Sunrise Hardware must NOT appear in User B's list
            waitUntil { vmB.uiState.value.customers.none { it.id == "cust-unassigned-1" } }
            assertFalse(vmB.uiState.value.customers.any { it.id == "cust-unassigned-1" })

            // Admin assigns a brand new customer to User B -> User B refreshes -> appears
            serverCustomers.add(
                ServerCustomer(
                    id = "cust-admin-99",
                    name = "Admin Assigned Depot",
                    code = "CUST-999",
                    phone = "9000011111",
                    address = "Indiranagar",
                    assignedTo = "user-b"
                )
            )
            vmB.loadCustomers(mine = true)
            waitUntil { vmB.uiState.value.customers.any { it.id == "cust-admin-99" } }
            assertTrue(vmB.uiState.value.customers.any { it.name == "Admin Assigned Depot" && it.assignedTo == "user-b" })
        } finally {
            dbB.close()
        }
        Unit
    }

    @Test
    fun `app-added customer appears immediately online and shows Queued honestly when offline`(): Unit = runBlocking {
        val vm = FieldTrackViewModel(repository)
        waitUntil { vm.uiState.value.gate == AppGate.MAIN }

        // 1. Online add
        var doneOnline = false
        vm.createCustomer(
            CreateCustomerRequest(
                name = "Field Added Traders",
                contactPerson = "Rohan",
                phone = "9811122233",
                address = "Koramangala 4th Block",
                notes = "Met owner"
            )
        ) { doneOnline = true }

        waitUntil { doneOnline && vm.uiState.value.customers.any { it.name == "Field Added Traders" } }
        val onlineAdded = vm.uiState.value.customers.first { it.name == "Field Added Traders" }
        assertEquals("user-a", onlineAdded.assignedTo)
        assertEquals("Customer Added", vm.uiState.value.feedback?.title)

        // 2. Offline add -> appears immediately marked "queued" (never "submitted")
        sessionStore.setBaseUrlOverride("http://127.0.0.1:1")
        var doneOffline = false
        vm.createCustomer(
            CreateCustomerRequest(
                name = "Offline Corner Store",
                contactPerson = "Meera",
                phone = "9822233344",
                address = "HSR Layout",
                notes = "No signal"
            )
        ) { doneOffline = true }

        waitUntil { doneOffline && vm.uiState.value.customers.any { it.name == "Offline Corner Store" } }
        val offlineAdded = vm.uiState.value.customers.first { it.name == "Offline Corner Store" }
        assertEquals("queued", offlineAdded.status)
        assertEquals("Queued Offline", vm.uiState.value.feedback?.title)
        assertEquals(1, db.queuedEventDao().getPendingCount())

        composeRule.setContent {
            FieldTrackTheme(darkTheme = true) {
                CustomersScreen(
                    customers = listOf(offlineAdded),
                    selectedHistory = null,
                    canAddCustomer = true,
                    isClockedIn = true,
                    isBusy = false,
                    timezone = "Asia/Kolkata",
                    resolvePhotoUrl = { null },
                    onSearch = { _, _ -> },
                    onOpenHistory = {},
                    onCloseHistory = {},
                    onCheckInCustomer = {},
                    onCreateCustomer = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Offline Corner Store").assertIsDisplayed()
        composeRule.onNodeWithText("Queued").assertIsDisplayed()
        composeRule.onAllNodesWithText("Submitted").assertCountEquals(0)
        Unit
    }

    // -------------------------------------------------------------------------
    // 3. TOKEN EXPIRED / 401 HANDLING + LOGOUT + QUEUE PRESERVATION + RE-LOGIN SYNC
    // -------------------------------------------------------------------------

    @Test
    fun `forced 401 on protected routes and logout clears session, returns to Login cleanly, preserves offline queue, and syncs after fresh login`(): Unit = runBlocking {
        val vm = FieldTrackViewModel(repository)
        waitUntil("initial MAIN") { vm.uiState.value.gate == AppGate.MAIN && vm.uiState.value.today != null }

        // Seed an offline-queued customer event in Room AFTER initial bootstrap completes (simulating offline work before JWT expires)
        val queuedCustomerJson = sessionStore.moshi.adapter(CreateCustomerRequest::class.java).toJson(
            CreateCustomerRequest(
                name = "Queued Before 401 Mart",
                contactPerson = "Kiran",
                phone = "9845098450",
                address = "Whitefield",
                notes = "Created offline before JWT expired"
            )
        )
        db.queuedEventDao().upsert(
            QueuedEventEntity(
                id = "ev-pre-401",
                eventType = QueuedEventEntity.TYPE_CUSTOMER_CREATE,
                priority = QueuedEventEntity.PRIORITY_PHASE2,
                title = "Add Customer: Queued Before 401 Mart",
                payloadJson = queuedCustomerJson
            )
        )
        assertEquals(1, db.queuedEventDao().getPendingCount())

        // Force server to reject all protected routes with 401 raw bearer-token error
        forceUnauthorized = true

        // Case A: Attendance OUT hits 401 -> lands on Login cleanly (never raw bearer-token error)
        vm.clockOut("Wrapping up")
        waitUntil("Case A clockOut -> LOGIN") { vm.uiState.value.gate == AppGate.LOGIN }
        assertNull("Token must be cleared on 401", sessionStore.getToken())
        assertEquals(SecureSessionStore.SESSION_EXPIRED_MESSAGE, vm.uiState.value.feedback?.message)
        assertFalse(
            "Must never show raw bearer-token error",
            vm.uiState.value.feedback!!.message.contains("bearer", ignoreCase = true)
        )
        assertEquals("Queued Room item must survive 401", 1, db.queuedEventDao().getPendingCount())

        // Case B: While clocked IN on MAIN with expired token -> Logout must NOT trap user behind "Clock OUT First"
        forceUnauthorized = false
        seedActiveSession("user-a", "Asha Rao", activeValidToken)
        sessionStore.setActiveShiftState(TimeAndGeoUtils.todayDateKey("Asia/Kolkata"), TimeAndGeoUtils.nowUtcIso())
        vm.bootstrapSession()
        waitUntil("Case B bootstrap -> MAIN") { vm.uiState.value.gate == AppGate.MAIN && vm.uiState.value.today != null }

        // Re-seed queued item in case bootstrap's post-login sync flushed it while online
        if (db.queuedEventDao().getPendingCount() == 0) {
            serverCustomers.removeAll { it.name == "Queued Before 401 Mart" }
            db.queuedEventDao().upsert(
                QueuedEventEntity(
                    id = "ev-pre-401-logout",
                    eventType = QueuedEventEntity.TYPE_CUSTOMER_CREATE,
                    priority = QueuedEventEntity.PRIORITY_PHASE2,
                    title = "Add Customer: Queued Before 401 Mart",
                    payloadJson = queuedCustomerJson
                )
            )
        }

        forceUnauthorized = true
        vm.logout(context)
        waitUntil("Case B logout 401 -> LOGIN") { vm.uiState.value.gate == AppGate.LOGIN }
        assertNull(sessionStore.getToken())
        assertEquals(SecureSessionStore.SESSION_EXPIRED_MESSAGE, vm.uiState.value.feedback?.message)
        assertEquals("Queued Room item must survive logout 401", 1, db.queuedEventDao().getPendingCount())

        // Case C: Fresh login succeeds -> returns to MAIN and automatically syncs preserved queued Room item!
        vm.login("9410460640", "secret123")
        waitUntil("Case C fresh login -> MAIN") { vm.uiState.value.gate == AppGate.MAIN }
        assertEquals("fresh.valid.jwt.token", sessionStore.getToken())

        // Wait for post-login auto-sync to flush the preserved queued event to the backend
        waitUntil("Case C post-login sync", timeoutMs = 5000L) { db.queuedEventDao().getPendingCount() == 0 }
        assertEquals(0, db.queuedEventDao().getPendingCount())
        assertTrue(
            "Preserved queued customer should have synced to backend after re-login",
            serverCustomers.any { it.name == "Queued Before 401 Mart" }
        )
        Unit
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private fun seedActiveSession(userId: String, name: String, token: String) {
        sessionStore.saveUserSession(
            token = token,
            user = SanitizedUser(
                id = userId,
                companyId = "c1",
                name = name,
                phone = "9410460640",
                role = "employee",
                deviceId = "AND-TEST-1",
                deviceSetupStatus = "active",
                config = UserConfig(trackingEnabled = false, offlineTrackingAllowed = true)
            ),
            config = UserConfig(trackingEnabled = false, offlineTrackingAllowed = true),
            switches = FeatureSwitches(employeeCanAddCustomers = true, photoProof = true, tasks = true),
            timezone = "Asia/Kolkata",
            branch = null
        )
    }

    private fun checkAuth(ex: HttpExchange): Boolean {
        val auth = ex.requestHeaders.getFirst("Authorization")
        capturedHeaders.add(ex.requestURI.path to auth)
        if (forceUnauthorized || auth.isNullOrBlank()) {
            respond(ex, 401, """{"error":"Missing or invalid bearer token."}""")
            return false
        }
        return true
    }

    private fun userIdFromAuth(ex: HttpExchange): String {
        val auth = ex.requestHeaders.getFirst("Authorization").orEmpty()
        return if (auth.contains("user-b")) "user-b" else "user-a"
    }

    private fun customerToJson(c: ServerCustomer): String {
        val assignedJson = if (c.assignedTo == null) "null" else "\"${c.assignedTo}\""
        return """{"_id":"${c.id}","name":"${c.name}","code":"${c.code}","phone":"${c.phone}","address":"${c.address}","assignedTo":$assignedJson,"totalVisits":0,"status":"active"}"""
    }

    /**
     * Generates a realistic ~4MB high-resolution JPEG with smooth gradients + textured blocks
     * and writes GPS EXIF metadata, simulating a full-res Android camera capture.
     */
    private fun createLargeNoisyPhotoFile(
        fileName: String,
        width: Int,
        height: Int,
        lat: Double,
        lng: Double
    ): File {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(width * height)
        var seed = 0x12345678
        for (y in 0 until height) {
            val rowOffset = y * width
            val baseG = (y * 255) / height
            for (x in 0 until width) {
                seed = seed xor (seed shl 13)
                seed = seed xor (seed ushr 17)
                seed = seed xor (seed shl 5)
                val baseR = (x * 255) / width
                val detail = (seed and 0x7F)
                val r = (baseR + detail) and 0xFF
                val g = (baseG + ((seed ushr 8) and 0x7F)) and 0xFF
                val b = (((x + y) / 4) + ((seed ushr 16) and 0x7F)) and 0xFF
                pixels[rowOffset + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)

        val dir = File(context.cacheDir, "photo-test").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out)
        }
        bitmap.recycle()
        TimeAndGeoUtils.writeGeoExif(file, lat, lng, TimeAndGeoUtils.nowUtcIso())
        return file
    }

    private fun extractMultipartFileBytes(rawMultipart: ByteArray, fieldName: String): ByteArray? {
        val text = String(rawMultipart, Charsets.ISO_8859_1)
        val marker = "name=\"$fieldName\""
        val idx = text.indexOf(marker)
        if (idx < 0) return null
        val headerEnd = text.indexOf("\r\n\r\n", idx)
        if (headerEnd < 0) return null
        val dataStart = headerEnd + 4
        val boundaryMarker = "\r\n--"
        val dataEnd = text.indexOf(boundaryMarker, dataStart)
        if (dataEnd < 0) return null
        return rawMultipart.copyOfRange(dataStart, dataEnd)
    }

    private suspend fun waitUntil(
        label: String = "condition",
        timeoutMs: Long = 3500L,
        predicate: suspend () -> Boolean
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            delay(20)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition [$label] timed out after ${timeoutMs}ms", predicate())
    }

    private fun respond(exchange: HttpExchange, status: Int, json: String) {
        val bytes = json.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }
}
