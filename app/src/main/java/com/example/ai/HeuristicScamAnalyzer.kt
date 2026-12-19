package com.example.ai

import com.example.model.AnalysisEngine
import com.example.model.ScanCategory
import com.example.model.ScanResult
import java.net.URI

object HeuristicScamAnalyzer {

    private val highRiskKeywords = listOf(
        "otp", "cvv", "mpin", "pin", "kyc", "pan update", "aadhaar", "aadhar",
        "account blocked", "account suspend", "suspended", "deactivate",
        "lottery", "jackpot", "25 lakh", "25,00,000", "crore", "won rs", "winner",
        "kbc", "processing fee", "registration fee", "customs duty", "parcel seized",
        "digital arrest", "cbi", "ncb", "trai", "sim block", "electricity bill",
        "power cut", "disconnection", "anydesk", "teamviewer", "quicksupport",
        "apk", "refund link", "cashback claim", "prize money", "click immediately"
    )

    private val urgencyPatterns = listOf(
        "urgent", "immediately", "within 24 hours", "within 2 hours", "today only",
        "last warning", "final notice", "expire today", "तुरंत", "अभी", "बंद हो जाएगा",
        "लॉटरी", "इनाम", "कलेक्ट रिक्वेस्ट"
    )

    private val suspiciousTlds = listOf(
        ".xyz", ".click", ".top", ".buzz", ".tk", ".ml", ".ga", ".cf", ".gq",
        ".icu", ".vip", ".work", ".loan", ".win", ".bid", ".club", ".info"
    )

    private val shorteners = listOf(
        "bit.ly", "tinyurl.com", "cutt.ly", "rb.gy", "is.gd", "t.co", "ow.ly", "shorturl.at"
    )

    private val impersonatedBrands = listOf(
        "sbi", "hdfc", "icici", "axis", "kotak", "pnb", "paytm", "phonepe", "gpay",
        "npci", "uidai", "epfo", "indpost", "bluedart", "delhivery", "amazon", "flipkart"
    )

    private val officialDomains = listOf(
        "sbi.co.in", "onlinesbi.sbi", "hdfcbank.com", "icicibank.com", "axisbank.com",
        "npci.org.in", "uidai.gov.in", "cybercrime.gov.in", "amazon.in", "flipkart.com",
        "delhivery.com", "bluedart.com", "paytm.com", "phonepe.com"
    )

    private val dangerousExtensions = listOf(
        ".apk", ".exe", ".bat", ".cmd", ".scr", ".vbs", ".ps1", ".msi", ".jar"
    )

