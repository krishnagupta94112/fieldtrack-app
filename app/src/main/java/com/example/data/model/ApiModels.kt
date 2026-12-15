package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

// --- Common & Errors ---

@JsonClass(generateAdapter = true)
data class HealthResponse(
    val status: String = "ok",
    val service: String = "FieldTrack API",
    val storageMode: String = "file",
    val timestamp: String = ""
)

@JsonClass(generateAdapter = true)
data class ApiErrorDetails(
    val formErrors: List<String>? = null,
    val fieldErrors: Map<String, List<String>>? = null
)

@JsonClass(generateAdapter = true)
data class ApiErrorResponse(
    val error: String? = null,
    val details: ApiErrorDetails? = null,
    val code: String? = null,
    val distanceMeters: Double? = null,
    val allowedRadiusMeters: Double? = null,
    val availableDays: Double? = null,
    val requestedDays: Double? = null,
    val missingFields: List<String>? = null,
    val bound: Boolean? = null,
    val deviceSetupStatus: String? = null
)

@JsonClass(generateAdapter = true)
data class GeoPointInput(
    val lat: Double,
    val lng: Double,
    val address: String? = null
)

@JsonClass(generateAdapter = true)
data class GeoCircle(
    val lat: Double,
    val lng: Double,
    val radiusMeters: Double = 250.0
)

// --- Auth, User & Company Config ---

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val phone: String,
    val password: String
)

@JsonClass(generateAdapter = true)
data class FeatureSwitches(
    val tracking: Boolean = true,
    val visits: Boolean = true,
    val photoProof: Boolean = true,
    val tasks: Boolean = true,
    val employeeCanCreateTasks: Boolean = true,
    val employeeCanAddCustomers: Boolean = true
)

@JsonClass(generateAdapter = true)
data class UserConfig(
    val attendanceMethod: String = "location-restricted",
    val attendanceLocation: GeoCircle? = null,
    val attendanceLocationId: String? = null,
    val workStartTime: String = "09:00",
    val workEndTime: String = "18:00",
    val workDays: List<Int> = listOf(1, 2, 3, 4, 5, 6),
    val trackingEnabled: Boolean = true,
    val trackingStartTime: String = "09:00",
    val trackingEndTime: String = "18:30",
    val trackingMode: String = "interval",
    val trackingIntervalSeconds: Int = 30,
    val offlineTrackingAllowed: Boolean = true
)

@JsonClass(generateAdapter = true)
data class BranchDoc(
    @Json(name = "_id") val id: String = "",
    val companyId: String = "",
    val name: String = "",
    val address: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radiusMeters: Double = 250.0,
    val workStartTime: String = "09:00",
    val workEndTime: String = "18:00",
    val workDays: List<Int> = listOf(1, 2, 3, 4, 5, 6),
    val timezone: String = "Asia/Kolkata"
)

@JsonClass(generateAdapter = true)
data class SanitizedUser(
    @Json(name = "_id") val id: String = "",
    val companyId: String = "",
    val name: String = "",
    val email: String? = null,
    val phone: String = "",
    val role: String = "employee",
    val reportingTo: String? = null,
    val branchId: String? = null,
    val departmentId: String? = null,
    val employeeCode: String = "",
    val jobTitle: String = "",
    val joiningDate: String = "",
    val employmentType: String = "field-agent",
    val status: String = "active",
    val deviceId: String? = null,
    val pendingDeviceId: String? = null,
    val deviceSetupStatus: String = "pending",
    val hasDevicePin: Boolean = false,
    val config: UserConfig = UserConfig()
) {
    val isManagerOrAdmin: Boolean
        get() = role == "manager" || role == "admin" || role == "super_admin"
}

@JsonClass(generateAdapter = true)
data class LoginResponse(
    val token: String,
    val user: SanitizedUser,
    val config: UserConfig = UserConfig(),
    val companyFeatureSwitches: FeatureSwitches? = null,
    val companyTimezone: String = "Asia/Kolkata",
    val branch: BranchDoc? = null
)

