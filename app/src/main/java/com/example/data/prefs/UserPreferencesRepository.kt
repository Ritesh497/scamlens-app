package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.auth.normalizePhoneForOtp
import com.example.auth.userIdForVerifiedPhone
import com.example.model.AccessibilitySettings
import com.example.model.AppLanguage
import com.example.model.LinkedDevice
import com.example.model.NotificationPreferences
import com.example.model.ParentalControlSettings
import com.example.model.SafetyEvent
import com.example.model.SubscriptionPlan
import com.example.model.UserAccount
import com.example.model.VerdictNotificationReceipt
import com.example.ui.theme.ScamLensThemeId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "scamlens_prefs")

data class ActiveMobileSession(
    val userId: String,
    val phoneNumber: String,
    val displayName: String,
    val optionalEmail: String = ""
)

data class UserPreferences(
    val activeUser: UserAccount? = null,
    val userName: String = "",
    val themeId: ScamLensThemeId = ScamLensThemeId.CYBER_NAVY,
    val autoScanOnPaste: Boolean = true,
    val adminApiBaseUrl: String = BuildConfig.ADMIN_API_BASE_URL.trim().trimEnd('/').ifBlank { "http://10.0.2.2:4000" },
    val customGeminiApiKey: String = sanitizeBuiltInKey(BuildConfig.CUSTOM_GEMINI_API_KEY),
    val backupGeminiApiKey: String = sanitizeBuiltInKey(BuildConfig.BACKUP_GEMINI_API_KEY),
    val hasCompletedIntroOnboarding: Boolean = false,
    val smsAlertConsent: Boolean? = null,
    val smsAlertQueue: List<com.example.model.SmsAlertQueueItem> = emptyList(),
    val chatFolders: List<com.example.model.ChatFolderSession> = emptyList(),
    val websiteIngestUrlOverride: String = "",
    val subscriptionPlan: SubscriptionPlan = SubscriptionPlan.FREE_SHIELD,
    val linkedDevices: List<LinkedDevice> = emptyList(),
    val safetyEvents: List<SafetyEvent> = defaultSafetyEvents(),
    val parentalControl: ParentalControlSettings = ParentalControlSettings(),
    val accessibility: AccessibilitySettings = AccessibilitySettings(),
    val appLanguage: AppLanguage = AppLanguage.HINDI,
    val notificationPrefs: NotificationPreferences = NotificationPreferences(),
    val verdictReceipts: List<VerdictNotificationReceipt> = emptyList()
)

private fun defaultSafetyEvents(): List<SafetyEvent> = listOf(
    SafetyEvent("evt_weekly_audit", "साप्ताहिक बैंक व UPI सुरक्षा जांच", "रविवार • 10:00 AM", true),
    SafetyEvent("evt_family_brief", "परिवार OTP व डिजिटल अरेस्ट जागरूकता", "बुधवार • 07:30 PM", true)
)