    fun analyze(
        input: String,
        category: ScanCategory,
        fallbackReason: String? = null
    ): ScanResult {
        val trimmed = input.trim()
        val lower = trimmed.lowercase()
        val flags = mutableListOf<String>()
        var score = 10

        when (category) {
            ScanCategory.TEXT -> {
                score = analyzeText(lower, flags)
            }
            ScanCategory.LINK -> {
                score = analyzeUrl(trimmed, lower, flags)
            }
            ScanCategory.FILE -> {
                score = analyzeFile(trimmed, lower, flags)
            }
            ScanCategory.PHONE -> {
                score = analyzePhone(trimmed, flags)
            }
            ScanCategory.UPI -> {
                score = analyzeUpi(trimmed, lower, flags)
            }
            ScanCategory.QR -> {
                score = analyzeQrPayload(trimmed, lower, flags)
            }
        }

        val clampedScore = score.coerceIn(4, 98)
        val verdict = ScanResult.verdictForScore(clampedScore)

        val adviceHindi = buildHindiAdvice(category, verdict, flags)
        val safeReply = buildSafeReplyHindi(verdict, category)
        val sourceInsight = when (category) {
            ScanCategory.LINK -> extractDomain(trimmed)?.let { "Domain inspected: $it" }
                ?: "URL pattern & domain structure check"
            ScanCategory.FILE -> "File extension & double-extension signature scan"
            ScanCategory.PHONE -> "Caller number prefix & spam pattern analysis"
            ScanCategory.UPI -> "UPI VPA handle & collect-trap heuristic"
            ScanCategory.QR -> "QR payload protocol & destination scan"
            ScanCategory.TEXT -> "Intent, urgency, credential & phishing keyword scan"
        }

        val summary = when (verdict) {
            com.example.model.VerdictLevel.SAFE ->
                "कोई बड़ा स्कैम पैटर्न नहीं मिला — संदेश सुरक्षित प्रतीत होता है।"
            com.example.model.VerdictLevel.SUSPICIOUS ->
                "संदिग्ध संकेत मिले हैं — किसी भी लिंक या पेमेंट से पहले सत्यापन करें।"
            com.example.model.VerdictLevel.HIGH_RISK ->
                "सावधान! यह हाई-रिस्क घोटाला (Scam) लगता है — तुरंत बचें।"
        }

        return ScanResult(
            snippet = trimmed.replace('\n', ' ').take(96),
            fullInput = trimmed,
            category = category,
            riskScore = clampedScore,
            verdict = verdict,
            summary = summary,
            redFlags = if (flags.isEmpty()) listOf("No critical threat signatures detected") else flags.distinct(),
            sourceInsight = sourceInsight,
            aiAdviceHindi = adviceHindi,
            safeReplyHindi = safeReply,
            engine = AnalysisEngine.RULE_FALLBACK,
            fallbackReason = fallbackReason
        )
    }

    private fun analyzeText(lower: String, flags: MutableList<String>): Int {
        var score = 8
        val matchedKeywords = highRiskKeywords.filter { it in lower }
        if (matchedKeywords.isNotEmpty()) {
            score += (matchedKeywords.size * 18).coerceAtMost(54)
            flags.add("High-risk keywords: ${matchedKeywords.take(4).joinToString(", ")}")
        }

        val matchedUrgency = urgencyPatterns.filter { it in lower }
        if (matchedUrgency.isNotEmpty()) {
            score += (matchedUrgency.size * 14).coerceAtMost(28)
            flags.add("Fake urgency / fear tactic: ${matchedUrgency.take(3).joinToString(", ")}")
        }

        // Check embedded URLs inside SMS/WhatsApp text
        val urlRegex = Regex("https?://[^\\s]+|www\\.[^\\s]+")
        val urls = urlRegex.findAll(lower).map { it.value }.toList()
        if (urls.isNotEmpty()) {
            val urlScore = urls.maxOf { analyzeUrl(it, it, flags) }
            if (urlScore > 40) {
                score = maxOf(score, urlScore)
            } else {
                score += 8
            }
        }

        // Official-looking delivery/OTP without action links tends to be safer
        if (flags.isEmpty() && ("delivered" in lower || "otp" !in lower && "kyc" !in lower)) {
            score = 12
        }
        if ("do not share" in lower && "http" !in lower && matchedUrgency.isEmpty()) {
            score = 14
            flags.add("Standard bank security reminder (no phishing link)")
        }

        return score
    }

    private fun analyzeUrl(raw: String, lower: String, flags: MutableList<String>): Int {
        var score = 12
        val domain = extractDomain(raw).orEmpty().lowercase()

        if (officialDomains.any { domain == it || domain.endsWith(".$it") }) {
            flags.add("Verified official domain: $domain")
            return 10
        }

        if (lower.startsWith("http://")) {
            score += 22
            flags.add("Unencrypted HTTP link (no SSL/HTTPS)")
        }

        if (suspiciousTlds.any { domain.endsWith(it) || it in lower }) {
            score += 36
            flags.add("High-risk domain extension (.xyz / .click / .top / free TLD)")
        }

        if (shorteners.any { it in domain }) {
            score += 28
            flags.add("Hidden destination via URL shortener ($domain)")
        }

        val brandInUrl = impersonatedBrands.firstOrNull { it in domain || it in lower }
        if (brandInUrl != null && officialDomains.none { domain.endsWith(it) }) {
            score += 38
            flags.add("Possible brand typosquatting / impersonation ($brandInUrl)")
        }

        if (Regex("\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}").containsMatchIn(domain)) {
            score += 42
            flags.add("Raw IP address used instead of domain name")
        }

        if ("@" in raw) {
            score += 30
            flags.add("Deceptive '@' redirect trick in URL")
        }

        if (lower.endsWith(".apk") || ".apk?" in lower) {
            score += 45
            flags.add("Direct Android APK download link (malware risk)")
        }

        if (listOf("kyc", "verify", "reward", "claim", "refund", "login").any { it in lower }) {
            score += 18
            flags.add("Phishing path keyword detected in URL")
        }

        return score
    }

