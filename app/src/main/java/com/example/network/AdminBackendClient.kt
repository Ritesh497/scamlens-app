package com.example.network

import android.util.Log
import com.example.BuildConfig
import com.example.model.AppUpdateConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "AdminBackendClient"

class AdminBackendClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(4, TimeUnit.SECONDS)
        .callTimeout(7, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun sanitizeBaseUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        return if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
            trimmed
        } else {
            null
        }
    }

    /**
     * Sends ONLY Email ID and Mobile Number to the private Admin Website API.
     * No scan history, messages, or personal telemetry are ever included.
     */
    suspend fun syncUserContactOnly(
        baseUrl: String,
        email: String,
        mobileNumber: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanBase = sanitizeBaseUrl(baseUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid Admin Website URL"))

        val payload = JSONObject().apply {
            put("email", email.trim().lowercase())
            put("mobile", mobileNumber.trim())
        }.toString()

        val builder = Request.Builder()
            .url("$cleanBase/api/users/sync")
            .post(payload.toRequestBody(jsonMediaType))
            .header("Accept", "application/json")

        val rawIngestKey = BuildConfig.APP_INGEST_KEY.trim()
        val ingestKey = if (rawIngestKey.startsWith("YOUR_") || rawIngestKey.startsWith("MY_")) "" else rawIngestKey
        if (ingestKey.isNotEmpty()) {
            builder.header("x-app-ingest-key", ingestKey)
        }

        try {
            client.newCall(builder.build()).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    val err = "Admin sync HTTP ${response.code}"
                    Log.w(TAG, err)
                    Result.failure(IllegalStateException(err))
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Admin sync unreachable: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Fetches the latest app version config controlled by the Admin Website.
     */
    suspend fun fetchAppConfig(baseUrl: String): Result<AppUpdateConfig> = withContext(Dispatchers.IO) {
        val cleanBase = sanitizeBaseUrl(baseUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid Admin Website URL"))

        val request = Request.Builder()
            .url("$cleanBase/api/app-config")
            .get()
            .header("Accept", "application/json")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Config HTTP ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                val updateUrl = json.optString("updateUrl").trim()
                val safeUrl = if (updateUrl.startsWith("https://") || updateUrl.startsWith("http://")) {
                    updateUrl
                } else {
                    cleanBase
                }
                Result.success(
                    AppUpdateConfig(
                        latestVersionCode = json.optInt("latestVersionCode", BuildConfig.VERSION_CODE),
                        latestVersionName = json.optString("latestVersionName", BuildConfig.VERSION_NAME),
                        updateTitle = json.optString("updateTitle", "ScamLens Update Available"),
                        updateNotes = json.optString("updateNotes", "Security definitions & UI improvements."),
                        updateUrl = safeUrl,
                        forceUpdate = json.optBoolean("forceUpdate", false)
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "App config check failed: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Looks up whether an Email ID is already linked to the verified mobile number.
     */
    suspend fun lookupEmailByMobile(
        baseUrl: String,
        mobileNumber: String
    ): Result<String?> = withContext(Dispatchers.IO) {
        val cleanBase = sanitizeBaseUrl(baseUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("Admin endpoint unavailable"))

        val payload = JSONObject().apply {
            put("mobile", mobileNumber.trim())
        }.toString()

        val builder = Request.Builder()
            .url("$cleanBase/api/users/lookup-email-by-mobile")
            .post(payload.toRequestBody(jsonMediaType))
            .header("Accept", "application/json")

        val rawIngestKey = BuildConfig.APP_INGEST_KEY.trim()
        val ingestKey = if (rawIngestKey.startsWith("YOUR_") || rawIngestKey.startsWith("MY_")) "" else rawIngestKey
        if (ingestKey.isNotEmpty()) {
            builder.header("x-app-ingest-key", ingestKey)
        }

        try {
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Lookup HTTP ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                val found = json.optBoolean("found", false)
                val email = json.optString("email").trim().lowercase()
                if (found && email.isNotBlank() && email != "null") {
                    Result.success(email)
                } else {
                    Result.success(null)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Email lookup by mobile unavailable: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Dispatches scan/complaint verdict confirmation under "ScamLens by Ritesh Technology"
     * to the user's signed-in email/mobile via the Admin Backend hook.
     */
    suspend fun dispatchVerdictNotification(
        baseUrl: String,
        email: String,
        mobileNumber: String,
        categoryLabel: String,
        verdictLabel: String,
        riskScore: Int,
        summary: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val cleanBase = sanitizeBaseUrl(baseUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("Admin endpoint unavailable"))

        val cleanEmail = email.trim().lowercase()
        val cleanMobile = mobileNumber.trim()
        if (cleanEmail.isBlank() && cleanMobile.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Signed-in email or mobile required"))
        }

        val payload = JSONObject().apply {
            if (cleanEmail.isNotBlank()) put("email", cleanEmail)
            if (cleanMobile.isNotBlank()) put("mobile", cleanMobile)
            put("category", categoryLabel)
            put("verdict", verdictLabel)
            put("riskScore", riskScore.coerceIn(0, 100))
            put("summary", summary.take(360))
        }.toString()

        val builder = Request.Builder()
            .url("$cleanBase/api/notifications/verdict")
            .post(payload.toRequestBody(jsonMediaType))
            .header("Accept", "application/json")

        val rawIngestKey = BuildConfig.APP_INGEST_KEY.trim()
        val ingestKey = if (rawIngestKey.startsWith("YOUR_") || rawIngestKey.startsWith("MY_")) "" else rawIngestKey
        if (ingestKey.isNotEmpty()) {
            builder.header("x-app-ingest-key", ingestKey)
        }

        try {
            client.newCall(builder.build()).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(true)
                } else {
                    Log.w(TAG, "Verdict notification HTTP ${response.code}")
                    Result.failure(IllegalStateException("Notify HTTP ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Verdict notification backend unreachable: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Dispatches strictly sanitized login telemetry ({ userId, authMethod, timestamp })
     * to the configured website webhook or admin portal — never sends passwords, tokens, or OTPs.
     */
    suspend fun sendSanitizedLoginEvent(
        userId: String,
        authMethod: String,
        timestampIso: String = java.time.Instant.now().toString(),
        overrideUrl: String = "",
        websiteIngestUrl: String = BuildConfig.WEBSITE_LOGIN_INGEST_URL,
        websiteIngestSecret: String = BuildConfig.WEBSITE_LOGIN_INGEST_SECRET,
        adminBaseUrl: String = BuildConfig.ADMIN_API_BASE_URL
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val targetUrl = resolveWebsiteLoginIngestUrl(websiteIngestUrl, adminBaseUrl, overrideUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("नया Website HTTPS URL सेट करना बाकी है"))

        val cleanUserId = userId.trim().take(128)
        if (cleanUserId.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("userId is required"))
        }

        val payload = buildSanitizedLoginEventPayload(
            userId = cleanUserId,
            authMethod = authMethod,
            timestampIso = timestampIso
        )

        postToWebhook(targetUrl, payload, websiteIngestSecret)
    }

    /**
     * Verifies a user/admin-entered HTTPS website endpoint using an HTTPS POST connection_test ping.
     */
    suspend fun testWebsiteConnection(
        overrideUrl: String,
        userId: String,
        websiteIngestSecret: String = BuildConfig.WEBSITE_LOGIN_INGEST_SECRET,
        websiteIngestUrl: String = BuildConfig.WEBSITE_LOGIN_INGEST_URL
    ): Result<String> = withContext(Dispatchers.IO) {
        val targetUrl = validateHttpsWebsiteUrl(overrideUrl)
            ?: validateHttpsWebsiteUrl(websiteIngestUrl)
            ?: return@withContext Result.failure(
                IllegalArgumentException("कृपया मान्य https:// वेबसाइट एंडपॉइंट URL दर्ज करें (जैसे https://domain.com/api/login-events)।")
            )

        val uid = escapeJsonString(userId.trim().take(128).ifBlank { "scamlens_test" })
        val ts = escapeJsonString(java.time.Instant.now().toString())
        val payload = """{"eventType":"connection_test","userId":"$uid","authMethod":"connection_test","timestamp":"$ts"}"""

        postToWebhook(targetUrl, payload, websiteIngestSecret).map {
            "कनेक्शन सफल: $targetUrl"
        }
    }

    /**
     * Sends user SMS alert consent status to the configured HTTPS website endpoint.
     */
    suspend fun sendSmsConsentEvent(
        userId: String,
        allowed: Boolean,
        mobileNumber: String,
        overrideUrl: String = "",
        websiteIngestUrl: String = BuildConfig.WEBSITE_LOGIN_INGEST_URL,
        websiteIngestSecret: String = BuildConfig.WEBSITE_LOGIN_INGEST_SECRET
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val targetUrl = validateHttpsWebsiteUrl(overrideUrl)
            ?: validateHttpsWebsiteUrl(websiteIngestUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("नया Website HTTPS URL सेट करना बाकी है"))

        val uid = escapeJsonString(userId.trim().take(128))
        val mobile = escapeJsonString(mobileNumber.trim().take(20))
        val ts = escapeJsonString(java.time.Instant.now().toString())
        val payload = """{"eventType":"sms_consent","userId":"$uid","authMethod":"sms_consent","mobile":"$mobile","smsAllowed":$allowed,"senderIdentity":"ScamLens by Ritesh Technology","timestamp":"$ts"}"""
        postToWebhook(targetUrl, payload, websiteIngestSecret)
    }

    /**
     * Dispatches SMS alert summary payload for scanned suspicious SMS/phone/UPI items
     * under sender identity "ScamLens by Ritesh Technology" when a valid HTTPS endpoint is configured.
     */
    suspend fun sendSmsAlertSummaryEvent(
        userId: String,
        mobileNumber: String,
        categoryLabel: String,
        verdictLabel: String,
        riskScore: Int,
        summary: String,
        overrideUrl: String = "",
        websiteIngestUrl: String = BuildConfig.WEBSITE_LOGIN_INGEST_URL,
        websiteIngestSecret: String = BuildConfig.WEBSITE_LOGIN_INGEST_SECRET
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val targetUrl = validateHttpsWebsiteUrl(overrideUrl)
            ?: validateHttpsWebsiteUrl(websiteIngestUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("नया Website HTTPS URL सेट करना बाकी है"))

        val uid = escapeJsonString(userId.trim().take(128))
        val mobile = escapeJsonString(mobileNumber.trim().take(20))
        val cat = escapeJsonString(categoryLabel.trim().take(24))
        val verdict = escapeJsonString(verdictLabel.trim().take(40))
        val safeSummary = escapeJsonString(summary.trim().take(320))
        val ts = escapeJsonString(java.time.Instant.now().toString())
        val payload = """{"eventType":"sms_alert_summary","userId":"$uid","authMethod":"sms_alert","mobile":"$mobile","senderIdentity":"ScamLens by Ritesh Technology","category":"$cat","verdict":"$verdict","riskScore":${riskScore.coerceIn(0, 100)},"summary":"$safeSummary","timestamp":"$ts"}"""
        postToWebhook(targetUrl, payload, websiteIngestSecret)
    }

    private fun postToWebhook(
        targetUrl: String,
        payload: String,
        websiteIngestSecret: String
    ): Result<Unit> {
        val builder = Request.Builder()
            .url(targetUrl)
            .post(payload.toRequestBody(jsonMediaType))
            .header("Accept", "application/json")

        val cleanSecret = sanitizeSecretValue(websiteIngestSecret)
        if (cleanSecret.isNotEmpty()) {
            builder.header("Authorization", "Bearer $cleanSecret")
        }
        val cleanIngestKey = sanitizeSecretValue(BuildConfig.APP_INGEST_KEY)
        if (cleanIngestKey.isNotEmpty()) {
            builder.header("x-app-ingest-key", cleanIngestKey)
        }

        return try {
            client.newCall(builder.build()).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Log.w(TAG, "Website sync HTTP ${response.code}")
                    Result.failure(IllegalStateException("HTTP ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Website sync unreachable: ${e.message}")
            Result.failure(e)
        }
    }

    companion object {
        fun sanitizeSecretValue(raw: String): String {
            val trimmed = raw.trim()
            return if (
                trimmed.isEmpty() ||
                trimmed.startsWith("YOUR_", ignoreCase = true) ||
                trimmed.startsWith("MY_", ignoreCase = true)
            ) {
                ""
            } else {
                trimmed
            }
        }

        private fun escapeJsonString(value: String): String = buildString(value.length + 8) {
            for (ch in value) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> if (ch.code < 0x20) {
                        append("\\u%04x".format(ch.code))
                    } else {
                        append(ch)
                    }
                }
            }
        }

        fun buildSanitizedLoginEventPayload(
            userId: String,
            authMethod: String,
            timestampIso: String
        ): String {
            val uid = escapeJsonString(userId.trim().take(128))
            val method = escapeJsonString(authMethod.trim().ifBlank { "unknown" }.take(32))
            val ts = escapeJsonString(timestampIso.trim().take(64))
            return """{"eventType":"login","userId":"$uid","authMethod":"$method","timestamp":"$ts"}"""
        }

        fun validateHttpsWebsiteUrl(raw: String): String? {
            val trimmed = raw.trim().trimEnd('/')
            if (
                trimmed.isEmpty() ||
                trimmed.startsWith("YOUR_", ignoreCase = true) ||
                trimmed.startsWith("MY_", ignoreCase = true) ||
                trimmed.contains("<") ||
                trimmed.contains(">") ||
                trimmed.contains(" ") ||
                !trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("https://ai.studio/apps/", ignoreCase = true)
            ) {
                return null
            }
            val afterScheme = trimmed.substringAfter("://")
            return if (afterScheme.isNotBlank() && afterScheme.contains(".")) {
                trimmed
            } else {
                null
            }
        }

        fun resolveWebsiteLoginIngestUrl(
            websiteIngestUrl: String,
            adminBaseUrl: String,
            overrideUrl: String = ""
        ): String? {
            validateHttpsWebsiteUrl(overrideUrl)?.let { return it }
            validateHttpsWebsiteUrl(websiteIngestUrl)?.let { return it }
            val base = adminBaseUrl.trim().trimEnd('/')
            if (base.startsWith("https://", ignoreCase = true) && !base.startsWith("https://ai.studio/apps/", ignoreCase = true)) {
                return "$base/api/login-events"
            }
            val isLocalEmulator = base.startsWith("http://10.0.2.2") ||
                base.startsWith("http://localhost") ||
                base.startsWith("http://127.0.0.1")
            return if (isLocalEmulator) {
                "$base/api/login-events"
            } else {
                null
            }
        }
    }
}
