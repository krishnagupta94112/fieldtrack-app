package com.example.sync

import android.content.Context
import androidx.work.*
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.network.ApiClientFactory
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.MultipartBody
import okhttp3.RequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

data class SyncSummary(
    val syncedPoints: Int = 0,
    val duplicatePoints: Int = 0,
    val syncedEvents: Int = 0,
    val failedEvents: Int = 0,
    val lastSyncTimeIso: String? = null,
    val lastMessage: String? = null,
    val authExpired: Boolean = false
)

class SyncEngine(
    private val context: Context,
    private val db: FieldTrackDatabase,
    private val sessionStore: SecureSessionStore,
    private val apiFactory: ApiClientFactory
) {
    private val moshi = sessionStore.moshi
    private val mapAdapter = moshi.adapter<Map<String, String>>(
        Types.newParameterizedType(Map::class.java, String::class.java, String::class.java)
    )

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncSummary = MutableStateFlow(SyncSummary())
    val lastSyncSummary: StateFlow<SyncSummary> = _lastSyncSummary.asStateFlow()

    fun scheduleBackgroundSync() {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_SYNC_WORK,
                ExistingWorkPolicy.KEEP,
                request
            )
        }
    }

    /**
     * Deterministically flushes offline data in strict server-safe order:
     * 1. ATTENDANCE_IN events (server silently drops location points if no AttendanceDay exists!)
     * 2. Location point batches (max 500 per request, idempotent by clientPointId)
     * 3. Visits, Phase 2 events (Tasks, Customers, Leave, Reimbursements, Forms)
     * 4. ATTENDANCE_OUT events last
     */
    suspend fun syncAllNow(): SyncSummary {
        if (sessionStore.getToken().isNullOrBlank()) {
            return SyncSummary(lastMessage = "Not signed in")
        }
        if (_isSyncing.value) return _lastSyncSummary.value
        _isSyncing.value = true
        var syncedEvents = 0
        var failedEvents = 0
        var syncedPoints = 0
        var duplicatePoints = 0
        var message: String? = null

        try {
            val api = apiFactory.api
            val allEvents = db.queuedEventDao().getAllPendingOrdered()

            // Phase A: Flush ATTENDANCE_IN first
            val inEvents = allEvents.filter { it.eventType == QueuedEventEntity.TYPE_ATTENDANCE_IN }
            for (event in inEvents) {
                when (val outcome = dispatchEvent(event)) {
                    EventOutcome.Succeeded -> {
                        db.queuedEventDao().deleteById(event.id)
                        syncedEvents++
                    }
                    is EventOutcome.PermanentFailure -> {
                        db.queuedEventDao().markError(event.id, QueuedEventEntity.STATUS_FAILED, outcome.reason)
                        failedEvents++
                        message = outcome.reason
                    }
                    EventOutcome.AuthExpired -> {
                        // Keep queued event STATUS_PENDING in Room so it syncs after re-login
                        return finalizeSummary(
                            syncedPoints, duplicatePoints, syncedEvents, failedEvents,
                            SecureSessionStore.SESSION_EXPIRED_MESSAGE,
                            authExpired = true
                        )
                    }
                    is EventOutcome.RetryableFailure -> {
                        db.queuedEventDao().markError(event.id, QueuedEventEntity.STATUS_PENDING, outcome.reason)
                        message = outcome.reason
                        // Network down — stop flushing remaining items for this cycle
                        return finalizeSummary(syncedPoints, duplicatePoints, syncedEvents, failedEvents, message)
                    }
                }
            }

            // Phase B: Flush location points in batches of max 500
            while (true) {
                val batch = db.locationPointDao().getPendingBatch(500)
                if (batch.isEmpty()) break
                val payload = LocationBatchRequest(
                    points = batch.map {
                        LocationPointInput(
                            clientPointId = it.clientPointId,
                            timestamp = it.timestamp,
                            latitude = it.latitude,
                            longitude = it.longitude,
                            accuracyMeters = it.accuracyMeters,
                            speedKmh = it.speedKmh,
                            batteryLevel = it.batteryLevel,
                            isMock = it.isMock,
                            source = it.source
                        )
                    }
                )
                val response = try {
                    api.uploadLocationBatch(payload)
                } catch (io: IOException) {
                    message = "Offline — ${batch.size} points waiting to sync"
                    return finalizeSummary(syncedPoints, duplicatePoints, syncedEvents, failedEvents, message)
                }
                if (response.isSuccessful) {
                    val body = response.body()
                    val handled = (body?.accepted ?: 0) + (body?.duplicates ?: 0)
                    if (handled > 0) {
                        // Mark accepted/duplicate points synced only after server acceptance
                        db.locationPointDao().markSynced(batch.map { it.clientPointId })
                        syncedPoints += body?.accepted ?: 0
                        duplicatePoints += body?.duplicates ?: 0
                    } else {
                        // Contract Quirk #3: server silently skipped points (likely no AttendanceDay yet)
                        message = "Points queued until attendance IN is active on server"
                        break
                    }
                } else if (response.code() == 401) {
                    // Keep location points queued (synced = 0) so they upload after fresh login
                    return finalizeSummary(
                        syncedPoints, duplicatePoints, syncedEvents, failedEvents,
                        SecureSessionStore.SESSION_EXPIRED_MESSAGE,
                        authExpired = true
                    )
                } else {
                    val err = apiFactory.parseError(response)
                    message = err.message
                    break
                }
            }

            // Phase C: Flush visits, Phase 2 events, and ATTENDANCE_OUT
            val otherEvents = allEvents.filter { it.eventType != QueuedEventEntity.TYPE_ATTENDANCE_IN }
            for (event in otherEvents) {
                when (val outcome = dispatchEvent(event)) {
                    EventOutcome.Succeeded -> {
                        db.queuedEventDao().deleteById(event.id)
                        syncedEvents++
                    }
                    is EventOutcome.PermanentFailure -> {
                        db.queuedEventDao().markError(event.id, QueuedEventEntity.STATUS_FAILED, outcome.reason)
                        failedEvents++
                        message = outcome.reason
                    }
                    EventOutcome.AuthExpired -> {
                        // Keep queued event STATUS_PENDING in Room so it syncs after fresh login
                        return finalizeSummary(
                            syncedPoints, duplicatePoints, syncedEvents, failedEvents,
                            SecureSessionStore.SESSION_EXPIRED_MESSAGE,
                            authExpired = true
                        )
                    }
                    is EventOutcome.RetryableFailure -> {
                        db.queuedEventDao().markError(event.id, QueuedEventEntity.STATUS_PENDING, outcome.reason)
                        message = outcome.reason
                        break
                    }
                }
            }

            // Prune synced points from previous days so Room stays lean
            val todayKey = com.example.util.TimeAndGeoUtils.todayDateKey(sessionStore.getTimezone())
            db.locationPointDao().pruneOldSynced(todayKey)

            return finalizeSummary(syncedPoints, duplicatePoints, syncedEvents, failedEvents, message ?: "Sync complete")
        } finally {
            _isSyncing.value = false
        }
    }

    private fun finalizeSummary(
        syncedPoints: Int,
        duplicatePoints: Int,
        syncedEvents: Int,
        failedEvents: Int,
        message: String?,
        authExpired: Boolean = false
    ): SyncSummary {
        val summary = SyncSummary(
            syncedPoints = syncedPoints,
            duplicatePoints = duplicatePoints,
            syncedEvents = syncedEvents,
            failedEvents = failedEvents,
            lastSyncTimeIso = com.example.util.TimeAndGeoUtils.nowIsoInTimezone(sessionStore.getTimezone()),
            lastMessage = message,
            authExpired = authExpired
        )
        _lastSyncSummary.value = summary
        return summary
    }

    private sealed class EventOutcome {
        data object Succeeded : EventOutcome()
        data object AuthExpired : EventOutcome()
        data class RetryableFailure(val reason: String) : EventOutcome()
        data class PermanentFailure(val reason: String) : EventOutcome()
    }

    private suspend fun dispatchEvent(event: QueuedEventEntity): EventOutcome {
        val api = apiFactory.api
        val filesMap = runCatching { mapAdapter.fromJson(event.fileMapJson) }.getOrNull().orEmpty()
        return try {
            val response = when (event.eventType) {
                QueuedEventEntity.TYPE_ATTENDANCE_IN -> {
                    val req = moshi.adapter(AttendanceInRequest::class.java).fromJson(event.payloadJson)
                        ?: return EventOutcome.PermanentFailure("Corrupt attendance IN payload")
                    api.attendanceIn(req)
                }
                QueuedEventEntity.TYPE_ATTENDANCE_OUT -> {
                    val req = moshi.adapter(AttendanceOutRequest::class.java).fromJson(event.payloadJson)
                        ?: return EventOutcome.PermanentFailure("Corrupt attendance OUT payload")
                    api.attendanceOut(req)
                }
                QueuedEventEntity.TYPE_VISIT_CHECKIN -> {
                    val fields = parseTextFields(event.payloadJson)
                    val photo = ApiClientFactory.filePart("photo", filesMap["photo"])
                    api.visitCheckInMultipart(fields, photo)
                }
                QueuedEventEntity.TYPE_VISIT_CHECKOUT -> {
                    val raw = parseStringMap(event.payloadJson)
                    val visitId = raw["_visitId"] ?: return EventOutcome.PermanentFailure("Missing visit ID")
                    val fields = raw.filterKeys { it != "_visitId" }.mapValues { ApiClientFactory.textPart(it.value) }
                    val photo = ApiClientFactory.filePart("photo", filesMap["photo"])
                    api.visitCheckOutMultipart(visitId, fields, photo)
                }
                QueuedEventEntity.TYPE_TASK_CREATE -> {
                    val req = moshi.adapter(CreateTaskRequest::class.java).fromJson(event.payloadJson)
                        ?: return EventOutcome.PermanentFailure("Corrupt task create payload")
                    api.createMobileTask(req)
                }
                QueuedEventEntity.TYPE_TASK_START -> {
                    val raw = parseStringMap(event.payloadJson)
                    val taskId = raw["taskId"] ?: return EventOutcome.PermanentFailure("Missing task ID")
                    api.startMobileTask(taskId)
                }
                QueuedEventEntity.TYPE_TASK_COMPLETE -> {
                    val raw = parseStringMap(event.payloadJson)
                    val taskId = raw["_taskId"] ?: return EventOutcome.PermanentFailure("Missing task ID")
                    val fields = raw.filterKeys { it != "_taskId" }.mapValues { ApiClientFactory.textPart(it.value) }
                    val photo = ApiClientFactory.filePart("photo", filesMap["photo"])
                    api.completeMobileTask(taskId, fields, photo)
                }
                QueuedEventEntity.TYPE_CUSTOMER_CREATE -> {
                    val req = moshi.adapter(CreateCustomerRequest::class.java).fromJson(event.payloadJson)
                        ?: return EventOutcome.PermanentFailure("Corrupt customer payload")
                    api.createMobileCustomer(req)
                }
                QueuedEventEntity.TYPE_LEAVE_APPLY -> {
                    val fields = parseTextFields(event.payloadJson)
                    val attachment = ApiClientFactory.filePart("attachment", filesMap["attachment"])
                    api.applyLeave(fields, attachment)
                }
                QueuedEventEntity.TYPE_LEAVE_CANCEL -> {
                    val raw = parseStringMap(event.payloadJson)
                    val requestId = raw["requestId"] ?: return EventOutcome.PermanentFailure("Missing leave request ID")
                    api.cancelLeaveRequest(requestId)
                }
                QueuedEventEntity.TYPE_REIMBURSEMENT_SUBMIT -> {
                    val fields = parseTextFields(event.payloadJson)
                    val receipt = ApiClientFactory.filePart("receipt", filesMap["receipt"])
                    api.submitReimbursement(fields, receipt)
                }
                QueuedEventEntity.TYPE_FORM_SUBMIT -> {
                    val raw = parseStringMap(event.payloadJson)
                    val formId = raw["_formId"] ?: return EventOutcome.PermanentFailure("Missing form ID")
                    val fields = raw.filterKeys { it != "_formId" }.mapValues { ApiClientFactory.textPart(it.value) }
                    val parts = mutableListOf<MultipartBody.Part>()
                    filesMap.forEach { (fieldId, path) ->
                        ApiClientFactory.filePart(fieldId, path)?.let { parts.add(it) }
                    }
                    api.submitMobileForm(formId, fields, parts)
                }
                else -> return EventOutcome.PermanentFailure("Unknown queued event type: ${event.eventType}")
            }

            if (response.isSuccessful) {
                EventOutcome.Succeeded
            } else {
                val err = apiFactory.parseError(response)
                when (response.code()) {
                    409 -> {
                        // Already IN / already checked out / already completed on server -> safe to clear duplicate
                        EventOutcome.Succeeded
                    }
                    401 -> EventOutcome.AuthExpired
                    in 500..599, 429 -> EventOutcome.RetryableFailure(err.message)
                    else -> EventOutcome.PermanentFailure(err.message)
                }
            }
        } catch (io: IOException) {
            EventOutcome.RetryableFailure("Waiting for network connection")
        } catch (e: Exception) {
            EventOutcome.PermanentFailure(e.message ?: "Sync failed")
        }
    }

    private fun parseStringMap(json: String): Map<String, String> {
        return runCatching { mapAdapter.fromJson(json) }.getOrNull().orEmpty()
    }

    private fun parseTextFields(json: String): Map<String, RequestBody> {
        return parseStringMap(json).mapValues { ApiClientFactory.textPart(it.value) }
    }

    companion object {
        const val UNIQUE_SYNC_WORK = "fieldtrack_offline_sync"
    }
}

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? com.example.FieldTrackApplication ?: return Result.failure()
        val summary = app.container.syncEngine.syncAllNow()
        val remainingPoints = app.container.database.locationPointDao().getPendingCount()
        val remainingEvents = app.container.database.queuedEventDao().getPendingCount()
        return if (remainingPoints > 0 || remainingEvents > 0) {
            if (summary.failedEvents > 0 && remainingPoints == 0) Result.success()
            else Result.retry()
        } else {
            Result.success()
        }
    }
}
