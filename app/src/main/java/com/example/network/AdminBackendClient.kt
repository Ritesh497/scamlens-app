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
}
