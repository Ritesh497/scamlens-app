package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

import androidx.compose.material3.Typography
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.lerp

@Immutable
data class ScamLensExtendedColors(
    val glassCard: Color,
    val glassBorder: Color,
    val safe: Color,
    val safeContainer: Color,
    val suspicious: Color,
    val suspiciousContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val subtleText: Color,
    val isDark: Boolean,
    val highContrastBorders: Boolean = false
)

val LocalScamLensColors = staticCompositionLocalOf {
    ScamLensExtendedColors(
        glassCard = Color(0xFF0F1924),
        glassBorder = Color(0xFF1E2D3D),
        safe = SafeGreen,
        safeContainer = Color(0xFF092A20),
        suspicious = SuspiciousAmber,
        suspiciousContainer = Color(0xFF2D1E07),
        danger = DangerCrimson,
        dangerContainer = Color(0xFF2F0D10),
        subtleText = Color(0xFF8FA3B8),
        isDark = true,
        highContrastBorders = false
    )
}

val ScamLensShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private fun colorSchemeFor(themeId: ScamLensThemeId): Pair<ColorScheme, ScamLensExtendedColors> {
    return when (themeId) {
        ScamLensThemeId.CYBER_NAVY -> darkColorScheme(
            primary = Color(0xFF10B981),
            onPrimary = Color(0xFF031A11),
            primaryContainer = Color(0xFF0B3B2B),
            onPrimaryContainer = Color(0xFFA7F3D0),
            secondary = Color(0xFF38BDF8),
            onSecondary = Color(0xFF041C2B),
            secondaryContainer = Color(0xFF0F293D),
            onSecondaryContainer = Color(0xFFBAE6FD),
            tertiary = Color(0xFFF59E0B),
            background = Color(0xFF070D14),
            onBackground = Color(0xFFF1F5F9),
            surface = Color(0xFF0F1924),
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF152332),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0xFF223447),
            error = DangerCrimson,
            onError = Color.White
        ) to ScamLensExtendedColors(
            glassCard = Color(0xFF0F1924),
            glassBorder = Color(0xFF1F3247),
            safe = Color(0xFF10B981),
            safeContainer = Color(0xFF0A2E23),
            suspicious = Color(0xFFF59E0B),
            suspiciousContainer = Color(0xFF302006),
            danger = Color(0xFFEF4444),
            dangerContainer = Color(0xFF330F12),
            subtleText = Color(0xFF8DA2B8),
            isDark = true
        )

        ScamLensThemeId.EMERALD_MATRIX -> darkColorScheme(
            primary = Color(0xFF22C55E),
            onPrimary = Color(0xFF021C0A),
            primaryContainer = Color(0xFF0B3B1B),
            onPrimaryContainer = Color(0xFFBBF7D0),
            secondary = Color(0xFF14B8A6),
            onSecondary = Color(0xFF031D1A),
            secondaryContainer = Color(0xFF0A2F2A),
            onSecondaryContainer = Color(0xFF99F6E4),
            tertiary = Color(0xFFF59E0B),
            background = Color(0xFF040F0A),
            onBackground = Color(0xFFECFDF5),
            surface = Color(0xFF0B1F16),
            onSurface = Color(0xFFECFDF5),
            surfaceVariant = Color(0xFF112C20),
            onSurfaceVariant = Color(0xFF86B89D),
            outline = Color(0xFF1C4532),
            error = DangerCrimson,
            onError = Color.White
        ) to ScamLensExtendedColors(
            glassCard = Color(0xFF0B1F16),
            glassBorder = Color(0xFF1B4330),
            safe = Color(0xFF22C55E),
            safeContainer = Color(0xFF092C16),
            suspicious = Color(0xFFF59E0B),
            suspiciousContainer = Color(0xFF2F2007),
            danger = Color(0xFFEF4444),
            dangerContainer = Color(0xFF320F12),
            subtleText = Color(0xFF86B89D),
            isDark = true
        )

        ScamLensThemeId.OBSIDIAN_GOLD -> darkColorScheme(
            primary = Color(0xFFF59E0B),
            onPrimary = Color(0xFF1F1200),
            primaryContainer = Color(0xFF3B2604),
            onPrimaryContainer = Color(0xFFFDE68A),
            secondary = Color(0xFF10B981),
            onSecondary = Color(0xFF031D13),
            secondaryContainer = Color(0xFF0B3325),
            onSecondaryContainer = Color(0xFFA7F3D0),
            tertiary = Color(0xFF38BDF8),
            background = Color(0xFF0B0A08),
            onBackground = Color(0xFFFAF7F2),
            surface = Color(0xFF17140F),
            onSurface = Color(0xFFFAF7F2),
            surfaceVariant = Color(0xFF221E16),
            onSurfaceVariant = Color(0xFFB5A996),
            outline = Color(0xFF362F22),
            error = DangerCrimson,
            onError = Color.White
        ) to ScamLensExtendedColors(
            glassCard = Color(0xFF17140F),
            glassBorder = Color(0xFF362E20),
            safe = Color(0xFF10B981),
            safeContainer = Color(0xFF0B2E22),
            suspicious = Color(0xFFF59E0B),
            suspiciousContainer = Color(0xFF342205),
            danger = Color(0xFFEF4444),
            dangerContainer = Color(0xFF330F12),
            subtleText = Color(0xFFB5A996),
            isDark = true
        )

        ScamLensThemeId.COBALT_SENTINEL -> darkColorScheme(
            primary = Color(0xFF38BDF8),
            onPrimary = Color(0xFF031926),
            primaryContainer = Color(0xFF0E3452),
            onPrimaryContainer = Color(0xFFBAE6FD),
            secondary = Color(0xFF10B981),
            onSecondary = Color(0xFF031D14),
            secondaryContainer = Color(0xFF093225),
            onSecondaryContainer = Color(0xFFA7F3D0),
            tertiary = Color(0xFFF59E0B),
            background = Color(0xFF060B18),
            onBackground = Color(0xFFF0F6FF),
            surface = Color(0xFF0E182E),
            onSurface = Color(0xFFF0F6FF),
            surfaceVariant = Color(0xFF162442),
            onSurfaceVariant = Color(0xFF93A8CE),
            outline = Color(0xFF243761),
            error = DangerCrimson,
            onError = Color.White
        ) to ScamLensExtendedColors(
            glassCard = Color(0xFF0E182E),
            glassBorder = Color(0xFF21345C),
            safe = Color(0xFF10B981),
            safeContainer = Color(0xFF0A2C22),
            suspicious = Color(0xFFF59E0B),
            suspiciousContainer = Color(0xFF302008),
            danger = Color(0xFFEF4444),
            dangerContainer = Color(0xFF330E14),
            subtleText = Color(0xFF93A8CE),
            isDark = true
        )

        ScamLensThemeId.ARCTIC_SHIELD -> lightColorScheme(
            primary = Color(0xFF059669),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD1FAE5),
            onPrimaryContainer = Color(0xFF064E3B),
            secondary = Color(0xFF0284C7),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0F2FE),
            onSecondaryContainer = Color(0xFF0C4A6E),
            tertiary = Color(0xFFD97706),
            background = Color(0xFFF1F5F9),
            onBackground = Color(0xFF0F172A),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFE2E8F0),
            onSurfaceVariant = Color(0xFF475569),
            outline = Color(0xFFCBD5E1),
            error = Color(0xFFDC2626),
            onError = Color.White
        ) to ScamLensExtendedColors(
            glassCard = Color(0xFFFFFFFF),
            glassBorder = Color(0xFFE2E8F0),
            safe = Color(0xFF059669),
            safeContainer = Color(0xFFECFDF5),
            suspicious = Color(0xFFD97706),
            suspiciousContainer = Color(0xFFFFFBEB),
            danger = Color(0xFFDC2626),
            dangerContainer = Color(0xFFFEF2F2),
            subtleText = Color(0xFF64748B),
            isDark = false
        )
    }
}

