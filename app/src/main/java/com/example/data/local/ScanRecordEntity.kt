package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.AnalysisEngine
import com.example.model.ScanCategory
import com.example.model.ScanResult
import com.example.model.VerdictLevel

@Entity(tableName = "scan_records")
data class ScanRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: String,
    val snippet: String,
    val fullInput: String,
    val categoryName: String,
    val riskScore: Int,
    val verdictName: String,
    val summary: String,
    val redFlagsSerialized: String,
    val sourceInsight: String,
    val aiAdviceHindi: String,
    val safeReplyHindi: String,
    val engineName: String,
    val fallbackReason: String?,
    val timestampMillis: Long
) {
    fun toDomain(): ScanResult = ScanResult(
        id = id,
        userId = userId,
        snippet = snippet,
        fullInput = fullInput,
        category = runCatching { ScanCategory.valueOf(categoryName) }.getOrDefault(ScanCategory.TEXT),
        riskScore = riskScore,
        verdict = runCatching { VerdictLevel.valueOf(verdictName) }.getOrDefault(VerdictLevel.SUSPICIOUS),
        summary = summary,
        redFlags = redFlagsSerialized.split("|||").filter { it.isNotBlank() },
        sourceInsight = sourceInsight,
        aiAdviceHindi = aiAdviceHindi,
        safeReplyHindi = safeReplyHindi,
        engine = runCatching { AnalysisEngine.valueOf(engineName) }.getOrDefault(AnalysisEngine.RULE_FALLBACK),
        fallbackReason = fallbackReason,
        timestampMillis = timestampMillis
    )

    companion object {
        fun fromDomain(result: ScanResult, userId: String): ScanRecordEntity = ScanRecordEntity(
            id = result.id,
            userId = userId,
            snippet = result.snippet,
            fullInput = result.fullInput,
            categoryName = result.category.name,
            riskScore = result.riskScore,
            verdictName = result.verdict.name,
            summary = result.summary,
            redFlagsSerialized = result.redFlags.joinToString("|||"),
            sourceInsight = result.sourceInsight,
            aiAdviceHindi = result.aiAdviceHindi,
            safeReplyHindi = result.safeReplyHindi,
            engineName = result.engine.name,
            fallbackReason = result.fallbackReason,
            timestampMillis = result.timestampMillis
        )
    }
}
