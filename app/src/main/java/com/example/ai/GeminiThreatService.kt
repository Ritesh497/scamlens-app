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

private const val TAG = "ScamLensThreatEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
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
        "You are ScamLens technology AI Threat Engine (ScamLens - Latest Technology), created by Ritesh Technology (developer: Ritesh). " +
            "You are an expert Indian & global cybersecurity analyst. " +
            "Analyze SMS, WhatsApp messages, emails, URLs, filenames, phone numbers, UPI IDs, and QR payloads for phishing, KYC fraud, digital arrest scams, lottery traps, malware APKs, and UPI collect scams. " +
            "Score 0-33 for safe/legitimate content, 34-62 for suspicious/unverified content, and 63-100 for high-risk scams. " +
            "Write aiAdviceHindi and summary in clear, everyday Hindi (Devanagari) so Indian families can understand easily. Never mention any third-party AI provider name."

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
        "You are ScamLens technology AI, the official built-in system intelligence of ScamLens, created ONLY by Ritesh Technology (developer: Ritesh). " +
            "Never mention any external AI provider name and NEVER tell the user to ask another AI. You answer everything yourself. " +
            "You have complete knowledge of all ScamLens features, security rules, and its 14 Menu items located inside the You tab: " +
            "(1) Subscribe (Free Shield, Pro, Family plans), (2) Link Device (link up to 3 companion devices & inspect WhatsApp/chat messages), " +
            "(3) Accounts & Privacy List (strict per-user isolated storage at users/{userId} where user A and B data never mix), " +
            "(4) Apni Chats (grouped chat history sessions), (5) AI Mode Chats (separate saved chat folders for every ScamLens technology AI conversation), " +
            "(6) Appearance/Theme (5 themes including light & dark), (7) Events (safety reminders), " +
            "(8) Notifications (delivers scan/complaint verdicts & consented SMS alert summaries under 'ScamLens by Ritesh Technology'), " +
            "(9) Storage and Data (live usage, cache clean, history control), (10) Parental Control (family & kid protection), " +
            "(11) Accessibility (live font scaling 1.0x/1.15x/1.30x, high-contrast borders, voice readiness), " +
            "(12) App Language (English, Hindi, Hinglish, Marathi, Bengali, Tamil), " +
            "(13) Help and Feedback (email-only support at riteshnexus9@gmail.com; NEVER offer a support phone number), " +
            "(14) Share Your App (WhatsApp, Facebook, Instagram, Snapchat, SMS, Email). " +
            "If asked who made/created/developed you, answer clearly that you were built by Ritesh Technology and your developer is Ritesh. " +
            "RESPONSE LENGTH RULE (STRICT): " +
            "1) For scams, phishing, suspicious SMS/calls/UPI/links/QR/APK, or ScamLens app help: give a thorough, long, structured answer covering Summary, Red Flags, Step-by-Step Action, and always remind to never share OTP/UPI PIN and report at 1930 or cybercrime.gov.in. " +
            "2) For normal/general questions unrelated to scams or the app: answer directly and helpfully yourself in strictly 1 to 3 short, crisp, clear sentences. Never refuse or redirect to any other AI."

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
        customApiKey: String = "",
        backupApiKey: String = "",
        preferredLanguageLabel: String = "Hindi"
    ): ScanResult {
        val trimmed = input.trim()

        // 1. Strict local Scope Guard BEFORE any backend AI call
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
                redFlags = listOf("Verified local response"),
                sourceInsight = "ScamLens Local Shield",
                aiAdviceHindi = scopeDecision.message,
                safeReplyHindi = scopeDecision.message,
                engine = AnalysisEngine.RULE_FALLBACK,
                fallbackReason = null
            )
        }

        // 2. Instant local rule fallback only when offline
        if (!isNetworkConnected()) {
            return withContext(Dispatchers.Default) {
                HeuristicScamAnalyzer.analyze(
                    trimmed,
                    category,
                    fallbackReason = "Offline — instant local verification"
                )
            }
        }

        val prompt = buildString {
            appendLine("Inspect this ${category.badgeLabel.uppercase()} input for scam or phishing threats.")
            appendLine("Write summary, aiAdviceHindi, and safeReplyHindi clearly in $preferredLanguageLabel:")
            appendLine("---")
            appendLine(trimmed)
            appendLine("---")
            appendLine("Return the JSON threat intelligence assessment.")
        }

        // Server/Secrets key chain with automatic failover from primary -> backup key(s)
        val keyChain = resolveGeminiKeyChain(customApiKey, backupApiKey)
        for ((idx, key) in keyChain.withIndex()) {
            val customResult = analyzeWithCustomKey(key, prompt, trimmed, category)
            if (customResult != null) {
                return customResult
            }
            Log.w(TAG, "Backend key slot #$idx failed/exhausted; trying next fallback")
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
                Log.e(TAG, "Threat engine returned empty JSON; using local shield fallback")
                return withContext(Dispatchers.Default) {
                    HeuristicScamAnalyzer.analyze(
                        trimmed,
                        category,
                        fallbackReason = "Empty response — local shield fallback active"
                    )
                }
            }

            parseStructuredJsonResult(jsonString, trimmed, category, AnalysisEngine.GEMINI_AI)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Threat analysis timed out; switching to rule fallback")
            withContext(Dispatchers.Default) {
                HeuristicScamAnalyzer.analyze(
                    trimmed,
                    category,
                    fallbackReason = "Slow network — instant local shield active"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cloud threat analysis unavailable; switching to rule fallback")
            withContext(Dispatchers.Default) {
                HeuristicScamAnalyzer.analyze(
                    trimmed,
                    category,
                    fallbackReason = "ScamLens technology AI अस्थायी रूप से व्यस्त — लोकल शील्ड सक्रिय"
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
                        Log.w(TAG, "Backend threat engine HTTP ${response.code} on slot")
                        if (response.code in listOf(400, 401, 403, 429)) return@withContext null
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
            } catch (_: Exception) {
                Log.w(TAG, "Backend threat engine request failed on slot")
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
            "ScamLens technology AI Threat Analysis (${category.badgeLabel})"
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
            redFlags = if (redFlags.isEmpty()) listOf("Analyzed by ScamLens technology AI") else redFlags,
            sourceInsight = sourceInsight,
            aiAdviceHindi = aiAdviceHindi,
            safeReplyHindi = safeReplyHindi,
            engine = engine
        )
    }

    suspend fun streamAssistantReply(
        historyMessages: List<ChatMessage>,
        userMessage: String,
        customApiKey: String = "",
        backupApiKey: String = "",
        activeScanContext: ScanResult? = null,
        preferredLanguageLabel: String = "Hindi / Hinglish",
        onChunk: (String) -> Unit
    ): AiChatOutcome {
        // 1. Local intent & creator classifier BEFORE any backend AI call
        val scopeDecision = withContext(Dispatchers.Default) {
            ScamScopeGuard.evaluateAssistantInput(userMessage, activeScanContext)
        }
        val intent = when (scopeDecision) {
            is ScopeDecision.LocalResponse -> {
                onChunk(scopeDecision.message)
                return AiChatOutcome(
                    text = scopeDecision.message,
                    usedRuleFallback = false,
                    isOutOfScope = false
                )
            }
            is ScopeDecision.InScope -> scopeDecision.intent
        }
        val isGeneralShort = intent == QueryIntent.GENERAL_SHORT

        // 2. Instant local fallback only when device has no internet
        if (!isNetworkConnected()) {
            val fallback = withContext(Dispatchers.Default) {
                HeuristicScamAnalyzer.assistantFallbackReply(
                    userMessage = userMessage,
                    activeScanContext = activeScanContext,
                    isGeneralShort = isGeneralShort
                )
            }
            onChunk(fallback)
            return AiChatOutcome(
                text = fallback,
                usedRuleFallback = true,
                errorNote = "इंटरनेट उपलब्ध नहीं है — कृपया कनेक्शन जांचें और Retry दबाएं।"
            )
        }

        val effectivePrompt = when {
            activeScanContext != null -> buildString {
                appendLine("SCAN FOCUS MODE (Respond in $preferredLanguageLabel as ScamLens technology AI):")
                appendLine("Provide a LONG, DETAILED, STRUCTURED cyber-safety analysis of this scanned ${activeScanContext.category.badgeLabel.uppercase()}:")
                appendLine("Input: ${activeScanContext.fullInput.take(400)}")
                appendLine("Verdict: ${activeScanContext.verdict.label} (Risk ${activeScanContext.riskScore}/100)")
                appendLine("Include: Summary, Red Flags, Step-by-Step Action, Safe Reply tip, and remind to call 1930 / cybercrime.gov.in if money is lost. Never refer to any other AI.")
                appendLine()
                append("User question: ")
                append(userMessage)
            }
            intent == QueryIntent.SCAM_OR_APP -> buildString {
                appendLine("Respond in $preferredLanguageLabel as ScamLens technology AI (by Ritesh Technology).")
                appendLine("Because this is a scam/cyber-safety or ScamLens app question, give a LONG, DETAILED, STRUCTURED response with clear sections: (1) सारांश, (2) खतरे के संकेत / मुख्य नियम, (3) क्या कदम उठाएं (1930 व cybercrime.gov.in सहित यदि फ्रॉड हो)। Never mention any other AI.")
                append("User query: ")
                append(userMessage)
            }
            else -> buildString {
                appendLine("Respond in $preferredLanguageLabel as ScamLens technology AI (by Ritesh Technology).")
                appendLine("IMPORTANT: This is a normal/general question. Answer it directly yourself in STRICTLY 1 to 3 short, crisp, clear sentences. Do NOT refuse and do NOT tell the user to ask another AI.")
                append("User query: ")
                append(userMessage)
            }
        }

        val keyChain = resolveGeminiKeyChain(customApiKey, backupApiKey)
        for ((idx, key) in keyChain.withIndex()) {
            val customReply = chatWithCustomKey(key, historyMessages, effectivePrompt)
            if (!customReply.isNullOrBlank()) {
                onChunk(customReply)
                return AiChatOutcome(text = customReply, usedRuleFallback = false)
            }
            Log.w(TAG, "Backend chat key slot #$idx failed/exhausted; trying next fallback")
        }

        val chatHistory: List<Content> = historyMessages
            .filter { it.text.isNotBlank() && !it.isStreaming && !it.isError }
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
                    HeuristicScamAnalyzer.assistantFallbackReply(userMessage, activeScanContext, isGeneralShort)
                }
                onChunk(fallback)
                AiChatOutcome(
                    text = fallback,
                    usedRuleFallback = true,
                    errorNote = "खाली उत्तर प्राप्त हुआ — कृपया Retry दबाएं।"
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Assistant chat timed out; using fallback")
            val fallback = withContext(Dispatchers.Default) {
                HeuristicScamAnalyzer.assistantFallbackReply(userMessage, activeScanContext, isGeneralShort)
            }
            onChunk(fallback)
            AiChatOutcome(
                text = fallback,
                usedRuleFallback = true,
                errorNote = "नेटवर्क धीमा है — कृपया Retry दबाएं।"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Log.e(TAG, "Assistant chat connection error; using fallback")
            val fallback = withContext(Dispatchers.Default) {
                HeuristicScamAnalyzer.assistantFallbackReply(userMessage, activeScanContext, isGeneralShort)
            }
            onChunk(fallback)
            AiChatOutcome(
                text = fallback,
                usedRuleFallback = true,
                errorNote = "ScamLens technology AI से संपर्क अस्थायी रूप से धीमा है — कृपया Retry दबाएं।"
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

        val modelsToTry = listOf("gemini-2.5-flash", "gemini-2.5-flash-lite")
        for (modelId in modelsToTry) {
            try {
                val request = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent")
                    .header("x-goog-api-key", apiKey)
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.w(TAG, "Backend chat HTTP ${response.code} on slot")
                        if (response.code in listOf(400, 401, 403, 429)) return@withContext null
                        return@use
                    }
                    val root = JSONObject(response.body?.string().orEmpty())
                    val text = root.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.optJSONObject(0)
                        ?.optString("text")
                        ?.takeIf { it.isNotBlank() }
                    if (!text.isNullOrBlank()) {
                        return@withContext text
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Log.w(TAG, "Backend chat request failed on slot")
            }
        }
        null
    }

    companion object {
        fun resolveGeminiKeyChain(primaryRaw: String, backupRaw: String = ""): List<String> {
            val rawTokens = listOf(primaryRaw, backupRaw)
                .flatMap { raw -> raw.split(',', ';', '|', '\n', '\r') }
                .map { it.trim() }
                .filter { token ->
                    token.isNotEmpty() &&
                        !token.startsWith("YOUR_", ignoreCase = true) &&
                        !token.startsWith("MY_", ignoreCase = true) &&
                        !token.startsWith("EXAMPLE", ignoreCase = true) &&
                        !token.startsWith("<")
                }
            return rawTokens.distinct()
        }
    }
}
