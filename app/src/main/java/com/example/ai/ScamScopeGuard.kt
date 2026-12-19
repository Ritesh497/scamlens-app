package com.example.ai

import com.example.model.ScanCategory
import com.example.model.ScanResult

enum class QueryIntent {
    SCAM_OR_APP,
    GENERAL_SHORT
}

sealed class ScopeDecision {
    data class InScope(val intent: QueryIntent = QueryIntent.SCAM_OR_APP) : ScopeDecision()
    data class LocalResponse(
        val message: String,
        val isOutOfScope: Boolean = false
    ) : ScopeDecision()
}

/**
 * Local intent & response-depth classifier executed before backend AI calls.
 * NEVER refers users to another AI:
 * - Scam / cyber-safety / ScamLens queries -> detailed, structured answers
 * - General / normal queries -> short, crisp, clear answers from ScamLens technology AI itself
 */
object ScamScopeGuard {

    const val CREATOR_IDENTITY_REPLY =
        "Mujhe Ritesh Technology naam ki company ne banaya hai aur mere developer ka naam Ritesh hai. Main ScamLens technology AI hoon."

    private const val GREETING_REPLY =
        "नमस्ते! मैं ScamLens technology AI हूँ (by Ritesh Technology)। आप मुझसे किसी संदिग्ध SMS, लिंक, फोन नंबर, UPI, कॉल, या कोई भी सामान्य सवाल पूछ सकते हैं।"

    private val urlOrDomainRegex = Regex(
        pattern = "(https?://[^\\s]+|www\\.[^\\s]+|\\b[a-z0-9-]+\\.(com|in|co\\.in|org|net|xyz|click|top|buzz|tk|ml|ga|cf|gq|icu|vip|info|io|app|gov\\.in|edu|me|ly|gl)(/[^\\s]*)?)",
        option = RegexOption.IGNORE_CASE
    )
    private val upiRegex = Regex("\\b[a-z0-9._-]{2,}@[a-z]{2,}\\b|upi://", RegexOption.IGNORE_CASE)
    private val phoneDigitsRegex = Regex("(\\+?\\d[\\d\\s-]{5,}\\d)")
    private val fileExtRegex = Regex("\\.(apk|exe|bat|cmd|scr|vbs|ps1|msi|jar|pdf|docx?|xlsx?|zip|rar)\\b", RegexOption.IGNORE_CASE)
    private val currencyRegex = Regex("(₹|rs\\.?\\s*\\d|\\binr\\s*\\d|\\d+\\s*(lakh|crore|thousand|k\\b))", RegexOption.IGNORE_CASE)

    private val pureGreetingSet = setOf(
        "hi", "hii", "hiii", "hello", "hey", "namaste", "namaskar", "pranam",
        "good morning", "good evening", "good afternoon", "kaise ho", "how are you",
        "नमस्ते", "हैलो", "हेलो"
    )

    private val creatorIdentityPhrases = listOf(
        "kisne banaya", "kisne bnaya", "banaya kisne", "bnaya kisne",
        "tumhe kisne", "tujhe kisne", "aapko kisne", "app kisne", "app ko kisne",
        "scamlens kisne", "ye app kisne", "yeh app kisne", "kisne develop",
        "kisne design", "kis company", "company ka naam", "company name",
        "who made you", "who created you", "who built you", "who developed you",
        "who made this app", "who created this app", "who built this app",
        "your creator", "your developer", "your founder", "your owner",
        "who is your creator", "who is your developer", "who is the developer",
        "developer kaun", "developer kon", "creator kaun", "creator kon",
        "founder kaun", "owner kaun", "tumhara developer", "tumhara creator",
        "developer name", "creator name", "developer ka naam", "creator ka naam",
        "ritesh technology", "किसने बनाया", "तुम्हें किसने बनाया", "आपको किसने बनाया",
        "डेवलपर कौन", "कंपनी का नाम"
    )

