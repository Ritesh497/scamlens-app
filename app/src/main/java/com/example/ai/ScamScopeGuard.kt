package com.example.ai

import com.example.model.ScanCategory
import com.example.model.ScanResult

sealed class ScopeDecision {
    data object InScope : ScopeDecision()
    data class LocalResponse(
        val message: String,
        val isOutOfScope: Boolean
    ) : ScopeDecision()
}

/**
 * Fast, deterministic local scope & intent filter executed BEFORE any Gemini API call.
 * Handles creator identity locally and blocks non-scam/unrelated prompts immediately on-device.
 */
object ScamScopeGuard {

    const val OUT_OF_SCOPE_MESSAGE =
        "Yeh sawal aap kisi aur AI se pooch sakte hain. Mujhse only for aap scam ke related sawal pooch sakte hain."

    const val CREATOR_IDENTITY_REPLY =
        "Mujhe Ritesh Technology naam ki company ne banaya hai aur mere developer ka naam Ritesh hai."

    private const val GREETING_REPLY =
        "नमस्ते! मैं ScamLens AI सहायक हूँ। आप मुझसे किसी संदिग्ध SMS, लिंक, फोन नंबर, UPI ID, QR या ऑनलाइन फ्रॉड के बारे में पूछ सकते हैं।"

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
        "why", "kyu", "kyun", "kyon", "kaise", "how", "what", "kya", "should i",
        "click", "open", "khol", "kholu", "kholna", "bharosa", "explain", "samjhao",
        "samjho", "matlab", "batao", "next", "kya karu", "kya kare", "this link",
        "ye link", "yeh link", "is link", "this url", "this site", "this scan",
        "isme", "iska", "iski", "iske", "score", "red flag", "advice", "salah"
    )

    private val obviousOutOfScopePatterns = listOf(
        "prime minister", "president", "chief minister", "pradhanmantri", "pm of",
        "capital of", "rajdhani", "history of", "who invented", "who discovered",
        "who wrote", "who is the", "kahan hai", "kab hua", "photosynthesis",
        "quantum", "gravity", "black hole", "solar system", "planet", "biology", "chemistry",
        "physics", "geography", "taj mahal", "eiffel tower", "world war", "constitution",
        "gdp", "population", "currency of",
        "python", "javascript", "java code", "kotlin code", "c++", "html", "css", "sql",
        "write a program", "write code", "code likho", "program likho", "algorithm",
        "leetcode", "react", "node.js", "fix this bug", "regex for",
        "solve ", "calculate", "derivative", "integral", "algebra", "trigonometry",
        "square root", "kitna hota hai", "equation",
        "poem", "kavita", "shayari", "story", "kahani", "joke", "chutkula",
        "essay", "nibandh", "letter to", "leave application", "speech on", "resume",
        "recipe", "banane ki vidhi", "cook ", "biryani", "paneer", "pasta", "cake",
        "weather", "mausam", "temperature", "rain today", "forecast",
        "cricket", "ipl", "world cup", "football", "fifa", "virat", "rohit", "dhoni",
        "movie", "song", "lyrics", "gaana", "actor", "actress", "bollywood", "hollywood",
        "horoscope", "rashifal", "astrology", "kundli",
        "workout", "diet plan", "weight loss", "gym", "yoga",
        "translate ", "translation", "meaning of ", "synonym", "antonym",
        "travel", "hotel", "flight ticket", "itinerary", "best place to visit",
        "love advice", "girlfriend", "boyfriend", "exam tips", "homework"
    )

    private val generalQuestionStarts = listOf(
        "who is ", "who was ", "what is ", "what are ", "where is ", "when was ", "when did ",
        "why is ", "why does ", "how to make ", "how to cook ", "how tall ", "how old ",
        "tell me about ", "explain ", "define ", "write a ", "write an ", "give me a ",
        "generate a ", "create a ", "kya hai ", "kaun tha ", "kaun hai ", "batao "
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
        val hasCyberKeyword = hasCyberKeyword(lower)
        val hasOutOfScopeTopic = hasObviousOutOfScopeTopic(lower)

        if (hasOutOfScopeTopic && !hasArtifact && !hasCyberKeyword) {
            return ScopeDecision.LocalResponse(OUT_OF_SCOPE_MESSAGE, isOutOfScope = true)
        }

        if (hasArtifact || hasCyberKeyword) {
            return ScopeDecision.InScope
        }

        if (activeScanContext != null && !hasOutOfScopeTopic) {
            val isFollowUpAboutScan = scanFollowUpTerms.any { it in lower }
            if (isFollowUpAboutScan) {
                return ScopeDecision.InScope
            }
        }

        return ScopeDecision.LocalResponse(OUT_OF_SCOPE_MESSAGE, isOutOfScope = true)
    }

    fun evaluateScannerInput(
        input: String,
        category: ScanCategory
    ): ScopeDecision {
        val trimmed = input.trim()
        if (trimmed.isBlank()) {
            return ScopeDecision.LocalResponse(OUT_OF_SCOPE_MESSAGE, isOutOfScope = true)
        }
        val lower = trimmed.lowercase()

        if (isCreatorIdentityQuestion(trimmed)) {
            return ScopeDecision.LocalResponse(CREATOR_IDENTITY_REPLY, isOutOfScope = false)
        }

        val hasArtifact = hasCyberArtifact(trimmed)
        val hasCyberKeyword = hasCyberKeyword(lower)
        val hasOutOfScopeTopic = hasObviousOutOfScopeTopic(lower)

        return when (category) {
            ScanCategory.LINK -> {
                if (urlOrDomainRegex.containsMatchIn(trimmed) || hasCyberKeyword) {
                    ScopeDecision.InScope
                } else {
                    ScopeDecision.LocalResponse(OUT_OF_SCOPE_MESSAGE, isOutOfScope = true)
                }
            }
            ScanCategory.UPI -> {
                if (upiRegex.containsMatchIn(trimmed) || ("@" in trimmed && !hasOutOfScopeTopic)) {
                    ScopeDecision.InScope
                } else if (hasOutOfScopeTopic || !hasCyberKeyword) {
                    ScopeDecision.LocalResponse(OUT_OF_SCOPE_MESSAGE, isOutOfScope = true)
                } else {
                    ScopeDecision.InScope
                }
            }
            ScanCategory.PHONE -> {
                val digitCount = trimmed.count { it.isDigit() }
                if (digitCount >= 4 && !hasOutOfScopeTopic) {
                    ScopeDecision.InScope
                } else if (hasOutOfScopeTopic || digitCount < 3) {
                    ScopeDecision.LocalResponse(OUT_OF_SCOPE_MESSAGE, isOutOfScope = true)
                } else {
                    ScopeDecision.InScope
                }
            }
            ScanCategory.FILE -> {
                if (fileExtRegex.containsMatchIn(trimmed) || hasCyberKeyword) {
                    ScopeDecision.InScope
                } else {
                    ScopeDecision.LocalResponse(OUT_OF_SCOPE_MESSAGE, isOutOfScope = true)
                }
            }
            ScanCategory.QR -> {
                if (hasArtifact || hasCyberKeyword || !hasOutOfScopeTopic) {
                    ScopeDecision.InScope
                } else {
                    ScopeDecision.LocalResponse(OUT_OF_SCOPE_MESSAGE, isOutOfScope = true)
                }
            }
            ScanCategory.TEXT -> {
                if (hasArtifact || hasCyberKeyword || currencyRegex.containsMatchIn(trimmed)) {
                    ScopeDecision.InScope
                } else if (hasOutOfScopeTopic || looksLikeGeneralQuestion(lower)) {
                    ScopeDecision.LocalResponse(OUT_OF_SCOPE_MESSAGE, isOutOfScope = true)
                } else if (trimmed.length < 18 && !trimmed.contains("\n")) {
                    ScopeDecision.LocalResponse(OUT_OF_SCOPE_MESSAGE, isOutOfScope = true)
                } else {
                    ScopeDecision.InScope
                }
            }
        }
    }

    private fun hasCyberArtifact(text: String): Boolean {
        return urlOrDomainRegex.containsMatchIn(text) ||
            upiRegex.containsMatchIn(text) ||
            phoneDigitsRegex.containsMatchIn(text) ||
            fileExtRegex.containsMatchIn(text)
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

    private fun hasObviousOutOfScopeTopic(lower: String): Boolean {
        if (obviousOutOfScopePatterns.any { it in lower }) return true
        if (Regex("^\\s*\\d+\\s*[+\\-*/x×÷]\\s*\\d+\\s*[=?]*\\s*$", RegexOption.IGNORE_CASE).matches(lower)) {
            return true
        }
        return false
    }

    private fun looksLikeGeneralQuestion(lower: String): Boolean {
        return generalQuestionStarts.any { lower.startsWith(it) } ||
            (lower.endsWith("?") && !hasCyberKeyword(lower))
    }
}
