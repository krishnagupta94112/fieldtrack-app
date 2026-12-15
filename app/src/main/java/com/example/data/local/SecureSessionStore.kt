package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.BuildConfig
import com.example.data.model.BranchDoc
import com.example.data.model.FeatureSwitches
import com.example.data.model.SanitizedUser
import com.example.data.model.UserConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SessionExpiredEvent(
    val id: Long,
    val message: String
)

/**
 * Hardware-backed Android Keystore (AES-256-GCM) encrypted storage for the JWT token
 * and session metadata. Automatically falls back gracefully on JVM unit tests where
 * AndroidKeyStore is absent.
 */
class SecureSessionStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val userAdapter = moshi.adapter(SanitizedUser::class.java)
    private val configAdapter = moshi.adapter(UserConfig::class.java)
    private val switchesAdapter = moshi.adapter(FeatureSwitches::class.java)
    private val branchAdapter = moshi.adapter(BranchDoc::class.java)

    private val _isDarkTheme = MutableStateFlow(prefs.getBoolean(KEY_DARK_THEME, true))
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _baseUrl = MutableStateFlow(loadNormalizedBaseUrl())
    val baseUrl: StateFlow<String> = _baseUrl.asStateFlow()

    private val sessionExpiryCounter = AtomicLong(0L)
    private val _sessionExpiredEvent = MutableStateFlow<SessionExpiredEvent?>(null)
    val sessionExpiredEvent: StateFlow<SessionExpiredEvent?> = _sessionExpiredEvent.asStateFlow()

    fun getToken(): String? {
        val raw = prefs.getString(KEY_JWT_ENCRYPTED, null) ?: return null
        return decrypt(raw)?.takeIf { it.isNotBlank() }
    }

    fun saveToken(token: String) {
        val encrypted = encrypt(token)
        prefs.edit().putString(KEY_JWT_ENCRYPTED, encrypted).apply()
        _sessionExpiredEvent.value = null
    }

    fun clearSession(reason: String? = null) {
        prefs.edit()
            .remove(KEY_JWT_ENCRYPTED)
            .remove(KEY_USER_JSON)
            .remove(KEY_CONFIG_JSON)
            .remove(KEY_SWITCHES_JSON)
            .remove(KEY_BRANCH_JSON)
            .remove(KEY_ACTIVE_SHIFT_DATE)
            .remove(KEY_ACTIVE_SHIFT_IN_TIME)
            .remove(KEY_ACTIVE_VISIT_ID)
            .apply()
        if (reason != null) {
            _sessionExpiredEvent.value = SessionExpiredEvent(
                id = sessionExpiryCounter.incrementAndGet(),
                message = reason
            )
        }
    }

    fun consumeSessionExpiredEvent() {
        _sessionExpiredEvent.value = null
    }

    fun saveUserSession(
        token: String,
        user: SanitizedUser,
        config: UserConfig,
        switches: FeatureSwitches?,
        timezone: String,
        branch: BranchDoc?
    ) {
        saveToken(token)
        prefs.edit()
            .putString(KEY_USER_JSON, userAdapter.toJson(user))
            .putString(KEY_CONFIG_JSON, configAdapter.toJson(config))
            .putString(KEY_SWITCHES_JSON, switchesAdapter.toJson(switches ?: FeatureSwitches()))
            .putString(KEY_TIMEZONE, timezone.ifBlank { "Asia/Kolkata" })
            .apply {
                if (branch != null) putString(KEY_BRANCH_JSON, branchAdapter.toJson(branch))
                else remove(KEY_BRANCH_JSON)
            }
            .apply()
    }

    fun updateUser(user: SanitizedUser) {
        prefs.edit().putString(KEY_USER_JSON, userAdapter.toJson(user)).apply()
    }

    fun updateConfig(
        config: UserConfig,
        deviceSetupStatus: String,
        deviceId: String?,
        switches: FeatureSwitches?,
        timezone: String,
        branch: BranchDoc?
    ) {
        val currentUser = getUser()?.copy(
            config = config,
            deviceSetupStatus = deviceSetupStatus,
            deviceId = deviceId ?: getUser()?.deviceId
        )
        prefs.edit()
            .putString(KEY_CONFIG_JSON, configAdapter.toJson(config))
            .putString(KEY_SWITCHES_JSON, switchesAdapter.toJson(switches ?: FeatureSwitches()))
            .putString(KEY_TIMEZONE, timezone.ifBlank { "Asia/Kolkata" })
            .apply {
                if (currentUser != null) putString(KEY_USER_JSON, userAdapter.toJson(currentUser))
                if (branch != null) putString(KEY_BRANCH_JSON, branchAdapter.toJson(branch))
                else remove(KEY_BRANCH_JSON)
            }
            .apply()
    }

    fun getUser(): SanitizedUser? {
        val json = prefs.getString(KEY_USER_JSON, null) ?: return null
        return runCatching { userAdapter.fromJson(json) }.getOrNull()
    }

    fun getConfig(): UserConfig {
        val json = prefs.getString(KEY_CONFIG_JSON, null) ?: return UserConfig()
        return runCatching { configAdapter.fromJson(json) }.getOrNull() ?: UserConfig()
    }

    fun getFeatureSwitches(): FeatureSwitches {
        val json = prefs.getString(KEY_SWITCHES_JSON, null) ?: return FeatureSwitches()
        return runCatching { switchesAdapter.fromJson(json) }.getOrNull() ?: FeatureSwitches()
    }

    fun getTimezone(): String = prefs.getString(KEY_TIMEZONE, "Asia/Kolkata") ?: "Asia/Kolkata"

    fun getBranch(): BranchDoc? {
        val json = prefs.getString(KEY_BRANCH_JSON, null) ?: return null
        return runCatching { branchAdapter.fromJson(json) }.getOrNull()
    }

    /**
     * Generates and persists a stable device identifier for POST /api/mobile/device/register.
     */
    fun getOrCreateDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val androidId = runCatching {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()?.takeIf { it.isNotBlank() && it != "9774d56d682e549c" }
        val generated = if (androidId != null) {
            "AND-${androidId.take(12).uppercase()}"
        } else {
            "AND-${UUID.randomUUID().toString().replace("-", "").take(12).uppercase()}"
        }
        prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
        return generated
    }

    fun setActiveShiftState(dateKey: String?, inTimeIso: String?) {
        prefs.edit().apply {
            if (dateKey != null && inTimeIso != null) {
                putString(KEY_ACTIVE_SHIFT_DATE, dateKey)
                putString(KEY_ACTIVE_SHIFT_IN_TIME, inTimeIso)
            } else {
                remove(KEY_ACTIVE_SHIFT_DATE)
                remove(KEY_ACTIVE_SHIFT_IN_TIME)
            }
        }.apply()
    }

    fun getActiveShiftDate(): String? = prefs.getString(KEY_ACTIVE_SHIFT_DATE, null)
    fun getActiveShiftInTime(): String? = prefs.getString(KEY_ACTIVE_SHIFT_IN_TIME, null)

    fun isPermissionsOnboardingDone(): Boolean = prefs.getBoolean(KEY_PERMS_DONE, false)
    fun setPermissionsOnboardingDone(done: Boolean) {
        prefs.edit().putBoolean(KEY_PERMS_DONE, done).apply()
    }

    fun setDarkTheme(dark: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_THEME, dark).apply()
        _isDarkTheme.value = dark
    }

    fun getActiveBaseUrl(): String = _baseUrl.value

    fun setBaseUrlOverride(url: String?) {
        val cleaned = normalizeUrl(url)
        if (cleaned == null) {
            prefs.edit().remove(KEY_BASE_URL_OVERRIDE).apply()
        } else {
            prefs.edit().putString(KEY_BASE_URL_OVERRIDE, cleaned).apply()
        }
        _baseUrl.value = loadNormalizedBaseUrl()
    }

    private fun loadNormalizedBaseUrl(): String {
        val override = prefs.getString(KEY_BASE_URL_OVERRIDE, null)
        return normalizeUrl(override)
            ?: normalizeUrl(BuildConfig.API_BASE_URL)
            ?: "https://fieldtrack-admin-backend.onrender.com"
    }

    private fun normalizeUrl(raw: String?): String? {
        val trimmed = raw?.trim()?.trimEnd('/') ?: return null
        if (trimmed.isEmpty()) return null
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return null
        return trimmed
    }

    private fun getOrCreateSecretKey(): SecretKey? {
        return runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            keyGen.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            keyGen.generateKey()
        }.getOrNull()
    }

    private fun encrypt(plainText: String): String {
        val key = getOrCreateSecretKey() ?: return "PLAIN:$plainText"
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + cipherBytes.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
            "GCM:" + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrElse { "PLAIN:$plainText" }
    }

    private fun decrypt(stored: String): String? {
        if (stored.startsWith("PLAIN:")) return stored.removePrefix("PLAIN:")
        if (!stored.startsWith("GCM:")) return stored
        val key = getOrCreateSecretKey() ?: return null
        return runCatching {
            val combined = Base64.decode(stored.removePrefix("GCM:"), Base64.NO_WRAP)
            if (combined.size <= 12) return null
            val iv = combined.copyOfRange(0, 12)
            val cipherBytes = combined.copyOfRange(12, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrNull()
    }

    companion object {
        const val SESSION_EXPIRED_MESSAGE = "Session expired, please log in again"
        private const val PREFS_NAME = "fieldtrack_secure_prefs"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "fieldtrack_jwt_aes_key"
        private const val KEY_JWT_ENCRYPTED = "jwt_encrypted"
        private const val KEY_USER_JSON = "user_json"
        private const val KEY_CONFIG_JSON = "config_json"
        private const val KEY_SWITCHES_JSON = "switches_json"
        private const val KEY_TIMEZONE = "company_timezone"
        private const val KEY_BRANCH_JSON = "branch_json"
        private const val KEY_DEVICE_ID = "stable_device_id"
        private const val KEY_ACTIVE_SHIFT_DATE = "active_shift_date"
        private const val KEY_ACTIVE_SHIFT_IN_TIME = "active_shift_in_time"
        private const val KEY_ACTIVE_VISIT_ID = "active_visit_id"
        private const val KEY_PERMS_DONE = "permissions_onboarding_done"
        private const val KEY_DARK_THEME = "dark_theme_enabled"
        private const val KEY_BASE_URL_OVERRIDE = "base_url_override"
    }
}