    private val cyberSecurityKeywords = listOf(
        "scam", "fraud", "phish", "phishing", "spam", "fake", "legit", "genuine",
        "safe", "unsafe", "safety", "risk", "risky", "danger", "dangerous", "threat",
        "hack", "hacked", "hacker", "malware", "virus", "trojan", "spyware", "ransomware",
        "suspicious", "spoof", "typosquat", "verify", "verification", "trust", "scammer",
        "cyber", "cybercrime", "1930", "complaint", "report", "block", "freeze",
        "sms", "whatsapp", "email", "mail", "message", "msg", "link", "url", "website",
        "webpage", "domain", "site", "qr", "barcode", "otp", "pin", "mpin", "upi",
        "cvv", "kyc", "pan", "aadhaar", "aadhar", "bank", "account", "card", "debit",
        "credit", "atm", "ifsc", "yono", "sbi", "hdfc", "icici", "axis", "pnb", "kotak",
        "gpay", "phonepe", "paytm", "bhim", "npci", "collect", "mandate", "autopay",
        "refund", "cashback", "lottery", "jackpot", "prize", "kbc", "winner", "reward",
        "parcel", "courier", "customs", "challan", "rto", "traffic", "electricity",
        "bill", "disconnection", "sim", "trai", "police", "cbi", "ncb", "ed",
        "digital arrest", "arrest", "warrant", "anydesk", "teamviewer", "quicksupport",
        "screen share", "apk", "file", "download", "install", "caller", "helpline",
        "customer care", "number", "phone", "call", "payment", "pay", "transfer",
        "deduct", "deducted", "debited", "credited", "olx", "delivered", "order",
        "amazon", "flipkart", "delhivery", "bluedart", "indpost", "scamlens",
        "ghotala", "thagi", "dhokha", "farzi", "nakli", "asli", "surakshit", "khatra",
        "khatarnak", "sandeh", "sandigdh", "janch", "jaanch", "bachav", "paise", "paisa",
        "khata", "kat gaye", "kata", "inaam", "inam", "lotari", "madad", "sahayata",
        "घोटाला", "ठगी", "फ्रॉड", "धोखा", "संदिग्ध", "सुरक्षित", "खतरनाक", "खतरा",
        "लिंक", "मैसेज", "संदेश", "नंबर", "कॉल", "ओटीपी", "पिन", "बैंक", "खाता",
        "लॉटरी", "इनाम", "फर्जी", "नकली", "असली", "अरेस्ट", "पुलिस", "साइबर",
        "बचाव", "रिपोर्ट", "मदद", "जांच", "स्कैन", "पैसे", "पैसा", "रिक्वेस्ट", "फाइल"
    )

    private val scanFollowUpTerms = listOf(
        "click", "open", "khol", "kholu", "kholna", "bharosa", "explain", "samjhao",
        "samjho", "kya karu", "kya kare", "this link",
        "ye link", "yeh link", "is link", "this url", "this site", "this scan",
        "isme", "iska", "iski", "iske", "score", "red flag", "advice", "salah"
    )

    private val appFeatureHelpKeywords = listOf(
        "scamlens technology", "scamlens", "menu", "subscribe", "subscription", "plan",
        "link device", "companion", "privacy list", "users/", "isolation", "chat folder",
        "chat history", "ai mode", "appearance", "theme", "events", "reminder", "notifications",
        "storage", "cache", "parental", "kid", "family", "accessibility", "font size",
        "high contrast", "app language", "marathi", "bengali", "tamil", "hindi", "hinglish",
        "help and feedback", "feedback", "share your app", "onboarding", "sms alert",
        "website connection", "मेन्यू", "प्राइवेसी", "पैरेंटल", "एक्सेसिबिलिटी", "भाषा",
        "स्टोरेज", "थीम", "नोटिफिकेशन", "ऐप कैसे", "फीचर", "फ़ीचर", "मदद कैसे"
    )

