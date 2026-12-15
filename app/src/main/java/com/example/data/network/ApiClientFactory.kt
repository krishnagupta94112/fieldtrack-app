package com.example.data.network

import com.example.BuildConfig
import com.example.data.local.SecureSessionStore
import com.example.data.model.ApiErrorResponse
import com.squareup.moshi.Moshi
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

data class ParsedApiError(
    val httpCode: Int,
    val message: String,
    val code: String? = null,
    val distanceMeters: Double? = null,
    val allowedRadiusMeters: Double? = null,
    val availableDays: Double? = null,
    val requestedDays: Double? = null,
    val missingFields: List<String> = emptyList(),
    val deviceSetupStatus: String? = null,
    val fieldErrors: Map<String, List<String>> = emptyMap(),
    val formErrors: List<String> = emptyList()
)

class ApiClientFactory(private val sessionStore: SecureSessionStore) {

    private val moshi: Moshi = sessionStore.moshi
    private val errorAdapter = moshi.adapter(ApiErrorResponse::class.java)
    private val rawMapAdapter = moshi.adapter<Map<String, Any?>>(
        com.squareup.moshi.Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    private val dynamicHostInterceptor = Interceptor { chain ->
        val original = chain.request()
        val activeBase = sessionStore.getActiveBaseUrl().toHttpUrlOrNull()
        val updatedRequest = if (activeBase != null) {
            val newUrl = original.url.newBuilder()
                .scheme(activeBase.scheme)
                .host(activeBase.host)
                .port(activeBase.port)
                .build()
            original.newBuilder().url(newUrl).build()
        } else {
            original
        }
        chain.proceed(updatedRequest)
    }

    private val authInterceptor = Interceptor { chain ->
        val original = chain.request()
        val path = original.url.encodedPath
        val isPublic = path.endsWith("/api/mobile/login") ||
            path.endsWith("/api/health") ||
            path.startsWith("/uploads/")
        val token = if (!isPublic) sessionStore.getToken() else null
        val requestBuilder = original.newBuilder()
            .header("Accept", "application/json")
        if (!token.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }
        val response = chain.proceed(requestBuilder.build())
        // Contract: JWT expires in 24h and there is NO refresh endpoint.
        // On any 401 for protected routes (except device PIN mismatch on /device/register),
        // clear token & emit session expiry so UI immediately returns to Login cleanly.
        if (response.code == 401 && !isPublic) {
            val isDevicePinMismatch = path.endsWith("/api/mobile/device/register") && runCatching {
                response.peekBody(2048).string().contains("pin", ignoreCase = true)
            }.getOrDefault(false)
            if (!isDevicePinMismatch) {
                sessionStore.clearSession(SecureSessionStore.SESSION_EXPIRED_MESSAGE)
            }
        }
        response
    }

    val okHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(45, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .addInterceptor(dynamicHostInterceptor)
            .addInterceptor(authInterceptor)
        if (BuildConfig.DEBUG) {
            val logger = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("Authorization")
            }
            builder.addInterceptor(logger)
        }
        builder.build()
    }

    val api: FieldTrackApi by lazy {
        val fallbackBase = sessionStore.getActiveBaseUrl().trimEnd('/') + "/"
        Retrofit.Builder()
            .baseUrl(fallbackBase)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(FieldTrackApi::class.java)
    }

    fun <T> parseError(response: Response<T>): ParsedApiError {
        val rawBody = runCatching { response.errorBody()?.string() }.getOrNull()
        return parseErrorBody(response.code(), rawBody)
    }

