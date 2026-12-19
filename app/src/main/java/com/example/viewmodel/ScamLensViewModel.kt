package com.example.viewmodel

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.ai.GeminiThreatService
import com.example.ai.ScamScopeGuard
import com.example.ai.ScopeDecision
import com.example.data.local.ScanHistoryRepository
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.remote.FirestoreUserRepository
import com.example.model.AccessibilitySettings
import com.example.model.AnalysisEngine
import com.example.model.AppLanguage
import com.example.model.AppUpdateConfig
import com.example.model.ChatFolderSession
import com.example.model.ChatMessage
import com.example.model.DailySafetyPoint
import com.example.model.HistoryFilter
import com.example.model.InputTab
import com.example.model.LinkedDevice
import com.example.model.LiveAlert
import com.example.model.MenuSection
import com.example.model.NotificationPreferences
import com.example.model.ParentalControlSettings
import com.example.model.QuickCheckTab
import com.example.model.SafetyEvent
import com.example.model.ScanCategory
import com.example.model.ScanResult
import com.example.model.SmsAlertQueueItem
import com.example.model.SubscriptionPlan
import com.example.model.VerdictLevel
import com.example.model.VerdictNotificationReceipt
import com.example.network.AdminBackendClient
import com.example.auth.PhoneValidationResult
import com.example.auth.validateMobileForOtp
import com.example.ui.screens.OnboardingRotationConfig
import com.example.ui.theme.ScamLensThemeId
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

data class WelcomeDispatchReceipt(
    val recipientTarget: String,
    val displayName: String,
    val message: String,
    val bioSignature: String = "by Ritesh Technology"
)

data class ScamLensUiState(
    val userPrefs: UserPreferences = UserPreferences(),
    val isProfileReady: Boolean = false,
    val onboardingRotationConfig: OnboardingRotationConfig? = null,
    val isOnboardingSubmitting: Boolean = false,
    val onboardingError: String? = null,
    val pendingEmailReminderBadge: Boolean = false,
    val welcomeDispatchReceipt: WelcomeDispatchReceipt? = null,
    val activeTab: Int = 0,
    val protectionScore: Int = 73,
    val scannerTab: InputTab = InputTab.TEXT,
    val scannerInput: String = "",
    val isScanning: Boolean = false,
    val latestScanResult: ScanResult? = null,
    val quickCheckTab: QuickCheckTab = QuickCheckTab.PHONE,
    val quickCheckInput: String = "",
    val isQuickChecking: Boolean = false,
    val messageGuardInput: String = "",
    val isMessageGuardLoading: Boolean = false,
    val messageGuardResult: ScanResult? = null,
    val scanHistory: List<ScanResult> = emptyList(),
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
    val weeklySafety: List<DailySafetyPoint> = defaultWeeklyPoints(),
    val liveAlerts: List<LiveAlert> = defaultLiveAlerts(),
    val activeAlertIndex: Int = 0,
    val homeChatInput: String = "",
    val isHomeChatSending: Boolean = false,
    val homeChatPrompt: String? = null,
    val homeChatReply: String? = null,
    val homeChatUsedFallback: Boolean = false,
    val isAssistantOpen: Boolean = false,
    val isQrScannerOpen: Boolean = false,
    val selectedHistoryDetail: ScanResult? = null,
    val assistantLockedScan: ScanResult? = null,
    val activeChatFolderId: String? = null,
    val activeChatFolderTitle: String = "New Chat",
    val isViewingArchivedChatFolder: Boolean = false,
    val chatMessages: List<ChatMessage> = defaultChatMessages(),
    val isAssistantTyping: Boolean = false,
    val availableUpdate: AppUpdateConfig? = null,
    val isCheckingUpdates: Boolean = false,
    val statusBannerMessage: String? = null,
    val isMenuOpen: Boolean = false,
    val activeMenuSection: MenuSection? = null,
    val isShareSheetOpen: Boolean = false,
    val showFirstTimeOnboarding: Boolean = false,
    val showSmsConsentPrompt: Boolean = false,
    val showWelcomeBackBanner: Boolean = false,
    val latestVerdictNotification: VerdictNotificationReceipt? = null,
    val websiteConnectionStatus: String? = null,
    val isTestingWebsiteConnection: Boolean = false
)

private fun defaultChatMessages(): List<ChatMessage> = listOf(
    ChatMessage(
        id = "welcome",
        isUser = false,
        text = "नमस्ते! मैं ScamLens technology AI हूँ (by Ritesh Technology)। संदिग्ध SMS, KYC कॉल, UPI, लिंक या ScamLens के किसी भी फ़ीचर की विस्तृत जानकारी लें — या कोई भी सामान्य प्रश्न सीधे पूछें!"
    )
)

private fun defaultWeeklyPoints(): List<DailySafetyPoint> = listOf(
    DailySafetyPoint("र", 2, 1),
    DailySafetyPoint("सो", 4, 2),
    DailySafetyPoint("मं", 3, 1),
    DailySafetyPoint("बु", 5, 2),
    DailySafetyPoint("गु", 3, 0),
    DailySafetyPoint("शु", 6, 3),
    DailySafetyPoint("श", 4, 1)
)

private fun defaultLiveAlerts(): List<LiveAlert> = listOf(
    LiveAlert(
        id = "alert_voice_spam",
        tag = "VOICE SCAM",
        title = "+91 70XX वॉइस-स्पैम — 'आपका कंप्यूटर वायरस से भर गया है'",
        detail = "फर्जी टेक-सपोर्ट कॉल करके AnyDesk / TeamViewer इंस्टॉल करवाने की कोशिश।",
        samplePayload = "+91 7099887766 — Call claiming your computer has a virus and asking to install AnyDesk support app immediately.",
        category = ScanCategory.PHONE,
        severityLabel = "HIGH RISK"
    ),
    LiveAlert(
        id = "alert_sbi_kyc",
        tag = "KYC PHISHING",
        title = "SBI KYC WhatsApp लिंक — 'खाता आज रात बंद होगा'",
        detail = "नकली .xyz लिंक पर PAN और OTP मांगने वाला फिशिंग अभियान सक्रिय है।",
        samplePayload = "Dear SBI Customer, Your YONO account will be BLOCKED today. Update KYC immediately via https://sbi-kyc-update-alert.xyz/verify or lose access.",
        category = ScanCategory.TEXT,
        severityLabel = "CRITICAL"
    ),
    LiveAlert(
        id = "alert_upi_collect",
        tag = "UPI TRAP",
        title = "UPI कैशबैक झांसा — '₹4,999 पाने के लिए PIN डालें'",
        detail = "OLX/Marketplace खरीदार बनकर कलेक्ट रिक्वेस्ट भेजकर पैसे काटे जा रहे हैं।",
        samplePayload = "upi://pay?pa=cashback-reward99@ybl&pn=Cashback%20Claim&am=4999&mode=02",
        category = ScanCategory.UPI,
        severityLabel = "HIGH RISK"
    ),
    LiveAlert(
        id = "alert_apk_challan",
        tag = "APK MALWARE",
        title = "RTO Traffic Challan.apk — व्हाट्सएप पर फर्जी फाइल",
        detail = "ट्रैफिक चालान या शादी के कार्ड के नाम पर खतरनाक APK भेजी जा रही है।",
        samplePayload = "RTO_eChallan_Notice_2026.pdf.apk",
        category = ScanCategory.FILE,
        severityLabel = "MALWARE"
    )
)