    private fun analyzeFile(raw: String, lower: String, flags: MutableList<String>): Int {
        var score = 10
        val extHit = dangerousExtensions.firstOrNull { lower.endsWith(it) }
        if (extHit != null) {
            score += 65
            flags.add("Executable/Installer file ($extHit) — high malware risk")
        }

        if (Regex("\\.(pdf|jpg|jpeg|png|doc|docx)\\.(apk|exe|bat|scr|vbs)$").containsMatchIn(lower)) {
            score += 25
            flags.add("Double extension spoofing (disguised as document/photo)")
        }

        val lureWords = listOf("kyc", "challan", "rto", "wedding", "invite", "sbi", "hdfc", "pmkisan", "apk")
        val matchedLure = lureWords.filter { it in lower }
        if (matchedLure.isNotEmpty() && extHit != null) {
            score += 18
            flags.add("Common scam lure filename (${matchedLure.joinToString(", ")})")
        }

        if (extHit == null && (lower.endsWith(".pdf") || lower.endsWith(".png") || lower.endsWith(".jpg"))) {
            score = 16
            flags.add("Standard document/image extension — verify sender before opening")
        } else if (extHit == null && flags.isEmpty()) {
            score = 28
            flags.add("Unknown file type — scan with antivirus if from unknown sender")
        }

        return score
    }

    private fun analyzePhone(raw: String, flags: MutableList<String>): Int {
        val digits = raw.filter { it.isDigit() || it == '+' }
        val clean10 = digits.takeLast(10)
        var score = 18

        if (digits.startsWith("+") && !digits.startsWith("+91")) {
            score += 48
            flags.add("International / VoIP country code (${digits.take(4)}) — common WhatsApp/voice scam vector")
        }

        if (clean10.length != 10 && !digits.startsWith("1800") && !digits.startsWith("1930")) {
            score += 32
            flags.add("Unusual phone number length or spoofed caller ID")
        }

        if (digits.startsWith("140") || digits.startsWith("160")) {
            score += 24
            flags.add("Telemarketing / automated promotional header (140/160 series)")
        }

        if (Regex("(\\d)\\1{4,}").containsMatchIn(clean10)) {
            score += 30
            flags.add("Suspicious repeating-digit pattern (often used in fake helpline ads)")
        }

        if (clean10.startsWith("70") || clean10.startsWith("62") || digits.contains("xx", ignoreCase = true)) {
            score += 22
            flags.add("Verify caller identity — never trust 'Customer Care' numbers found on Google Search")
        }

        if (digits == "1930") {
            flags.clear()
            flags.add("Official National Cyber Crime Helpline (1930)")
            return 5
        }

        if (flags.isEmpty()) {
            flags.add("No spam prefix matched — still never share OTP or screen-share on call")
            score = 22
        }
        return score
    }