private fun scaledTypography(scale: Float): Typography {
    val factor = scale.coerceIn(0.95f, 1.35f)
    if (factor == 1.0f) return ScamLensTypography
    return Typography(
        displayLarge = ScamLensTypography.displayLarge.copy(
            fontSize = ScamLensTypography.displayLarge.fontSize * factor,
            lineHeight = ScamLensTypography.displayLarge.lineHeight * factor
        ),
        headlineMedium = ScamLensTypography.headlineMedium.copy(
            fontSize = ScamLensTypography.headlineMedium.fontSize * factor,
            lineHeight = ScamLensTypography.headlineMedium.lineHeight * factor
        ),
        titleLarge = ScamLensTypography.titleLarge.copy(
            fontSize = ScamLensTypography.titleLarge.fontSize * factor,
            lineHeight = ScamLensTypography.titleLarge.lineHeight * factor
        ),
        titleMedium = ScamLensTypography.titleMedium.copy(
            fontSize = ScamLensTypography.titleMedium.fontSize * factor,
            lineHeight = ScamLensTypography.titleMedium.lineHeight * factor
        ),
        bodyLarge = ScamLensTypography.bodyLarge.copy(
            fontSize = ScamLensTypography.bodyLarge.fontSize * factor,
            lineHeight = ScamLensTypography.bodyLarge.lineHeight * factor
        ),
        bodyMedium = ScamLensTypography.bodyMedium.copy(
            fontSize = ScamLensTypography.bodyMedium.fontSize * factor,
            lineHeight = ScamLensTypography.bodyMedium.lineHeight * factor
        ),
        labelLarge = ScamLensTypography.labelLarge.copy(
            fontSize = ScamLensTypography.labelLarge.fontSize * factor,
            lineHeight = ScamLensTypography.labelLarge.lineHeight * factor
        ),
        labelSmall = ScamLensTypography.labelSmall.copy(
            fontSize = ScamLensTypography.labelSmall.fontSize * factor,
            lineHeight = ScamLensTypography.labelSmall.lineHeight * factor
        )
    )
}

@Composable
fun ScamLensTheme(
    themeId: ScamLensThemeId = ScamLensThemeId.CYBER_NAVY,
    accessibilityFontScale: Float = 1.0f,
    highContrastBorders: Boolean = false,
    appLanguage: com.example.model.AppLanguage = com.example.model.AppLanguage.HINDI,
    content: @Composable () -> Unit
) {
    val (colorScheme, baseExtended) = colorSchemeFor(themeId)
    val extendedColors = remember(baseExtended, highContrastBorders, colorScheme) {
        if (highContrastBorders) {
            baseExtended.copy(
                glassBorder = lerp(baseExtended.glassBorder, colorScheme.primary, 0.55f),
                highContrastBorders = true
            )
        } else {
            baseExtended
        }
    }
    val typography = remember(accessibilityFontScale) { scaledTypography(accessibilityFontScale) }
    val strings = remember(appLanguage) { stringsFor(appLanguage) }
    CompositionLocalProvider(
        LocalScamLensColors provides extendedColors,
        LocalAppStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = ScamLensShapes,
            content = content
        )
    }
}