@JsonClass(generateAdapter = true)
data class MobileConfigResponse(
    val config: UserConfig = UserConfig(),
    val deviceSetupStatus: String = "pending",
    val deviceId: String? = null,
    val companyFeatureSwitches: FeatureSwitches? = null,
    val companyTimezone: String = "Asia/Kolkata",
    val branch: BranchDoc? = null
)

@JsonClass(generateAdapter = true)
data class AuthMeResponse(
    val user: SanitizedUser,
    val unreadNotifications: Int = 0
)

@JsonClass(generateAdapter = true)
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String
)

@JsonClass(generateAdapter = true)
data class ChangePasswordResponse(
    val message: String = "Password updated successfully."
)

@JsonClass(generateAdapter = true)
data class DeviceRegisterRequest(
    val deviceId: String,
    val devicePin: String
)

@JsonClass(generateAdapter = true)
data class DeviceRegisterResponse(
    val bound: Boolean = false,
    val deviceSetupStatus: String = "pending",
    val deviceId: String? = null,
    val user: SanitizedUser? = null,
    val error: String? = null
)

// --- Attendance, Visits & Tracking ---

@JsonClass(generateAdapter = true)
data class AttendanceInRequest(
    val planNote: String = "",
    val time: String? = null,
    val location: GeoPointInput,
    val batteryLevel: Int? = null
)

@JsonClass(generateAdapter = true)
data class AttendanceOutRequest(
    val endNote: String = "",
    val time: String? = null,
    val location: GeoPointInput,
    val batteryLevel: Int? = null
)

@JsonClass(generateAdapter = true)
data class AttendanceDayDoc(
    @Json(name = "_id") val id: String = "",
    val companyId: String = "",
    val userId: String = "",
    val date: String = "",
    val planNote: String = "",
    val inTime: String? = null,
    val inLocation: GeoPointInput? = null,
    val outTime: String? = null,
    val outLocation: GeoPointInput? = null,
    val endNote: String = "",
    val status: String = "present",
    val lateByMinutes: Int = 0,
    val earlyByMinutes: Int = 0,
    val totalWorkMinutes: Int = 0,
    val totalDistanceKm: Double = 0.0,
    val checkinCount: Int = 0,
    val waitingMinutes: Int = 0,
    val locationGapMinutes: Int = 0,
    val mockLocationCount: Int = 0,
    val lastLocationAt: String? = null,
    val lastLocation: GeoPointInput? = null,
    val lastBatteryLevel: Int? = null
)

@JsonClass(generateAdapter = true)
data class AttendanceInResponse(
    val attendanceDay: AttendanceDayDoc
)