    private fun analyzeUpi(raw: String, lower: String, flags: MutableList<String>): Int {
        var score = 16
        if ("@" !in lower && !lower.startsWith("upi://")) {
            flags.add("Invalid UPI ID format (missing '@' handle like name@bank)")
            return 45
        }

        val scamUpiTerms = listOf(
            "cashback", "reward", "prize", "lottery", "refund", "kyc", "support",
            "helpline", "care", "verify", "claim", "winner", "bonus", "gift"
        )
        val matchedTerms = scamUpiTerms.filter { it in lower }
        if (matchedTerms.isNotEmpty()) {
            score += 52
            flags.add("Deceptive UPI handle keywords: ${matchedTerms.joinToString(", ")}")
        }

        if ("upi://pay" in lower && ("am=" in lower || "mode=02" in lower || "collect" in lower)) {
            score += 36
            flags.add("Pre-filled payment/collect URI — approving deducts money from your account")
        }

        val knownHandles = listOf("@okaxis", "@okicici", "@oksbi", "@okhdfcbank", "@ybl", "@ibl", "@axl", "@paytm", "@upi")
        val handle = lower.substringAfter("@", "").substringBefore("?").let { "@$it" }
        if (handle.length > 1 && knownHandles.none { handle.startsWith(it) }) {
            score += 18
            flags.add("Uncommon UPI PSP handle ($handle) — verify recipient name before paying")
        }

        if (flags.isEmpty()) {
            flags.add("Valid UPI VPA format — remember: receiving money NEVER requires your UPI PIN")
            score = 20
        }
        return score
    }

    private fun analyzeQrPayload(raw: String, lower: String, flags: MutableList<String>): Int {
        return when {
            lower.startsWith("upi://") -> {
                flags.add("Payment QR detected (UPI URI)")
                maxOf(42, analyzeUpi(raw, lower, flags))
            }
            lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("www.") -> {
                flags.add("URL embedded inside QR code")
                analyzeUrl(raw, lower, flags)
            }
            else -> {
                flags.add("Text QR payload inspected")
                analyzeText(lower, flags)
            }
        }
    }

    private fun extractDomain(url: String): String? {
        return try {
            val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
            URI(normalized).host?.removePrefix("www.")
        } catch (_: Exception) {
            null
        }
    }

    private fun buildHindiAdvice(
        category: ScanCategory,
        verdict: com.example.model.VerdictLevel,
        flags: List<String>
    ): String {
        return when (verdict) {
            com.example.model.VerdictLevel.HIGH_RISK -> when (category) {
                ScanCategory.FILE ->
                    "यह फाइल (.apk / .exe) खतरनाक हो सकती है। इसे बिल्कुल इंस्टॉल या ओपन न करें। अज्ञात WhatsApp फाइलें आपका बैंकिंग डेटा और OTP चुरा सकती हैं। तुरंत डिलीट करें।"
                ScanCategory.UPI, ScanCategory.QR ->
                    "सावधान! पैसे प्राप्त करने या कैशबैक लेने के लिए कभी भी UPI PIN नहीं डालना होता। इस लिंक/QR पर PIN डालने से आपके खाते से पैसे कट जाएंगे। तुरंत मना करें।"
                ScanCategory.PHONE ->
                    "यह नंबर संदिग्ध या स्पैम पैटर्न से मेल खाता है। खुद को बैंक, पुलिस या कूरियर बताने वालों को कभी OTP, आधार या स्क्रीन-शेयरिंग न दें।"
                else ->
                    "यह एक खतरनाक फ़िशिंग/घोटाला प्रयास है। दिए गए लिंक पर क्लिक न करें, न ही OTP, PIN या KYC जानकारी साझा करें। तुरंत नंबर ब्लॉक करें और धोखाधड़ी होने पर 1930 पर कॉल करें।"
            }

            com.example.model.VerdictLevel.SUSPICIOUS ->
                "इसमें कुछ संदिग्ध संकेत मिले हैं (${flags.firstOrNull() ?: "अज्ञात स्रोत"})। बिना आधिकारिक वेबसाइट या बैंक ऐप से पुष्टि किए कोई पेमेंट, क्लिक या जानकारी साझा न करें।"

            com.example.model.VerdictLevel.SAFE ->
                "प्रारंभिक जांच में कोई बड़ा खतरा नहीं दिखा, फिर भी हमेशा सतर्क रहें: कभी किसी के साथ OTP, UPI PIN या निजी पासवर्ड साझा न करें।"
        }
    }

