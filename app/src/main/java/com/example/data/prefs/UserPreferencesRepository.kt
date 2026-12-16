package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.model.UserAccount
import com.example.ui.theme.ScamLensThemeId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "scamlens_prefs")

data class UserPreferences(
    val activeUser: UserAccount? = null,
    val userName: String = "रक्षित",
    val themeId: ScamLensThemeId = ScamLensThemeId.CYBER_NAVY,
    val autoScanOnPaste: Boolean = true,
    val adminApiBaseUrl: String = BuildConfig.ADMIN_API_BASE_URL.trim().trimEnd('/').ifBlank { "http://10.0.2.2:4000" },
    val customGeminiApiKey: String = sanitizeBuiltInKey(BuildConfig.CUSTOM_GEMINI_API_KEY)
)

private fun sanitizeBuiltInKey(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.startsWith("YOUR_") || trimmed.startsWith("MY_")) "" else trimmed
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ACCOUNTS_CACHE_JSON = stringPreferencesKey("verified_accounts_cache_json")
    }

    private fun themeKey(userId: String) = stringPreferencesKey("theme_$userId")
    private fun autoScanKey(userId: String) = booleanPreferencesKey("auto_scan_$userId")

    fun observePreferencesForUser(
        userId: String,
        verifiedEmail: String,
        fallbackDisplayName: String,
        verifiedPhone: String = ""
    ): Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val accounts = parseAccounts(prefs[Keys.ACCOUNTS_CACHE_JSON])
        val cached = accounts.firstOrNull { it.userId == userId }
        val resolvedEmail = verifiedEmail.ifBlank { cached?.email.orEmpty() }
        val resolvedPhone = cached?.mobileNumber?.ifBlank { verifiedPhone } ?: verifiedPhone
        val effectiveName = cached?.displayName
            ?: fallbackDisplayName.ifBlank {
                resolvedEmail.substringBefore("@").replaceFirstChar { it.uppercase() }
                    .ifBlank { if (resolvedPhone.isNotBlank()) "रक्षित" else "रक्षित" }
            }

        val activeAccount = cached?.copy(
            email = resolvedEmail,
            mobileNumber = resolvedPhone
        ) ?: UserAccount(
            userId = userId,
            email = resolvedEmail,
            mobileNumber = resolvedPhone,
            displayName = effectiveName,
            syncedToAdmin = false,
            lastActiveAt = System.currentTimeMillis()
        )

        val themeId = ScamLensThemeId.fromId(prefs[themeKey(userId)] ?: ScamLensThemeId.CYBER_NAVY.id)
        val autoScan = prefs[autoScanKey(userId)] ?: true

        UserPreferences(
            activeUser = activeAccount,
            userName = effectiveName,
            themeId = themeId,
            autoScanOnPaste = autoScan,
            adminApiBaseUrl = BuildConfig.ADMIN_API_BASE_URL.trim().trimEnd('/').ifBlank { "http://10.0.2.2:4000" },
            customGeminiApiKey = sanitizeBuiltInKey(BuildConfig.CUSTOM_GEMINI_API_KEY)
        )
    }

    suspend fun saveVerifiedAccount(
        userId: String,
        email: String,
        mobileNumber: String,
        displayName: String,
        syncedToAdmin: Boolean
    ) {
        val cleanEmail = email.trim().lowercase()
        val cleanMobile = mobileNumber.trim()
        val cleanName = displayName.trim().take(24)
            .ifBlank { cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() } }
            .ifBlank { "रक्षित" }

        context.dataStore.edit { prefs ->
            val current = parseAccounts(prefs[Keys.ACCOUNTS_CACHE_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.userId == userId }
            val updated = UserAccount(
                userId = userId,
                email = cleanEmail,
                mobileNumber = cleanMobile,
                displayName = cleanName,
                syncedToAdmin = syncedToAdmin || (idx >= 0 && current[idx].syncedToAdmin),
                lastActiveAt = System.currentTimeMillis()
            )
            if (idx >= 0) {
                current[idx] = updated
            } else {
                current.add(updated)
            }
            prefs[Keys.ACCOUNTS_CACHE_JSON] = serializeAccounts(current)
        }
    }

    suspend fun markAccountSynced(userId: String) {
        context.dataStore.edit { prefs ->
            val current = parseAccounts(prefs[Keys.ACCOUNTS_CACHE_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.userId == userId }
            if (idx >= 0) {
                current[idx] = current[idx].copy(syncedToAdmin = true)
                prefs[Keys.ACCOUNTS_CACHE_JSON] = serializeAccounts(current)
            }
        }
    }

    suspend fun updateUserName(userId: String, name: String) {
        val clean = name.trim().take(24).ifBlank { "रक्षित" }
        context.dataStore.edit { prefs ->
            val current = parseAccounts(prefs[Keys.ACCOUNTS_CACHE_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.userId == userId }
            if (idx >= 0) {
                current[idx] = current[idx].copy(displayName = clean)
                prefs[Keys.ACCOUNTS_CACHE_JSON] = serializeAccounts(current)
            }
        }
    }

    suspend fun updateTheme(userId: String, themeId: ScamLensThemeId) {
        context.dataStore.edit { it[themeKey(userId)] = themeId.id }
    }

    suspend fun updateAutoScanOnPaste(userId: String, enabled: Boolean) {
        context.dataStore.edit { it[autoScanKey(userId)] = enabled }
    }

    suspend fun findCachedEmailByMobile(mobileNumber: String): String? {
        val targetDigits = mobileNumber.filter { it.isDigit() }
        if (targetDigits.length < 10) return null
        val targetTail10 = targetDigits.takeLast(10)
        val prefs = context.dataStore.data.first()
        val accounts = parseAccounts(prefs[Keys.ACCOUNTS_CACHE_JSON])
        return accounts
            .filter { acc ->
                val digits = acc.mobileNumber.filter { it.isDigit() }
                acc.email.isNotBlank() &&
                    (digits == targetDigits || (digits.length >= 10 && digits.takeLast(10) == targetTail10))
            }
            .maxByOrNull { it.lastActiveAt }
            ?.email
            ?.trim()
            ?.lowercase()
    }

    companion object {
        private fun parseAccounts(json: String?): List<UserAccount> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    UserAccount(
                        userId = obj.optString("userId"),
                        email = obj.optString("email"),
                        mobileNumber = obj.optString("mobileNumber"),
                        displayName = obj.optString("displayName"),
                        syncedToAdmin = obj.optBoolean("syncedToAdmin", false),
                        lastActiveAt = obj.optLong("lastActiveAt", 0L)
                    ).takeIf { it.userId.isNotBlank() && it.email.isNotBlank() }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun serializeAccounts(accounts: List<UserAccount>): String {
            val arr = JSONArray()
            accounts.forEach { acc ->
                arr.put(
                    JSONObject().apply {
                        put("userId", acc.userId)
                        put("email", acc.email)
                        put("mobileNumber", acc.mobileNumber)
                        put("displayName", acc.displayName)
                        put("syncedToAdmin", acc.syncedToAdmin)
                        put("lastActiveAt", acc.lastActiveAt)
                    }
                )
            }
            return arr.toString()
        }
    }
}
