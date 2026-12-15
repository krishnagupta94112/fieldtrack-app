package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.data.model.*
import com.example.util.TimeAndGeoUtils
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches FieldTrack`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("FieldTrack", context.getString(R.string.app_name))
    }

    @Test
    fun `today response handles approved leave day quirk honestly`() {
        val approvedLeave = TodayResponse(
            date = "2026-12-14",
            status = "active",
            attendanceDay = AttendanceDayDoc(
                id = "day1",
                date = "2026-12-14",
                inTime = null,
                outTime = null,
                status = "leave"
            )
        )
        assertFalse(approvedLeave.isActivelyClockedIn)
        assertTrue(approvedLeave.isApprovedLeaveDay)

        val clockedIn = TodayResponse(
            date = "2026-12-14",
            status = "active",
            attendanceDay = AttendanceDayDoc(
                id = "day2",
                date = "2026-12-14",
                inTime = "2026-12-14T03:35:00.000Z",
                outTime = null,
                status = "present"
            )
        )
        assertTrue(clockedIn.isActivelyClockedIn)
        assertFalse(clockedIn.isClockedOut)
    }

    @Test
    fun `role gating hides Team tab from employees and enables for managers`() {
        val employee = SanitizedUser(id = "1", role = "employee")
        val manager = SanitizedUser(id = "2", role = "manager")
        val admin = SanitizedUser(id = "3", role = "super_admin")

        assertFalse(employee.isManagerOrAdmin)
        assertTrue(manager.isManagerOrAdmin)
        assertTrue(admin.isManagerOrAdmin)
    }

    @Test
    fun `secure session store persists jwt, device id, and base url override`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SecureSessionStore(context)
        store.saveToken("test.jwt.token")
        assertEquals("test.jwt.token", store.getToken())

        val devId = store.getOrCreateDeviceId()
        assertTrue(devId.startsWith("AND-"))
        assertEquals(devId, store.getOrCreateDeviceId())

        store.setBaseUrlOverride(null)
        assertEquals("https://fieldtrack-admin-backend.onrender.com", BuildConfig.API_BASE_URL)
        assertEquals("https://fieldtrack-admin-backend.onrender.com", store.getActiveBaseUrl())

        store.setBaseUrlOverride("http://192.168.1.42:3000/")
        assertEquals("http://192.168.1.42:3000", store.getActiveBaseUrl())

        store.setBaseUrlOverride(null)
        assertEquals("https://fieldtrack-admin-backend.onrender.com", store.getActiveBaseUrl())

        store.clearSession()
        assertNull(store.getToken())
    }

    @Test
    fun `room offline queue enforces attendance IN before visits and deduplicates location points`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FieldTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.queuedEventDao().upsert(
                QueuedEventEntity(
                    id = "ev-out",
                    eventType = QueuedEventEntity.TYPE_ATTENDANCE_OUT,
                    priority = QueuedEventEntity.PRIORITY_ATTENDANCE_OUT,
                    title = "OUT",
                    payloadJson = "{}"
                )
            )
            db.queuedEventDao().upsert(
                QueuedEventEntity(
                    id = "ev-visit",
                    eventType = QueuedEventEntity.TYPE_VISIT_CHECKIN,
                    priority = QueuedEventEntity.PRIORITY_VISIT,
                    title = "Visit",
                    payloadJson = "{}"
                )
            )
            db.queuedEventDao().upsert(
                QueuedEventEntity(
                    id = "ev-in",
                    eventType = QueuedEventEntity.TYPE_ATTENDANCE_IN,
                    priority = QueuedEventEntity.PRIORITY_ATTENDANCE_IN,
                    title = "IN",
                    payloadJson = "{}"
                )
            )
            val ordered = db.queuedEventDao().getAllPendingOrdered()
            assertEquals(listOf("ev-in", "ev-visit", "ev-out"), ordered.map { it.id })

            val p1 = QueuedLocationPointEntity(
                clientPointId = "uuid-1",
                timestamp = "2026-12-14T04:00:00Z",
                latitude = 12.9716,
                longitude = 77.5946,
                accuracyMeters = 10.0,
                speedKmh = 12.0,
                batteryLevel = 88,
                isMock = false,
                dateKey = "2026-12-14"
            )
            db.locationPointDao().insert(p1)
            db.locationPointDao().insert(p1) // duplicate clientPointId ignored
            assertEquals(1, db.locationPointDao().getPendingCount())

            db.locationPointDao().markSynced(listOf("uuid-1"))
            assertEquals(0, db.locationPointDao().getPendingCount())
        } finally {
            db.close()
        }
    }

    @Test
    fun `haversine distance matches expected range`() {
        val meters = TimeAndGeoUtils.haversineMeters(12.9716, 77.5946, 12.9784, 77.6408)
        assertTrue(meters in 4800.0..5400.0)
    }
}
