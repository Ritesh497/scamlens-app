package com.example

import com.example.ai.HeuristicScamAnalyzer
import com.example.ai.ScamScopeGuard
import com.example.ai.ScopeDecision
import com.example.auth.normalizePhoneForOtp
import com.example.model.AnalysisEngine
import com.example.model.ScanCategory
import com.example.model.ScanResult
import com.example.model.VerdictLevel
import org.junit.Assert.assertEquals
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
    fun outOfScopeAssistantQuestionsAreBlockedLocally() {
        val queries = listOf(
            "Who is the Prime Minister of India?",
            "Write Python code to reverse a list",
            "Biryani recipe batao",
            "25 * 40 kitna hota hai?"
        )
        queries.forEach { query ->
            val decision = ScamScopeGuard.evaluateAssistantInput(query)
            assertTrue("Expected blocked for: $query", decision is ScopeDecision.LocalResponse)
            val local = decision as ScopeDecision.LocalResponse
            assertTrue(local.isOutOfScope)
            assertEquals(
                "Yeh sawal aap kisi aur AI se pooch sakte hain. Mujhse only for aap scam ke related sawal pooch sakte hain.",
                local.message
            )
        }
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
        assertEquals(ScopeDecision.InScope, safeFollowUp)

        val unrelatedFollowUp = ScamScopeGuard.evaluateAssistantInput("What is the weather in Mumbai today?", scannedLink)
        assertTrue(unrelatedFollowUp is ScopeDecision.LocalResponse)
        assertTrue((unrelatedFollowUp as ScopeDecision.LocalResponse).isOutOfScope)
    }

    @Test
    fun scannerBlocksGeneralKnowledgeAndAllowsCyberInputs() {
        val gkDecision = ScamScopeGuard.evaluateScannerInput("Tell me a joke about school", ScanCategory.TEXT)
        assertTrue(gkDecision is ScopeDecision.LocalResponse)

        val smsDecision = ScamScopeGuard.evaluateScannerInput(
            "Dear customer update KYC via http://fakebank.xyz or OTP blocked",
            ScanCategory.TEXT
        )
        assertEquals(ScopeDecision.InScope, smsDecision)

        val upiDecision = ScamScopeGuard.evaluateScannerInput("cashback@ybl", ScanCategory.UPI)
        assertEquals(ScopeDecision.InScope, upiDecision)
    }

    @Test
    fun normalizePhoneForOtpValidation() {
        assertEquals("+919876543210", normalizePhoneForOtp("9876543210"))
        assertEquals("+919876543210", normalizePhoneForOtp("+91 98765 43210"))
        assertEquals("+14155552671", normalizePhoneForOtp("+1 415 555 2671"))
        assertNull(normalizePhoneForOtp("12345"))
        assertNull(normalizePhoneForOtp("abc"))
    }
}
