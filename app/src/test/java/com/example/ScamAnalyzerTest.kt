package com.example

import com.example.ai.GeminiThreatService
import com.example.ai.HeuristicScamAnalyzer
import com.example.ai.QueryIntent
import com.example.ai.ScamScopeGuard
import com.example.ai.ScopeDecision
import com.example.auth.PhoneValidationResult
import com.example.auth.createInAppOtpChallenge
import com.example.auth.normalizePhoneForOtp
import com.example.auth.userIdForVerifiedPhone
import com.example.auth.validateMobileForOtp
import com.example.auth.verifyInAppOtp
import com.example.model.AnalysisEngine
import com.example.model.AppLanguage
import com.example.model.MenuSection
import com.example.model.ScanCategory
import com.example.model.ScanResult
import com.example.model.VerdictLevel
import com.example.network.AdminBackendClient
import com.example.ui.theme.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScamAnalyzerTest {

    @Test
    fun kycPhishingSmsIsFlaggedAsHighRisk() {
        val sample = "Dear SBI Customer, your YONO account & PAN KYC is suspended! Click http://sbi-kyc-update.xyz/verify and share OTP within 2 hours."
        val result = HeuristicScamAnalyzer.analyze(sample, ScanCategory.TEXT)
        assertEquals(VerdictLevel.HIGH_RISK, result.verdict)
        assertTrue(result.riskScore >= 63)
        assertTrue(result.aiAdviceHindi.isNotBlank())
    }

    @Test
    fun legitimateOrderMessageIsSafe() {
        val sample = "Your Amazon order #408-9211820 has been delivered at reception. Track safely on amazon.in."
        val result = HeuristicScamAnalyzer.analyze(sample, ScanCategory.TEXT)
        assertEquals(VerdictLevel.SAFE, result.verdict)
        assertTrue(result.riskScore <= 33)
    }

    @Test
    fun doubleExtensionApkIsHighRisk() {
        val result = HeuristicScamAnalyzer.analyze("RTO_Challan_2026.pdf.apk", ScanCategory.FILE)
        assertEquals(VerdictLevel.HIGH_RISK, result.verdict)
        assertTrue(result.riskScore >= 63)
    }

    @Test
    fun upiCollectTrapIsDetected() {
        val result = HeuristicScamAnalyzer.analyze(
            "upi://pay?pa=cashback-reward99@ybl&am=4999&mode=02",
            ScanCategory.QR
        )
        assertEquals(VerdictLevel.HIGH_RISK, result.verdict)
        assertTrue(result.redFlags.any { "UPI" in it || "Deceptive" in it || "Payment" in it })
    }

    @Test
    fun officialHelpline1930IsSafe() {
        val result = HeuristicScamAnalyzer.analyze("1930", ScanCategory.PHONE)
        assertEquals(VerdictLevel.SAFE, result.verdict)
        assertTrue(result.riskScore <= 15)
    }

    @Test
    fun generalQuestionsAreAnsweredDirectlyAsShortInsteadOfReferringOtherAi() {
        val queries = listOf(
            "Who is the Prime Minister of India?",
            "Write Python code to reverse a list",
            "Biryani recipe batao",
            "25 * 40 kitna hota hai?"
        )
        queries.forEach { query ->
            val decision = ScamScopeGuard.evaluateAssistantInput(query)
            assertTrue("Expected InScope for: $query", decision is ScopeDecision.InScope)
            val inScope = decision as ScopeDecision.InScope
            assertEquals(QueryIntent.GENERAL_SHORT, inScope.intent)
        }
        val fallback = HeuristicScamAnalyzer.assistantFallbackReply(
            userMessage = "Biryani recipe batao",
            activeScanContext = null,
            isGeneralShort = true
        )
        assertFalse(fallback.contains("kisi aur AI", ignoreCase = true))
        assertFalse(fallback.contains("दूसरे AI", ignoreCase = true))
    }

    @Test
    fun creatorIdentityQuestionsReturnRiteshTechnology() {
        val creatorQueries = listOf(
            "Tumhe kisne banaya?",
            "Who made you?",
            "Developer ka naam kya hai?",
            "Kis company ne ye app banaya?"
        )
        creatorQueries.forEach { query ->
            val decision = ScamScopeGuard.evaluateAssistantInput(query)
            assertTrue("Expected local creator reply for: $query", decision is ScopeDecision.LocalResponse)
            val local = decision as ScopeDecision.LocalResponse
            assertEquals(false, local.isOutOfScope)
            assertTrue(local.message.contains("Ritesh Technology"))
            assertTrue(local.message.contains("Ritesh"))
        }
    }

    @Test
    fun scannedLinkFollowUpAllowsSafetyAndBlocksUnrelated() {
        val scannedLink = ScanResult(
            snippet = "http://sbi-kyc-update.xyz/verify",
            fullInput = "http://sbi-kyc-update.xyz/verify",
            category = ScanCategory.LINK,
            riskScore = 88,
            verdict = VerdictLevel.HIGH_RISK,
            summary = "High risk phishing link",
            redFlags = listOf("Suspicious .xyz TLD"),
            sourceInsight = "Domain inspected",
            aiAdviceHindi = "Click na karein",
            engine = AnalysisEngine.RULE_FALLBACK
        )

        val safeFollowUp = ScamScopeGuard.evaluateAssistantInput("Kya main is link par click karun?", scannedLink)
        assertEquals(ScopeDecision.InScope(QueryIntent.SCAM_OR_APP), safeFollowUp)

        val generalFollowUp = ScamScopeGuard.evaluateAssistantInput("What is the weather in Mumbai today?", scannedLink)
        assertEquals(ScopeDecision.InScope(QueryIntent.GENERAL_SHORT), generalFollowUp)
    }

    @Test
    fun scannerAllowsCyberInputsAndHandlesBlankTextWithoutOtherAiReferral() {
        val blankDecision = ScamScopeGuard.evaluateScannerInput("   ", ScanCategory.TEXT)
        assertTrue(blankDecision is ScopeDecision.LocalResponse)
        val localMsg = (blankDecision as ScopeDecision.LocalResponse).message
        assertFalse(localMsg.contains("kisi aur AI", ignoreCase = true))
        assertFalse(localMsg.contains("दूसरे AI", ignoreCase = true))

        val generalTextDecision = ScamScopeGuard.evaluateScannerInput("Tell me a joke about school", ScanCategory.TEXT)
        assertEquals(ScopeDecision.InScope(QueryIntent.SCAM_OR_APP), generalTextDecision)

        val smsDecision = ScamScopeGuard.evaluateScannerInput(
            "Dear customer update KYC via http://fakebank.xyz or OTP blocked",
            ScanCategory.TEXT
        )
        assertEquals(ScopeDecision.InScope(QueryIntent.SCAM_OR_APP), smsDecision)

        val upiDecision = ScamScopeGuard.evaluateScannerInput("cashback@ybl", ScanCategory.UPI)
        assertEquals(ScopeDecision.InScope(QueryIntent.SCAM_OR_APP), upiDecision)
    }

    @Test
    fun normalizePhoneForOtpValidation() {
        assertEquals("+919876543210", normalizePhoneForOtp("9876543210"))
        assertEquals("+919876543210", normalizePhoneForOtp("+91 98765 43210"))
        assertEquals("+14155552671", normalizePhoneForOtp("+1 415 555 2671"))
        assertNull(normalizePhoneForOtp("12345"))
        assertNull(normalizePhoneForOtp("abc"))
    }

    @Test
    fun antiDummyPhoneGuardBlocksDummyPatternsAndAcceptsValidIndianMobile() {
        val dummyNumbers = listOf(
            "1234567890",
            "9999999999",
            "9876543210",
            "5123456789",
            "9898989898"
        )
        dummyNumbers.forEach { num ->
            assertTrue(
                "Expected rejected for $num",
                validateMobileForOtp(num) is PhoneValidationResult.Rejected
            )
        }
        val valid = validateMobileForOtp("9820417365")
        assertTrue(valid is PhoneValidationResult.Valid)
        assertEquals("+919820417365", (valid as PhoneValidationResult.Valid).normalizedE164)
    }

    @Test
    fun scamLensMenuHelpIsInScopeForIntelligentAiAndMenuHas14ItemsWithShareLast() {
        val appHelpDecision = ScamScopeGuard.evaluateAssistantInput(
            "ScamLens Link Device aur Parental Control menu kaise kaam karta hai?"
        )
        assertEquals(ScopeDecision.InScope(QueryIntent.SCAM_OR_APP), appHelpDecision)

        val ordered = MenuSection.entries.sortedBy { it.order }
        assertEquals(14, ordered.size)
        assertEquals(MenuSection.SUBSCRIBE, ordered.first())
        assertEquals(MenuSection.SHARE_APP, ordered.last())
        assertEquals(14, MenuSection.SHARE_APP.order)
        assertEquals("Share Your App", MenuSection.SHARE_APP.title)
    }

    @Test
    fun verifiedPhoneUserIdsAreDeterministicAndIsolatedPerNumber() {
        val uidA1 = userIdForVerifiedPhone("9876543210")
        val uidA2 = userIdForVerifiedPhone("+91 98765 43210")
        val uidB = userIdForVerifiedPhone("9876543211")

        assertTrue(uidA1.startsWith("mob_"))
        assertEquals(uidA1, uidA2)
        assertNotEquals(uidA1, uidB)
    }

    @Test
    fun inAppSixDigitOtpGeneratesAndVerifiesCleanly() {
        val start = 1_700_000_000_000L
        val challenge = createInAppOtpChallenge(
            normalizedPhone = "+919876543210",
            reasonNotice = "Fallback OTP active",
            nowMillis = start
        )
        assertEquals(6, challenge.code.length)
        assertTrue(challenge.code.all { it.isDigit() })
        assertEquals("ScamLens by Ritesh Technology", challenge.issuedByBrand)

        val ok = verifyInAppOtp(challenge, challenge.code, nowMillis = start + 30_000L)
        assertTrue(ok.isSuccess)
        assertEquals("+919876543210", ok.getOrNull())

        val wrong = verifyInAppOtp(challenge, "000000".takeIf { it != challenge.code } ?: "111111", nowMillis = start + 30_000L)
        assertFalse(wrong.isSuccess)

        val expired = verifyInAppOtp(challenge, challenge.code, nowMillis = start + 10 * 60_000L)
        assertFalse(expired.isSuccess)
    }

    @Test
    fun appLanguageLiveStringsSupportHindiEnglishAndHinglishDistinctly() {
        val en = stringsFor(AppLanguage.ENGLISH)
        val hi = stringsFor(AppLanguage.HINDI)
        val hinglish = stringsFor(AppLanguage.HINGLISH)

        assertNotEquals(en.digitalSafetyStrong, hi.digitalSafetyStrong)
        assertNotEquals(en.digitalSafetyStrong, hinglish.digitalSafetyStrong)
        assertNotEquals(hi.digitalSafetyStrong, hinglish.digitalSafetyStrong)

        assertEquals("Your Chats", en.menuTitle(MenuSection.MY_CHATS))
        assertEquals("अपनी Chats", hi.menuTitle(MenuSection.MY_CHATS))
        assertEquals("Apni Chats", hinglish.menuTitle(MenuSection.MY_CHATS))
        assertEquals("Replay Intro", en.replayIntroBtn)
        assertTrue(en.menuSubtitle(MenuSection.AI_MODE_CHATS).contains("ScamLens technology AI"))
        assertTrue(hi.menuSubtitle(MenuSection.AI_MODE_CHATS).contains("ScamLens technology AI"))
    }

    @Test
    fun geminiKeyChainSplitsDeduplicatesAndDropsPlaceholders() {
        val chain = GeminiThreatService.resolveGeminiKeyChain(
            primaryRaw = "YOUR_KEY_HERE, key_primary_1 ; key_primary_2",
            backupRaw = "MY_BACKUP_KEY|key_primary_2\nkey_backup_3"
        )
        assertEquals(
            listOf("key_primary_1", "key_primary_2", "key_backup_3"),
            chain
        )
    }

    @Test
    fun sanitizedLoginPayloadExcludesPiiAndResolvesWebhookCleanly() {
        val raw = AdminBackendClient.buildSanitizedLoginEventPayload(
            userId = "mob_abc123",
            authMethod = "mobile_otp",
            timestampIso = "2026-12-18T10:00:00Z"
        )
        assertEquals(
            """{"eventType":"login","userId":"mob_abc123","authMethod":"mobile_otp","timestamp":"2026-12-18T10:00:00Z"}""",
            raw
        )
        assertFalse(raw.contains("email"))
        assertFalse(raw.contains("mobileNumber"))
        assertFalse(raw.contains("password"))
        assertFalse(raw.contains("token"))

        // AI Studio UI URL is rejected cleanly
        assertNull(AdminBackendClient.validateHttpsWebsiteUrl("https://ai.studio/apps/f0a078f9-3bdd-49f6-a9c3-4efe3361a99e"))
        assertEquals(
            "https://portal.example.com/api/login-events",
            AdminBackendClient.resolveWebsiteLoginIngestUrl(
                websiteIngestUrl = "https://ai.studio/apps/f0a078f9-3bdd-49f6-a9c3-4efe3361a99e",
                adminBaseUrl = "https://portal.example.com/"
            )
        )
        // Override URL takes highest priority when valid HTTPS
        assertEquals(
            "https://custom-site.example.org/api/login-events",
            AdminBackendClient.resolveWebsiteLoginIngestUrl(
                websiteIngestUrl = "https://hooks.example.com/ingest",
                adminBaseUrl = "https://portal.example.com/",
                overrideUrl = "https://custom-site.example.org/api/login-events/"
            )
        )
        assertEquals(
            "https://hooks.example.com/ingest",
            AdminBackendClient.resolveWebsiteLoginIngestUrl(
                websiteIngestUrl = "https://hooks.example.com/ingest",
                adminBaseUrl = "https://portal.example.com/"
            )
        )
    }
}