private fun sanitizeBuiltInKey(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.startsWith("YOUR_") || trimmed.startsWith("MY_")) "" else trimmed
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ACCOUNTS_CACHE_JSON = stringPreferencesKey("verified_accounts_cache_json")
        val ACTIVE_MOBILE_SESSION_JSON = stringPreferencesKey("active_mobile_session_json")
        val WEBSITE_INGEST_URL_OVERRIDE = stringPreferencesKey("website_ingest_url_override")
    }

    private fun themeKey(userId: String) = stringPreferencesKey("theme_$userId")
    private fun autoScanKey(userId: String) = booleanPreferencesKey("auto_scan_$userId")
    private fun onboardingKey(userId: String) = booleanPreferencesKey("intro_onboarding_$userId")
    private fun smsConsentKey(userId: String) = stringPreferencesKey("sms_consent_$userId")
    private fun smsQueueKey(userId: String) = stringPreferencesKey("sms_queue_$userId")
    private fun chatFoldersKey(userId: String) = stringPreferencesKey("chat_folders_$userId")
    private fun subscriptionKey(userId: String) = stringPreferencesKey("subscription_$userId")
    private fun linkedDevicesKey(userId: String) = stringPreferencesKey("linked_devices_$userId")
    private fun safetyEventsKey(userId: String) = stringPreferencesKey("safety_events_$userId")
    private fun parentalKey(userId: String) = stringPreferencesKey("parental_$userId")
    private fun accessibilityKey(userId: String) = stringPreferencesKey("accessibility_$userId")
    private fun languageKey(userId: String) = stringPreferencesKey("language_$userId")
    private fun notificationPrefsKey(userId: String) = stringPreferencesKey("notif_prefs_$userId")
    private fun verdictReceiptsKey(userId: String) = stringPreferencesKey("verdict_receipts_$userId")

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
        val effectiveName = cached?.displayName?.trim().orEmpty()
            .ifBlank { fallbackDisplayName.trim() }
            .ifBlank { "" }
        val resolvedAuthProvider = cached?.authProvider?.ifBlank {
            if (userId.startsWith("mob_")) "mobile" else "email"
        } ?: if (userId.startsWith("mob_")) "mobile" else "email"

        val activeAccount = cached?.copy(
            email = resolvedEmail,
            mobileNumber = resolvedPhone,
            displayName = effectiveName,
            authProvider = resolvedAuthProvider
        ) ?: UserAccount(
            userId = userId,
            email = resolvedEmail,
            mobileNumber = resolvedPhone,
            displayName = effectiveName,
            authProvider = resolvedAuthProvider,
            syncedToAdmin = false,
            lastActiveAt = System.currentTimeMillis()
        )

        val smsConsentRaw = prefs[smsConsentKey(userId)]
        val parsedSmsConsent = when (smsConsentRaw) {
            "true" -> true
            "false" -> false
            else -> null
        }

        UserPreferences(
            activeUser = activeAccount,
            userName = effectiveName,
            themeId = ScamLensThemeId.fromId(prefs[themeKey(userId)] ?: ScamLensThemeId.CYBER_NAVY.id),
            autoScanOnPaste = prefs[autoScanKey(userId)] ?: true,
            adminApiBaseUrl = BuildConfig.ADMIN_API_BASE_URL.trim().trimEnd('/').ifBlank { "http://10.0.2.2:4000" },
            customGeminiApiKey = sanitizeBuiltInKey(BuildConfig.CUSTOM_GEMINI_API_KEY),
            backupGeminiApiKey = sanitizeBuiltInKey(BuildConfig.BACKUP_GEMINI_API_KEY),
            hasCompletedIntroOnboarding = prefs[onboardingKey(userId)] ?: false,
            smsAlertConsent = parsedSmsConsent,
            smsAlertQueue = parseSmsQueue(prefs[smsQueueKey(userId)]),
            chatFolders = parseChatFolders(prefs[chatFoldersKey(userId)]),
            websiteIngestUrlOverride = prefs[Keys.WEBSITE_INGEST_URL_OVERRIDE].orEmpty(),
            subscriptionPlan = SubscriptionPlan.fromId(prefs[subscriptionKey(userId)] ?: SubscriptionPlan.FREE_SHIELD.id),
            linkedDevices = parseLinkedDevices(prefs[linkedDevicesKey(userId)]),
            safetyEvents = parseSafetyEvents(prefs[safetyEventsKey(userId)]) ?: defaultSafetyEvents(),
            parentalControl = parseParental(prefs[parentalKey(userId)]),
            accessibility = parseAccessibility(prefs[accessibilityKey(userId)]),
            appLanguage = AppLanguage.fromCode(prefs[languageKey(userId)] ?: AppLanguage.HINDI.code),
            notificationPrefs = parseNotifPrefs(prefs[notificationPrefsKey(userId)]),
            verdictReceipts = parseVerdictReceipts(prefs[verdictReceiptsKey(userId)])
        )
    }

    suspend fun saveVerifiedAccount(
        userId: String,
        email: String,
        mobileNumber: String,
        displayName: String,
        syncedToAdmin: Boolean,
        birthDate: String? = null,
        discoverySource: String? = null,
        emailSkipped: Boolean? = null,
        hasCompletedProfileRotation: Boolean? = null,
        authProvider: String? = null
    ) {
        val cleanEmail = email.trim().lowercase()
        val cleanMobile = mobileNumber.trim()
        val cleanName = displayName.trim().take(40)

        context.dataStore.edit { prefs ->
            val current = parseAccounts(prefs[Keys.ACCOUNTS_CACHE_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.userId == userId }
            val existing = if (idx >= 0) current[idx] else null
            val resolvedName = cleanName.ifBlank { existing?.displayName.orEmpty() }
            val updated = UserAccount(
                userId = userId,
                email = cleanEmail,
                mobileNumber = cleanMobile,
                displayName = resolvedName,
                birthDate = birthDate?.trim() ?: existing?.birthDate.orEmpty(),
                discoverySource = discoverySource?.trim() ?: existing?.discoverySource.orEmpty(),
                emailSkipped = emailSkipped ?: existing?.emailSkipped ?: false,
                hasCompletedProfileRotation = hasCompletedProfileRotation
                    ?: existing?.hasCompletedProfileRotation ?: false,
                authProvider = authProvider?.trim()?.takeIf { it.isNotBlank() }
                    ?: existing?.authProvider?.takeIf { it.isNotBlank() }
                    ?: if (userId.startsWith("mob_")) "mobile" else "email",
                syncedToAdmin = syncedToAdmin || (existing?.syncedToAdmin == true),
                lastActiveAt = System.currentTimeMillis()
            )
            if (idx >= 0) current[idx] = updated else current.add(updated)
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
        val clean = name.trim().take(40)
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

    suspend fun markIntroOnboardingCompleted(userId: String) {
        context.dataStore.edit { it[onboardingKey(userId)] = true }
    }

    suspend fun updateSubscriptionPlan(userId: String, plan: SubscriptionPlan) {
        context.dataStore.edit { it[subscriptionKey(userId)] = plan.id }
    }

    suspend fun saveLinkedDevices(userId: String, devices: List<LinkedDevice>) {
        context.dataStore.edit { it[linkedDevicesKey(userId)] = serializeLinkedDevices(devices.take(3)) }
    }

    suspend fun saveSafetyEvents(userId: String, events: List<SafetyEvent>) {
        context.dataStore.edit { it[safetyEventsKey(userId)] = serializeSafetyEvents(events) }
    }

    suspend fun updateParentalControl(userId: String, settings: ParentalControlSettings) {
        context.dataStore.edit {
            it[parentalKey(userId)] = JSONObject().apply {
                put("blockHighRiskLinks", settings.blockHighRiskLinks)
                put("apkInstallGuard", settings.apkInstallGuard)
                put("upiPinLockWarning", settings.upiPinLockWarning)
                put("kidSafeFilter", settings.kidSafeFilter)
            }.toString()
        }
    }

    suspend fun updateAccessibility(userId: String, settings: AccessibilitySettings) {
        context.dataStore.edit {
            it[accessibilityKey(userId)] = JSONObject().apply {
                put("fontScaleMultiplier", settings.fontScaleMultiplier.toDouble())
                put("highContrastBorders", settings.highContrastBorders)
                put("voiceAssistSummary", settings.voiceAssistSummary)
            }.toString()
        }
    }

    suspend fun updateAppLanguage(userId: String, language: AppLanguage) {
        context.dataStore.edit { it[languageKey(userId)] = language.code }
    }

    suspend fun updateNotificationPrefs(userId: String, notifPrefs: NotificationPreferences) {
        context.dataStore.edit {
            it[notificationPrefsKey(userId)] = JSONObject().apply {
                put("scanVerdictAlerts", notifPrefs.scanVerdictAlerts)
                put("highRiskPushAlerts", notifPrefs.highRiskPushAlerts)
                put("sendVerdictToSignedInContact", notifPrefs.sendVerdictToSignedInContact)
            }.toString()
        }
    }

    suspend fun appendVerdictReceipt(userId: String, receipt: VerdictNotificationReceipt) {
        context.dataStore.edit { prefs ->
            val current = parseVerdictReceipts(prefs[verdictReceiptsKey(userId)]).toMutableList()
            current.add(0, receipt)
            prefs[verdictReceiptsKey(userId)] = serializeVerdictReceipts(current.take(25))
        }
    }

    suspend fun clearNonEssentialCacheForUser(userId: String) {
        context.dataStore.edit { prefs ->
            prefs.remove(verdictReceiptsKey(userId))
        }
    }

    suspend fun updateSmsAlertConsent(userId: String, allowed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[smsConsentKey(userId)] = if (allowed) "true" else "false"
        }
    }

    suspend fun appendSmsAlertQueueItem(userId: String, item: com.example.model.SmsAlertQueueItem) {
        context.dataStore.edit { prefs ->
            val current = parseSmsQueue(prefs[smsQueueKey(userId)]).toMutableList()
            current.add(0, item)
            prefs[smsQueueKey(userId)] = serializeSmsQueue(current.take(40))
        }
    }

    suspend fun saveChatFolders(userId: String, folders: List<com.example.model.ChatFolderSession>) {
        context.dataStore.edit { prefs ->
            prefs[chatFoldersKey(userId)] = serializeChatFolders(folders.take(40))
        }
    }

    suspend fun updateWebsiteIngestUrlOverride(url: String) {
        context.dataStore.edit { prefs ->
            val trimmed = url.trim().trimEnd('/')
            if (trimmed.isEmpty()) {
                prefs.remove(Keys.WEBSITE_INGEST_URL_OVERRIDE)
            } else {
                prefs[Keys.WEBSITE_INGEST_URL_OVERRIDE] = trimmed
            }
        }
    }

    fun observeActiveMobileSession(): Flow<ActiveMobileSession?> =
        context.dataStore.data.map { prefs ->
            parseActiveMobileSession(prefs[Keys.ACTIVE_MOBILE_SESSION_JSON])
        }

    suspend fun saveActiveMobileSession(
        rawPhone: String,
        displayName: String = ""
    ): ActiveMobileSession {
        val normalizedPhone = normalizePhoneForOtp(rawPhone) ?: rawPhone.trim()
        val uid = userIdForVerifiedPhone(normalizedPhone)
        var resolvedSession = ActiveMobileSession(
            userId = uid,
            phoneNumber = normalizedPhone,
            displayName = displayName.trim()
        )
        context.dataStore.edit { prefs ->
            val accounts = parseAccounts(prefs[Keys.ACCOUNTS_CACHE_JSON])
            val existing = accounts.firstOrNull { it.userId == uid }
            val resolvedName = displayName.trim()
                .ifBlank { existing?.displayName.orEmpty() }
                .take(40)
            val resolvedEmail = existing?.email.orEmpty()
            resolvedSession = ActiveMobileSession(
                userId = uid,
                phoneNumber = normalizedPhone,
                displayName = resolvedName,
                optionalEmail = resolvedEmail
            )
            prefs[Keys.ACTIVE_MOBILE_SESSION_JSON] = JSONObject().apply {
                put("userId", uid)
                put("phoneNumber", normalizedPhone)
                put("displayName", resolvedName)
                put("optionalEmail", resolvedEmail)
            }.toString()
        }
        return resolvedSession
    }

    suspend fun updateOptionalEmailForActiveMobileSession(userId: String, cleanEmail: String) {
        context.dataStore.edit { prefs ->
            val currentSession = parseActiveMobileSession(prefs[Keys.ACTIVE_MOBILE_SESSION_JSON])
            if (currentSession != null && currentSession.userId == userId) {
                prefs[Keys.ACTIVE_MOBILE_SESSION_JSON] = JSONObject().apply {
                    put("userId", currentSession.userId)
                    put("phoneNumber", currentSession.phoneNumber)
                    put("displayName", currentSession.displayName)
                    put("optionalEmail", cleanEmail)
                }.toString()
            }
        }
    }

    suspend fun clearActiveMobileSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_MOBILE_SESSION_JSON)
        }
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
        private fun parseActiveMobileSession(json: String?): ActiveMobileSession? {
            if (json.isNullOrBlank()) return null
            return try {
                val obj = JSONObject(json)
                val userId = obj.optString("userId")
                val phone = obj.optString("phoneNumber")
                if (userId.isBlank() || phone.isBlank()) return null
                ActiveMobileSession(
                    userId = userId,
                    phoneNumber = phone,
                    displayName = obj.optString("displayName", "").trim(),
                    optionalEmail = obj.optString("optionalEmail", "")
                )
            } catch (_: Exception) {
                null
            }
        }

        private fun parseAccounts(json: String?): List<UserAccount> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    val uid = obj.optString("userId")
                    UserAccount(
                        userId = uid,
                        email = obj.optString("email"),
                        mobileNumber = obj.optString("mobileNumber"),
                        displayName = obj.optString("displayName"),
                        birthDate = obj.optString("birthDate", ""),
                        discoverySource = obj.optString("discoverySource", ""),
                        emailSkipped = obj.optBoolean("emailSkipped", false),
                        hasCompletedProfileRotation = obj.optBoolean("hasCompletedProfileRotation", false),
                        authProvider = obj.optString("authProvider", if (uid.startsWith("mob_")) "mobile" else "email"),
                        syncedToAdmin = obj.optBoolean("syncedToAdmin", false),
                        lastActiveAt = obj.optLong("lastActiveAt", 0L)
                    ).takeIf { it.userId.isNotBlank() && (it.email.isNotBlank() || it.mobileNumber.isNotBlank()) }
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
                        put("birthDate", acc.birthDate)
                        put("discoverySource", acc.discoverySource)
                        put("emailSkipped", acc.emailSkipped)
                        put("hasCompletedProfileRotation", acc.hasCompletedProfileRotation)
                        put("authProvider", acc.authProvider)
                        put("syncedToAdmin", acc.syncedToAdmin)
                        put("lastActiveAt", acc.lastActiveAt)
                    }
                )
            }
            return arr.toString()
        }

        private fun parseLinkedDevices(json: String?): List<LinkedDevice> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    LinkedDevice(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        sourceApp = obj.optString("sourceApp", "WhatsApp"),
                        linkedAtMillis = obj.optLong("linkedAtMillis", System.currentTimeMillis())
                    ).takeIf { it.id.isNotBlank() && it.name.isNotBlank() }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun serializeLinkedDevices(devices: List<LinkedDevice>): String {
            val arr = JSONArray()
            devices.forEach { d ->
                arr.put(
                    JSONObject().apply {
                        put("id", d.id)
                        put("name", d.name)
                        put("sourceApp", d.sourceApp)
                        put("linkedAtMillis", d.linkedAtMillis)
                    }
                )
            }
            return arr.toString()
        }

        private fun parseSafetyEvents(json: String?): List<SafetyEvent>? {
            if (json.isNullOrBlank()) return null
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    SafetyEvent(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        scheduleLabel = obj.optString("scheduleLabel"),
                        enabled = obj.optBoolean("enabled", true)
                    ).takeIf { it.id.isNotBlank() && it.title.isNotBlank() }
                }
            } catch (_: Exception) {
                null
            }
        }

        private fun serializeSafetyEvents(events: List<SafetyEvent>): String {
            val arr = JSONArray()
            events.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("title", e.title)
                        put("scheduleLabel", e.scheduleLabel)
                        put("enabled", e.enabled)
                    }
                )
            }
            return arr.toString()
        }

        private fun parseParental(json: String?): ParentalControlSettings {
            if (json.isNullOrBlank()) return ParentalControlSettings()
            return try {
                val obj = JSONObject(json)
                ParentalControlSettings(
                    blockHighRiskLinks = obj.optBoolean("blockHighRiskLinks", true),
                    apkInstallGuard = obj.optBoolean("apkInstallGuard", true),
                    upiPinLockWarning = obj.optBoolean("upiPinLockWarning", true),
                    kidSafeFilter = obj.optBoolean("kidSafeFilter", false)
                )
            } catch (_: Exception) {
                ParentalControlSettings()
            }
        }

        private fun parseAccessibility(json: String?): AccessibilitySettings {
            if (json.isNullOrBlank()) return AccessibilitySettings()
            return try {
                val obj = JSONObject(json)
                AccessibilitySettings(
                    fontScaleMultiplier = obj.optDouble("fontScaleMultiplier", 1.0).toFloat().coerceIn(0.95f, 1.35f),
                    highContrastBorders = obj.optBoolean("highContrastBorders", false),
                    voiceAssistSummary = obj.optBoolean("voiceAssistSummary", true)
                )
            } catch (_: Exception) {
                AccessibilitySettings()
            }
        }

        private fun parseNotifPrefs(json: String?): NotificationPreferences {
            if (json.isNullOrBlank()) return NotificationPreferences()
            return try {
                val obj = JSONObject(json)
                NotificationPreferences(
                    scanVerdictAlerts = obj.optBoolean("scanVerdictAlerts", true),
                    highRiskPushAlerts = obj.optBoolean("highRiskPushAlerts", true),
                    sendVerdictToSignedInContact = obj.optBoolean("sendVerdictToSignedInContact", true)
                )
            } catch (_: Exception) {
                NotificationPreferences()
            }
        }

        private fun parseVerdictReceipts(json: String?): List<VerdictNotificationReceipt> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    VerdictNotificationReceipt(
                        id = obj.optString("id"),
                        targetContact = obj.optString("targetContact"),
                        categoryLabel = obj.optString("categoryLabel"),
                        verdictLabel = obj.optString("verdictLabel"),
                        riskScore = obj.optInt("riskScore", 0),
                        summary = obj.optString("summary"),
                        deliveredViaBackend = obj.optBoolean("deliveredViaBackend", false),
                        timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis())
                    ).takeIf { it.id.isNotBlank() }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun serializeVerdictReceipts(list: List<VerdictNotificationReceipt>): String {
            val arr = JSONArray()
            list.forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("targetContact", r.targetContact)
                        put("categoryLabel", r.categoryLabel)
                        put("verdictLabel", r.verdictLabel)
                        put("riskScore", r.riskScore)
                        put("summary", r.summary)
                        put("deliveredViaBackend", r.deliveredViaBackend)
                        put("timestampMillis", r.timestampMillis)
                    }
                )
            }
            return arr.toString()
        }

        private fun parseSmsQueue(json: String?): List<com.example.model.SmsAlertQueueItem> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    com.example.model.SmsAlertQueueItem(
                        id = obj.optString("id"),
                        senderIdentity = obj.optString("senderIdentity", "ScamLens by Ritesh Technology"),
                        targetMobile = obj.optString("targetMobile"),
                        categoryLabel = obj.optString("categoryLabel"),
                        verdictLabel = obj.optString("verdictLabel"),
                        riskScore = obj.optInt("riskScore", 0),
                        summaryText = obj.optString("summaryText"),
                        dispatchStatus = obj.optString("dispatchStatus", "QUEUED_LOCAL"),
                        timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis())
                    ).takeIf { it.id.isNotBlank() }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun serializeSmsQueue(list: List<com.example.model.SmsAlertQueueItem>): String {
            val arr = JSONArray()
            list.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("senderIdentity", item.senderIdentity)
                        put("targetMobile", item.targetMobile)
                        put("categoryLabel", item.categoryLabel)
                        put("verdictLabel", item.verdictLabel)
                        put("riskScore", item.riskScore)
                        put("summaryText", item.summaryText)
                        put("dispatchStatus", item.dispatchStatus)
                        put("timestampMillis", item.timestampMillis)
                    }
                )
            }
            return arr.toString()
        }

        private fun parseChatFolders(json: String?): List<com.example.model.ChatFolderSession> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    val id = obj.optString("id")
                    if (id.isBlank()) return@mapNotNull null
                    val msgArr = obj.optJSONArray("messages") ?: JSONArray()
                    val msgs = (0 until msgArr.length()).mapNotNull { mIdx ->
                        val mObj = msgArr.optJSONObject(mIdx) ?: return@mapNotNull null
                        com.example.model.ChatMessage(
                            id = mObj.optString("id"),
                            isUser = mObj.optBoolean("isUser", false),
                            text = mObj.optString("text"),
                            isStreaming = false,
                            isRuleFallback = mObj.optBoolean("isRuleFallback", false),
                            isError = mObj.optBoolean("isError", false),
                            timestampMillis = mObj.optLong("timestampMillis", System.currentTimeMillis())
                        ).takeIf { it.id.isNotBlank() && it.text.isNotBlank() }
                    }
                    com.example.model.ChatFolderSession(
                        id = id,
                        title = obj.optString("title", "New ScamLens Chat"),
                        messages = msgs,
                        linkedScanSnippet = obj.optString("linkedScanSnippet", ""),
                        createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                        updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis())
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun serializeChatFolders(list: List<com.example.model.ChatFolderSession>): String {
            val arr = JSONArray()
            list.forEach { folder ->
                val msgArr = JSONArray()
                folder.messages.filter { !it.isStreaming && it.text.isNotBlank() }.takeLast(40).forEach { msg ->
                    msgArr.put(
                        JSONObject().apply {
                            put("id", msg.id)
                            put("isUser", msg.isUser)
                            put("text", msg.text.take(4000))
                            put("isRuleFallback", msg.isRuleFallback)
                            put("isError", msg.isError)
                            put("timestampMillis", msg.timestampMillis)
                        }
                    )
                }
                arr.put(
                    JSONObject().apply {
                        put("id", folder.id)
                        put("title", folder.title.take(80))
                        put("linkedScanSnippet", folder.linkedScanSnippet.take(120))
                        put("createdAtMillis", folder.createdAtMillis)
                        put("updatedAtMillis", folder.updatedAtMillis)
                        put("messages", msgArr)
                    }
                )
            }
            return arr.toString()
        }
    }
}
