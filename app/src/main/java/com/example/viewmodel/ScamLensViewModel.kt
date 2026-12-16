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
import com.example.model.AnalysisEngine
import com.example.model.AppUpdateConfig
import com.example.model.ChatMessage
import com.example.model.DailySafetyPoint
import com.example.model.HistoryFilter
import com.example.model.InputTab
import com.example.model.LiveAlert
import com.example.model.QuickCheckTab
import com.example.model.ScanCategory
import com.example.model.ScanResult
import com.example.model.VerdictLevel
import com.example.network.AdminBackendClient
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
    val needsMobileOnboarding: Boolean = false,
    val needsEmailOnboarding: Boolean = false,
    val isOnboardingSubmitting: Boolean = false,
    val onboardingError: String? = null,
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
    val chatMessages: List<ChatMessage> = defaultChatMessages(),
    val isAssistantTyping: Boolean = false,
    val availableUpdate: AppUpdateConfig? = null,
    val isCheckingUpdates: Boolean = false,
    val statusBannerMessage: String? = null
)

private fun defaultChatMessages(): List<ChatMessage> = listOf(
    ChatMessage(
        id = "welcome",
        isUser = false,
        text = "नमस्ते! मैं ScamLens AI सहायक हूँ (by Ritesh Technology)। कोई संदिग्ध SMS, KYC कॉल, या UPI कलेक्ट रिक्वेस्ट मिली है? यहाँ पूछें!"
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

    init {
        bootstrapUserProfile()
    }

    private fun bootstrapUserProfile() {
        viewModelScope.launch {
            val remoteProfile = firestoreRepo.getUserProfile(currentUserId).getOrNull()
            if (remoteProfile != null && remoteProfile.mobileNumber.isNotBlank() && remoteProfile.email.isNotBlank()) {
                val resolvedEmail = verifiedEmail.ifBlank { remoteProfile.email }
                val resolvedMobile = remoteProfile.mobileNumber.ifBlank { verifiedPhone }
                prefsRepo.saveVerifiedAccount(
                    userId = currentUserId,
                    email = resolvedEmail,
                    mobileNumber = resolvedMobile,
                    displayName = remoteProfile.displayName,
                    syncedToAdmin = remoteProfile.syncedToAdmin
                )
                prefsRepo.updateTheme(currentUserId, ScamLensThemeId.fromId(remoteProfile.themeId))
                prefsRepo.updateAutoScanOnPaste(currentUserId, remoteProfile.autoScanOnPaste)

                _state.update {
                    it.copy(
                        isProfileReady = true,
                        needsMobileOnboarding = false,
                        needsEmailOnboarding = false
                    )
                }
                triggerWelcomeDispatch(
                    email = resolvedEmail,
                    mobile = resolvedMobile,
                    displayName = remoteProfile.displayName,
                    discoveryNote = null
                )
                if (!remoteProfile.syncedToAdmin) {
                    retryPendingAdminSync(silent = true)
                }
                checkForAppUpdates(silent = true)
                return@launch
            }

            val cachedPrefs = userPrefsFlow.first()
            val cachedEmail = cachedPrefs.activeUser?.email.orEmpty().ifBlank { verifiedEmail }
            val cachedMobile = cachedPrefs.activeUser?.mobileNumber.orEmpty().ifBlank { verifiedPhone }

            if (cachedEmail.isNotBlank() && cachedMobile.isNotBlank()) {
                _state.update {
                    it.copy(
                        isProfileReady = true,
                        needsMobileOnboarding = false,
                        needsEmailOnboarding = false
                    )
                }
                firestoreRepo.upsertUserProfile(
                    userId = currentUserId,
                    email = cachedEmail,
                    mobileNumber = cachedMobile,
                    displayName = cachedPrefs.userName,
                    themeId = cachedPrefs.themeId.id,
                    autoScanOnPaste = cachedPrefs.autoScanOnPaste,
                    syncedToAdmin = cachedPrefs.activeUser?.syncedToAdmin ?: false
                )
                triggerWelcomeDispatch(
                    email = cachedEmail,
                    mobile = cachedMobile,
                    displayName = cachedPrefs.userName,
                    discoveryNote = null
                )
                if (cachedPrefs.activeUser?.syncedToAdmin == false) {
                    retryPendingAdminSync(silent = true)
                }
                checkForAppUpdates(silent = true)
                return@launch
            }

            // Phone OTP user without email: automatically search linked Email ID
            if (verifiedPhone.isNotBlank() && cachedEmail.isBlank()) {
                val baseUrl = cachedPrefs.adminApiBaseUrl
                val remoteLookupEmail = adminClient.lookupEmailByMobile(baseUrl, verifiedPhone).getOrNull()
                val discoveredEmail = remoteLookupEmail?.takeIf { Patterns.EMAIL_ADDRESS.matcher(it).matches() }
                    ?: prefsRepo.findCachedEmailByMobile(verifiedPhone)

                if (!discoveredEmail.isNullOrBlank()) {
                    val autoName = verifiedDisplayName.ifBlank {
                        discoveredEmail.substringBefore("@").replaceFirstChar { it.uppercase() }
                    }.ifBlank { "रक्षित" }.take(40)

                    val synced = adminClient.syncUserContactOnly(
                        baseUrl = baseUrl,
                        email = discoveredEmail,
                        mobileNumber = verifiedPhone
                    ).isSuccess

                    prefsRepo.saveVerifiedAccount(
                        userId = currentUserId,
                        email = discoveredEmail,
                        mobileNumber = verifiedPhone,
                        displayName = autoName,
                        syncedToAdmin = synced
                    )
                    firestoreRepo.upsertUserProfile(
                        userId = currentUserId,
                        email = discoveredEmail,
                        mobileNumber = verifiedPhone,
                        displayName = autoName,
                        themeId = cachedPrefs.themeId.id,
                        autoScanOnPaste = cachedPrefs.autoScanOnPaste,
                        syncedToAdmin = synced
                    )

                    _state.update {
                        it.copy(
                            isProfileReady = true,
                            needsMobileOnboarding = false,
                            needsEmailOnboarding = false
                        )
                    }
                    triggerWelcomeDispatch(
                        email = discoveredEmail,
                        mobile = verifiedPhone,
                        displayName = autoName,
                        discoveryNote = "मोबाइल नंबर से जुड़ी Email ID ($discoveredEmail) अपने-आप प्रोफ़ाइल में जुड़ गई!"
                    )
                    checkForAppUpdates(silent = true)
                } else {
                    // No linked Email ID found -> show safe fallback Email prompt
                    _state.update {
                        it.copy(
                            isProfileReady = true,
                            needsMobileOnboarding = false,
                            needsEmailOnboarding = true
                        )
                    }
                }
                return@launch
            }

            // Email/Google user missing Mobile Number -> show Mobile onboarding
            _state.update {
                it.copy(
                    isProfileReady = true,
                    needsMobileOnboarding = true,
                    needsEmailOnboarding = false
                )
            }
        }
    }

    fun submitMobileOnboarding(mobileNumber: String, displayName: String) {
        val cleanMobile = mobileNumber.trim()
        val digitsOnly = cleanMobile.filter { it.isDigit() }
        if (digitsOnly.length < 10 || digitsOnly.length > 15) {
            _state.update { it.copy(onboardingError = "कृपया 10 से 15 अंकों का सही Mobile Number दर्ज करें") }
            return
        }

        val formattedMobile = if (cleanMobile.startsWith("+")) "+$digitsOnly" else digitsOnly
        val activeEmail = verifiedEmail.ifBlank { uiState.value.userPrefs.activeUser?.email.orEmpty() }
        val cleanName = displayName.trim().ifBlank {
            verifiedDisplayName.ifBlank { activeEmail.substringBefore("@").ifBlank { "रक्षित" } }
        }.take(40)

        viewModelScope.launch {
            _state.update { it.copy(isOnboardingSubmitting = true, onboardingError = null) }
            val currentPrefs = uiState.value.userPrefs

            // Send STRICTLY ONLY Email ID & Mobile Number to private Admin Portal
            val syncResult = adminClient.syncUserContactOnly(
                baseUrl = currentPrefs.adminApiBaseUrl,
                email = activeEmail,
                mobileNumber = formattedMobile
            )
            val synced = syncResult.isSuccess

            prefsRepo.saveVerifiedAccount(
                userId = currentUserId,
                email = activeEmail,
                mobileNumber = formattedMobile,
                displayName = cleanName,
                syncedToAdmin = synced
            )

            firestoreRepo.upsertUserProfile(
                userId = currentUserId,
                email = activeEmail,
                mobileNumber = formattedMobile,
                displayName = cleanName,
                themeId = currentPrefs.themeId.id,
                autoScanOnPaste = currentPrefs.autoScanOnPaste,
                syncedToAdmin = synced
            )

            _state.update {
                it.copy(
                    isOnboardingSubmitting = false,
                    needsMobileOnboarding = false,
                    needsEmailOnboarding = false,
                    onboardingError = null
                )
            }
            triggerWelcomeDispatch(
                email = activeEmail,
                mobile = formattedMobile,
                displayName = cleanName,
                discoveryNote = null
            )
            checkForAppUpdates(silent = true)
        }
    }

    fun submitEmailOnboarding(email: String, displayName: String) {
        val cleanEmail = email.trim().lowercase()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            _state.update { it.copy(onboardingError = "कृपया सही Email ID दर्ज करें (उदा. name@gmail.com)") }
            return
        }

        val activePhone = verifiedPhone.ifBlank { uiState.value.userPrefs.activeUser?.mobileNumber.orEmpty() }
        if (activePhone.filter { it.isDigit() }.length < 10) {
            _state.update { it.copy(onboardingError = "मोबाइल नंबर सत्यापित नहीं हो सका — कृपया पुनः लॉगिन करें") }
            return
        }

        val cleanName = displayName.trim().ifBlank {
            verifiedDisplayName.ifBlank { cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() } }
        }.ifBlank { "रक्षित" }.take(40)

        viewModelScope.launch {
            _state.update { it.copy(isOnboardingSubmitting = true, onboardingError = null) }
            val currentPrefs = uiState.value.userPrefs

            // Send STRICTLY ONLY Email ID & Mobile Number to private Admin Portal
            val synced = adminClient.syncUserContactOnly(
                baseUrl = currentPrefs.adminApiBaseUrl,
                email = cleanEmail,
                mobileNumber = activePhone
            ).isSuccess

            prefsRepo.saveVerifiedAccount(
                userId = currentUserId,
                email = cleanEmail,
                mobileNumber = activePhone,
                displayName = cleanName,
                syncedToAdmin = synced
            )

            firestoreRepo.upsertUserProfile(
                userId = currentUserId,
                email = cleanEmail,
                mobileNumber = activePhone,
                displayName = cleanName,
                themeId = currentPrefs.themeId.id,
                autoScanOnPaste = currentPrefs.autoScanOnPaste,
                syncedToAdmin = synced
            )

            _state.update {
                it.copy(
                    isOnboardingSubmitting = false,
                    needsMobileOnboarding = false,
                    needsEmailOnboarding = false,
                    onboardingError = null
                )
            }
            triggerWelcomeDispatch(
                email = cleanEmail,
                mobile = activePhone,
                displayName = cleanName,
                discoveryNote = null
            )
            checkForAppUpdates(silent = true)
        }
    }

    private fun triggerWelcomeDispatch(
        email: String,
        mobile: String,
        displayName: String,
        discoveryNote: String?
    ) {
        val recipient = listOf(mobile, email).filter { it.isNotBlank() }.joinToString(" • ")
        val message = buildString {
            append("नमस्ते $displayName! आपने अपने नंबर/ID ($recipient) से ScamLens में साइन इन किया है। आपकी डिजिटल सुरक्षा के लिए धन्यवाद!")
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
                    redFlags = listOf(
                        if (scopeCheck.isOutOfScope) "Out-of-scope query — Gemini API not called"
                        else "Verified local response"
                    ),
                    sourceInsight = "Local Scope Guard",
                    aiAdviceHindi = scopeCheck.message,
                    safeReplyHindi = scopeCheck.message,
                    engine = AnalysisEngine.RULE_FALLBACK,
                    fallbackReason = if (scopeCheck.isOutOfScope) "Out-of-scope input" else null
                )
                _state.update {
                    it.copy(
                        isQuickChecking = false,
                        isScanning = false,
                        activeTab = 1,
                        latestScanResult = blockedResult,
                        statusBannerMessage = if (scopeCheck.isOutOfScope) ScamScopeGuard.OUT_OF_SCOPE_MESSAGE else null
                    )
                }
                return@launch
            }

            _state.update { it.copy(isQuickChecking = true, isScanning = true, activeTab = 1) }
            val result = aiService.analyzeThreat(
                input = payload,
                category = category,
                customApiKey = uiState.value.userPrefs.customGeminiApiKey
            )
            val saved = persistScan(result)
            _state.update {
                it.copy(
                    isQuickChecking = false,
                    isScanning = false,
                    latestScanResult = saved
                )
            }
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
                    redFlags = listOf(
                        if (scopeCheck.isOutOfScope) "Out-of-scope query — Gemini API not called"
                        else "Verified local response"
                    ),
                    sourceInsight = "Local Scope Guard",
                    aiAdviceHindi = scopeCheck.message,
                    safeReplyHindi = scopeCheck.message,
                    engine = AnalysisEngine.RULE_FALLBACK,
                    fallbackReason = if (scopeCheck.isOutOfScope) "Out-of-scope input" else null
                )
                _state.update {
                    it.copy(
                        isScanning = false,
                        latestScanResult = blockedResult,
                        statusBannerMessage = if (scopeCheck.isOutOfScope) ScamScopeGuard.OUT_OF_SCOPE_MESSAGE else null
                    )
                }
                return@launch
            }

            _state.update { it.copy(isScanning = true) }
            val result = aiService.analyzeThreat(
                input = payload,
                category = category,
                customApiKey = uiState.value.userPrefs.customGeminiApiKey
            )
            val saved = persistScan(result)
            _state.update {
                it.copy(
                    isScanning = false,
                    latestScanResult = saved
                )
            }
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
                    redFlags = listOf(
                        if (scopeCheck.isOutOfScope) "Out-of-scope query — Gemini API not called"
                        else "Verified local response"
                    ),
                    sourceInsight = "Local Scope Guard",
                    aiAdviceHindi = scopeCheck.message,
                    safeReplyHindi = scopeCheck.message,
                    engine = AnalysisEngine.RULE_FALLBACK,
                    fallbackReason = if (scopeCheck.isOutOfScope) "Out-of-scope input" else null
                )
                _state.update {
                    it.copy(
                        messageGuardInput = target,
                        isMessageGuardLoading = false,
                        messageGuardResult = blockedResult,
                        statusBannerMessage = if (scopeCheck.isOutOfScope) ScamScopeGuard.OUT_OF_SCOPE_MESSAGE else null
                    )
                }
                return@launch
            }

            _state.update { it.copy(messageGuardInput = target, isMessageGuardLoading = true) }
            val result = aiService.analyzeThreat(
                input = target,
                category = ScanCategory.TEXT,
                customApiKey = uiState.value.userPrefs.customGeminiApiKey
            )
            val saved = persistScan(result)
            _state.update {
                it.copy(
                    isMessageGuardLoading = false,
                    messageGuardResult = saved
                )
            }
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
            val outcome = aiService.streamAssistantReply(
                historyMessages = priorHistory,
                userMessage = clean,
                customApiKey = uiState.value.userPrefs.customGeminiApiKey,
                activeScanContext = null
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

    fun openAssistant(initialPrompt: String? = null) {
        _state.update { it.copy(isAssistantOpen = true, assistantLockedScan = null) }
        if (!initialPrompt.isNullOrBlank()) {
            sendAssistantMessage(initialPrompt)
        }
    }

    fun openAssistantForScan(scan: ScanResult) {
        _state.update {
            it.copy(
                isAssistantOpen = true,
                assistantLockedScan = scan
            )
        }
        val prompt = "इस स्कैन किए गए ${scan.category.badgeLabel} (${scan.snippet}) की scam/cyber-safety जांच सरल हिंदी में समझाएं — Risk: ${scan.riskScore}/100"
        sendAssistantMessage(prompt)
    }

    fun clearAssistantScanFocus() {
        _state.update { it.copy(assistantLockedScan = null) }
    }

    fun closeAssistant() {
        _state.update { it.copy(isAssistantOpen = false) }
    }

    fun sendAssistantMessage(text: String) {
        val clean = text.trim()
        if (clean.isBlank() || _state.value.isAssistantTyping) return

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
            _state.update {
                it.copy(
                    chatMessages = it.chatMessages + userMsg + instantReply,
                    isAssistantTyping = false
                )
            }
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
                chatMessages = it.chatMessages + userMsg + placeholderBot,
                isAssistantTyping = true
            )
        }

        viewModelScope.launch {
            val outcome = aiService.streamAssistantReply(
                historyMessages = priorHistory,
                userMessage = clean,
                customApiKey = uiState.value.userPrefs.customGeminiApiKey,
                activeScanContext = lockedScan
            ) { partial ->
                _state.update { state ->
                    state.copy(
                        chatMessages = state.chatMessages.map { msg ->
                            if (msg.id == botId) msg.copy(text = partial, isStreaming = true) else msg
                        }
                    )
                }
            }
            _state.update { state ->
                state.copy(
                    isAssistantTyping = false,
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
        val clean = name.trim().ifBlank { "रक्षित" }.take(60)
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
}