    fun buildSafeReplyHindi(
        verdict: com.example.model.VerdictLevel,
        category: ScanCategory = ScanCategory.TEXT
    ): String {
        return when (verdict) {
            com.example.model.VerdictLevel.HIGH_RISK ->
                "नमस्ते, मैं किसी अनवेरिफाइड लिंक, KYC या पेमेंट रिक्वेस्ट पर क्लिक या OTP/PIN साझा नहीं करता। कृपया आधिकारिक बैंक शाखा या ऐप से ही संपर्क करें।"
            com.example.model.VerdictLevel.SUSPICIOUS ->
                "कृपया इस जानकारी की आधिकारिक वेबसाइट या कस्टमर केयर से पुष्टि भेजें। मैं बिना सत्यापन के कोई लिंक नहीं खोलूंगा या पेमेंट नहीं करूंगा।"
            com.example.model.VerdictLevel.SAFE ->
                if (category == ScanCategory.UPI) {
                    "कृपया आधिकारिक नाम कन्फर्म करें, उसके बाद ही मैं वेरिफाइड UPI से पेमेंट करूंगा।"
                } else {
                    "धन्यवाद, जानकारी प्राप्त हुई। सुरक्षित रहने के लिए मैं आधिकारिक ऐप से ही जांच करूंगा।"
                }
        }
    }

