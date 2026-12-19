package com.example.model

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val englishLabel: String,
    val welcomePhrase: String,
    val homeGreetingPrefix: String
) {
    HINDI(
        code = "hi",
        nativeLabel = "हिन्दी (Hindi)",
        englishLabel = "Hindi",
        welcomePhrase = "ScamLens सुरक्षा सक्रिय है",
        homeGreetingPrefix = "नमस्ते"
    ),
    ENGLISH(
        code = "en",
        nativeLabel = "English",
        englishLabel = "English",
        welcomePhrase = "ScamLens Protection Active",
        homeGreetingPrefix = "Hello"
    ),
    HINGLISH(
        code = "hi-Latn",
        nativeLabel = "Hinglish (Hindi + English)",
        englishLabel = "Hinglish",
        welcomePhrase = "ScamLens Protection Active Hai",
        homeGreetingPrefix = "Namaste"
    ),
    MARATHI(
        code = "mr",
        nativeLabel = "मराठी (Marathi)",
        englishLabel = "Marathi",
        welcomePhrase = "ScamLens संरक्षण सक्रिय आहे",
        homeGreetingPrefix = "नमस्कार"
    ),
    BENGALI(
        code = "bn",
        nativeLabel = "বাংলা (Bengali)",
        englishLabel = "Bengali",
        welcomePhrase = "ScamLens সুরক্ষা সক্রিয়",
        homeGreetingPrefix = "নমস্কার"
    ),
    TAMIL(
        code = "ta",
        nativeLabel = "தமிழ் (Tamil)",
        englishLabel = "Tamil",
        welcomePhrase = "ScamLens பாதுகாப்பு செயலில்",
        homeGreetingPrefix = "வணக்கம்"
    );

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.find { it.code.equals(code, ignoreCase = true) } ?: HINDI
    }
}

enum class SubscriptionPlan(
    val id: String,
    val title: String,
    val badge: String,
    val priceLabel: String,
    val benefits: List<String>
) {
    FREE_SHIELD(
        id = "free_shield",
        title = "Free Shield",
        badge = "ACTIVE BASE",
        priceLabel = "₹0 / हमेशा निःशुल्क",
        benefits = listOf(
            "SMS, लिंक, फ़ोन नंबर व UPI स्कैनिंग",
            "ScamLens technology AI सहायता",
            "1930 साइबर क्राइम हेल्पलाइन त्वरित मदद"
        )
    ),
    PRO_GUARD(
        id = "pro_guard",
        title = "ScamLens Pro",
        badge = "PRO INTELLIGENCE",
        priceLabel = "₹99 / माह",
        benefits = listOf(
            "रीयल-टाइम संदेश व QR डीप AI विश्लेषण",
            "3 लिंक किए गए डिवाइस तक सिंक सपोर्ट",
            "प्राथमिकता जाँच परिणाम सूचना (SMS/Email हुक)"
        )
    ),
    FAMILY_SHIELD(
        id = "family_shield",
        title = "Family Guardian",
        badge = "PARENTAL + FAMILY",
        priceLabel = "₹199 / माह",
        benefits = listOf(
            "पूरे परिवार व बच्चों के लिए पैरेंटल कंट्रोल",
            "वरिष्ठ नागरिकों हेतु एक्सेसिबिलिटी सुरक्षा मोड",
            "सभी 3 कंपैनियन डिवाइस पर लाइव अलर्ट"
        )
    );

    companion object {
        fun fromId(id: String): SubscriptionPlan =
            entries.find { it.id == id } ?: FREE_SHIELD
    }
}

data class LinkedDevice(
    val id: String,
    val name: String,
    val sourceApp: String,
    val linkedAtMillis: Long = System.currentTimeMillis()
)

data class SafetyEvent(
    val id: String,
    val title: String,
    val scheduleLabel: String,
    val enabled: Boolean = true
)

data class ParentalControlSettings(
    val blockHighRiskLinks: Boolean = true,
    val apkInstallGuard: Boolean = true,
    val upiPinLockWarning: Boolean = true,
    val kidSafeFilter: Boolean = false
)

data class AccessibilitySettings(
    val fontScaleMultiplier: Float = 1.0f,
    val highContrastBorders: Boolean = false,
    val voiceAssistSummary: Boolean = true
)

data class NotificationPreferences(
    val scanVerdictAlerts: Boolean = true,
    val highRiskPushAlerts: Boolean = true,
    val sendVerdictToSignedInContact: Boolean = true
)

data class VerdictNotificationReceipt(
    val id: String,
    val targetContact: String,
    val categoryLabel: String,
    val verdictLabel: String,
    val riskScore: Int,
    val summary: String,
    val deliveredViaBackend: Boolean,
    val timestampMillis: Long = System.currentTimeMillis()
)

enum class MenuSection(val order: Int, val title: String, val subtitle: String) {
    SUBSCRIBE(1, "Subscribe", "प्लान, लाभ और सदस्यता स्थिति"),
    LINK_DEVICE(2, "Link Device", "WhatsApp / चैट मैसेज जांच के लिए 3 डिवाइस जोड़ें"),
    ACCOUNTS_PRIVACY(3, "Accounts और Privacy List", "अकाउंट जानकारी और users/{userId} प्राइवेसी"),
    MY_CHATS(4, "अपनी Chats", "समूहबद्ध जांच और चैट सत्र इतिहास"),
    AI_MODE_CHATS(5, "AI Mode Chats", "ScamLens technology AI के अलग-अलग चैट फ़ोल्डर"),
    APPEARANCE_THEME(6, "Appearance / Theme", "लाइट, डार्क व 5 डैशबोर्ड थीम्स"),
    EVENTS(7, "Events", "सुरक्षा रिमाइंडर और शेड्यूल इवेंट्स"),
    NOTIFICATIONS(8, "Notifications", "जाँच परिणाम सूचना व ईमेल/मोबाइल डिलीवरी"),
    STORAGE_DATA(9, "Storage and Data", "स्टोरेज उपयोग, कैश और डेटा नियंत्रण"),
    PARENTAL_CONTROL(10, "Parental Control", "परिवार व बच्चों की ऑनलाइन सुरक्षा नियम"),
    ACCESSIBILITY(11, "Accessibility", "फ़ॉन्ट आकार, हाई-कंट्रास्ट और पढ़ने में आसानी"),
    APP_LANGUAGE(12, "App Language", "English, हिन्दी, Hinglish, मराठी, বাংলা, தமிழ்"),
    HELP_FEEDBACK(13, "Help and Feedback", "केवल ईमेल सहायता व AI गाइडेंस"),
    SHARE_APP(14, "Share Your App", "WhatsApp, Facebook, Instagram, Snapchat, SMS, Email")
}
