package com.example.model

enum class InputTab(val label: String, val hindiSub: String) {
    TEXT("Text", "SMS / WhatsApp"),
    LINK("Link", "URL जांच"),
    FILE("File", "APK / PDF")
}

enum class QuickCheckTab(val label: String) {
    PHONE("फोन नंबर"),
    UPI("UPI आईडी")
}

enum class ScanCategory(val badgeLabel: String) {
    TEXT("text"),
    LINK("link"),
    FILE("file"),
    PHONE("phone"),
    UPI("upi"),
    QR("qr")
}

enum class VerdictLevel(val label: String, val hindiLabel: String) {
    SAFE("SAFE", "सुरक्षित"),
    SUSPICIOUS("SUSPICIOUS", "संदिग्ध"),
    HIGH_RISK("HIGH-RISK SCAM", "खतरनाक घोटाला")
}

enum class AnalysisEngine(val label: String) {
    GEMINI_AI("ScamLens technology AI"),
    CUSTOM_GEMINI("ScamLens technology AI"),
    RULE_FALLBACK("Local Shield Engine")
}

data class UserAccount(
    val userId: String,
    val email: String,
    val mobileNumber: String,
    val displayName: String,
    val birthDate: String = "",
    val discoverySource: String = "",
    val emailSkipped: Boolean = false,
    val hasCompletedProfileRotation: Boolean = false,
    val authProvider: String = "email",
    val syncedToAdmin: Boolean = false,
    val lastActiveAt: Long = System.currentTimeMillis()
)

data class AppUpdateConfig(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val updateTitle: String,
    val updateNotes: String,
    val updateUrl: String,
    val forceUpdate: Boolean = false
)

data class ScanResult(
    val id: Long = 0L,
    val cloudDocId: String = "",
    val userId: String = "",
    val snippet: String,
    val fullInput: String,
    val category: ScanCategory,
    val riskScore: Int,
    val verdict: VerdictLevel,
    val summary: String,
    val redFlags: List<String>,
    val sourceInsight: String,
    val aiAdviceHindi: String,
    val safeReplyHindi: String = "",
    val engine: AnalysisEngine,
    val fallbackReason: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
) {
    companion object {
        fun verdictForScore(score: Int): VerdictLevel = when {
            score <= 33 -> VerdictLevel.SAFE
            score <= 62 -> VerdictLevel.SUSPICIOUS
            else -> VerdictLevel.HIGH_RISK
        }
    }
}

data class LiveAlert(
    val id: String,
    val tag: String,
    val title: String,
    val detail: String,
    val samplePayload: String,
    val category: ScanCategory,
    val severityLabel: String
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val isRuleFallback: Boolean = false,
    val isError: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class ChatFolderSession(
    val id: String,
    val title: String,
    val messages: List<ChatMessage>,
    val linkedScanSnippet: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class SmsAlertQueueItem(
    val id: String,
    val senderIdentity: String = "ScamLens by Ritesh Technology",
    val targetMobile: String,
    val categoryLabel: String,
    val verdictLabel: String,
    val riskScore: Int,
    val summaryText: String,
    val dispatchStatus: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class DailySafetyPoint(
    val dayShortHindi: String,
    val scanCount: Int,
    val threatCount: Int
)

enum class HistoryFilter(val label: String) {
    ALL("All"),
    HIGH_RISK("High Risk"),
    SUSPICIOUS("Suspicious"),
    SAFE("Safe")
}