@JsonClass(generateAdapter = true)
data class ComputationSummary(
    val totalDistanceKm: Double = 0.0,
    val validPointCount: Int = 0,
    val totalPointCount: Int = 0,
    val waitingMinutes: Int = 0,
    val locationGapMinutes: Int = 0,
    val mockLocationCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class AttendanceOutResponse(
    val attendanceDay: AttendanceDayDoc,
    val computation: ComputationSummary? = null
)

@JsonClass(generateAdapter = true)
data class VisitDoc(
    @Json(name = "_id") val id: String = "",
    val companyId: String = "",
    val userId: String = "",
    val attendanceDayId: String = "",
    val customerId: String? = null,
    val locationId: String? = null,
    val taskId: String? = null,
    val customerName: String = "",
    val checkinTime: String = "",
    val checkinLocation: GeoPointInput? = null,
    val checkoutTime: String? = null,
    val checkoutLocation: GeoPointInput? = null,
    val eventType: String = "visit",
    val peopleMetCount: Int = 1,
    val notes: String = "",
    val photoUrl: String? = null,
    val status: String = "ongoing",
    val durationMinutes: Int = 0,
    val distanceFromPreviousKm: Double = 0.0,
    val geofenceFlagged: Boolean = false,
    val geofenceDistanceMeters: Double? = null,
    val approvalStatus: String = "not-required",
    val approvedBy: String? = null
)

@JsonClass(generateAdapter = true)
data class VisitResponse(
    val visit: VisitDoc
)

@JsonClass(generateAdapter = true)
data class LocationPointInput(
    val clientPointId: String,
    val timestamp: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double = 12.0,
    val speedKmh: Double = 0.0,
    val batteryLevel: Int? = null,
    val isMock: Boolean = false,
    val source: String = "gps"
)

@JsonClass(generateAdapter = true)
data class LocationBatchRequest(
    val points: List<LocationPointInput>
)

@JsonClass(generateAdapter = true)
data class LocationBatchResponse(
    val accepted: Int = 0,
    val duplicates: Int = 0,
    val mockFlagged: Int = 0,
    val totalDistanceKm: Double = 0.0,
    val locationGapMinutes: Int = 0
)

@JsonClass(generateAdapter = true)
data class TodaySyncState(
    val pointCount: Int = 0,
    val lastLocationAt: String? = null,
    val mockLocationCount: Int = 0,
    val locationGapMinutes: Int = 0
)

@JsonClass(generateAdapter = true)
data class TodayResponse(
    val date: String = "",
    val status: String = "not-started",
    val attendanceDay: AttendanceDayDoc? = null,
    val elapsedMinutes: Int = 0,
    val totalDistanceKm: Double = 0.0,
    val visits: List<VisitDoc> = emptyList(),
    val syncState: TodaySyncState = TodaySyncState()
) {
    /**
     * Contract quirk #4: On an approved-leave day, GET /api/mobile/me/today may return
     * status = "active" with attendanceDay.inTime = null. Shift is only actively IN when
     * inTime != null and outTime == null.
     */
    val isActivelyClockedIn: Boolean
        get() = attendanceDay?.inTime != null && attendanceDay.outTime == null

    val isClockedOut: Boolean
        get() = attendanceDay?.inTime != null && attendanceDay.outTime != null

    val isApprovedLeaveDay: Boolean
        get() = attendanceDay != null && attendanceDay.inTime == null && attendanceDay.status == "leave"
}

// --- Phase 2: Tasks ---

@JsonClass(generateAdapter = true)
data class TaskHistoryEntry(
    val at: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val action: String = "",
    val note: String = ""
)

@JsonClass(generateAdapter = true)
data class TaskDoc(
    @Json(name = "_id") val id: String = "",
    val title: String = "",
    val description: String = "",
    val taskType: String = "visit",
    val assignedTo: String = "",
    val assignedBy: String = "",
    val customerId: String? = null,
    val locationId: String? = null,
    val dueDate: String = "",
    val dueTime: String = "17:00",
    val reminderMinutesBefore: Int = 30,
    val repeat: String = "none",
    val priority: String = "medium",
    val status: String = "pending",
    val completedAt: String? = null,
    val completionNote: String = "",
    val completionPhotoUrl: String? = null,
    val visitId: String? = null,
    val customerName: String? = null,
    val locationName: String? = null,
    val history: List<TaskHistoryEntry> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TaskListResponse(
    val data: List<TaskDoc> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TaskResponse(
    val task: TaskDoc
)

@JsonClass(generateAdapter = true)
data class CreateTaskRequest(
    val title: String,
    val description: String = "",
    val taskType: String = "visit",
    val customerId: String? = null,
    val locationId: String? = null,
    val dueDate: String,
    val dueTime: String = "17:00",
    val reminderMinutesBefore: Int = 30,
    val repeat: String = "none",
    val priority: String = "medium"
)

@JsonClass(generateAdapter = true)
data class CompleteTaskResponse(
    val task: TaskDoc,
    val nextOccurrence: TaskDoc? = null,
    val visit: VisitDoc? = null
)

// --- Phase 2: Customers & Locations ---

@JsonClass(generateAdapter = true)
data class CustomerDoc(
    @Json(name = "_id") val id: String = "",
    val name: String = "",
    val code: String = "",
    val contactPerson: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusMeters: Double = 150.0,
    val assignedTo: String? = null,
    val tags: List<String> = emptyList(),
    val status: String = "active",
    val notes: String = "",
    val lastVisitAt: String? = null,
    val totalVisits: Int = 0
)

@JsonClass(generateAdapter = true)
data class CustomerListResponse(
    val data: List<CustomerDoc> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CustomerResponse(
    val customer: CustomerDoc
)

@JsonClass(generateAdapter = true)
data class CustomerHistoryResponse(
    val customer: CustomerDoc,
    val visits: List<VisitDoc> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CreateCustomerRequest(
    val name: String,
    val code: String? = null,
    val contactPerson: String = "",
    val phone: String,
    val email: String = "",
    val address: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusMeters: Double = 150.0,
    val tags: List<String> = emptyList(),
    val notes: String = ""
)

@JsonClass(generateAdapter = true)
data class LocationDoc(
    @Json(name = "_id") val id: String = "",
    val name: String = "",
    val address: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radiusMeters: Double = 200.0,
    val assignedUserIds: List<String> = emptyList(),
    val notes: String = "",
    val status: String = "active"
)

@JsonClass(generateAdapter = true)
data class LocationListResponse(
    val data: List<LocationDoc> = emptyList()
)

// --- Phase 2: Leave ---

@JsonClass(generateAdapter = true)
data class LeaveTypeDoc(
    @Json(name = "_id") val id: String = "",
    val name: String = "",
    val code: String = "",
    val annualQuota: Double = 0.0,
    val paid: Boolean = true,
    val halfDayAllowed: Boolean = true,
    val attachmentRequired: Boolean = false
)

@JsonClass(generateAdapter = true)
data class LeaveBalanceDoc(
    @Json(name = "_id") val id: String = "",
    val leaveTypeId: String = "",
    val year: Int = 2026,
    val allotted: Double = 0.0,
    val used: Double = 0.0,
    val pending: Double = 0.0,
    val leaveTypeName: String = "",
    val leaveTypeCode: String = "",
    val paid: Boolean = true,
    val halfDayAllowed: Boolean = true,
    val attachmentRequired: Boolean = false,
    val available: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class LeaveBalanceResponse(
    val year: Int = 2026,
    val data: List<LeaveBalanceDoc> = emptyList(),
    val leaveTypes: List<LeaveTypeDoc> = emptyList()
)

@JsonClass(generateAdapter = true)
data class LeaveRequestDoc(
    @Json(name = "_id") val id: String = "",
    val leaveTypeId: String = "",
    val kind: String = "leave",
    val fromDate: String = "",
    val toDate: String = "",
    val daysCount: Double = 0.0,
    val halfDay: String = "none",
    val permissionFromTime: String = "",
    val permissionToTime: String = "",
    val reason: String = "",
    val attachmentUrl: String? = null,
    val status: String = "pending",
    val decisionNote: String = "",
    val createdAt: String = "",
    val leaveTypeName: String? = null,
    val leaveTypeCode: String? = null
)

@JsonClass(generateAdapter = true)
data class LeaveListResponse(
    val data: List<LeaveRequestDoc> = emptyList()
)

@JsonClass(generateAdapter = true)
data class LeaveRequestResponse(
    val request: LeaveRequestDoc
)

// --- Phase 2: Reimbursement ---

@JsonClass(generateAdapter = true)
data class VehicleRates(
    val bike: Double = 6.0,
    val car: Double = 12.0,
    val bus: Double = 3.0,
    val train: Double = 2.5,
    val flight: Double = 18.0
) {
    fun rateFor(vehicle: String): Double = when (vehicle.lowercase()) {
        "bike" -> bike
        "car" -> car
        "bus" -> bus
        "train" -> train
        "flight" -> flight
        else -> 0.0
    }
}

@JsonClass(generateAdapter = true)
data class ReimbursementSettingsDoc(
    @Json(name = "_id") val id: String = "",
    val perKmRateByVehicle: VehicleRates = VehicleRates(),
    val receiptRequired: Boolean = true,
    val approvalLevels: Int = 1,
    val currency: String = "INR"
)

@JsonClass(generateAdapter = true)
data class ReimbursementClaimDoc(
    @Json(name = "_id") val id: String = "",
    val type: String = "travel",
    val vehicleType: String? = null,
    val date: String = "",
    val amount: Double = 0.0,
    val distanceKm: Double = 0.0,
    val ratePerKm: Double = 0.0,
    val fromPlace: String = "",
    val toPlace: String = "",
    val description: String = "",
    val receiptUrl: String? = null,
    val attendanceDayId: String? = null,
    val trackedDistanceKm: Double? = null,
    val exceedsTrackedFlag: Boolean = false,
    val status: String = "pending",
    val decisionNote: String = "",
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class ReimbursementListResponse(
    val data: List<ReimbursementClaimDoc> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ReimbursementClaimResponse(
    val claim: ReimbursementClaimDoc
)

// --- Phase 2: Forms ---

@JsonClass(generateAdapter = true)
data class FormFieldDefinition(
    val id: String = "",
    val type: String = "text",
    val label: String = "",
    val placeholder: String? = null,
    val required: Boolean = false,
    val options: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class FormTemplateDoc(
    @Json(name = "_id") val id: String = "",
    val name: String = "",
    val description: String = "",
    val fields: List<FormFieldDefinition> = emptyList(),
    val assignedRoles: List<String> = emptyList(),
    val status: String = "active"
)

@JsonClass(generateAdapter = true)
data class FormListResponse(
    val data: List<FormTemplateDoc> = emptyList()
)

@JsonClass(generateAdapter = true)
data class FormSubmissionDoc(
    @Json(name = "_id") val id: String = "",
    val formId: String = "",
    val userId: String = "",
    val visitId: String? = null,
    val answers: Map<String, Any?> = emptyMap(),
    val location: GeoPointInput? = null,
    val submittedAt: String = "",
    val formName: String? = null
)

@JsonClass(generateAdapter = true)
data class FormSubmissionListResponse(
    val data: List<FormSubmissionDoc> = emptyList()
)

@JsonClass(generateAdapter = true)
data class FormSubmissionResponse(
    val submission: FormSubmissionDoc
)

// --- Notifications ---

@JsonClass(generateAdapter = true)
data class NotificationDoc(
    @Json(name = "_id") val id: String = "",
    val userId: String = "",
    val type: String = "",
    val title: String = "",
    val body: String = "",
    val relatedId: String? = null,
    val isRead: Boolean = false,
    val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class NotificationListResponse(
    val data: List<NotificationDoc> = emptyList(),
    val unreadCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class MarkAllReadResponse(
    val markedRead: Int = 0
)

// --- Manager Tracking & Dashboard ---

@JsonClass(generateAdapter = true)
data class TrackingRosterRow(
    val userId: String = "",
    val name: String = "",
    val role: String = "employee",
    val jobTitle: String = "",
    val employeeCode: String = "",
    val branchName: String? = null,
    val departmentName: String? = null,
    val attendanceStatus: String = "absent",
    val isPresent: Boolean = false,
    val isLive: Boolean = false,
    val inTime: String? = null,
    val outTime: String? = null,
    val lateByMinutes: Int = 0,
    val totalDistanceKm: Double = 0.0,
    val totalWorkMinutes: Int = 0,
    val checkinCount: Int = 0,
    val waitingMinutes: Int = 0,
    val locationGapMinutes: Int = 0,
    val mockLocationCount: Int = 0,
    val lastLocation: GeoPointInput? = null,
    val lastLocationAt: String? = null,
    val lastBatteryLevel: Int? = null,
    val pointCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class TrackingRosterCounts(
    val present: Int = 0,
    val absent: Int = 0
)

@JsonClass(generateAdapter = true)
data class TrackingRosterResponse(
    val date: String = "",
    val timezone: String = "Asia/Kolkata",
    val data: List<TrackingRosterRow> = emptyList(),
    val counts: TrackingRosterCounts = TrackingRosterCounts()
)

@JsonClass(generateAdapter = true)
data class TrackingDayUser(
    @Json(name = "_id") val id: String = "",
    val name: String = "",
    val jobTitle: String = "",
    val employeeCode: String = "",
    val role: String = "employee"
)

@JsonClass(generateAdapter = true)
data class LocationPointDoc(
    @Json(name = "_id") val id: String = "",
    val timestamp: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 12.0,
    val speedKmh: Double = 0.0,
    val batteryLevel: Int? = null,
    val isMock: Boolean = false,
    val source: String = "gps",
    val clientPointId: String = ""
)

@JsonClass(generateAdapter = true)
data class SegmentPoint(
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val timestamp: String = "",
    val isMock: Boolean = false,
    val speedKmh: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class RouteSegment(
    val type: String = "solid",
    val distanceKm: Double? = null,
    val durationMinutes: Int? = null,
    val points: List<SegmentPoint> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GapInfo(
    val startTime: String = "",
    val endTime: String = "",
    val durationMinutes: Int = 0,
    val from: GeoPointInput? = null,
    val to: GeoPointInput? = null
)

@JsonClass(generateAdapter = true)
data class WaitingCluster(
    val startTime: String = "",
    val endTime: String = "",
    val durationMinutes: Int = 0,
    val location: GeoPointInput? = null,
    val pointCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class TimelineEntry(
    val id: String = "",
    val type: String = "",
    val timestamp: String = "",
    val title: String = "",
    val subtitle: String = "",
    val location: GeoPointInput? = null
)

@JsonClass(generateAdapter = true)
data class TrackingDaySummary(
    val totalWorkMinutes: Int = 0,
    val totalDistanceKm: Double = 0.0,
    val checkinCount: Int = 0,
    val waitingMinutes: Int = 0,
    val locationGapMinutes: Int = 0,
    val mockLocationCount: Int = 0,
    val validPointCount: Int = 0,
    val totalPointCount: Int = 0,
    val lastBatteryLevel: Int? = null,
    val lastLocationAt: String? = null
)

@JsonClass(generateAdapter = true)
data class TrackingDayDetailResponse(
    val date: String = "",
    val timezone: String = "Asia/Kolkata",
    val user: TrackingDayUser = TrackingDayUser(),
    val attendanceDay: AttendanceDayDoc? = null,
    val points: List<LocationPointDoc> = emptyList(),
    val segments: List<RouteSegment> = emptyList(),
    val gaps: List<GapInfo> = emptyList(),
    val waitingClusters: List<WaitingCluster> = emptyList(),
    val mockPoints: List<LocationPointDoc> = emptyList(),
    val visits: List<VisitDoc> = emptyList(),
    val timeline: List<TimelineEntry> = emptyList(),
    val summary: TrackingDaySummary = TrackingDaySummary()
)

@JsonClass(generateAdapter = true)
data class DashboardAttendanceStats(
    val present: Int = 0,
    val absent: Int = 0,
    @Json(name = "half-day") val halfDay: Int = 0,
    val leave: Int = 0
)

@JsonClass(generateAdapter = true)
data class DashboardVisitsStats(
    val total: Int = 0,
    val completed: Int = 0,
    val ongoing: Int = 0
)

@JsonClass(generateAdapter = true)
data class DashboardResponse(
    val date: String = "",
    val timezone: String = "Asia/Kolkata",
    val attendance: DashboardAttendanceStats = DashboardAttendanceStats(),
    val visits: DashboardVisitsStats = DashboardVisitsStats(),
    val totalDistanceKm: Double = 0.0
)
