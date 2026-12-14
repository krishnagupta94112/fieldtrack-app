package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FieldTrackDatabase
import com.example.data.local.SecureSessionStore
import com.example.data.network.ApiClientFactory
import com.example.data.repository.FieldTrackRepository
import com.example.sync.SyncEngine
import com.example.ui.screens.LoginScreen
import com.example.ui.theme.FieldTrackTheme
import com.example.ui.viewmodel.AppGate
import com.example.ui.viewmodel.AppUiState
import com.example.ui.viewmodel.FeedbackTone
import com.example.ui.viewmodel.FieldTrackViewModel
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Types
import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MobileLoginRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: FieldTrackDatabase
    private lateinit var sessionStore: SecureSessionStore
    private lateinit var viewModel: FieldTrackViewModel
    private lateinit var server: HttpServer
    private lateinit var baseUrl: String

    private val recordedLoginBodies = CopyOnWriteArrayList<Map<String, Any?>>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FieldTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        sessionStore = SecureSessionStore(context)
        sessionStore.clearSession()

        val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        val mapAdapter: JsonAdapter<Map<String, Any?>> = sessionStore.moshi.adapter(mapType)

        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newCachedThreadPool()
        server.createContext("/api/mobile/login") { exchange ->
            val raw = exchange.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = runCatching { mapAdapter.fromJson(raw) }.getOrNull().orEmpty()
            recordedLoginBodies.add(parsed)

            val identifier = (parsed["phone"] as? String).orEmpty()
            val password = (parsed["password"] as? String).orEmpty()
            val normalizedDigits = normalizeIndianMobile(identifier)

            val responseJson: String
            val statusCode: Int
            when {
                password != "Pass@1234" -> {
                    statusCode = 401
                    responseJson = """{"error":"Invalid phone or password."}"""
                }
                normalizedDigits == "9410460640" -> {
                    // Mobile-only user created in admin with NO email ("email": null)
                    statusCode = 200
                    responseJson = """
                        {
                          "token": "jwt.mobile.only.user",
                          "user": {
                            "_id": "user_mobile_only_1",
                            "companyId": "comp_1",
                            "name": "Ravi Kumar",
                            "email": null,
                            "phone": "9410460640",
                            "role": "employee",
                            "employeeCode": "FT-201",
                            "status": "active",
                            "deviceId": null,
                            "deviceSetupStatus": "pending"
                          },
                          "config": {
                            "attendanceMethod": "anywhere",
                            "trackingEnabled": true,
                            "trackingIntervalSeconds": 60
                          },
                          "companyTimezone": "Asia/Kolkata"
                        }
                    """.trimIndent()
                }
                identifier.equals("arjun.field@fieldtrack.demo", ignoreCase = true) -> {
                    // Existing user with email + password
                    statusCode = 200
                    responseJson = """
                        {
                          "token": "jwt.email.user",
                          "user": {
                            "_id": "user_email_1",
                            "companyId": "comp_1",
                            "name": "Arjun Nair",
                            "email": "arjun.field@fieldtrack.demo",
                            "phone": "+919800000011",
                            "role": "employee",
                            "employeeCode": "FT-101",
                            "status": "active",
                            "deviceId": null,
                            "deviceSetupStatus": "pending"
                          },
                          "config": {
                            "attendanceMethod": "anywhere",
                            "trackingEnabled": true,
                            "trackingIntervalSeconds": 60
                          },
                          "companyTimezone": "Asia/Kolkata"
                        }
                    """.trimIndent()
                }
                else -> {
                    statusCode = 401
                    responseJson = """{"error":"Invalid phone or password."}"""
                }
            }

            val bytes = responseJson.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(statusCode, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()

        baseUrl = "http://127.0.0.1:${server.address.port}"
        sessionStore.setBaseUrlOverride(baseUrl)

        val apiFactory = ApiClientFactory(sessionStore)
        val syncEngine = SyncEngine(context, db, sessionStore, apiFactory)
        val repository = FieldTrackRepository(context, db, sessionStore, apiFactory, syncEngine)
        viewModel = FieldTrackViewModel(repository)
        viewModel.bootstrapSession()
        waitUntil { viewModel.uiState.value.gate == AppGate.LOGIN }
        recordedLoginBodies.clear()
    }

    @After
    fun tearDown() {
        server.stop(0)
        db.close()
    }

    @Test
    fun `test 1 - mobile-only user without email logs in with plain 10-digit number and trimmed spaces`() {
        viewModel.login("  9410460640  ", "Pass@1234")
        waitUntil { viewModel.uiState.value.gate == AppGate.DEVICE_BINDING }

        assertEquals(1, recordedLoginBodies.size)
        assertEquals("9410460640", recordedLoginBodies.first()["phone"])
        assertEquals("Pass@1234", recordedLoginBodies.first()["password"])
        assertEquals("jwt.mobile.only.user", sessionStore.getToken())
        val user = viewModel.uiState.value.user
        assertNotNull(user)
        assertEquals("Ravi Kumar", user?.name)
        assertNull(user?.email)
        assertEquals("9410460640", user?.phone)
    }

    @Test
    fun `test 2 - same mobile-only user logs in with +91 prefix and spaced number without crashing`() {
        viewModel.login("+919410460640", "Pass@1234")
        waitUntil { viewModel.uiState.value.gate == AppGate.DEVICE_BINDING }

        assertEquals(1, recordedLoginBodies.size)
        assertEquals("+919410460640", recordedLoginBodies.first()["phone"])
        assertEquals("jwt.mobile.only.user", sessionStore.getToken())
        assertNull(viewModel.uiState.value.user?.email)

        // Also verify spaces inside a +91 number are sent as typed (only outer spaces trimmed) and do not crash
        sessionStore.clearSession()
        viewModel.bootstrapSession()
        waitUntil { viewModel.uiState.value.gate == AppGate.LOGIN }

        viewModel.login(" +91 94104 60640 ", "Pass@1234")
        waitUntil { viewModel.uiState.value.gate == AppGate.DEVICE_BINDING }

        assertEquals(2, recordedLoginBodies.size)
        assertEquals("+91 94104 60640", recordedLoginBodies[1]["phone"])
    }

    @Test
    fun `test 3 - existing user with email still logs in with email and password`() {
        viewModel.login("arjun.field@fieldtrack.demo", "Pass@1234")
        waitUntil { viewModel.uiState.value.gate == AppGate.DEVICE_BINDING }

        assertEquals(1, recordedLoginBodies.size)
        assertEquals("arjun.field@fieldtrack.demo", recordedLoginBodies.first()["phone"])
        assertEquals("jwt.email.user", sessionStore.getToken())
        assertEquals("arjun.field@fieldtrack.demo", viewModel.uiState.value.user?.email)
    }

    @Test
    fun `test 4 - wrong password shows single clear error message without revealing which field failed`() {
        viewModel.login("9410460640", "WrongPassword!")
        waitUntil { !viewModel.uiState.value.isBusy && viewModel.uiState.value.feedback != null }

        assertEquals(1, recordedLoginBodies.size)
        assertEquals(AppGate.LOGIN, viewModel.uiState.value.gate)
        val banner = viewModel.uiState.value.feedback
        assertNotNull(banner)
        assertEquals(FeedbackTone.ERROR, banner?.tone)
        assertEquals("Wrong mobile number/email or password", banner?.message)
        assertNull(sessionStore.getToken())
    }

    @Test
    fun `test 5 - empty or whitespace identifier is blocked with clear message and makes no API call`() {
        viewModel.login("", "Pass@1234")
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(0, recordedLoginBodies.size)
        assertEquals(AppGate.LOGIN, viewModel.uiState.value.gate)
        val emptyBanner = viewModel.uiState.value.feedback
        assertNotNull(emptyBanner)
        assertEquals(FeedbackTone.ERROR, emptyBanner?.tone)
        assertTrue(emptyBanner!!.message.contains("mobile number or email", ignoreCase = true))

        viewModel.dismissFeedback()
        viewModel.login("     ", "Pass@1234")
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(0, recordedLoginBodies.size)
        assertNotNull(viewModel.uiState.value.feedback)
        assertEquals(FeedbackTone.ERROR, viewModel.uiState.value.feedback?.tone)
    }

    @Test
    fun `login screen displays Mobile Number or Email label and submits plain mobile number without email validation`() {
        var submittedIdentifier: String? = null
        var submittedPassword: String? = null

        composeRule.setContent {
            FieldTrackTheme(darkTheme = true) {
                LoginScreen(
                    uiState = AppUiState(gate = AppGate.LOGIN),
                    baseUrl = baseUrl,
                    onLogin = { id, pw ->
                        submittedIdentifier = id
                        submittedPassword = pw
                    },
                    onUpdateBaseUrl = {},
                    onTestHealth = {},
                    onDismissFeedback = {}
                )
            }
        }

        composeRule.onAllNodesWithText("Mobile Number or Email").onFirst().assertIsDisplayed()
        composeRule.onNodeWithTag("login_phone_input").performScrollTo().performTextInput("9410460640")
        composeRule.onNodeWithTag("login_password_input").performScrollTo().performTextInput("Pass@1234")
        composeRule.onNodeWithTag("login_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("9410460640", submittedIdentifier)
        assertEquals("Pass@1234", submittedPassword)
    }

    private fun normalizeIndianMobile(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length == 12 && digits.startsWith("91")) digits.substring(2) else digits
    }

    private fun waitUntil(timeoutMs: Long = 5_000, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            Thread.sleep(20)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition was not met within ${timeoutMs}ms", predicate())
    }
}
