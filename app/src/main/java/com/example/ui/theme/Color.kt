package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Semantic Risk & Status Colors (consistent across all 5 themes)
val SafeGreen = Color(0xFF10B981)
val SafeGreenSoft = Color(0xFF064E3B)
val SuspiciousAmber = Color(0xFFF59E0B)
val SuspiciousAmberSoft = Color(0xFF78350F)
val DangerCrimson = Color(0xFFEF4444)
val DangerCrimsonSoft = Color(0xFF7F1D1D)
val CyanAccent = Color(0xFF38BDF8)

enum class ScamLensThemeId(
    val id: String,
    val displayName: String,
    val hindiLabel: String,
    val previewPrimary: Color,
    val previewBackground: Color,
    val previewSurface: Color,
    val isDark: Boolean
) {
    CYBER_NAVY(
        id = "cyber_navy",
        displayName = "Cyber Navy",
        hindiLabel = "डिफ़ॉल्ट डार्क",
        previewPrimary = Color(0xFF10B981),
        previewBackground = Color(0xFF070D14),
        previewSurface = Color(0xFF0F1924),
        isDark = true
    ),
    EMERALD_MATRIX(
        id = "emerald_matrix",
        displayName = "Emerald Matrix",
        hindiLabel = "मैट्रिक्स ग्रीन",
        previewPrimary = Color(0xFF22C55E),
        previewBackground = Color(0xFF040F0A),
        previewSurface = Color(0xFF0B1F16),
        isDark = true
    ),
    OBSIDIAN_GOLD(
        id = "obsidian_gold",
        displayName = "Obsidian Gold",
        hindiLabel = "गोल्ड शील्ड",
        previewPrimary = Color(0xFFF59E0B),
        previewBackground = Color(0xFF0B0A08),
        previewSurface = Color(0xFF17140F),
        isDark = true
    ),
    COBALT_SENTINEL(
        id = "cobalt_sentinel",
        displayName = "Cobalt Sentinel",
        hindiLabel = "कोबाल्ट ब्लू",
        previewPrimary = Color(0xFF38BDF8),
        previewBackground = Color(0xFF060B18),
        previewSurface = Color(0xFF0E182E),
        isDark = true
    ),
    ARCTIC_SHIELD(
        id = "arctic_shield",
        displayName = "Arctic Shield",
        hindiLabel = "लाइट मोड",
        previewPrimary = Color(0xFF059669),
        previewBackground = Color(0xFFF1F5F9),
        previewSurface = Color(0xFFFFFFFF),
        isDark = false
    );

    companion object {
        fun fromId(id: String): ScamLensThemeId =
            entries.find { it.id == id } ?: CYBER_NAVY
    }
}
