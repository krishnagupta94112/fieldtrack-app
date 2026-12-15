package com.example.data.repository

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.network.ApiClientFactory
import com.example.data.network.ParsedApiError
import com.example.sync.SyncEngine
import com.example.tracking.LocationTrackingService
import com.example.util.TimeAndGeoUtils
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MultipartBody
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.resume

sealed class RepoResult<out T> {
    data class Success<T>(val data: T) : RepoResult<T>()
    data class Queued(val message: String) : RepoResult<Nothing>()
    data class Error(val error: ParsedApiError) : RepoResult<Nothing>()
}

class FieldTrackRepository(
    private val context: Context,
    private val db: FieldTrackDatabase,
    val sessionStore: SecureSessionStore,
    val apiFactory: ApiClientFactory,
    val syncEngine: SyncEngine
) {
    val appContext: Context = context.applicationContext
    private val api get() = apiFactory.api
    private val moshi = sessionStore.moshi
    private val mapAdapter = moshi.adapter<Map<String, String>>(
        Types.newParameterizedType(Map::class.java, String::class.java, String::class.java)
    )
    private val geoAdapter = moshi.adapter(GeoPointInput::class.java)

    private suspend fun preparePhotoPath(
        photoPath: String?,
        lat: Double? = null,
        lng: Double? = null
    ): String? {
        if (photoPath.isNullOrBlank()) return null
        return withContext(Dispatchers.IO) {
            val file = File(photoPath)
            if (!file.exists() || !file.isFile) return@withContext photoPath
            TimeAndGeoUtils.compressPhotoForUpload(
                sourceFile = file,
                geoLat = lat,
                geoLng = lng,
                capturedIso = TimeAndGeoUtils.nowUtcIso()
            ).absolutePath
        }
    }

    val pendingPointsCount: Flow<Int> = db.locationPointDao().observePendingCount()
    val pendingEventsCount: Flow<Int> = db.queuedEventDao().observePendingCount()
    val totalPendingSyncCount: Flow<Int> = combine(pendingPointsCount, pendingEventsCount) { pts, evs -> pts + evs }
    val pendingEvents: Flow<List<QueuedEventEntity>> = db.queuedEventDao().observeAll()

    fun observeTodayLocalPoints(): Flow<List<QueuedLocationPointEntity>> {
        val today = TimeAndGeoUtils.todayDateKey(sessionStore.getTimezone())
        return db.locationPointDao().observePointsForDate(today)
    }

    fun observeTodayLocalGaps(): Flow<List<LocalGapEventEntity>> {
        val today = TimeAndGeoUtils.todayDateKey(sessionStore.getTimezone())
        return db.localGapDao().observeGapsForDate(today)
    }

    suspend fun checkHealth(): RepoResult<HealthResponse> = executeOnlineOnly { api.getHealth() }

    suspend fun login(phone: String, password: String): RepoResult<LoginResponse> {
        val res = executeOnlineOnly { api.login(LoginRequest(phone.trim(), password)) }
        if (res is RepoResult.Success) {
            val body = res.data
            sessionStore.saveUserSession(
                token = body.token,
                user = body.user,
                config = body.config,
                switches = body.companyFeatureSwitches,
                timezone = body.companyTimezone,
                branch = body.branch
            )
        }
        return res
    }

    suspend fun refreshConfig(): RepoResult<MobileConfigResponse> {
        val res = executeOnlineOnly { api.getMobileConfig() }
        if (res is RepoResult.Success) {
            val body = res.data
            sessionStore.updateConfig(
                config = body.config,
                deviceSetupStatus = body.deviceSetupStatus,
                deviceId = body.deviceId,
                switches = body.companyFeatureSwitches,
                timezone = body.companyTimezone,
                branch = body.branch
            )
        }
        return res
    }

    suspend fun registerDevice(deviceId: String, pin: String): RepoResult<DeviceRegisterResponse> {
        return try {
            val resp = api.registerDevice(DeviceRegisterRequest(deviceId.trim(), pin.trim()))
            if (resp.isSuccessful && resp.body() != null) {
                val body = resp.body()!!
                body.user?.let { sessionStore.updateUser(it) }
                RepoResult.Success(body)
            } else {
                val err = apiFactory.parseError(resp)
                if (resp.code() == 409) {
                    sessionStore.getUser()?.let {
                        sessionStore.updateUser(it.copy(deviceSetupStatus = err.deviceSetupStatus ?: "reset-requested"))
                    }
                }
                RepoResult.Error(err)
            }
        } catch (e: IOException) {
            RepoResult.Error(ParsedApiError(0, "Unable to reach server. Check your network and Server URL."))
        } catch (e: Exception) {
            RepoResult.Error(ParsedApiError(0, e.message ?: "Device registration failed."))
        }
    }

    suspend fun getMeToday(): RepoResult<TodayResponse> {
        val res = executeOnlineOnly { api.getMeToday() }
        if (res is RepoResult.Success) {
            val today = res.data
            if (today.isActivelyClockedIn) {
                sessionStore.setActiveShiftState(today.date, today.attendanceDay?.inTime)
            } else if (today.isClockedOut || today.status == "not-started" || today.isApprovedLeaveDay) {
                sessionStore.setActiveShiftState(null, null)
            }
        }
        return res
    }

    suspend fun changePassword(current: String, newPass: String): RepoResult<ChangePasswordResponse> =
        executeOnlineOnly { api.changePassword(ChangePasswordRequest(current, newPass)) }

    suspend fun markAttendanceIn(planNote: String, location: GeoPointInput): RepoResult<AttendanceInResponse> {
        val user = sessionStore.getUser()
        if (user?.deviceSetupStatus != "active") {
            return RepoResult.Error(
                ParsedApiError(403, "Device is not approved yet. Complete device PIN binding before clocking IN.")
            )
        }
        val timezone = sessionStore.getTimezone()
        val nowIso = TimeAndGeoUtils.nowUtcIso()
        val todayKey = TimeAndGeoUtils.todayDateKey(timezone)
        val battery = TimeAndGeoUtils.getBatteryLevel(context)
        val req = AttendanceInRequest(
            planNote = planNote.trim(),
            time = nowIso,
            location = location,
            batteryLevel = battery
        )

        return try {
            val resp = api.attendanceIn(req)
            if (resp.isSuccessful && resp.body() != null) {
                val body = resp.body()!!
                sessionStore.setActiveShiftState(body.attendanceDay.date, body.attendanceDay.inTime ?: nowIso)
                if (sessionStore.getConfig().trackingEnabled) {
                    LocationTrackingService.start(context)
                }
                RepoResult.Success(body)
            } else {
                // Server explicitly rejected (e.g. OUTSIDE_GEOFENCE 400 or Double IN 409) — do NOT start tracking!
                RepoResult.Error(apiFactory.parseError(resp))
            }
        } catch (io: IOException) {
            if (!sessionStore.getConfig().offlineTrackingAllowed) {
                return RepoResult.Error(ParsedApiError(0, "Offline attendance is disabled by company policy. Connect to internet."))
            }
            val event = QueuedEventEntity(
                id = UUID.randomUUID().toString(),
                eventType = QueuedEventEntity.TYPE_ATTENDANCE_IN,
                priority = QueuedEventEntity.PRIORITY_ATTENDANCE_IN,
                title = "Attendance IN ($todayKey)",
                payloadJson = moshi.adapter(AttendanceInRequest::class.java).toJson(req)
            )
            db.queuedEventDao().upsert(event)
            sessionStore.setActiveShiftState(todayKey, nowIso)
            if (sessionStore.getConfig().trackingEnabled) {
                LocationTrackingService.start(context)
            }
            syncEngine.scheduleBackgroundSync()
            RepoResult.Queued("Offline — Attendance IN queued and tracking started.")
        }
    }

    suspend fun markAttendanceOut(endNote: String, location: GeoPointInput): RepoResult<AttendanceOutResponse> {
        val nowIso = TimeAndGeoUtils.nowUtcIso()
        val battery = TimeAndGeoUtils.getBatteryLevel(context)
        val req = AttendanceOutRequest(
            endNote = endNote.trim(),
            time = nowIso,
            location = location,
            batteryLevel = battery
        )

        // Flush pending points before OUT if online; abort early if token already expired (401)
        val preSync = runCatching { syncEngine.syncAllNow() }.getOrNull()
        if (preSync?.authExpired == true || sessionStore.getToken().isNullOrBlank()) {
            return RepoResult.Error(ParsedApiError(401, SecureSessionStore.SESSION_EXPIRED_MESSAGE))
        }

        return try {
            val resp = api.attendanceOut(req)
            if (resp.isSuccessful && resp.body() != null) {
                sessionStore.setActiveShiftState(null, null)
                LocationTrackingService.stop(context)
                RepoResult.Success(resp.body()!!)
            } else {
                RepoResult.Error(apiFactory.parseError(resp))
            }
        } catch (io: IOException) {
            val event = QueuedEventEntity(
                id = UUID.randomUUID().toString(),
                eventType = QueuedEventEntity.TYPE_ATTENDANCE_OUT,
                priority = QueuedEventEntity.PRIORITY_ATTENDANCE_OUT,
                title = "Attendance OUT",
                payloadJson = moshi.adapter(AttendanceOutRequest::class.java).toJson(req)
            )
            db.queuedEventDao().upsert(event)
            sessionStore.setActiveShiftState(null, null)
            LocationTrackingService.stop(context)
            syncEngine.scheduleBackgroundSync()
            RepoResult.Queued("Offline — Attendance OUT queued. Tracking stopped.")
        }
    }

    suspend fun visitCheckIn(
        customerName: String,
        customerId: String?,
        locationId: String?,
        taskId: String?,
        eventType: String,
        peopleMetCount: Int,
        notes: String,
        requiresApproval: Boolean,
        location: GeoPointInput,
        photoPath: String?
    ): RepoResult<VisitResponse> {
        val nowIso = TimeAndGeoUtils.nowUtcIso()
        val map = mutableMapOf(
            "eventType" to eventType,
            "peopleMetCount" to peopleMetCount.toString(),
            "notes" to notes.trim(),
            "time" to nowIso,
            "requiresApproval" to requiresApproval.toString(),
            "location" to geoAdapter.toJson(location)
        )
        if (customerName.isNotBlank()) map["customerName"] = customerName.trim()
        if (!customerId.isNullOrBlank()) map["customerId"] = customerId
        if (!locationId.isNullOrBlank()) map["locationId"] = locationId
        if (!taskId.isNullOrBlank()) map["taskId"] = taskId

        val compressedPhotoPath = preparePhotoPath(photoPath, location.lat, location.lng)

        return try {
            val parts = map.mapValues { ApiClientFactory.textPart(it.value) }
            val photoPart = ApiClientFactory.filePart("photo", compressedPhotoPath)
            val resp = api.visitCheckInMultipart(parts, photoPart)
            if (resp.isSuccessful && resp.body() != null) RepoResult.Success(resp.body()!!)
            else RepoResult.Error(apiFactory.parseError(resp))
        } catch (io: IOException) {
            val filesMap = if (!compressedPhotoPath.isNullOrBlank()) mapOf("photo" to compressedPhotoPath) else emptyMap()
            db.queuedEventDao().upsert(
                QueuedEventEntity(
                    id = UUID.randomUUID().toString(),
                    eventType = QueuedEventEntity.TYPE_VISIT_CHECKIN,
                    priority = QueuedEventEntity.PRIORITY_VISIT,
                    title = "Visit Check-In: ${customerName.ifBlank { "Customer" }}",
                    payloadJson = mapAdapter.toJson(map),
                    fileMapJson = mapAdapter.toJson(filesMap)
                )
            )
            syncEngine.scheduleBackgroundSync()
            RepoResult.Queued("Queued offline — Visit check-in will sync when internet returns.")
        }
    }

    suspend fun visitCheckOut(
        visitId: String,
        eventType: String,
        peopleMetCount: Int,
        notes: String,
        location: GeoPointInput?,
        photoPath: String?
    ): RepoResult<VisitResponse> {
        val nowIso = TimeAndGeoUtils.nowUtcIso()
        val map = mutableMapOf(
            "eventType" to eventType,
            "peopleMetCount" to peopleMetCount.toString(),
            "notes" to notes.trim(),
            "time" to nowIso
        )
        if (location != null) map["location"] = geoAdapter.toJson(location)

        val compressedPhotoPath = preparePhotoPath(photoPath, location?.lat, location?.lng)

        return try {
            val parts = map.mapValues { ApiClientFactory.textPart(it.value) }
            val photoPart = ApiClientFactory.filePart("photo", compressedPhotoPath)
            val resp = api.visitCheckOutMultipart(visitId, parts, photoPart)
            if (resp.isSuccessful && resp.body() != null) RepoResult.Success(resp.body()!!)
            else RepoResult.Error(apiFactory.parseError(resp))
        } catch (io: IOException) {
            val queuedMap = map + ("_visitId" to visitId)
            val filesMap = if (!compressedPhotoPath.isNullOrBlank()) mapOf("photo" to compressedPhotoPath) else emptyMap()
            db.queuedEventDao().upsert(
                QueuedEventEntity(
                    id = UUID.randomUUID().toString(),
                    eventType = QueuedEventEntity.TYPE_VISIT_CHECKOUT,
                    priority = QueuedEventEntity.PRIORITY_VISIT,
                    title = "Visit Check-Out ($eventType)",
                    payloadJson = mapAdapter.toJson(queuedMap),
                    fileMapJson = mapAdapter.toJson(filesMap)
                )
            )
            syncEngine.scheduleBackgroundSync()
            RepoResult.Queued("Queued offline — Visit check-out will sync when internet returns.")
        }
    }

    // --- Phase 2: Tasks ---

    suspend fun getTasks(): RepoResult<TaskListResponse> = executeOnlineOnly { api.getMobileTasks() }

    suspend fun createTask(req: CreateTaskRequest): RepoResult<TaskResponse> {
        return try {
            val resp = api.createMobileTask(req)
            if (resp.isSuccessful && resp.body() != null) RepoResult.Success(resp.body()!!)
            else RepoResult.Error(apiFactory.parseError(resp))
        } catch (io: IOException) {
            db.queuedEventDao().upsert(
                QueuedEventEntity(
                    id = UUID.randomUUID().toString(),
                    eventType = QueuedEventEntity.TYPE_TASK_CREATE,
                    priority = QueuedEventEntity.PRIORITY_PHASE2,
                    title = "Create Task: ${req.title}",
                    payloadJson = moshi.adapter(CreateTaskRequest::class.java).toJson(req)
                )
            )
            syncEngine.scheduleBackgroundSync()
            RepoResult.Queued("Queued offline — Task creation will sync automatically.")
        }
    }

    suspend fun startTask(taskId: String, taskTitle: String): RepoResult<TaskResponse> {
        return try {
            val resp = api.startMobileTask(taskId)
            if (resp.isSuccessful && resp.body() != null) RepoResult.Success(resp.body()!!)
            else RepoResult.Error(apiFactory.parseError(resp))
        } catch (io: IOException) {
            db.queuedEventDao().upsert(
                QueuedEventEntity(
                    id = UUID.randomUUID().toString(),
                    eventType = QueuedEventEntity.TYPE_TASK_START,
                    priority = QueuedEventEntity.PRIORITY_PHASE2,
                    title = "Start Task: $taskTitle",
                    payloadJson = mapAdapter.toJson(mapOf("taskId" to taskId))
                )
            )
            syncEngine.scheduleBackgroundSync()
            RepoResult.Queued("Queued offline — Task start will sync automatically.")
        }
    }

    suspend fun completeTask(
        taskId: String,
        taskTitle: String,
        note: String,
        location: GeoPointInput?,
        photoPath: String?
    ): RepoResult<CompleteTaskResponse> {
        val map = mutableMapOf("completionNote" to note.trim())
        if (location != null) map["location"] = geoAdapter.toJson(location)
        val compressedPhotoPath = preparePhotoPath(photoPath, location?.lat, location?.lng)
        return try {
            val parts = map.mapValues { ApiClientFactory.textPart(it.value) }
            val photoPart = ApiClientFactory.filePart("photo", compressedPhotoPath)
            val resp = api.completeMobileTask(taskId, parts, photoPart)
            if (resp.isSuccessful && resp.body() != null) RepoResult.Success(resp.body()!!)
            else RepoResult.Error(apiFactory.parseError(resp))
        } catch (io: IOException) {
            val queuedMap = map + ("_taskId" to taskId)
            val filesMap = if (!compressedPhotoPath.isNullOrBlank()) mapOf("photo" to compressedPhotoPath) else emptyMap()
            db.queuedEventDao().upsert(
                QueuedEventEntity(
                    id = UUID.randomUUID().toString(),
                    eventType = QueuedEventEntity.TYPE_TASK_COMPLETE,
                    priority = QueuedEventEntity.PRIORITY_PHASE2,
                    title = "Complete Task: $taskTitle",
                    payloadJson = mapAdapter.toJson(queuedMap),
                    fileMapJson = mapAdapter.toJson(filesMap)
                )
            )
            syncEngine.scheduleBackgroundSync()
            RepoResult.Queued("Queued offline — Task completion will sync automatically.")
        }
    }

    // --- Phase 2: Customers & Locations ---

    suspend fun getCustomers(mine: Boolean = true, search: String? = null): RepoResult<CustomerListResponse> =
        executeOnlineOnly { api.getMobileCustomers(mine = mine, search = search?.takeIf { it.isNotBlank() }) }

    suspend fun claimCustomer(customerId: String): RepoResult<CustomerResponse> =
        executeOnlineOnly { api.claimMobileCustomer(customerId) }

    suspend fun getCustomerHistory(customerId: String): RepoResult<CustomerHistoryResponse> =
        executeOnlineOnly { api.getMobileCustomerHistory(customerId) }

    suspend fun getLocations(): RepoResult<LocationListResponse> =
        executeOnlineOnly { api.getMobileLocations() }

    suspend fun createCustomer(req: CreateCustomerRequest): RepoResult<CustomerResponse> {
        return try {
            val resp = api.createMobileCustomer(req)
            if (resp.isSuccessful && resp.body() != null) RepoResult.Success(resp.body()!!)
            else RepoResult.Error(apiFactory.parseError(resp))
        } catch (io: IOException) {
            db.queuedEventDao().upsert(
                QueuedEventEntity(
                    id = UUID.randomUUID().toString(),
                    eventType = QueuedEventEntity.TYPE_CUSTOMER_CREATE,
                    priority = QueuedEventEntity.PRIORITY_PHASE2,
                    title = "Add Customer: ${req.name}",
                    payloadJson = moshi.adapter(CreateCustomerRequest::class.java).toJson(req)
                )
            )
            syncEngine.scheduleBackgroundSync()
            RepoResult.Queued("Queued offline — New customer will sync automatically.")
        }
    }

    // --- Phase 2: Leave ---

    suspend fun getLeaveBalance(): RepoResult<LeaveBalanceResponse> =
        executeOnlineOnly { api.getLeaveBalance() }

    suspend fun getMyLeaveRequests(): RepoResult<LeaveListResponse> =
        executeOnlineOnly { api.getMyLeaveRequests() }

    suspend fun applyLeave(
        leaveTypeId: String,
        kind: String,
        fromDate: String,
        toDate: String,
        halfDay: String,
        permissionFromTime: String,
        permissionToTime: String,
        reason: String,
        attachmentPath: String?
    ): RepoResult<LeaveRequestResponse> {
        val map = mutableMapOf(
            "leaveTypeId" to leaveTypeId,
            "kind" to kind,
            "fromDate" to fromDate,
            "toDate" to toDate,
            "halfDay" to halfDay,
            "permissionFromTime" to permissionFromTime,
            "permissionToTime" to permissionToTime,
            "reason" to reason.trim()
        )
        val compressedAttachmentPath = preparePhotoPath(attachmentPath)
        return try {
            val parts = map.mapValues { ApiClientFactory.textPart(it.value) }
            val filePart = ApiClientFactory.filePart("attachment", compressedAttachmentPath)
            val resp = api.applyLeave(parts, filePart)
            if (resp.isSuccessful && resp.body() != null) RepoResult.Success(resp.body()!!)
            else RepoResult.Error(apiFactory.parseError(resp))
        } catch (io: IOException) {
            val filesMap = if (!compressedAttachmentPath.isNullOrBlank()) mapOf("attachment" to compressedAttachmentPath) else emptyMap()
            db.queuedEventDao().upsert(
                QueuedEventEntity(
                    id = UUID.randomUUID().toString(),
                    eventType = QueuedEventEntity.TYPE_LEAVE_APPLY,
                    priority = QueuedEventEntity.PRIORITY_PHASE2,
                    title = "Leave Request ($fromDate)",
                    payloadJson = mapAdapter.toJson(map),
                    fileMapJson = mapAdapter.toJson(filesMap)
                )
            )
            syncEngine.scheduleBackgroundSync()
            RepoResult.Queued("Queued offline — Leave request will sync when connected.")
        }
    }

    suspend fun cancelLeave(requestId: String): RepoResult<LeaveRequestResponse> {
        return try {
            val resp = api.cancelLeaveRequest(requestId)
            if (resp.isSuccessful && resp.body() != null) RepoResult.Success(resp.body()!!)
            else RepoResult.Error(apiFactory.parseError(resp))
        } catch (io: IOException) {
            db.queuedEventDao().upsert(
                QueuedEventEntity(
                    id = UUID.randomUUID().toString(),
                    eventType = QueuedEventEntity.TYPE_LEAVE_CANCEL,
                    priority = QueuedEventEntity.PRIORITY_PHASE2,
                    title = "Cancel Leave Request",
                    payloadJson = mapAdapter.toJson(mapOf("requestId" to requestId))
                )
            )
            syncEngine.scheduleBackgroundSync()
            RepoResult.Queued("Queued offline — Cancellation will sync when connected.")
        }
    }

    // --- Phase 2: Reimbursement ---

    suspend fun getReimbursementRates(): RepoResult<ReimbursementSettingsDoc> =
        executeOnlineOnly { api.getReimbursementRates() }

    suspend fun getMyReimbursements(): RepoResult<ReimbursementListResponse> =
        executeOnlineOnly { api.getMyReimbursements() }

    suspend fun submitReimbursement(
        type: String,
        vehicleType: String?,
        date: String,
        distanceKm: Double,
        amount: Double,
        fromPlace: String,
        toPlace: String,
        description: String,
        attendanceDayId: String?,
        receiptPath: String?
    ): RepoResult<ReimbursementClaimResponse> {
        val map = mutableMapOf(
            "type" to type,
            "date" to date,
            "distanceKm" to distanceKm.toString(),
            "amount" to amount.toString(),
            "fromPlace" to fromPlace.trim(),
            "toPlace" to toPlace.trim(),
            "description" to description.trim()
        )
        if (!vehicleType.isNullOrBlank()) map["vehicleType"] = vehicleType
        if (!attendanceDayId.isNullOrBlank()) map["attendanceDayId"] = attendanceDayId

        val compressedReceiptPath = preparePhotoPath(receiptPath)
        return try {
            val parts = map.mapValues { ApiClientFactory.textPart(it.value) }
            val receiptPart = ApiClientFactory.filePart("receipt", compressedReceiptPath)
            val resp = api.submitReimbursement(parts, receiptPart)
            if (resp.isSuccessful && resp.body() != null) RepoResult.Success(resp.body()!!)
            else RepoResult.Error(apiFactory.parseError(resp))
        } catch (io: IOException) {
            val filesMap = if (!compressedReceiptPath.isNullOrBlank()) mapOf("receipt" to compressedReceiptPath) else emptyMap()
            db.queuedEventDao().upsert(
                QueuedEventEntity(
                    id = UUID.randomUUID().toString(),
                    eventType = QueuedEventEntity.TYPE_REIMBURSEMENT_SUBMIT,
                    priority = QueuedEventEntity.PRIORITY_PHASE2,
                    title = "Claim ($type · $date)",
                    payloadJson = mapAdapter.toJson(map),
                    fileMapJson = mapAdapter.toJson(filesMap)
                )
            )
            syncEngine.scheduleBackgroundSync()
            RepoResult.Queued("Queued offline — Reimbursement claim will sync when connected.")
        }
    }

    // --- Phase 2: Forms ---

    suspend fun getForms(): RepoResult<FormListResponse> = executeOnlineOnly { api.getMobileForms() }

    suspend fun getMyFormSubmissions(): RepoResult<FormSubmissionListResponse> =
        executeOnlineOnly { api.getMyFormSubmissions() }

    suspend fun submitForm(
        formId: String,
        formName: String,
        answersJson: String,
        location: GeoPointInput?,
        filePathsByFieldId: Map<String, String>
    ): RepoResult<FormSubmissionResponse> {
        val map = mutableMapOf("answers" to answersJson)
        if (location != null) map["location"] = geoAdapter.toJson(location)
        val compressedFilesByField = linkedMapOf<String, String>()
        filePathsByFieldId.forEach { (fieldId, path) ->
            val prepared = preparePhotoPath(path, location?.lat, location?.lng)
            if (!prepared.isNullOrBlank()) {
                compressedFilesByField[fieldId] = prepared
            }
        }
        return try {
            val parts = map.mapValues { ApiClientFactory.textPart(it.value) }
            val files = mutableListOf<MultipartBody.Part>()
            compressedFilesByField.forEach { (fieldId, path) ->
                ApiClientFactory.filePart(fieldId, path)?.let { files.add(it) }
            }
            val resp = api.submitMobileForm(formId, parts, files)
            if (resp.isSuccessful && resp.body() != null) RepoResult.Success(resp.body()!!)
            else RepoResult.Error(apiFactory.parseError(resp))
        } catch (io: IOException) {
            val queuedMap = map + ("_formId" to formId)
            db.queuedEventDao().upsert(
                QueuedEventEntity(
                    id = UUID.randomUUID().toString(),
                    eventType = QueuedEventEntity.TYPE_FORM_SUBMIT,
                    priority = QueuedEventEntity.PRIORITY_PHASE2,
                    title = "Form: $formName",
                    payloadJson = mapAdapter.toJson(queuedMap),
                    fileMapJson = mapAdapter.toJson(compressedFilesByField)
                )
            )
            syncEngine.scheduleBackgroundSync()
            RepoResult.Queued("Queued offline — Form submission will sync when connected.")
        }
    }

    // --- Notifications ---

    suspend fun getNotifications(): RepoResult<NotificationListResponse> =
        executeOnlineOnly { api.getNotifications() }

    suspend fun markNotificationRead(id: String): RepoResult<NotificationDoc> =
        executeOnlineOnly { api.markNotificationRead(id) }

    suspend fun markAllNotificationsRead(): RepoResult<MarkAllReadResponse> =
        executeOnlineOnly { api.markAllNotificationsRead() }

    // --- Manager Team & Approvals ---

    suspend fun getManagerDashboard(date: String? = null): RepoResult<DashboardResponse> =
        executeOnlineOnly { api.getDashboard(date) }

    suspend fun getTeamRoster(date: String? = null, search: String? = null): RepoResult<TrackingRosterResponse> =
        executeOnlineOnly { api.getTrackingRoster(date = date, search = search?.takeIf { it.isNotBlank() }) }

    suspend fun getEmployeeDayDetail(userId: String, date: String? = null): RepoResult<TrackingDayDetailResponse> =
        executeOnlineOnly { api.getTrackingEmployeeDay(userId, date) }

    suspend fun approveVisit(visitId: String): RepoResult<VisitResponse> =
        executeOnlineOnly { api.approveVisit(visitId) }

    suspend fun rejectVisit(visitId: String): RepoResult<VisitResponse> =
        executeOnlineOnly { api.rejectVisit(visitId) }

    // --- Location Helper ---

    @SuppressLint("MissingPermission")
    suspend fun getFreshLocation(): GeoPointInput? {
        if (!TimeAndGeoUtils.hasFineLocation(context)) return null
        val client = LocationServices.getFusedLocationProviderClient(context)
        val live: Location? = suspendCancellableCoroutine { cont ->
            val cts = CancellationTokenSource()
            cont.invokeOnCancellation { cts.cancel() }
            runCatching {
                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                    .addOnSuccessListener { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }
        if (live != null) {
            return GeoPointInput(lat = live.latitude, lng = live.longitude)
        }
        val lastKnown: Location? = suspendCancellableCoroutine { cont ->
            runCatching {
                client.lastLocation
                    .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(null) }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }
        if (lastKnown != null) {
            return GeoPointInput(lat = lastKnown.latitude, lng = lastKnown.longitude)
        }
        // Fallback to latest saved local point today if GPS fix timed out indoors
        val today = TimeAndGeoUtils.todayDateKey(sessionStore.getTimezone())
        val latest = db.locationPointDao().getLatestPointForDate(today)
        return latest?.let { GeoPointInput(it.latitude, it.longitude) }
    }

    private suspend fun <T> executeOnlineOnly(call: suspend () -> retrofit2.Response<T>): RepoResult<T> {
        return try {
            val resp = call()
            if (resp.isSuccessful && resp.body() != null) {
                RepoResult.Success(resp.body()!!)
            } else {
                RepoResult.Error(apiFactory.parseError(resp))
            }
        } catch (io: IOException) {
            RepoResult.Error(ParsedApiError(0, "No connection to FieldTrack server. Check network & Server URL."))
        } catch (e: Exception) {
            RepoResult.Error(ParsedApiError(0, e.message ?: "Unexpected error occurred."))
        }
    }
}
