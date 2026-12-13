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
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "scamlens_prefs")

data class UserPreferences(
    val activeUser: UserAccount? = null,
    val knownAccounts: List<UserAccount> = emptyList(),
    val userName: String = "रक्षित",
    val themeId: ScamLensThemeId = ScamLensThemeId.CYBER_NAVY,
    val autoScanOnPaste: Boolean = true,
    val preferRuleMode: Boolean = false,
    val adminApiBaseUrl: String = BuildConfig.ADMIN_API_BASE_URL.ifBlank { "http://10.0.2.2:4000" },
    val customGeminiApiKey: String = sanitizeBuiltInKey(BuildConfig.CUSTOM_GEMINI_API_KEY)
)

private fun sanitizeBuiltInKey(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.startsWith("YOUR_") || trimmed.startsWith("MY_")) "" else trimmed
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ACTIVE_USER_ID = stringPreferencesKey("active_user_id")
        val KNOWN_ACCOUNTS_JSON = stringPreferencesKey("known_accounts_json")
        val ADMIN_API_BASE_URL = stringPreferencesKey("admin_api_base_url")
    }

    private fun themeKey(userId: String) = stringPreferencesKey("theme_$userId")
    private fun autoScanKey(userId: String) = booleanPreferencesKey("auto_scan_$userId")
    private fun ruleModeKey(userId: String) = booleanPreferencesKey("rule_mode_$userId")

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val accounts = parseAccounts(prefs[Keys.KNOWN_ACCOUNTS_JSON])
        val activeId = prefs[Keys.ACTIVE_USER_ID]
        val activeAccount = accounts.firstOrNull { it.userId == activeId }

        val effectiveId = activeAccount?.userId ?: "guest"
        val themeId = ScamLensThemeId.fromId(prefs[themeKey(effectiveId)] ?: ScamLensThemeId.CYBER_NAVY.id)
        val autoScan = prefs[autoScanKey(effectiveId)] ?: true
        val ruleMode = prefs[ruleModeKey(effectiveId)] ?: false

        val storedUrl = prefs[Keys.ADMIN_API_BASE_URL]?.trim().orEmpty()
        val adminUrl = storedUrl.ifBlank {
            BuildConfig.ADMIN_API_BASE_URL.ifBlank { "http://10.0.2.2:4000" }
        }

        val customKey = sanitizeBuiltInKey(BuildConfig.CUSTOM_GEMINI_API_KEY)

        UserPreferences(
            activeUser = activeAccount,
            knownAccounts = accounts.sortedByDescending { it.lastActiveAt },
            userName = activeAccount?.displayName ?: "रक्षित",
            themeId = themeId,
            autoScanOnPaste = autoScan,
            preferRuleMode = ruleMode,
            adminApiBaseUrl = adminUrl,
            customGeminiApiKey = customKey
        )
    }

    suspend fun loginOrSwitchAccount(
        email: String,
        mobileNumber: String,
        displayName: String,
        syncedToAdmin: Boolean
    ): UserAccount {
        val cleanEmail = email.trim().lowercase()
        val cleanMobile = mobileNumber.trim()
        val userId = deriveUserId(cleanEmail)
        val cleanName = displayName.trim().take(24)
            .ifBlank { cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() } }
            .ifBlank { "रक्षित" }

        val account = UserAccount(
            userId = userId,
            email = cleanEmail,
            mobileNumber = cleanMobile,
            displayName = cleanName,
            syncedToAdmin = syncedToAdmin,
            lastActiveAt = System.currentTimeMillis()
        )

        context.dataStore.edit { prefs ->
            val current = parseAccounts(prefs[Keys.KNOWN_ACCOUNTS_JSON]).toMutableList()
            val existingIdx = current.indexOfFirst { it.userId == userId }
            if (existingIdx >= 0) {
                val prev = current[existingIdx]
                current[existingIdx] = account.copy(
                    syncedToAdmin = syncedToAdmin || prev.syncedToAdmin
                )
            } else {
                current.add(account)
            }
            prefs[Keys.KNOWN_ACCOUNTS_JSON] = serializeAccounts(current)
            prefs[Keys.ACTIVE_USER_ID] = userId
        }
        return account
    }

    suspend fun switchToExistingAccount(userId: String) {
        context.dataStore.edit { prefs ->
            val current = parseAccounts(prefs[Keys.KNOWN_ACCOUNTS_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.userId == userId }
            if (idx >= 0) {
                current[idx] = current[idx].copy(lastActiveAt = System.currentTimeMillis())
                prefs[Keys.KNOWN_ACCOUNTS_JSON] = serializeAccounts(current)
                prefs[Keys.ACTIVE_USER_ID] = userId
            }
        }
    }

    suspend fun markAccountSynced(userId: String) {
        context.dataStore.edit { prefs ->
            val current = parseAccounts(prefs[Keys.KNOWN_ACCOUNTS_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.userId == userId }
            if (idx >= 0) {
                current[idx] = current[idx].copy(syncedToAdmin = true)
                prefs[Keys.KNOWN_ACCOUNTS_JSON] = serializeAccounts(current)
            }
        }
    }

    suspend fun logout() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_USER_ID)
        }
    }

    suspend fun updateUserName(userId: String, name: String) {
        val clean = name.trim().take(24).ifBlank { "रक्षित" }
        context.dataStore.edit { prefs ->
            val current = parseAccounts(prefs[Keys.KNOWN_ACCOUNTS_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.userId == userId }
            if (idx >= 0) {
                current[idx] = current[idx].copy(displayName = clean)
                prefs[Keys.KNOWN_ACCOUNTS_JSON] = serializeAccounts(current)
            }
        }
    }

    suspend fun updateTheme(userId: String, themeId: ScamLensThemeId) {
        context.dataStore.edit { it[themeKey(userId)] = themeId.id }
    }

    suspend fun updateAutoScanOnPaste(userId: String, enabled: Boolean) {
        context.dataStore.edit { it[autoScanKey(userId)] = enabled }
    }

    suspend fun updatePreferRuleMode(userId: String, enabled: Boolean) {
        context.dataStore.edit { it[ruleModeKey(userId)] = enabled }
    }

    suspend fun updateAdminApiBaseUrl(url: String) {
        val cleaned = url.trim().trimEnd('/')
        context.dataStore.edit {
            it[Keys.ADMIN_API_BASE_URL] = cleaned
        }
    }

    companion object {
        fun deriveUserId(email: String): String {
            val normalized = email.trim().lowercase()
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(normalized.toByteArray(Charsets.UTF_8))
            val hex = digest.joinToString("") { "%02x".format(it) }.take(16)
            return "usr_$hex"
        }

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