@OptIn(ExperimentalCoroutinesApi::class)
class ScamLensViewModel(
    private val currentUserId: String,
    private val verifiedEmail: String,
    private val verifiedDisplayName: String,
    private val verifiedPhone: String,
    private val historyRepo: ScanHistoryRepository,
    private val prefsRepo: UserPreferencesRepository,
    private val firestoreRepo: FirestoreUserRepository,
    private val aiService: GeminiThreatService,
    private val adminClient: AdminBackendClient
) : ViewModel() {

    private val _state = MutableStateFlow(ScamLensUiState())

    private val userPrefsFlow = prefsRepo.observePreferencesForUser(
        userId = currentUserId,
        verifiedEmail = verifiedEmail,
        fallbackDisplayName = verifiedDisplayName,
        verifiedPhone = verifiedPhone
    )

    private val localScansFlow = historyRepo.observeScansForUser(currentUserId)

    private val remoteScansFlow = firestoreRepo.observeUserScans(currentUserId)
        .map { cloudScans ->
            historyRepo.reconcileCloudScans(currentUserId, cloudScans)
            cloudScans
        }
        .catch { error ->
            val firestoreErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreErr == null && error is CancellationException) throw error
            emit(emptyList())
        }

    val uiState: StateFlow<ScamLensUiState> = combine(
        _state,
        userPrefsFlow,
        localScansFlow,
        remoteScansFlow
    ) { state, prefs, localScans, _ ->
        val score = computeProtectionScore(localScans)
        val weekly = computeWeeklyActivity(localScans)
        state.copy(
            userPrefs = prefs,
            scanHistory = localScans,
            protectionScore = score,
            weeklySafety = weekly
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ScamLensUiState()
    )

    private var hasSyncedLoginEvent = false
    private var hasDispatchedWelcomeThisSession = false
    private var lastAssistantUserQuery: String? = null

    init {
        bootstrapUserProfile()
    }

    private fun syncSanitizedLoginEventOnce(overrideUrl: String = uiState.value.userPrefs.websiteIngestUrlOverride) {
        if (hasSyncedLoginEvent) return
        hasSyncedLoginEvent = true
        val authMethod = if (currentUserId.startsWith("mob_")) "mobile_otp" else "google_email"
        viewModelScope.launch {
            val res = adminClient.sendSanitizedLoginEvent(
                userId = currentUserId,
                authMethod = authMethod,
                overrideUrl = overrideUrl
            )
            res.onFailure { err ->
                if (overrideUrl.isBlank()) {
                    _state.update {
                        it.copy(
                            websiteConnectionStatus = err.message ?: "नया Website HTTPS URL सेट करना बाकी है"
                        )
                    }
                }
            }
        }
    }

    private fun enterPostOnboardingFlow(
        prefs: UserPreferences,
        email: String,
        mobile: String,
        displayName: String,
        emailReminder: Boolean
    ) {
        val needsIntro = !prefs.hasCompletedIntroOnboarding
        val needsSmsConsent = prefs.smsAlertConsent == null

        _state.update {
            it.copy(
                isProfileReady = true,
                onboardingRotationConfig = null,
                pendingEmailReminderBadge = emailReminder,
                showFirstTimeOnboarding = needsIntro,
                showSmsConsentPrompt = !needsIntro && needsSmsConsent,
                showWelcomeBackBanner = !needsIntro && !needsSmsConsent
            )
        }

        if (!needsIntro && !needsSmsConsent && !hasDispatchedWelcomeThisSession) {
            hasDispatchedWelcomeThisSession = true
            triggerWelcomeDispatch(
                email = email,
                mobile = mobile,
                displayName = displayName,
                discoveryNote = null
            )
        }
        syncSanitizedLoginEventOnce(prefs.websiteIngestUrlOverride)
        if (email.isNotBlank() && mobile.isNotBlank() && prefs.activeUser?.syncedToAdmin == false) {
            retryPendingAdminSync(silent = true)
        }
        checkForAppUpdates(silent = true)
    }

    private fun bootstrapUserProfile() {
        viewModelScope.launch {
            val remoteProfile = firestoreRepo.getUserProfile(currentUserId).getOrNull()
            val cachedPrefs = userPrefsFlow.first()
            val cachedAccount = cachedPrefs.activeUser

            val isMobileFlow = currentUserId.startsWith("mob_") ||
                (remoteProfile?.authProvider ?: cachedAccount?.authProvider) == "mobile"

            val resolvedEmail = verifiedEmail
                .ifBlank { remoteProfile?.email.orEmpty() }
                .ifBlank { cachedAccount?.email.orEmpty() }
            val resolvedMobile = (remoteProfile?.mobileNumber?.ifBlank { null }
                ?: cachedAccount?.mobileNumber?.ifBlank { null }
                ?: verifiedPhone)
            val resolvedName = (remoteProfile?.displayName?.ifBlank { null }
                ?: cachedAccount?.displayName?.ifBlank { null }
                ?: verifiedDisplayName)
                .trim()
            val resolvedBirthDate = remoteProfile?.birthDate?.ifBlank { null }
                ?: cachedAccount?.birthDate.orEmpty()
            val resolvedDiscovery = remoteProfile?.discoverySource?.ifBlank { null }
                ?: cachedAccount?.discoverySource.orEmpty()
            val resolvedEmailSkipped = remoteProfile?.emailSkipped ?: cachedAccount?.emailSkipped ?: false
            val completedRotation = (remoteProfile?.hasCompletedProfileRotation == true) ||
                (cachedAccount?.hasCompletedProfileRotation == true)
            val syncedFlag = (remoteProfile?.syncedToAdmin == true) || (cachedAccount?.syncedToAdmin == true)

            if (remoteProfile != null) {
                prefsRepo.saveVerifiedAccount(
                    userId = currentUserId,
                    email = resolvedEmail,
                    mobileNumber = resolvedMobile,
                    displayName = resolvedName,
                    syncedToAdmin = syncedFlag,
                    birthDate = resolvedBirthDate,
                    discoverySource = resolvedDiscovery,
                    emailSkipped = resolvedEmailSkipped,
                    hasCompletedProfileRotation = completedRotation,
                    authProvider = if (isMobileFlow) "mobile" else "email"
                )
                prefsRepo.updateTheme(currentUserId, ScamLensThemeId.fromId(remoteProfile.themeId))
                prefsRepo.updateAutoScanOnPaste(currentUserId, remoteProfile.autoScanOnPaste)
            }

            val latestPrefs = userPrefsFlow.first()
            val hasCoreProfile = completedRotation &&
                resolvedName.isNotBlank() &&
                resolvedBirthDate.isNotBlank() &&
                resolvedDiscovery.isNotBlank() &&
                (isMobileFlow || resolvedMobile.isNotBlank())

            if (!hasCoreProfile) {
                _state.update {
                    it.copy(
                        isProfileReady = true,
                        showFirstTimeOnboarding = false,
                        showSmsConsentPrompt = false,
                        showWelcomeBackBanner = false,
                        onboardingRotationConfig = OnboardingRotationConfig(
                            isMobilePrimaryFlow = isMobileFlow,
                            resumeEmailOnly = false,
                            initialName = resolvedName,
                            initialBirthDate = resolvedBirthDate,
                            initialDiscovery = resolvedDiscovery,
                            initialMobile = resolvedMobile,
                            initialEmail = resolvedEmail
                        )
                    )
                }
                return@launch
            }

            if (isMobileFlow && resolvedEmail.isBlank()) {
                // Returning mobile user skipped Email previously: show Email step again on start/resume (Skip allowed)
                _state.update {
                    it.copy(
                        isProfileReady = true,
                        pendingEmailReminderBadge = true,
                        showFirstTimeOnboarding = false,
                        showSmsConsentPrompt = false,
                        showWelcomeBackBanner = false,
                        onboardingRotationConfig = OnboardingRotationConfig(
                            isMobilePrimaryFlow = true,
                            resumeEmailOnly = true,
                            initialName = resolvedName,
                            initialBirthDate = resolvedBirthDate,
                            initialDiscovery = resolvedDiscovery,
                            initialMobile = resolvedMobile,
                            initialEmail = ""
                        )
                    )
                }
                return@launch
            }

            enterPostOnboardingFlow(
                prefs = latestPrefs,
                email = resolvedEmail,
                mobile = resolvedMobile,
                displayName = resolvedName,
                emailReminder = isMobileFlow && resolvedEmail.isBlank()
            )
        }
    }

    fun completeOnboardingRotation(
        displayName: String,
        birthDate: String,
        discoverySource: String,
        mobileNumber: String,
        email: String,
        emailSkipped: Boolean
    ) {
        val currentConfig = _state.value.onboardingRotationConfig
        val isMobileFlow = currentConfig?.isMobilePrimaryFlow ?: currentUserId.startsWith("mob_")
        val activeEmail = if (isMobileFlow) {
            email.trim().lowercase()
        } else {
            verifiedEmail.ifBlank { uiState.value.userPrefs.activeUser?.email.orEmpty() }.ifBlank { email.trim().lowercase() }
        }
        val activeMobile = if (isMobileFlow) {
            verifiedPhone.ifBlank { uiState.value.userPrefs.activeUser?.mobileNumber.orEmpty() }.ifBlank { mobileNumber.trim() }
        } else {
            when (val res = validateMobileForOtp(mobileNumber)) {
                is PhoneValidationResult.Valid -> res.normalizedE164
                is PhoneValidationResult.Rejected -> {
                    _state.update { it.copy(onboardingError = res.reason) }
                    return
                }
            }
        }
        val cleanName = displayName.trim().ifBlank { currentConfig?.initialName.orEmpty() }.take(40)
        val cleanBirth = birthDate.trim().ifBlank { currentConfig?.initialBirthDate.orEmpty() }
        val cleanDiscovery = discoverySource.trim().ifBlank { currentConfig?.initialDiscovery.orEmpty() }

        viewModelScope.launch {
            _state.update { it.copy(isOnboardingSubmitting = true, onboardingError = null) }
            val currentPrefs = uiState.value.userPrefs

            val synced = if (activeEmail.isNotBlank() && activeMobile.isNotBlank()) {
                adminClient.syncUserContactOnly(
                    baseUrl = currentPrefs.adminApiBaseUrl,
                    email = activeEmail,
                    mobileNumber = activeMobile
                ).isSuccess
            } else {
                false
            }

            prefsRepo.saveVerifiedAccount(
                userId = currentUserId,
                email = activeEmail,
                mobileNumber = activeMobile,
                displayName = cleanName,
                syncedToAdmin = synced,
                birthDate = cleanBirth,
                discoverySource = cleanDiscovery,
                emailSkipped = emailSkipped || (isMobileFlow && activeEmail.isBlank()),
                hasCompletedProfileRotation = true,
                authProvider = if (isMobileFlow) "mobile" else "email"
            )
            if (isMobileFlow && activeEmail.isNotBlank()) {
                prefsRepo.updateOptionalEmailForActiveMobileSession(currentUserId, activeEmail)
            }

            firestoreRepo.upsertUserProfile(
                userId = currentUserId,
                email = activeEmail,
                mobileNumber = activeMobile,
                displayName = cleanName,
                themeId = currentPrefs.themeId.id,
                autoScanOnPaste = currentPrefs.autoScanOnPaste,
                syncedToAdmin = synced,
                birthDate = cleanBirth,
                discoverySource = cleanDiscovery,
                emailSkipped = emailSkipped || (isMobileFlow && activeEmail.isBlank()),
                hasCompletedProfileRotation = true,
                authProvider = if (isMobileFlow) "mobile" else "email"
            )

            _state.update { it.copy(isOnboardingSubmitting = false, onboardingError = null) }
            val updatedPrefs = userPrefsFlow.first()
            enterPostOnboardingFlow(
                prefs = updatedPrefs,
                email = activeEmail,
                mobile = activeMobile,
                displayName = cleanName,
                emailReminder = isMobileFlow && activeEmail.isBlank()
            )
        }
    }

    fun updateOptionalEmail(rawEmail: String) {
        val cleanEmail = rawEmail.trim().lowercase()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            showBanner("कृपया सही Email ID दर्ज करें (उदा. name@gmail.com)")
            return
        }

        val currentPrefs = uiState.value.userPrefs
        val activeMobile = verifiedPhone.ifBlank { currentPrefs.activeUser?.mobileNumber.orEmpty() }
        val activeName = currentPrefs.userName.trim()

        viewModelScope.launch {
            val synced = if (activeMobile.isNotBlank()) {
                adminClient.syncUserContactOnly(
                    baseUrl = currentPrefs.adminApiBaseUrl,
                    email = cleanEmail,
                    mobileNumber = activeMobile
                ).isSuccess
            } else {
                false
            }

            prefsRepo.saveVerifiedAccount(
                userId = currentUserId,
                email = cleanEmail,
                mobileNumber = activeMobile,
                displayName = activeName,
                syncedToAdmin = synced,
                emailSkipped = false,
                hasCompletedProfileRotation = currentPrefs.activeUser?.hasCompletedProfileRotation ?: true
            )
            prefsRepo.updateOptionalEmailForActiveMobileSession(currentUserId, cleanEmail)

            if (activeMobile.isNotBlank()) {
                firestoreRepo.upsertUserProfile(
                    userId = currentUserId,
                    email = cleanEmail,
                    mobileNumber = activeMobile,
                    displayName = activeName,
                    themeId = currentPrefs.themeId.id,
                    autoScanOnPaste = currentPrefs.autoScanOnPaste,
                    syncedToAdmin = synced,
                    birthDate = currentPrefs.activeUser?.birthDate.orEmpty(),
                    discoverySource = currentPrefs.activeUser?.discoverySource.orEmpty(),
                    emailSkipped = false,
                    hasCompletedProfileRotation = currentPrefs.activeUser?.hasCompletedProfileRotation ?: true,
                    authProvider = currentPrefs.activeUser?.authProvider ?: "mobile"
                )
            }
            _state.update { it.copy(pendingEmailReminderBadge = false) }
            showBanner("Email ID सुरक्षित रूप से सेव हो गई")
        }
    }

    private fun triggerWelcomeDispatch(
        email: String,
        mobile: String,
        displayName: String,
        discoveryNote: String?
    ) {
        val recipient = listOf(mobile, email).filter { it.isNotBlank() }.joinToString(" • ")
        val salutation = if (displayName.isNotBlank()) "नमस्ते $displayName!" else "नमस्ते!"
        val message = buildString {
            append("$salutation आपने अपने नंबर/ID ($recipient) से ScamLens में साइन इन किया है। आपकी डिजिटल सुरक्षा के लिए धन्यवाद!")
            if (!discoveryNote.isNullOrBlank()) {
                append("\n\n$discoveryNote")
            }
        }
        val assistantMsg = ChatMessage(
            id = "welcome_$currentUserId",
            isUser = false,
            text = "$message\n\n— by Ritesh Technology"
        )
        _state.update { state ->
            val prior = state.chatMessages.filterNot {
                it.id == "welcome" || it.id == "welcome_$currentUserId"
            }
            state.copy(
                welcomeDispatchReceipt = WelcomeDispatchReceipt(
                    recipientTarget = recipient,
                    displayName = displayName,
                    message = message,
                    bioSignature = "by Ritesh Technology"
                ),
                chatMessages = listOf(assistantMsg) + prior,
                statusBannerMessage = discoveryNote ?: "ScamLens में स्वागत है! ($recipient) — धन्यवाद!"
            )
        }
    }

    fun dismissWelcomeReceipt() {
        _state.update { it.copy(welcomeDispatchReceipt = null) }
    }

    fun clearOnboardingError() {
        _state.update { it.copy(onboardingError = null) }
    }

    fun retryPendingAdminSync(silent: Boolean = false) {
        val active = uiState.value.userPrefs.activeUser ?: return
        if (active.mobileNumber.isBlank() || active.email.isBlank()) return

        viewModelScope.launch {
            val res = adminClient.syncUserContactOnly(
                baseUrl = uiState.value.userPrefs.adminApiBaseUrl,
                email = active.email,
                mobileNumber = active.mobileNumber
            )
            if (res.isSuccess) {
                prefsRepo.markAccountSynced(currentUserId)
                firestoreRepo.updateSyncedToAdmin(currentUserId, true)
                if (!silent) {
                    showBanner("प्रोफ़ाइल सफलतापूर्वक सिंक हो गई")
                }
            } else if (!silent) {
                showBanner("सर्वर अभी उपलब्ध नहीं है — कृपया कुछ देर बाद पुनः प्रयास करें")
            }
        }
    }

    fun checkForAppUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _state.update { it.copy(isCheckingUpdates = true) }
            }
            val res = adminClient.fetchAppConfig(uiState.value.userPrefs.adminApiBaseUrl)
            res.onSuccess { config ->
                val isNewer = config.latestVersionCode > BuildConfig.VERSION_CODE
                _state.update {
                    it.copy(
                        isCheckingUpdates = false,
                        availableUpdate = if (isNewer) config else null,
                        statusBannerMessage = if (!silent) {
                            if (isNewer) "नया अपडेट v${config.latestVersionName} उपलब्ध है!"
                            else "आपका ऐप पहले से नवीनतम वर्ज़न (v${BuildConfig.VERSION_NAME}) पर है"
                        } else {
                            it.statusBannerMessage
                        }
                    )
                }
            }.onFailure {
                _state.update {
                    it.copy(
                        isCheckingUpdates = false,
                        statusBannerMessage = if (!silent) {
                            "अपडेट की जांच अभी पूरी नहीं हो सकी"
                        } else {
                            it.statusBannerMessage
                        }
                    )
                }
            }
        }
    }

    fun dismissOptionalUpdate() {
        val current = _state.value.availableUpdate
        if (current != null && !current.forceUpdate) {
            _state.update { it.copy(availableUpdate = null) }
        }
    }

    fun selectTab(index: Int) {
        _state.update { it.copy(activeTab = index.coerceIn(0, 2)) }
    }

    fun selectScannerTab(tab: InputTab) {
        _state.update { it.copy(scannerTab = tab) }
    }

    fun updateScannerInput(text: String) {
        _state.update { it.copy(scannerInput = text) }
    }

    fun applySamplePayload(tab: InputTab, sample: String, autoScan: Boolean = true) {
        _state.update { it.copy(scannerTab = tab, scannerInput = sample, activeTab = 1) }
        if (autoScan) {
            runMainScan()
        }
    }

    fun pasteAndMaybeScan(clipboardText: String) {
        val trimmed = clipboardText.trim()
        if (trimmed.isBlank()) {
            showBanner("क्लिपबोर्ड खाली है — कोई टेक्स्ट कॉपी करें")
            return
        }
        val detectedTab = when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("www.", ignoreCase = true) -> InputTab.LINK
            trimmed.endsWith(".apk", ignoreCase = true) ||
                trimmed.endsWith(".exe", ignoreCase = true) -> InputTab.FILE
            else -> InputTab.TEXT
        }
        _state.update { it.copy(scannerTab = detectedTab, scannerInput = trimmed) }
        if (uiState.value.userPrefs.autoScanOnPaste) {
            runMainScan()
        } else {
            showBanner("पेस्ट हो गया — Check for Scam दबाएं")
        }
    }

    fun runMainScan() {
        val current = _state.value
        val payload = current.scannerInput.trim()
        if (payload.isBlank()) {
            showBanner("कृपया जांचने के लिए कोई संदेश, लिंक या फाइल नाम डालें")
            return
        }
        val category = when (current.scannerTab) {
            InputTab.TEXT -> ScanCategory.TEXT
            InputTab.LINK -> ScanCategory.LINK
            InputTab.FILE -> ScanCategory.FILE
        }
        performScan(payload, category)
    }

    fun selectQuickCheckTab(tab: QuickCheckTab) {
        _state.update { it.copy(quickCheckTab = tab, quickCheckInput = "") }
    }

    fun updateQuickCheckInput(value: String) {
        _state.update { it.copy(quickCheckInput = value) }
    }

    fun runQuickNumberOrUpiCheck() {
        val current = _state.value
        val payload = current.quickCheckInput.trim()
        if (payload.isBlank()) {
            showBanner(
                if (current.quickCheckTab == QuickCheckTab.PHONE)
                    "कृपया फोन नंबर दर्ज करें"
                else
                    "कृपया UPI आईडी दर्ज करें"
            )
            return
        }
        val category = if (current.quickCheckTab == QuickCheckTab.PHONE) {
            ScanCategory.PHONE
        } else {
            ScanCategory.UPI
        }
        viewModelScope.launch {
            val scopeCheck = ScamScopeGuard.evaluateScannerInput(payload, category)
            if (scopeCheck is ScopeDecision.LocalResponse) {
                val blockedResult = ScanResult(
                    userId = currentUserId,
                    snippet = payload.take(96),
                    fullInput = payload,
                    category = category,
                    riskScore = 0,
                    verdict = VerdictLevel.SAFE,
                    summary = scopeCheck.message,
                    redFlags = listOf("Verified local security response"),
                    sourceInsight = "Local Scope Guard",
                    aiAdviceHindi = scopeCheck.message,
                    safeReplyHindi = scopeCheck.message,
                    engine = AnalysisEngine.RULE_FALLBACK,
                    fallbackReason = null
                )
                _state.update {
                    it.copy(
                        isQuickChecking = false,
                        isScanning = false,
                        activeTab = 1,
                        latestScanResult = blockedResult,
                        statusBannerMessage = null
                    )
                }
                return@launch
            }

            _state.update { it.copy(isQuickChecking = true, isScanning = true, activeTab = 1) }
            val prefsSnapshot = uiState.value.userPrefs
            val result = aiService.analyzeThreat(
                input = payload,
                category = category,
                customApiKey = prefsSnapshot.customGeminiApiKey,
                backupApiKey = prefsSnapshot.backupGeminiApiKey,
                preferredLanguageLabel = prefsSnapshot.appLanguage.englishLabel
            )
            val saved = persistScan(result)
            _state.update {
                it.copy(
                    isQuickChecking = false,
                    isScanning = false,
                    latestScanResult = saved
                )
            }
            dispatchScanVerdictNotification(saved)
        }
    }

    fun inspectQrPayload(payload: String) {
        val clean = payload.trim()
        if (clean.isBlank()) return
        _state.update {
            it.copy(
                isQrScannerOpen = false,
                activeTab = 1,
                scannerTab = if (clean.startsWith("http", ignoreCase = true)) InputTab.LINK else InputTab.TEXT,
                scannerInput = clean
            )
        }
        performScan(clean, ScanCategory.QR)
    }

    fun inspectLiveAlert(alert: LiveAlert) {
        val tab = when (alert.category) {
            ScanCategory.LINK -> InputTab.LINK
            ScanCategory.FILE -> InputTab.FILE
            else -> InputTab.TEXT
        }
        _state.update {
            it.copy(
                activeTab = 1,
                scannerTab = tab,
                scannerInput = alert.samplePayload
            )
        }
        performScan(alert.samplePayload, alert.category)
    }

    fun cycleLiveAlert() {
        _state.update { state ->
            val next = (state.activeAlertIndex + 1) % state.liveAlerts.size
            state.copy(activeAlertIndex = next)
        }
    }

    private fun performScan(payload: String, category: ScanCategory) {
        viewModelScope.launch {
            val scopeCheck = ScamScopeGuard.evaluateScannerInput(payload, category)
            if (scopeCheck is ScopeDecision.LocalResponse) {
                val blockedResult = ScanResult(
                    userId = currentUserId,
                    snippet = payload.replace('\n', ' ').take(96),
                    fullInput = payload,
                    category = category,
                    riskScore = 0,
                    verdict = VerdictLevel.SAFE,
                    summary = scopeCheck.message,
                    redFlags = listOf("Verified local security response"),
                    sourceInsight = "Local Scope Guard",
                    aiAdviceHindi = scopeCheck.message,
                    safeReplyHindi = scopeCheck.message,
                    engine = AnalysisEngine.RULE_FALLBACK,
                    fallbackReason = null
                )
                _state.update {
                    it.copy(
                        isScanning = false,
                        latestScanResult = blockedResult,
                        statusBannerMessage = null
                    )
                }
                return@launch
            }

            _state.update { it.copy(isScanning = true) }
            val prefsSnapshot = uiState.value.userPrefs
            val result = aiService.analyzeThreat(
                input = payload,
                category = category,
                customApiKey = prefsSnapshot.customGeminiApiKey,
                backupApiKey = prefsSnapshot.backupGeminiApiKey,
                preferredLanguageLabel = prefsSnapshot.appLanguage.englishLabel
            )
            val saved = persistScan(result)
            _state.update {
                it.copy(
                    isScanning = false,
                    latestScanResult = saved
                )
            }
            dispatchScanVerdictNotification(saved)
        }
    }

    private suspend fun persistScan(result: ScanResult): ScanResult {
        val cloudId = "scn_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val tagged = result.copy(cloudDocId = cloudId, userId = currentUserId)
        val localId = historyRepo.saveScanForUser(currentUserId, tagged)
        firestoreRepo.saveScan(currentUserId, cloudId, tagged)
        return tagged.copy(id = localId)
    }

    fun updateMessageGuardInput(text: String) {
        _state.update { it.copy(messageGuardInput = text) }
    }

    fun runMessageGuardCheck(pastedText: String? = null) {
        val target = (pastedText ?: _state.value.messageGuardInput).trim()
        if (target.isBlank()) {
            showBanner("Message Guard में चेक करने के लिए संदेश पेस्ट करें")
            return
        }
        viewModelScope.launch {
            val scopeCheck = ScamScopeGuard.evaluateScannerInput(target, ScanCategory.TEXT)
            if (scopeCheck is ScopeDecision.LocalResponse) {
                val blockedResult = ScanResult(
                    userId = currentUserId,
                    snippet = target.replace('\n', ' ').take(96),
                    fullInput = target,
                    category = ScanCategory.TEXT,
                    riskScore = 0,
                    verdict = VerdictLevel.SAFE,
                    summary = scopeCheck.message,
                    redFlags = listOf("Verified local security response"),
                    sourceInsight = "Local Scope Guard",
                    aiAdviceHindi = scopeCheck.message,
                    safeReplyHindi = scopeCheck.message,
                    engine = AnalysisEngine.RULE_FALLBACK,
                    fallbackReason = null
                )
                _state.update {
                    it.copy(
                        messageGuardInput = target,
                        isMessageGuardLoading = false,
                        messageGuardResult = blockedResult,
                        statusBannerMessage = null
                    )
                }
                return@launch
            }

            _state.update { it.copy(messageGuardInput = target, isMessageGuardLoading = true) }
            val prefsSnapshot = uiState.value.userPrefs
            val result = aiService.analyzeThreat(
                input = target,
                category = ScanCategory.TEXT,
                customApiKey = prefsSnapshot.customGeminiApiKey,
                backupApiKey = prefsSnapshot.backupGeminiApiKey,
                preferredLanguageLabel = prefsSnapshot.appLanguage.englishLabel
            )
            val saved = persistScan(result)
            _state.update {
                it.copy(
                    isMessageGuardLoading = false,
                    messageGuardResult = saved
                )
            }
            dispatchScanVerdictNotification(saved)
        }
    }

    // Home Bottom AI Typing Pad
    fun updateHomeChatInput(text: String) {
        _state.update { it.copy(homeChatInput = text) }
    }

    fun dismissHomeChatReply() {
        _state.update {
            it.copy(
                homeChatPrompt = null,
                homeChatReply = null,
                homeChatUsedFallback = false
            )
        }
    }

    fun submitHomeChatQuery() {
        val clean = _state.value.homeChatInput.trim()
        if (clean.isBlank() || _state.value.isHomeChatSending) return

        val scopeDecision = ScamScopeGuard.evaluateAssistantInput(clean, activeScanContext = null)
        if (scopeDecision is ScopeDecision.LocalResponse) {
            val userMsg = ChatMessage(id = UUID.randomUUID().toString(), isUser = true, text = clean)
            val replyMsg = ChatMessage(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = scopeDecision.message,
                isStreaming = false
            )
            _state.update {
                it.copy(
                    homeChatInput = "",
                    isHomeChatSending = false,
                    homeChatPrompt = clean,
                    homeChatReply = scopeDecision.message,
                    homeChatUsedFallback = false,
                    chatMessages = it.chatMessages + userMsg + replyMsg
                )
            }
            return
        }

        val userMsg = ChatMessage(id = UUID.randomUUID().toString(), isUser = true, text = clean)
        val botId = UUID.randomUUID().toString()
        val placeholder = ChatMessage(id = botId, isUser = false, text = "", isStreaming = true)
        val priorHistory = _state.value.chatMessages

        _state.update {
            it.copy(
                homeChatInput = "",
                isHomeChatSending = true,
                homeChatPrompt = clean,
                homeChatReply = "",
                homeChatUsedFallback = false,
                chatMessages = it.chatMessages + userMsg + placeholder
            )
        }

        viewModelScope.launch {
            val prefsSnapshot = uiState.value.userPrefs
            val outcome = aiService.streamAssistantReply(
                historyMessages = priorHistory,
                userMessage = clean,
                customApiKey = prefsSnapshot.customGeminiApiKey,
                backupApiKey = prefsSnapshot.backupGeminiApiKey,
                activeScanContext = null,
                preferredLanguageLabel = prefsSnapshot.appLanguage.englishLabel
            ) { partial ->
                _state.update { state ->
                    state.copy(
                        homeChatReply = partial,
                        chatMessages = state.chatMessages.map { msg ->
                            if (msg.id == botId) msg.copy(text = partial, isStreaming = true) else msg
                        }
                    )
                }
            }
            _state.update { state ->
                state.copy(
                    isHomeChatSending = false,
                    homeChatReply = outcome.text,
                    homeChatUsedFallback = outcome.usedRuleFallback,
                    chatMessages = state.chatMessages.map { msg ->
                        if (msg.id == botId) {
                            msg.copy(
                                text = outcome.text,
                                isStreaming = false,
                                isRuleFallback = outcome.usedRuleFallback
                            )
                        } else {
                            msg
                        }
                    }
                )
            }
        }
    }

    private fun persistActiveChatFolder(
        folderId: String?,
        title: String,
        messages: List<ChatMessage>,
        lockedScan: ScanResult?
    ) {
        if (folderId.isNullOrBlank()) return
        val hasUserMessage = messages.any { it.isUser && it.text.isNotBlank() }
        if (!hasUserMessage) return
        val resolvedTitle = title.takeIf { it.isNotBlank() && it != "New Chat" }
            ?: messages.firstOrNull { it.isUser }?.text?.trim()?.take(36)
            ?: "ScamLens Chat"
        val now = System.currentTimeMillis()
        val session = ChatFolderSession(
            id = folderId,
            title = resolvedTitle,
            messages = messages.filter { !it.isStreaming && it.text.isNotBlank() },
            linkedScanSnippet = lockedScan?.snippet.orEmpty(),
            createdAtMillis = uiState.value.userPrefs.chatFolders.firstOrNull { it.id == folderId }?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        viewModelScope.launch {
            val existing = uiState.value.userPrefs.chatFolders.filterNot { it.id == folderId }
            prefsRepo.saveChatFolders(currentUserId, listOf(session) + existing)
        }
    }

    fun openAssistant(initialPrompt: String? = null) {
        val newFolderId = "fld_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val freshTitle = if (!initialPrompt.isNullOrBlank()) initialPrompt.trim().take(36) else "New Chat"
        lastAssistantUserQuery = null
        _state.update {
            it.copy(
                isAssistantOpen = true,
                assistantLockedScan = null,
                activeChatFolderId = newFolderId,
                activeChatFolderTitle = freshTitle,
                isViewingArchivedChatFolder = false,
                chatMessages = defaultChatMessages(),
                isAssistantTyping = false
            )
        }
        if (!initialPrompt.isNullOrBlank()) {
            sendAssistantMessage(initialPrompt)
        }
    }

    fun openAssistantForScan(scan: ScanResult) {
        val newFolderId = "fld_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val title = "${scan.category.badgeLabel.uppercase()}: ${scan.snippet.take(24)}"
        lastAssistantUserQuery = null
        _state.update {
            it.copy(
                isAssistantOpen = true,
                assistantLockedScan = scan,
                activeChatFolderId = newFolderId,
                activeChatFolderTitle = title,
                isViewingArchivedChatFolder = false,
                chatMessages = defaultChatMessages(),
                isAssistantTyping = false
            )
        }
        val prompt = "इस स्कैन किए गए ${scan.category.badgeLabel} (${scan.snippet}) की scam/cyber-safety जांच सरल हिंदी में समझाएं — Risk: ${scan.riskScore}/100"
        sendAssistantMessage(prompt)
    }

    fun openSavedChatFolder(folder: ChatFolderSession) {
        _state.update {
            it.copy(
                isMenuOpen = false,
                activeMenuSection = null,
                isAssistantOpen = true,
                assistantLockedScan = null,
                activeChatFolderId = folder.id,
                activeChatFolderTitle = folder.title,
                isViewingArchivedChatFolder = true,
                chatMessages = folder.messages.ifEmpty { defaultChatMessages() },
                isAssistantTyping = false
            )
        }
    }

    fun deleteChatFolder(folderId: String) {
        viewModelScope.launch {
            val remaining = uiState.value.userPrefs.chatFolders.filterNot { it.id == folderId }
            prefsRepo.saveChatFolders(currentUserId, remaining)
            showBanner("चैट फ़ोल्डर हटाया गया")
        }
    }

    fun clearAssistantScanFocus() {
        _state.update { it.copy(assistantLockedScan = null) }
    }

    fun closeAssistant() {
        val snapshot = _state.value
        if (!snapshot.isViewingArchivedChatFolder) {
            persistActiveChatFolder(
                folderId = snapshot.activeChatFolderId,
                title = snapshot.activeChatFolderTitle,
                messages = snapshot.chatMessages,
                lockedScan = snapshot.assistantLockedScan
            )
        }
        _state.update {
            it.copy(
                isAssistantOpen = false,
                isViewingArchivedChatFolder = false,
                activeChatFolderId = null,
                activeChatFolderTitle = "New Chat",
                assistantLockedScan = null,
                chatMessages = defaultChatMessages(),
                isAssistantTyping = false
            )
        }
    }

    fun retryLastAssistantMessage() {
        val retryText = lastAssistantUserQuery?.takeIf { it.isNotBlank() } ?: return
        sendAssistantMessage(retryText)
    }

    fun sendAssistantMessage(text: String) {
        val clean = text.trim()
        if (clean.isBlank() || _state.value.isAssistantTyping || _state.value.isViewingArchivedChatFolder) return

        val folderId = _state.value.activeChatFolderId
            ?: "fld_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val resolvedTitle = _state.value.activeChatFolderTitle.takeIf { it != "New Chat" && it.isNotBlank() }
            ?: clean.take(36)
        lastAssistantUserQuery = clean

        val lockedScan = _state.value.assistantLockedScan
        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = clean
        )

        val localScopeDecision = ScamScopeGuard.evaluateAssistantInput(clean, lockedScan)
        if (localScopeDecision is ScopeDecision.LocalResponse) {
            val instantReply = ChatMessage(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = localScopeDecision.message,
                isStreaming = false,
                isRuleFallback = false
            )
            val updatedMessages = _state.value.chatMessages + userMsg + instantReply
            _state.update {
                it.copy(
                    activeChatFolderId = folderId,
                    activeChatFolderTitle = resolvedTitle,
                    chatMessages = updatedMessages,
                    isAssistantTyping = false
                )
            }
            persistActiveChatFolder(folderId, resolvedTitle, updatedMessages, lockedScan)
            return
        }

        val botId = UUID.randomUUID().toString()
        val placeholderBot = ChatMessage(
            id = botId,
            isUser = false,
            text = "",
            isStreaming = true
        )

        val priorHistory = _state.value.chatMessages
        _state.update {
            it.copy(
                activeChatFolderId = folderId,
                activeChatFolderTitle = resolvedTitle,
                chatMessages = it.chatMessages + userMsg + placeholderBot,
                isAssistantTyping = true
            )
        }

        viewModelScope.launch {
            val prefsSnapshot = uiState.value.userPrefs
            val outcome = aiService.streamAssistantReply(
                historyMessages = priorHistory,
                userMessage = clean,
                customApiKey = prefsSnapshot.customGeminiApiKey,
                backupApiKey = prefsSnapshot.backupGeminiApiKey,
                activeScanContext = lockedScan,
                preferredLanguageLabel = prefsSnapshot.appLanguage.englishLabel
            ) { partial ->
                _state.update { state ->
                    state.copy(
                        chatMessages = state.chatMessages.map { msg ->
                            if (msg.id == botId) msg.copy(text = partial, isStreaming = true) else msg
                        }
                    )
                }
            }
            val finalMessages = _state.value.chatMessages.map { msg ->
                if (msg.id == botId) {
                    msg.copy(
                        text = outcome.text,
                        isStreaming = false,
                        isRuleFallback = outcome.usedRuleFallback,
                        isError = !outcome.errorNote.isNullOrBlank()
                    )
                } else {
                    msg
                }
            }
            _state.update { state ->
                state.copy(
                    isAssistantTyping = false,
                    chatMessages = finalMessages
                )
            }
            persistActiveChatFolder(folderId, resolvedTitle, finalMessages, lockedScan)
        }
    }

    fun openQrScanner() {
        _state.update { it.copy(isQrScannerOpen = true) }
    }

    fun closeQrScanner() {
        _state.update { it.copy(isQrScannerOpen = false) }
    }

    fun selectHistoryFilter(filter: HistoryFilter) {
        _state.update { it.copy(historyFilter = filter) }
    }

    fun openHistoryDetail(scan: ScanResult?) {
        _state.update { it.copy(selectedHistoryDetail = scan) }
    }

    fun deleteScan(id: Long) {
        val targetCloudId = uiState.value.scanHistory.firstOrNull { it.id == id }?.cloudDocId.orEmpty()
        viewModelScope.launch {
            historyRepo.deleteScanForUser(id, currentUserId)
            if (targetCloudId.isNotBlank()) {
                firestoreRepo.deleteScan(currentUserId, targetCloudId)
            }
            if (_state.value.latestScanResult?.id == id) {
                _state.update { it.copy(latestScanResult = null) }
            }
            if (_state.value.selectedHistoryDetail?.id == id) {
                _state.update { it.copy(selectedHistoryDetail = null) }
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            historyRepo.clearAllForUser(currentUserId)
            firestoreRepo.clearAllScans(currentUserId)
            _state.update { it.copy(latestScanResult = null, selectedHistoryDetail = null) }
            showBanner("इस अकाउंट का स्कैन फोल्डर साफ कर दिया गया")
        }
    }

    fun updateUserName(name: String) {
        val clean = name.trim().take(60)
        if (clean.isBlank()) {
            showBanner("कृपया कम से कम 1 अक्षर का नाम लिखें")
            return
        }
        viewModelScope.launch {
            prefsRepo.updateUserName(currentUserId, clean)
            firestoreRepo.updateDisplayName(currentUserId, clean)
            showBanner("नाम अपडेट हो गया")
        }
    }

    fun updateTheme(themeId: ScamLensThemeId) {
        viewModelScope.launch {
            prefsRepo.updateTheme(currentUserId, themeId)
            firestoreRepo.updateTheme(currentUserId, themeId.id)
        }
    }

    fun updateAutoScanOnPaste(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.updateAutoScanOnPaste(currentUserId, enabled)
            firestoreRepo.updateAutoScanOnPaste(currentUserId, enabled)
        }
    }

    fun showBanner(message: String) {
        _state.update { it.copy(statusBannerMessage = message) }
    }

    fun clearBanner() {
        _state.update { it.copy(statusBannerMessage = null) }
    }

    fun buildShareReportText(result: ScanResult): String {
        val emoji = when (result.verdict) {
            VerdictLevel.SAFE -> "✅"
            VerdictLevel.SUSPICIOUS -> "⚠️"
            VerdictLevel.HIGH_RISK -> "🚨"
        }
        return buildString {
            appendLine("$emoji ScamLens Threat Alert (${result.verdict.label} — ${result.riskScore}/100)")
            appendLine("जांच: ${result.snippet}")
            appendLine()
            appendLine("AI सलाह: ${result.aiAdviceHindi}")
            if (result.redFlags.isNotEmpty()) {
                appendLine()
                appendLine("संकेत: ${result.redFlags.take(3).joinToString(" • ")}")
            }
            appendLine()
            append("सावधान रहें! अनजान लिंक या KYC पर OTP/PIN साझा न करें। धोखाधड़ी होने पर 1930 पर कॉल करें।")
        }
    }

    private fun computeProtectionScore(scans: List<ScanResult>): Int {
        if (scans.isEmpty()) return 73
        val caughtScams = scans.count { it.verdict == VerdictLevel.HIGH_RISK }
        val safeVerified = scans.count { it.verdict == VerdictLevel.SAFE }
        val bonus = (scans.size * 2 + caughtScams * 3 + safeVerified).coerceAtMost(24)
        return (73 + bonus).coerceIn(60, 99)
    }

    private fun computeWeeklyActivity(scans: List<ScanResult>): List<DailySafetyPoint> {
        val base = defaultWeeklyPoints().toMutableList()
        if (scans.isEmpty()) return base
        val cal = Calendar.getInstance()
        val countsByDow = IntArray(7)
        val threatsByDow = IntArray(7)
        scans.forEach { scan ->
            cal.timeInMillis = scan.timestampMillis
            val idx = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
            countsByDow[idx]++
            if (scan.verdict != VerdictLevel.SAFE) threatsByDow[idx]++
        }
        val labels = listOf("र", "सो", "मं", "बु", "गु", "शु", "श")
        return labels.mapIndexed { idx, label ->
            DailySafetyPoint(
                dayShortHindi = label,
                scanCount = base[idx].scanCount + countsByDow[idx],
                threatCount = base[idx].threatCount + threatsByDow[idx]
            )
        }
    }

    fun quickCheckSample(isPhone: Boolean) {
        val sample = if (isPhone) "+91 7099887766" else "cashback-reward99@ybl"
        _state.update {
            it.copy(
                quickCheckTab = if (isPhone) QuickCheckTab.PHONE else QuickCheckTab.UPI,
                quickCheckInput = sample
            )
        }
        runQuickNumberOrUpiCheck()
    }

    // ---- Onboarding, 14-Item Menu, Share Sheet & Branded Notification Controls ----

    fun completeFirstTimeOnboarding() {
        val prefs = uiState.value.userPrefs
        val needsSmsConsent = prefs.smsAlertConsent == null
        _state.update {
            it.copy(
                showFirstTimeOnboarding = false,
                showSmsConsentPrompt = needsSmsConsent
            )
        }
        viewModelScope.launch {
            prefsRepo.markIntroOnboardingCompleted(currentUserId)
            if (!needsSmsConsent && !hasDispatchedWelcomeThisSession) {
                hasDispatchedWelcomeThisSession = true
                val active = prefs.activeUser
                triggerWelcomeDispatch(
                    email = active?.email.orEmpty(),
                    mobile = active?.mobileNumber.orEmpty(),
                    displayName = prefs.userName,
                    discoveryNote = null
                )
            }
        }
    }

    fun submitSmsAlertConsent(allowed: Boolean) {
        val prefs = uiState.value.userPrefs
        val active = prefs.activeUser
        _state.update { it.copy(showSmsConsentPrompt = false) }
        viewModelScope.launch {
            prefsRepo.updateSmsAlertConsent(currentUserId, allowed)
            adminClient.sendSmsConsentEvent(
                userId = currentUserId,
                allowed = allowed,
                mobileNumber = active?.mobileNumber.orEmpty(),
                overrideUrl = prefs.websiteIngestUrlOverride
            )
            if (!hasDispatchedWelcomeThisSession) {
                hasDispatchedWelcomeThisSession = true
                triggerWelcomeDispatch(
                    email = active?.email.orEmpty(),
                    mobile = active?.mobileNumber.orEmpty(),
                    displayName = prefs.userName,
                    discoveryNote = null
                )
            }
            showBanner(
                if (allowed) "SMS सुरक्षा अलर्ट अनुमति सक्रिय हुई"
                else "SMS सुरक्षा अलर्ट बंद रखे गए हैं"
            )
        }
    }

    fun saveWebsiteIngestUrlOverride(rawUrl: String) {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isNotEmpty() && AdminBackendClient.validateHttpsWebsiteUrl(trimmed) == null) {
            _state.update {
                it.copy(
                    websiteConnectionStatus = "मान्य https:// URL दर्ज करें (उदा. https://domain.com/api/login-events)। ai.studio ऐप लिंक स्वीकार नहीं होता।"
                )
            }
            return
        }
        viewModelScope.launch {
            prefsRepo.updateWebsiteIngestUrlOverride(trimmed)
            _state.update {
                it.copy(
                    websiteConnectionStatus = if (trimmed.isBlank()) {
                        "नया Website HTTPS URL सेट करना बाकी है"
                    } else {
                        "URL सेव हुआ — जांचने के लिए 'Test Connection' दबाएं"
                    }
                )
            }
            showBanner(if (trimmed.isBlank()) "Website URL साफ किया गया" else "Website HTTPS URL सेव हो गया")
        }
    }

    fun testWebsiteConnection(rawUrl: String) {
        val target = rawUrl.trim().trimEnd('/')
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isTestingWebsiteConnection = true,
                    websiteConnectionStatus = "HTTPS कनेक्शन जांचा जा रहा है..."
                )
            }
            val result = adminClient.testWebsiteConnection(
                overrideUrl = target,
                userId = currentUserId
            )
            _state.update {
                it.copy(
                    isTestingWebsiteConnection = false,
                    websiteConnectionStatus = result.fold(
                        onSuccess = { msg -> msg },
                        onFailure = { err -> err.message ?: "कनेक्शन विफल — नया Website HTTPS URL जांचें" }
                    )
                )
            }
        }
    }

    fun replayIntro() {
        _state.update {
            it.copy(
                showFirstTimeOnboarding = true,
                showWelcomeBackBanner = false
            )
        }
    }

    fun dismissWelcomeBackBanner() {
        _state.update { it.copy(showWelcomeBackBanner = false) }
    }

    fun openMenu(section: MenuSection? = null) {
        _state.update { it.copy(isMenuOpen = true, activeMenuSection = section) }
    }

    fun selectMenuSection(section: MenuSection?) {
        _state.update { it.copy(activeMenuSection = section) }
    }

    fun closeMenu() {
        _state.update { it.copy(isMenuOpen = false, activeMenuSection = null) }
    }

    fun openShareSheet() {
        _state.update { it.copy(isShareSheetOpen = true) }
    }

    fun closeShareSheet() {
        _state.update { it.copy(isShareSheetOpen = false) }
    }

    fun clearLatestVerdictNotification() {
        _state.update { it.copy(latestVerdictNotification = null) }
    }

    fun updateSubscriptionPlan(plan: SubscriptionPlan) {
        viewModelScope.launch {
            prefsRepo.updateSubscriptionPlan(currentUserId, plan)
            showBanner("${plan.title} प्लान सक्रिय हो गया")
        }
    }

    fun addLinkedDevice(name: String, sourceApp: String) {
        val current = uiState.value.userPrefs.linkedDevices
        if (current.size >= 3) {
            showBanner("अधिकतम 3 कंपैनियन डिवाइस ही जोड़े जा सकते हैं")
            return
        }
        val newDevice = LinkedDevice(
            id = "dev_${UUID.randomUUID().toString().take(8)}",
            name = name.take(40),
            sourceApp = sourceApp.take(32)
        )
        viewModelScope.launch {
            prefsRepo.saveLinkedDevices(currentUserId, current + newDevice)
            showBanner("${newDevice.name} सफलतापूर्वक लिंक हो गया")
        }
    }

    fun removeLinkedDevice(deviceId: String) {
        val remaining = uiState.value.userPrefs.linkedDevices.filterNot { it.id == deviceId }
        viewModelScope.launch {
            prefsRepo.saveLinkedDevices(currentUserId, remaining)
            showBanner("डिवाइस अनलिंक किया गया")
        }
    }

    fun inspectMessageFromLinkedDevice(rawMessage: String) {
        val clean = rawMessage.trim()
        if (clean.isBlank()) return
        _state.update {
            it.copy(
                isMenuOpen = false,
                activeMenuSection = null,
                activeTab = 1,
                scannerTab = if (clean.startsWith("http", ignoreCase = true)) InputTab.LINK else InputTab.TEXT,
                scannerInput = clean
            )
        }
        performScan(clean, if (clean.startsWith("http", ignoreCase = true)) ScanCategory.LINK else ScanCategory.TEXT)
    }

    fun addSafetyEvent(title: String, scheduleLabel: String) {
        val current = uiState.value.userPrefs.safetyEvents
        val newEvt = SafetyEvent(
            id = "evt_${UUID.randomUUID().toString().take(8)}",
            title = title.take(60),
            scheduleLabel = scheduleLabel.take(36),
            enabled = true
        )
        viewModelScope.launch {
            prefsRepo.saveSafetyEvents(currentUserId, listOf(newEvt) + current)
            showBanner("सुरक्षा रिमाइंडर इवेंट जुड़ गया")
        }
    }

    fun toggleSafetyEvent(eventId: String) {
        val updated = uiState.value.userPrefs.safetyEvents.map {
            if (it.id == eventId) it.copy(enabled = !it.enabled) else it
        }
        viewModelScope.launch {
            prefsRepo.saveSafetyEvents(currentUserId, updated)
        }
    }

    fun deleteSafetyEvent(eventId: String) {
        val updated = uiState.value.userPrefs.safetyEvents.filterNot { it.id == eventId }
        viewModelScope.launch {
            prefsRepo.saveSafetyEvents(currentUserId, updated)
        }
    }

    fun updateNotificationPrefs(prefs: NotificationPreferences) {
        viewModelScope.launch {
            prefsRepo.updateNotificationPrefs(currentUserId, prefs)
        }
    }

    fun clearCacheOnly() {
        viewModelScope.launch {
            prefsRepo.clearNonEssentialCacheForUser(currentUserId)
            showBanner("अस्थायी कैश साफ हो गया — आपका स्कैन इतिहास सुरक्षित है")
        }
    }

    fun updateParentalControl(settings: ParentalControlSettings) {
        viewModelScope.launch {
            prefsRepo.updateParentalControl(currentUserId, settings)
        }
    }

    fun updateAccessibility(settings: AccessibilitySettings) {
        viewModelScope.launch {
            prefsRepo.updateAccessibility(currentUserId, settings)
        }
    }

    fun selectAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsRepo.updateAppLanguage(currentUserId, language)
            showBanner("ऐप भाषा अपडेट हुई: ${language.nativeLabel}")
        }
    }

    private fun dispatchScanVerdictNotification(result: ScanResult) {
        val currentPrefs = uiState.value.userPrefs
        val notifPrefs = currentPrefs.notificationPrefs
        if (!notifPrefs.scanVerdictAlerts) return
        if (result.sourceInsight == "Local Scope Guard") return

        val activeUser = currentPrefs.activeUser ?: return
        val email = activeUser.email.trim()
        val mobile = activeUser.mobileNumber.trim()
        if (email.isBlank() && mobile.isBlank()) return

        val targetLabel = listOf(mobile, email).filter { it.isNotBlank() }.joinToString(" • ")

        viewModelScope.launch {
            val deliveredViaBackend = if (notifPrefs.sendVerdictToSignedInContact) {
                adminClient.dispatchVerdictNotification(
                    baseUrl = currentPrefs.adminApiBaseUrl,
                    email = email,
                    mobileNumber = mobile,
                    categoryLabel = result.category.badgeLabel.uppercase(),
                    verdictLabel = result.verdict.label,
                    riskScore = result.riskScore,
                    summary = result.summary
                ).getOrDefault(false)
            } else {
                false
            }

            val receipt = VerdictNotificationReceipt(
                id = "ntf_${UUID.randomUUID().toString().take(8)}",
                targetContact = targetLabel,
                categoryLabel = result.category.badgeLabel.uppercase(),
                verdictLabel = result.verdict.label,
                riskScore = result.riskScore,
                summary = result.summary,
                deliveredViaBackend = deliveredViaBackend
            )
            prefsRepo.appendVerdictReceipt(currentUserId, receipt)
            _state.update { it.copy(latestVerdictNotification = receipt) }

            val shouldQueueSms = currentPrefs.smsAlertConsent == true &&
                mobile.isNotBlank() &&
                result.category in listOf(ScanCategory.TEXT, ScanCategory.PHONE, ScanCategory.UPI, ScanCategory.QR)
            if (shouldQueueSms) {
                val smsSent = adminClient.sendSmsAlertSummaryEvent(
                    userId = currentUserId,
                    mobileNumber = mobile,
                    categoryLabel = result.category.badgeLabel.uppercase(),
                    verdictLabel = result.verdict.label,
                    riskScore = result.riskScore,
                    summary = result.summary,
                    overrideUrl = currentPrefs.websiteIngestUrlOverride
                ).isSuccess
                val queueItem = SmsAlertQueueItem(
                    id = "sms_${UUID.randomUUID().toString().take(8)}",
                    senderIdentity = "ScamLens by Ritesh Technology",
                    targetMobile = mobile,
                    categoryLabel = result.category.badgeLabel.uppercase(),
                    verdictLabel = result.verdict.label,
                    riskScore = result.riskScore,
                    summaryText = result.summary.take(240),
                    dispatchStatus = if (smsSent) "SENT_WEBHOOK" else "QUEUED_LOCAL"
                )
                prefsRepo.appendSmsAlertQueueItem(currentUserId, queueItem)
            }
        }
    }
}
