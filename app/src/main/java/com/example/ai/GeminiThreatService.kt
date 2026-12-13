package com.example.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.model.AnalysisEngine
import com.example.model.ChatMessage
import com.example.model.ScanCategory
import com.example.model.ScanResult
import com.example.model.VerdictLevel
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiThreatService"
private const val PRIMARY_TIMEOUT_MS = 7_500L
private const val FALLBACK_TIMEOUT_MS = 6_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiChatOutcome(
    val text: String,
    val usedRuleFallback: Boolean,
    val isOutOfScope: Boolean = false,
    val errorNote: String? = null
)

class GeminiThreatService(private val appContext: Context? = null) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun isNetworkConnected(): Boolean {
        val ctx = appContext ?: return true
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    private val threatAnalysisSchema = Schema.obj(
        properties = mapOf(
            "riskScore" to Schema.integer(description = "Risk score from 0 (completely safe) to 100 (confirmed high-risk scam)"),
            "summary" to Schema.string(description = "One-line verdict summary in simple Hindi/Hinglish"),
            "redFlags" to Schema.array(
                items = Schema.string(),
                description = "2 to 5 concise red flags or safety indicators found in the input"
            ),
            "sourceInsight" to Schema.string(description = "Short technical inspection note about domain, sender pattern, or file/UPI handle"),
            "aiAdviceHindi" to Schema.string(description = "Clear, actionable 2-3 sentence advice in simple Hindi explaining why it is safe or dangerous and what to do next"),
            "safeReplyHindi" to Schema.string(description = "A polite, firm, safe reply in Hindi/Hinglish the user can send back without falling for the scam")
        )
    )

    private val scannerSystemPrompt =
        "You are ScamLens Threat Intelligence, an expert Indian & global cybersecurity analyst. " +
            "Analyze SMS, WhatsApp messages, emails, URLs, filenames, phone numbers, UPI IDs, and QR payloads for phishing, KYC fraud, digital arrest scams, lottery traps, malware APKs, and UPI collect scams. " +
            "Score 0-33 for safe/legitimate content, 34-62 for suspicious/unverified content, and 63-100 for high-risk scams. " +
            "Write aiAdviceHindi and summary in clear, everyday Hindi (Devanagari) so Indian families can understand easily."