    fun isCreatorIdentityQuestion(text: String): Boolean {
        val lower = text.trim().lowercase()
        if (creatorIdentityPhrases.any { it in lower }) return true
        val asksAboutMaking = ("made" in lower || "created" in lower || "banaya" in lower || "bnaya" in lower ||
            "developer" in lower || "creator" in lower || "founder" in lower || "company" in lower)
        val targetsApp = ("you" in lower || "tum" in lower || "aap" in lower || "app" in lower ||
            "scamlens" in lower || "this" in lower || "yeh" in lower || "ye" in lower || "kaun" in lower || "who" in lower)
        return asksAboutMaking && targetsApp
    }

    fun evaluateAssistantInput(
        userMessage: String,
        activeScanContext: ScanResult? = null
    ): ScopeDecision {
        val trimmed = userMessage.trim()
        if (trimmed.isBlank()) {
            return ScopeDecision.LocalResponse(GREETING_REPLY, isOutOfScope = false)
        }
        val lower = trimmed.lowercase()
        val normalizedGreeting = lower.trimEnd('!', '.', '?', ' ')
        if (normalizedGreeting in pureGreetingSet) {
            return ScopeDecision.LocalResponse(GREETING_REPLY, isOutOfScope = false)
        }

        if (isCreatorIdentityQuestion(trimmed)) {
            return ScopeDecision.LocalResponse(CREATOR_IDENTITY_REPLY, isOutOfScope = false)
        }

        val hasArtifact = hasCyberArtifact(trimmed)
        val hasCyber = hasCyberKeyword(lower)
        val hasAppHelp = hasAppHelpKeyword(lower)

        if (hasArtifact || hasCyber || hasAppHelp) {
            return ScopeDecision.InScope(QueryIntent.SCAM_OR_APP)
        }

        if (activeScanContext != null && scanFollowUpTerms.any { it in lower }) {
            return ScopeDecision.InScope(QueryIntent.SCAM_OR_APP)
        }

        // Normal / general questions are answered directly by ScamLens technology AI — strictly short & crisp!
        return ScopeDecision.InScope(QueryIntent.GENERAL_SHORT)
    }

    private fun hasAppHelpKeyword(lower: String): Boolean =
        appFeatureHelpKeywords.any { it in lower }

    fun evaluateScannerInput(
        input: String,
        category: ScanCategory
    ): ScopeDecision {
        val trimmed = input.trim()
        if (trimmed.isBlank()) {
            return ScopeDecision.LocalResponse(
                message = "कृपया जांचने के लिए कोई SMS, लिंक, फ़ोन नंबर, UPI ID या फ़ाइल नाम दर्ज करें।",
                isOutOfScope = false
            )
        }
        if (isCreatorIdentityQuestion(trimmed)) {
            return ScopeDecision.LocalResponse(CREATOR_IDENTITY_REPLY, isOutOfScope = false)
        }
        return when (category) {
            ScanCategory.LINK,
            ScanCategory.UPI,
            ScanCategory.PHONE,
            ScanCategory.FILE,
            ScanCategory.QR,
            ScanCategory.TEXT -> ScopeDecision.InScope(QueryIntent.SCAM_OR_APP)
        }
    }

    private fun hasCyberArtifact(text: String): Boolean {
        return urlOrDomainRegex.containsMatchIn(text) ||
            upiRegex.containsMatchIn(text) ||
            phoneDigitsRegex.containsMatchIn(text) ||
            fileExtRegex.containsMatchIn(text) ||
            currencyRegex.containsMatchIn(text)
    }

    private fun hasCyberKeyword(lower: String): Boolean {
        return cyberSecurityKeywords.any { kw ->
            if (kw.all { it.isLetterOrDigit() } && kw.length <= 4) {
                Regex("\\b${Regex.escape(kw)}\\b").containsMatchIn(lower)
            } else {
                kw in lower
            }
        }
    }
}
