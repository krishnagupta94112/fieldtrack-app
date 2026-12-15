package com.example.data.network

import com.example.data.model.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*

interface FieldTrackApi {

    // --- Health & Auth Utility ---

    @GET("api/health")
    suspend fun getHealth(): Response<HealthResponse>

    @GET("api/auth/me")
    suspend fun getAuthMe(): Response<AuthMeResponse>

    @POST("api/auth/change-password")
    suspend fun changePassword(@Body body: ChangePasswordRequest): Response<ChangePasswordResponse>

    // --- Mobile Phase 1 (9 endpoints) ---

    @POST("api/mobile/login")
    suspend fun login(@Body body: LoginRequest): Response<LoginResponse>

    @GET("api/mobile/config")
    suspend fun getMobileConfig(): Response<MobileConfigResponse>

    @POST("api/mobile/device/register")
    suspend fun registerDevice(@Body body: DeviceRegisterRequest): Response<DeviceRegisterResponse>

    @POST("api/mobile/attendance/in")
    suspend fun attendanceIn(@Body body: AttendanceInRequest): Response<AttendanceInResponse>

    @POST("api/mobile/attendance/out")
    suspend fun attendanceOut(@Body body: AttendanceOutRequest): Response<AttendanceOutResponse>

    @Multipart
    @POST("api/mobile/visits/checkin")
    suspend fun visitCheckInMultipart(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part photo: MultipartBody.Part?
    ): Response<VisitResponse>

    @Multipart
    @POST("api/mobile/visits/{id}/checkout")
    suspend fun visitCheckOutMultipart(
        @Path("id") visitId: String,
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part photo: MultipartBody.Part?
    ): Response<VisitResponse>

    @POST("api/mobile/locations/batch")
    suspend fun uploadLocationBatch(@Body body: LocationBatchRequest): Response<LocationBatchResponse>

    @GET("api/mobile/me/today")
    suspend fun getMeToday(): Response<TodayResponse>

    // --- Mobile Phase 2 (18 endpoints) ---

    @GET("api/mobile/tasks")
    suspend fun getMobileTasks(
        @Query("date") date: String? = null,
        @Query("status") status: String? = null,
        @Query("priority") priority: String? = null
    ): Response<TaskListResponse>

    @POST("api/mobile/tasks")
    suspend fun createMobileTask(@Body body: CreateTaskRequest): Response<TaskResponse>

    @POST("api/mobile/tasks/{id}/start")
    suspend fun startMobileTask(@Path("id") taskId: String): Response<TaskResponse>

    @Multipart
    @POST("api/mobile/tasks/{id}/complete")
    suspend fun completeMobileTask(
        @Path("id") taskId: String,
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part photo: MultipartBody.Part?
    ): Response<CompleteTaskResponse>

    @GET("api/mobile/customers")
    suspend fun getMobileCustomers(
        @Query("mine") mine: Boolean? = null,
        @Query("search") search: String? = null,
        @Query("tag") tag: String? = null
    ): Response<CustomerListResponse>

    @POST("api/mobile/customers")
    suspend fun createMobileCustomer(@Body body: CreateCustomerRequest): Response<CustomerResponse>

    @POST("api/mobile/customers/{id}/claim")
    suspend fun claimMobileCustomer(@Path("id") customerId: String): Response<CustomerResponse>

    @GET("api/mobile/customers/{id}/history")
    suspend fun getMobileCustomerHistory(@Path("id") customerId: String): Response<CustomerHistoryResponse>

    @GET("api/mobile/locations")
    suspend fun getMobileLocations(@Query("all") all: Boolean? = null): Response<LocationListResponse>

    @GET("api/mobile/leave/balance")
    suspend fun getLeaveBalance(@Query("year") year: Int? = null): Response<LeaveBalanceResponse>

    @Multipart
    @POST("api/mobile/leave/apply")
    suspend fun applyLeave(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part attachment: MultipartBody.Part?
    ): Response<LeaveRequestResponse>

    @GET("api/mobile/leave/mine")
    suspend fun getMyLeaveRequests(): Response<LeaveListResponse>

    @POST("api/mobile/leave/{id}/cancel")
    suspend fun cancelLeaveRequest(@Path("id") requestId: String): Response<LeaveRequestResponse>

    @GET("api/mobile/reimbursement/rates")
    suspend fun getReimbursementRates(): Response<ReimbursementSettingsDoc>

    @Multipart
    @POST("api/mobile/reimbursement")
    suspend fun submitReimbursement(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part receipt: MultipartBody.Part?
    ): Response<ReimbursementClaimResponse>

    @GET("api/mobile/reimbursement/mine")
    suspend fun getMyReimbursements(): Response<ReimbursementListResponse>

    @GET("api/mobile/forms")
    suspend fun getMobileForms(): Response<FormListResponse>

    @GET("api/mobile/forms/submissions/mine")
    suspend fun getMyFormSubmissions(): Response<FormSubmissionListResponse>

    @Multipart
    @POST("api/mobile/forms/{id}/submit")
    suspend fun submitMobileForm(
        @Path("id") formId: String,
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part files: List<MultipartBody.Part>
    ): Response<FormSubmissionResponse>

    // --- Notifications (3 endpoints — all roles) ---

    @GET("api/notifications")
    suspend fun getNotifications(): Response<NotificationListResponse>

    @POST("api/notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: String): Response<NotificationDoc>

    @POST("api/notifications/read-all")
    suspend fun markAllNotificationsRead(): Response<MarkAllReadResponse>

    // --- Manager / Admin Tracking & Approvals (5 endpoints) ---

    @GET("api/dashboard")
    suspend fun getDashboard(@Query("date") date: String? = null): Response<DashboardResponse>

    @GET("api/tracking")
    suspend fun getTrackingRoster(
        @Query("date") date: String? = null,
        @Query("status") status: String? = null,
        @Query("search") search: String? = null
    ): Response<TrackingRosterResponse>

    @GET("api/tracking/{userId}/day")
    suspend fun getTrackingEmployeeDay(
        @Path("userId") userId: String,
        @Query("date") date: String? = null
    ): Response<TrackingDayDetailResponse>

    @POST("api/visits/{id}/approve")
    suspend fun approveVisit(@Path("id") visitId: String): Response<VisitResponse>

    @POST("api/visits/{id}/reject")
    suspend fun rejectVisit(@Path("id") visitId: String): Response<VisitResponse>
}