    fun assistantFallbackReply(
        userMessage: String,
        activeScanContext: com.example.model.ScanResult? = null,
        isGeneralShort: Boolean = false
    ): String {
        if (activeScanContext != null) {
            val statusLine = "स्कैन सारांश (${activeScanContext.verdict.label} — ${activeScanContext.riskScore}/100): ${activeScanContext.summary}"
            val flagsBlock = if (activeScanContext.redFlags.isNotEmpty()) {
                "\n\nमुख्य संकेत:\n" + activeScanContext.redFlags.joinToString("\n") { "• $it" }
            } else ""
            val adviceLine = activeScanContext.aiAdviceHindi
            return "$statusLine$flagsBlock\n\nक्या करें:\n$adviceLine\n\nसुरक्षित जवाब सुझाव: ${activeScanContext.safeReplyHindi}\n\n(ScamLens technology AI • ऑफलाइन सुरक्षा इंजन सक्रिय — OTP/PIN साझा न करें, धोखाधड़ी पर 1930 पर कॉल करें।)"
        }
        val lower = userMessage.lowercase()
        return when {
            "menu" in lower || "feature" in lower || "subscribe" in lower || "link device" in lower ||
                "parental" in lower || "accessibility" in lower || "language" in lower || "privacy" in lower ||
                "मेन्यू" in lower || "फ़ीचर" in lower || "प्राइवेसी" in lower ->
                "मैं ScamLens technology AI हूँ (by Ritesh Technology)। You टैब के नीचे मेन्यू में 14 विकल्प हैं:\n" +
                    "• Subscribe, Link Device (3 डिवाइस तक व WhatsApp संदेश जाँच), Accounts & Privacy List (हर यूज़र के लिए अलग users/{userId} डेटा स्पेस)\n" +
                    "• अपनी Chats, AI Mode Chats (हर बातचीत अलग चैट फ़ोल्डर में सेव), Appearance/Theme (5 थीम्स), Events, Notifications (SMS अलर्ट सहमति व रसीद)\n" +
                    "• Storage & Data, Parental Control, Accessibility, App Language (Hindi / English / Hinglish + क्षेत्रीय भाषाएँ), Help & Feedback (केवल ईमेल सहायता) और Share Your App।"
            "upi" in lower || "qr" in lower || "pin" in lower || "gpay" in lower || "phonepe" in lower ->
                "UPI सुरक्षा विश्लेषण:\n" +
                    "1. मुख्य नियम: पैसे प्राप्त करने या कैशबैक लेने के लिए कभी भी UPI PIN नहीं डालना होता।\n" +
                    "2. बड़ा खतरा: Collect Request या QR कोड पर PIN डालने से आपके खाते से पैसे कट जाएंगे।\n" +
                    "3. तुरंत कदम: ऐसी रिक्वेस्ट को Decline करें और Sender को ब्लॉक करें।\n" +
                    "4. शिकायत: अगर पैसे कट जाएं तो तुरंत 1930 पर कॉल करें या cybercrime.gov.in पर रिपोर्ट दर्ज करें।"
            "kyc" in lower || "sbi" in lower || "bank" in lower || "otp" in lower ->
                "बैंक / KYC सुरक्षा विश्लेषण:\n" +
                    "1. खतरा संकेत: कोई भी असली बैंक WhatsApp, SMS लिंक या कॉल पर KYC अपडेट या OTP नहीं मांगता।\n" +
                    "2. नुकसान का तरीका: नकली .xyz / .click लिंक आपकी नेट-बैंकिंग जानकारी और OTP चुरा सकते हैं।\n" +
                    "3. सही तरीका: हमेशा केवल बैंक के आधिकारिक ऐप या नज़दीकी शाखा से ही KYC जांचें।\n" +
                    "4. आपात मदद: OTP साझा हो गया हो तो तुरंत बैंक से खाता लॉक कराएं और 1930 पर शिकायत करें।"
            "police" in lower || "arrest" in lower || "cbi" in lower || "parcel" in lower ->
                "डिजिटल अरेस्ट / पार्सल स्कैम विश्लेषण:\n" +
                    "1. सच्चाई: 'डिजिटल अरेस्ट' या वीडियो कॉल पर पैसे मांगने वाले केस 100% फर्जी होते हैं।\n" +
                    "2. पहचान: असली पुलिस, CBI या ED कभी भी UPI/RTGS से 'जांच शुल्क' ट्रांसफर करने को नहीं कहती।\n" +
                    "3. तुरंत कदम: डरें नहीं, कॉल तुरंत काटें और स्क्रीन रिकॉर्डिंग/नंबर सुरक्षित रखें।\n" +
                    "4. रिपोर्ट: तुरंत 1930 या cybercrime.gov.in पर शिकायत दर्ज करें।"
            "fraud" in lower || "lost" in lower || "money" in lower || "गए" in lower || "ठगी" in lower ->
                "तुरंत उठाने वाले कदम (Golden Hour):\n" +
                    "1. राष्ट्रीय साइबर हेल्पलाइन **1930** पर अभी कॉल करें।\n" +
                    "2. **cybercrime.gov.in** पर ट्रांज़ैक्शन ID व स्क्रीनशॉट के साथ शिकायत दर्ज करें।\n" +
                    "3. अपने बैंक कस्टमर केयर को कॉल करके खाता/कार्ड/UPI तुरंत फ्रीज़ करवाएं।\n" +
                    "4. संदिग्ध नंबर व लिंक किसी के साथ शेयर न करें और न ही दोबारा कॉल उठाएं।"
            isGeneralShort ->
                "नेटवर्क संपर्क अभी उपलब्ध नहीं है। कृपया Retry दबाएं — ScamLens technology AI आपको इसका सटीक व संक्षिप्त जवाब तुरंत देगा।"
            else ->
                "मैं ScamLens technology AI हूँ (by Ritesh Technology)। अभी नेटवर्क धीमा होने से ऑफलाइन सुरक्षा इंजन सक्रिय है — आप कोई भी संदिग्ध SMS, लिंक, फ़ोन नंबर या UPI ID Scan टैब में जांच सकते हैं या Retry करके दोबारा पूछ सकते हैं।"
        }
    }
}
