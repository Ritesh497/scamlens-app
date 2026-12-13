package com.example.viewmodel

import android.app.Application
import android.util.Patterns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.ai.GeminiThreatService
import com.example.ai.ScamScopeGuard
import com.example.ai.ScopeDecision
import com.example.data.local.ScamLensDatabase
import com.example.data.local.ScanHistoryRepository
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.UserPreferencesRepository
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

data class ScamLensUiState(
    val userPrefs: UserPreferences = UserPreferences(),
    val activeTab: Int = 0,
    val isAiOnline: Boolean = true,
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
    val isAssistantOpen: Boolean = false,
    val isQrScannerOpen: Boolean = false,
    val selectedHistoryDetail: ScanResult? = null,
    val assistantLockedScan: ScanResult? = null,
    val chatMessages: List<ChatMessage> = defaultChatMessages(),
    val isAssistantTyping: Boolean = false,
    val isLoggingIn: Boolean = false,
    val loginError: String? = null,
    val availableUpdate: AppUpdateConfig? = null,
    val isCheckingUpdates: Boolean = false,
    val statusBannerMessage: String? = null
)

private fun defaultChatMessages(): List<ChatMessage> = listOf(
    ChatMessage(
        id = "welcome",
        isUser = false,
        text = "नमस्ते! मैं ScamLens AI सहायक हूँ। कोई संदिग्ध SMS, KYC कॉल, या UPI कलेक्ट रिक्वेस्ट मिली है? यहाँ पूछें!"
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
class ScamLensViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ScamLensDatabase.getInstance(application)
    private val historyRepo = ScanHistoryRepository(database.scanDao(), application.applicationContext)
    private val prefsRepo = UserPreferencesRepository(application)
    private val aiService = GeminiThreatService(application.applicationContext)
    private val adminClient = AdminBackendClient()

    private val _state = MutableStateFlow(ScamLensUiState())

    private val userScansFlow = prefsRepo.preferencesFlow
        .map { it.activeUser?.userId }
        .distinctUntilChanged()
        .flatMapLatest { userId ->
            if (userId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                historyRepo.observeScansForUser(userId)
            }
        }

    val uiState: StateFlow<ScamLensUiState> = combine(
        _state,
        prefsRepo.preferencesFlow,
        userScansFlow
    ) { state, prefs, scans ->
        val score = computeProtectionScore(scans)
        val weekly = computeWeeklyActivity(scans)
        val effectiveAiOnline = !prefs.preferRuleMode && state.isAiOnline
        state.copy(
            userPrefs = prefs,
            scanHistory = scans,
            protectionScore = score,
            weeklySafety = weekly,
            isAiOnline = effectiveAiOnline
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ScamLensUiState()
    )

    init {
        checkForAppUpdates(silent = true)
    }

    private fun currentUserIdOrNull(): String? = uiState.value.userPrefs.activeUser?.userId

    fun submitLogin(email: String, mobileNumber: String, displayName: String) {
        val cleanEmail = email.trim().lowercase()
        val cleanMobile = mobileNumber.trim()
        val digitsOnly = cleanMobile.filter { it.isDigit() }

        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            _state.update { it.copy(loginError = "कृपया सही Email ID दर्ज करें (उदा. name@gmail.com)") }
            return
        }
        if (digitsOnly.length < 10 || digitsOnly.length > 15) {
            _state.update { it.copy(loginError = "कृपया 10 अंकों का सही Mobile Number दर्ज करें") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoggingIn = true, loginError = null) }
            val baseUrl = uiState.value.userPrefs.adminApiBaseUrl
            // Send ONLY Email ID & Mobile Number to the private Admin Website API
            val syncResult = adminClient.syncUserContactOnly(
                baseUrl = baseUrl,
                email = cleanEmail,
                mobileNumber = cleanMobile
            )
            val synced = syncResult.isSuccess
            prefsRepo.loginOrSwitchAccount(
                email = cleanEmail,
                mobileNumber = cleanMobile,
                displayName = displayName,
                syncedToAdmin = synced
            )
            _state.update {
                it.copy(
                    isLoggingIn = false,
                    activeTab = 0,
                    latestScanResult = null,
                    messageGuardResult = null,
                    scannerInput = "",
                    quickCheckInput = "",
                    chatMessages = defaultChatMessages(),
                    statusBannerMessage = if (synced) {
                        "लॉगिन सफल — Email & Mobile Admin वेबसाइट पर सिंक हो गया!"
                    } else {
                        "प्रोफ़ाइल सक्रिय (Admin वेबसाइट ऑफलाइन — बाद में सिंक होगा)"
                    }
                )
            }
            checkForAppUpdates(silent = true)
        }
    }

    fun switchToExistingAccount(userId: String) {
        viewModelScope.launch {
            prefsRepo.switchToExistingAccount(userId)
            _state.update {
                it.copy(
                    activeTab = 0,
                    latestScanResult = null,
                    messageGuardResult = null,
                    scannerInput = "",
                    quickCheckInput = "",
                    selectedHistoryDetail = null,
                    chatMessages = defaultChatMessages(),
                    statusBannerMessage = "अकाउंट स्विच हो गया — आपका निजी डेटा लोड हो गया"
                )
            }
            retryPendingAdminSync()
            checkForAppUpdates(silent = true)
        }
    }

    fun logoutToAccountPrompt() {
        viewModelScope.launch {
            prefsRepo.logout()
            _state.update {
                it.copy(
                    activeTab = 0,
                    latestScanResult = null,
                    messageGuardResult = null,
                    selectedHistoryDetail = null,
                    scannerInput = "",
                    quickCheckInput = "",
                    chatMessages = defaultChatMessages()
                )
            }
        }
    }

    fun retryPendingAdminSync() {
        val active = uiState.value.userPrefs.activeUser ?: return
        viewModelScope.launch {
            val baseUrl = uiState.value.userPrefs.adminApiBaseUrl
            val res = adminClient.syncUserContactOnly(
                baseUrl = baseUrl,
                email = active.email,
                mobileNumber = active.mobileNumber
            )
            if (res.isSuccess) {
                prefsRepo.markAccountSynced(active.userId)
                showBanner("Email व Mobile Admin वेबसाइट पर सिंक हो गया")
            } else {
                showBanner("Admin वेबसाइट से कनेक्शन नहीं हो सका (${baseUrl})")
            }
        }
    }

    fun checkForAppUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _state.update { it.copy(isCheckingUpdates = true) }
            }
            val baseUrl = uiState.value.userPrefs.adminApiBaseUrl
            val res = adminClient.fetchAppConfig(baseUrl)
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
                            "अपडेट सर्वर से संपर्क नहीं हो सका"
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
        val userId = currentUserIdOrNull() ?: return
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
                    snippet = payload.take(96),
                    fullInput = payload,
                    category = category,
                    riskScore = 0,
                    verdict = VerdictLevel.SAFE,
                    summary = scopeCheck.message,
                    redFlags = listOf("Out-of-scope query — Gemini API not called"),
                    sourceInsight = "Local Scope Guard",
                    aiAdviceHindi = scopeCheck.message,
                    safeReplyHindi = scopeCheck.message,
                    engine = AnalysisEngine.RULE_FALLBACK,
                    fallbackReason = "Out-of-scope input"
                )
                _state.update {
                    it.copy(
                        isQuickChecking = false,
                        isScanning = false,
                        activeTab = 1,
                        latestScanResult = blockedResult,
                        statusBannerMessage = ScamScopeGuard.OUT_OF_SCOPE_MESSAGE
                    )
                }
                return@launch
            }

            _state.update { it.copy(isQuickChecking = true, isScanning = true, activeTab = 1) }
            val result = aiService.analyzeThreat(
                input = payload,
                category = category,
                preferRuleMode = uiState.value.userPrefs.preferRuleMode,
                customApiKey = uiState.value.userPrefs.customGeminiApiKey
            )
            val savedId = historyRepo.saveScanForUser(userId, result)
            val saved = result.copy(id = savedId, userId = userId)
            _state.update {
                it.copy(
                    isQuickChecking = false,
                    isScanning = false,
                    latestScanResult = saved,
                    isAiOnline = result.engine != AnalysisEngine.RULE_FALLBACK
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
        val userId = currentUserIdOrNull() ?: return
        viewModelScope.launch {
            val scopeCheck = ScamScopeGuard.evaluateScannerInput(payload, category)
            if (scopeCheck is ScopeDecision.LocalResponse) {
                val blockedResult = ScanResult(
                    snippet = payload.replace('\n', ' ').take(96),
                    fullInput = payload,
                    category = category,
                    riskScore = 0,
                    verdict = VerdictLevel.SAFE,
                    summary = scopeCheck.message,
                    redFlags = listOf("Out-of-scope query — Gemini API not called"),
                    sourceInsight = "Local Scope Guard",
                    aiAdviceHindi = scopeCheck.message,
                    safeReplyHindi = scopeCheck.message,
                    engine = AnalysisEngine.RULE_FALLBACK,
                    fallbackReason = "Out-of-scope input"
                )
                _state.update {
                    it.copy(
                        isScanning = false,
                        latestScanResult = blockedResult,
                        statusBannerMessage = ScamScopeGuard.OUT_OF_SCOPE_MESSAGE
                    )
                }
                return@launch
            }

            _state.update { it.copy(isScanning = true) }
            val result = aiService.analyzeThreat(
                input = payload,
                category = category,
                preferRuleMode = uiState.value.userPrefs.preferRuleMode,
                customApiKey = uiState.value.userPrefs.customGeminiApiKey
            )
            val savedId = historyRepo.saveScanForUser(userId, result)
            val saved = result.copy(id = savedId, userId = userId)
            _state.update {
                it.copy(
                    isScanning = false,
                    latestScanResult = saved,
                    isAiOnline = result.engine != AnalysisEngine.RULE_FALLBACK
                )
            }
        }
    }

    fun updateMessageGuardInput(text: String) {
        _state.update { it.copy(messageGuardInput = text) }
    }

    fun runMessageGuardCheck(pastedText: String? = null) {
        val userId = currentUserIdOrNull() ?: return
        val target = (pastedText ?: _state.value.messageGuardInput).trim()
        if (target.isBlank()) {
            showBanner("Message Guard में चेक करने के लिए संदेश पेस्ट करें")
            return
        }
        viewModelScope.launch {
            val scopeCheck = ScamScopeGuard.evaluateScannerInput(target, ScanCategory.TEXT)
            if (scopeCheck is ScopeDecision.LocalResponse) {
                val blockedResult = ScanResult(
                    snippet = target.replace('\n', ' ').take(96),
                    fullInput = target,
                    category = ScanCategory.TEXT,
                    riskScore = 0,
                    verdict = VerdictLevel.SAFE,
                    summary = scopeCheck.message,
                    redFlags = listOf("Out-of-scope query — Gemini API not called"),
                    sourceInsight = "Local Scope Guard",
                    aiAdviceHindi = scopeCheck.message,
                    safeReplyHindi = scopeCheck.message,
                    engine = AnalysisEngine.RULE_FALLBACK,
                    fallbackReason = "Out-of-scope input"
                )
                _state.update {
                    it.copy(
                        messageGuardInput = target,
                        isMessageGuardLoading = false,
                        messageGuardResult = blockedResult,
                        statusBannerMessage = ScamScopeGuard.OUT_OF_SCOPE_MESSAGE
                    )
                }
                return@launch
            }

            _state.update { it.copy(messageGuardInput = target, isMessageGuardLoading = true) }
            val result = aiService.analyzeThreat(
                input = target,
                category = ScanCategory.TEXT,
                preferRuleMode = uiState.value.userPrefs.preferRuleMode,
                customApiKey = uiState.value.userPrefs.customGeminiApiKey
            )
            val savedId = historyRepo.saveScanForUser(userId, result)
            _state.update {
                it.copy(
                    isMessageGuardLoading = false,
                    messageGuardResult = result.copy(id = savedId, userId = userId),
                    isAiOnline = result.engine != AnalysisEngine.RULE_FALLBACK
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

        // Instant local Scope Guard check before creating streaming bubble or calling Gemini API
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
                preferRuleMode = uiState.value.userPrefs.preferRuleMode,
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
                    isAiOnline = if (outcome.isOutOfScope) state.isAiOnline else !outcome.usedRuleFallback,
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
        val userId = currentUserIdOrNull() ?: return
        viewModelScope.launch {
            historyRepo.deleteScanForUser(id, userId)
            if (_state.value.latestScanResult?.id == id) {
                _state.update { it.copy(latestScanResult = null) }
            }
            if (_state.value.selectedHistoryDetail?.id == id) {
                _state.update { it.copy(selectedHistoryDetail = null) }
            }
        }
    }

    fun clearAllHistory() {
        val userId = currentUserIdOrNull() ?: return
        viewModelScope.launch {
            historyRepo.clearAllForUser(userId)
            _state.update { it.copy(latestScanResult = null, selectedHistoryDetail = null) }
            showBanner("इस अकाउंट का स्कैन फोल्डर साफ कर दिया गया")
        }
    }

    fun updateUserName(name: String) {
        val userId = currentUserIdOrNull() ?: return
        viewModelScope.launch {
            prefsRepo.updateUserName(userId, name)
            showBanner("नाम अपडेट हो गया")
        }
    }

    fun updateTheme(themeId: ScamLensThemeId) {
        val userId = currentUserIdOrNull() ?: return
        viewModelScope.launch {
            prefsRepo.updateTheme(userId, themeId)
        }
    }

    fun updateAutoScanOnPaste(enabled: Boolean) {
        val userId = currentUserIdOrNull() ?: return
        viewModelScope.launch {
            prefsRepo.updateAutoScanOnPaste(userId, enabled)
        }
    }

    fun updatePreferRuleMode(enabled: Boolean) {
        val userId = currentUserIdOrNull() ?: return
        viewModelScope.launch {
            prefsRepo.updatePreferRuleMode(userId, enabled)
            _state.update { it.copy(isAiOnline = !enabled) }
        }
    }

    fun updateAdminApiBaseUrl(url: String) {
        viewModelScope.launch {
            prefsRepo.updateAdminApiBaseUrl(url)
            showBanner("Admin वेबसाइट URL सेव हो गया")
            checkForAppUpdates(silent = false)
        }
    }

    fun showBanner(message: String) {
        _state.update { it.copy(statusBannerMessage = message) }
    }

    fun clearBanner() {
        _state.update { it.copy(statusBannerMessage = null) }
    }

    fun clearLoginError() {
        _state.update { it.copy(loginError = null) }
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