    private val scannerSystemInstruction = content {
        text(scannerSystemPrompt)
    }

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = threatAnalysisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW),
            systemInstruction = scannerSystemInstruction
        )
    }

    private val fallbackStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
            systemInstruction = scannerSystemInstruction
        )
    }

    private val chatSystemPrompt =
        "You are ScamLens Assistant, a strict Indian cybersecurity guardian. " +
            "You ONLY answer questions about SMS, links/URLs, phone numbers, UPI IDs, QR codes, files/APKs, phishing, digital arrest, and cyber-safety. " +
            "If the user asks anything unrelated (general knowledge, coding, math, recipes, weather, stories, sports), reply ONLY with: \"Yeh sawal aap kisi aur AI se pooch sakte hain.\" " +
            "Respond in clear, simple Hindi and Hinglish mix. Always remind users: never share OTP/UPI PIN, and for cyber fraud call 1930 or report at cybercrime.gov.in."

    private val chatSystemInstruction = content {
        text(chatSystemPrompt)
    }

    private fun chatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = chatConfig(ThinkingLevel.LOW),
            systemInstruction = chatSystemInstruction
        )
    }

    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = chatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = chatSystemInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeThreat(
        input: String,
        category: ScanCategory,
        preferRuleMode: Boolean = false,
        customApiKey: String = ""
    ): ScanResult {
        val trimmed = input.trim()

        // 1. Strict local Scope Guard BEFORE any Gemini API call
        val scopeDecision = withContext(Dispatchers.Default) {
            ScamScopeGuard.evaluateScannerInput(trimmed, category)
        }
        if (scopeDecision is ScopeDecision.LocalResponse) {
            return ScanResult(
                snippet = trimmed.replace('\n', ' ').take(96),
                fullInput = trimmed,
                category = category,
                riskScore = 0,
                verdict = VerdictLevel.SAFE,
                summary = scopeDecision.message,
                redFlags = listOf("Out-of-scope query blocked locally — Gemini API not called"),
                sourceInsight = "Local Scope Guard",
                aiAdviceHindi = scopeDecision.message,
                safeReplyHindi = scopeDecision.message,
                engine = AnalysisEngine.RULE_FALLBACK,
                fallbackReason = "Out-of-scope input"
            )
        }

        // 2. Instant local rule fallback when offline or Rule Mode active (prevents hang)
        if (preferRuleMode || !isNetworkConnected()) {
            val reason = if (preferRuleMode) "Rule Mode selected" else "Offline — instant Rule Engine active"
            return withContext(Dispatchers.Default) {
                HeuristicScamAnalyzer.analyze(trimmed, category, fallbackReason = reason)
            }
        }

        val prompt = buildString {
            appendLine("Inspect this ${category.badgeLabel.uppercase()} input for scam or phishing threats:")
            appendLine("---")
            appendLine(trimmed)
            appendLine("---")
            appendLine("Return the JSON threat intelligence assessment.")
        }

        // Build-level/secrets custom Gemini key if configured
        val cleanCustomKey = customApiKey.trim()
        if (cleanCustomKey.isNotEmpty()) {
            val customResult = analyzeWithCustomKey(cleanCustomKey, prompt, trimmed, category)
            if (customResult != null) {
                return customResult
            }
            return withContext(Dispatchers.Default) {
                HeuristicScamAnalyzer.analyze(
                    trimmed,
                    category,
                    fallbackReason = "AI unreachable — instant Rule Engine active"
                )
            }
        }

        return try {
            val jsonString = runWithFallback(
                primary = primaryStructuredModel,
                fallback = fallbackStructuredModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                Log.e(TAG, "Gemini returned empty JSON; using heuristic fallback")
                return withContext(Dispatchers.Default) {
                    HeuristicScamAnalyzer.analyze(
                        trimmed,
                        category,
                        fallbackReason = "Empty AI response — Rule Engine fallback active"
                    )
                }
            }

            parseStructuredJsonResult(jsonString, trimmed, category, AnalysisEngine.GEMINI_AI)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Threat analysis timed out; switching to rule fallback", e)
            withContext(Dispatchers.Default) {
                HeuristicScamAnalyzer.analyze(
                    trimmed,
                    category,
                    fallbackReason = "Slow network — instant Rule Engine active"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI threat analysis failed; switching to rule fallback", e)
            withContext(Dispatchers.Default) {
                HeuristicScamAnalyzer.analyze(
                    trimmed,
                    category,
                    fallbackReason = "AI unavailable — instant Rule Engine active"
                )
            }
        }
    }

    private suspend fun analyzeWithCustomKey(
        apiKey: String,
        prompt: String,
        originalInput: String,
        category: ScanCategory
    ): ScanResult? = withContext(Dispatchers.IO) {
        val modelsToTry = listOf("gemini-2.5-flash", "gemini-2.5-flash-lite")
        val schemaJson = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put("riskScore", JSONObject().put("type", "INTEGER"))
                    put("summary", JSONObject().put("type", "STRING"))
                    put(
                        "redFlags",
                        JSONObject()
                            .put("type", "ARRAY")
                            .put("items", JSONObject().put("type", "STRING"))
                    )
                    put("sourceInsight", JSONObject().put("type", "STRING"))
                    put("aiAdviceHindi", JSONObject().put("type", "STRING"))
                    put("safeReplyHindi", JSONObject().put("type", "STRING"))
                }
            )
            put(
                "required",
                JSONArray(listOf("riskScore", "summary", "redFlags", "sourceInsight", "aiAdviceHindi", "safeReplyHindi"))
            )
        }

        val bodyJson = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", scannerSystemPrompt)))
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("responseSchema", schemaJson)
                    put("maxOutputTokens", 2048)
                }
            )
        }.toString()

        for (modelId in modelsToTry) {
            try {
                val request = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent")
                    .header("x-goog-api-key", apiKey)
                    .post(bodyJson.toRequestBody(jsonMediaType))
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.w(TAG, "Custom Gemini API HTTP ${response.code} on $modelId")
                        if (response.code in listOf(400, 401, 403)) return@withContext null
                        return@use
                    }
                    val raw = response.body?.string().orEmpty()
                    val root = JSONObject(raw)
                    val text = root.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.optJSONObject(0)
                        ?.optString("text")
                        .orEmpty()

                    if (text.isNotBlank()) {
                        return@withContext parseStructuredJsonResult(
                            text,
                            originalInput,
                            category,
                            AnalysisEngine.CUSTOM_GEMINI
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Custom Gemini key request failed on $modelId: ${e.message}")
            }
        }
        null
    }

    private fun parseStructuredJsonResult(
        jsonString: String,
        trimmed: String,
        category: ScanCategory,
        engine: AnalysisEngine
    ): ScanResult {
        val json = JSONObject(jsonString)
        val riskScore = json.optInt("riskScore", 50).coerceIn(0, 100)
        val summary = json.optString("summary").ifBlank { "AI Threat Analysis complete" }
        val redFlagsArray = json.optJSONArray("redFlags")
        val redFlags = if (redFlagsArray != null) {
            (0 until redFlagsArray.length())
                .mapNotNull { idx -> redFlagsArray.optString(idx).takeIf { it.isNotBlank() } }
        } else {
            emptyList()
        }
        val sourceInsight = json.optString("sourceInsight").ifBlank {
            "Contextual Gemini Threat Analysis (${category.badgeLabel})"
        }
        val aiAdviceHindi = json.optString("aiAdviceHindi").ifBlank {
            HeuristicScamAnalyzer.analyze(trimmed, category).aiAdviceHindi
        }
        val safeReplyHindi = json.optString("safeReplyHindi").ifBlank {
            HeuristicScamAnalyzer.buildSafeReplyHindi(
                ScanResult.verdictForScore(riskScore),
                category
            )
        }

        return ScanResult(
            snippet = trimmed.replace('\n', ' ').take(96),
            fullInput = trimmed,
            category = category,
            riskScore = riskScore,
            verdict = ScanResult.verdictForScore(riskScore),
            summary = summary,
            redFlags = if (redFlags.isEmpty()) listOf("Analyzed by Gemini AI") else redFlags,
            sourceInsight = sourceInsight,
            aiAdviceHindi = aiAdviceHindi,
            safeReplyHindi = safeReplyHindi,
            engine = engine
        )
    }

    suspend fun streamAssistantReply(
        historyMessages: List<ChatMessage>,
        userMessage: String,
        preferRuleMode: Boolean = false,
        customApiKey: String = "",
        activeScanContext: ScanResult? = null,
        onChunk: (String) -> Unit
    ): AiChatOutcome {
        // 1. Strict local Scope Guard BEFORE any Gemini API call
        val scopeDecision = withContext(Dispatchers.Default) {
            ScamScopeGuard.evaluateAssistantInput(userMessage, activeScanContext)
        }
        if (scopeDecision is ScopeDecision.LocalResponse) {
            onChunk(scopeDecision.message)
            return AiChatOutcome(
                text = scopeDecision.message,
                usedRuleFallback = false,
                isOutOfScope = scopeDecision.isOutOfScope
            )
        }

        // 2. Instant local fallback when Rule Mode or Offline (no wait / no hang)
        if (preferRuleMode || !isNetworkConnected()) {
            val fallback = withContext(Dispatchers.Default) {
                HeuristicScamAnalyzer.assistantFallbackReply(userMessage, activeScanContext)
            }
            onChunk(fallback)
            return AiChatOutcome(
                text = fallback,
                usedRuleFallback = true,
                errorNote = if (!preferRuleMode) "Offline — instant Rule Engine" else null
            )
        }

        val effectivePrompt = if (activeScanContext != null) {
            buildString {
                appendLine("STRICT LINK/SCAN FOCUS MODE:")
                appendLine("You MUST ONLY answer regarding the scam/safety analysis of this scanned ${activeScanContext.category.badgeLabel.uppercase()}:")
                appendLine("Input: ${activeScanContext.fullInput.take(300)}")
                appendLine("Verdict: ${activeScanContext.verdict.label} (Risk ${activeScanContext.riskScore}/100)")
                appendLine("If the user asks anything unrelated to this scanned item's cyber safety, reply ONLY with: \"Yeh sawal aap kisi aur AI se pooch sakte hain.\"")
                appendLine()
                append("User question: ")
                append(userMessage)
            }
        } else {
            userMessage
        }

        val cleanCustomKey = customApiKey.trim()
        if (cleanCustomKey.isNotEmpty()) {
            val customReply = chatWithCustomKey(cleanCustomKey, historyMessages, effectivePrompt)
            if (!customReply.isNullOrBlank()) {
                onChunk(customReply)
                return AiChatOutcome(text = customReply, usedRuleFallback = false)
            }
            val fallback = withContext(Dispatchers.Default) {
                HeuristicScamAnalyzer.assistantFallbackReply(userMessage, activeScanContext)
            }
            onChunk(fallback)
            return AiChatOutcome(
                text = fallback,
                usedRuleFallback = true,
                errorNote = "Rule Mode fallback"
            )
        }

        val chatHistory: List<Content> = historyMessages
            .filter { it.text.isNotBlank() && !it.isStreaming }
            .takeLast(8)
            .map { msg ->
                content(role = if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }

        return try {
            val reply = runWithFallback(
                primary = primaryChatModel,
                fallback = fallbackChatModel
            ) { model ->
                val chat = model.startChat(history = chatHistory)
                val accumulated = StringBuilder()
                chat.sendMessageStream(effectivePrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
            if (reply.isNotBlank()) {
                AiChatOutcome(text = reply, usedRuleFallback = false)
            } else {
                val fallback = withContext(Dispatchers.Default) {
                    HeuristicScamAnalyzer.assistantFallbackReply(userMessage, activeScanContext)
                }
                onChunk(fallback)
                AiChatOutcome(
                    text = fallback,
                    usedRuleFallback = true,
                    errorNote = "Empty AI response"
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Assistant chat timed out; using fallback", e)
            val fallback = withContext(Dispatchers.Default) {
                HeuristicScamAnalyzer.assistantFallbackReply(userMessage, activeScanContext)
            }
            onChunk(fallback)
            AiChatOutcome(
                text = fallback,
                usedRuleFallback = true,
                errorNote = "Slow network — instant Rule Mode guidance"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Assistant chat failed; using fallback", e)
            val fallback = withContext(Dispatchers.Default) {
                HeuristicScamAnalyzer.assistantFallbackReply(userMessage, activeScanContext)
            }
            onChunk(fallback)
            AiChatOutcome(
                text = fallback,
                usedRuleFallback = true,
                errorNote = e.localizedMessage
            )
        }
    }

    private suspend fun chatWithCustomKey(
        apiKey: String,
        historyMessages: List<ChatMessage>,
        userMessage: String
    ): String? = withContext(Dispatchers.IO) {
        val contents = JSONArray()
        historyMessages.filter { it.text.isNotBlank() && !it.isStreaming }.takeLast(10).forEach { msg ->
            contents.put(
                JSONObject()
                    .put("role", if (msg.isUser) "user" else "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
            )
        }
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", userMessage)))
        )

        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", chatSystemPrompt)))
            )
            put("contents", contents)
        }.toString()

        try {
            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent")
                .header("x-goog-api-key", apiKey)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val root = JSONObject(response.body?.string().orEmpty())
                root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    ?.takeIf { it.isNotBlank() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Custom Gemini chat failed: ${e.message}")
            null
        }
    }
}