    internal fun parseErrorBody(httpCode: Int, rawBody: String?): ParsedApiError {
        val parsed = rawBody?.let { runCatching { errorAdapter.fromJson(it) }.getOrNull() }
        val rawMap = rawBody?.let { runCatching { rawMapAdapter.fromJson(it) }.getOrNull() }

        val fallbackMsg = when (httpCode) {
            400 -> "Invalid request. Check your details and try again."
            401 -> SecureSessionStore.SESSION_EXPIRED_MESSAGE
            403 -> "Permission denied for this action."
            404 -> "Requested resource was not found."
            409 -> "Conflict with existing server state."
            429 -> "Too many attempts. Please wait and try again later."
            in 500..599 -> "Server error ($httpCode). Please try again."
            else -> "Request failed (HTTP $httpCode)."
        }

        val normalizedFieldErrors = linkedMapOf<String, List<String>>()
        parsed?.details?.fieldErrors?.forEach { (field, reasons) ->
            val cleanField = field.trim()
            val cleanReasons = reasons.mapNotNull { it.trim().takeIf { s -> s.isNotEmpty() } }
            if (cleanField.isNotEmpty() && cleanReasons.isNotEmpty()) {
                normalizedFieldErrors[cleanField] = cleanReasons
            }
        }
        if (normalizedFieldErrors.isEmpty()) {
            val detailsMap = rawMap?.get("details") as? Map<*, *>
            val fieldMap = detailsMap?.get("fieldErrors") as? Map<*, *>
            fieldMap?.forEach { (k, v) ->
                val cleanField = (k as? String)?.trim().orEmpty()
                val reasons = when (v) {
                    is List<*> -> v.mapNotNull { item -> item?.toString()?.trim()?.takeIf { it.isNotEmpty() } }
                    is String -> listOfNotNull(v.trim().takeIf { it.isNotEmpty() })
                    else -> emptyList()
                }
                if (cleanField.isNotEmpty() && reasons.isNotEmpty()) {
                    normalizedFieldErrors[cleanField] = reasons
                }
            }
        }

        val normalizedFormErrors = buildList {
            parsed?.details?.formErrors
                ?.mapNotNull { it.trim().takeIf { s -> s.isNotEmpty() } }
                ?.let { addAll(it) }
            if (isEmpty()) {
                val detailsMap = rawMap?.get("details") as? Map<*, *>
                val rawForm = detailsMap?.get("formErrors") as? List<*>
                rawForm?.mapNotNull { item -> item?.toString()?.trim()?.takeIf { it.isNotEmpty() } }
                    ?.let { addAll(it) }
            }
        }

        val missingFields = parsed?.missingFields ?: emptyList()
        val baseError = parsed?.error?.takeIf { it.isNotBlank() }
            ?: (rawMap?.get("error") as? String)?.takeIf { it.isNotBlank() }
            ?: fallbackMsg

        val detailLines = buildList {
            normalizedFieldErrors.forEach { (field, reasons) ->
                add("$field: ${reasons.joinToString(", ")}")
            }
            normalizedFormErrors.forEach { add(it) }
            if (normalizedFieldErrors.isEmpty() && missingFields.isNotEmpty()) {
                add("Missing fields: ${missingFields.joinToString(", ")}")
            }
        }

        val fullMessage = if (detailLines.isNotEmpty()) {
            "$baseError\n${detailLines.joinToString("\n")}"
        } else {
            baseError
        }

        return ParsedApiError(
            httpCode = httpCode,
            message = fullMessage,
            code = parsed?.code ?: (rawMap?.get("code") as? String),
            distanceMeters = parsed?.distanceMeters,
            allowedRadiusMeters = parsed?.allowedRadiusMeters,
            availableDays = parsed?.availableDays,
            requestedDays = parsed?.requestedDays,
            missingFields = missingFields,
            deviceSetupStatus = parsed?.deviceSetupStatus,
            fieldErrors = normalizedFieldErrors,
            formErrors = normalizedFormErrors
        )
    }

    fun resolveUploadUrl(relativeOrFullPath: String?): String? {
        val trimmed = relativeOrFullPath?.trim() ?: return null
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        val base = sessionStore.getActiveBaseUrl().trimEnd('/')
        val cleanPath = if (trimmed.startsWith("/")) trimmed else "/$trimmed"
        return "$base$cleanPath"
    }

    companion object {
        private val TEXT_PLAIN = "text/plain".toMediaType()

        fun textPart(value: String): RequestBody = value.toRequestBody(TEXT_PLAIN)

        fun filePart(fieldName: String, filePath: String?): MultipartBody.Part? {
            if (filePath.isNullOrBlank()) return null
            val file = File(filePath)
            if (!file.exists() || !file.isFile) return null
            val mime = when (file.extension.lowercase()) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                "pdf" -> "application/pdf"
                else -> "image/jpeg"
            }
            val body = file.asRequestBody(mime.toMediaType())
            return MultipartBody.Part.createFormData(fieldName, file.name, body)
        }
    }
}
