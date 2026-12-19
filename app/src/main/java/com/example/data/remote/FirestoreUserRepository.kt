package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.model.AnalysisEngine
import com.example.model.ScanCategory
import com.example.model.ScanResult
import com.example.model.VerdictLevel
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = Firebase.auth.currentUser
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val mobileNumber: String = "",
    val displayName: String = "",
    val birthDate: String = "",
    val discoverySource: String = "",
    val emailSkipped: Boolean = false,
    val hasCompletedProfileRotation: Boolean = false,
    val authProvider: String = "email",
    val themeId: String = "cyber_navy",
    val autoScanOnPaste: Boolean = true,
    val syncedToAdmin: Boolean = false,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreScanRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val snippet: String = "",
    val fullInput: String = "",
    val category: String = "TEXT",
    val riskScore: Long = 0L,
    val verdict: String = "SAFE",
    val summary: String = "",
    val redFlags: List<String> = emptyList(),
    val sourceInsight: String = "",
    val aiAdviceHindi: String = "",
    val safeReplyHindi: String = "",
    val engine: String = "RULE_FALLBACK",
    val fallbackReason: String? = null,
    val timestampMillis: Long = 0L,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): ScanResult = ScanResult(
        id = 0L,
        cloudDocId = id,
        userId = userId,
        snippet = snippet,
        fullInput = fullInput,
        category = enumValues<ScanCategory>().firstOrNull { it.name == category } ?: ScanCategory.TEXT,
        riskScore = riskScore.toInt().coerceIn(0, 100),
        verdict = enumValues<VerdictLevel>().firstOrNull { it.name == verdict } ?: VerdictLevel.SUSPICIOUS,
        summary = summary,
        redFlags = redFlags,
        sourceInsight = sourceInsight,
        aiAdviceHindi = aiAdviceHindi,
        safeReplyHindi = safeReplyHindi,
        engine = enumValues<AnalysisEngine>().firstOrNull { it.name == engine } ?: AnalysisEngine.RULE_FALLBACK,
        fallbackReason = fallbackReason,
        timestampMillis = timestampMillis
    )
}

class FirestoreUserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun matchingFirebaseUidOrNull(expectedUserId: String): String? {
        val uid = auth.currentUser?.uid ?: return null
        return if (uid == expectedUserId) uid else null
    }

    suspend fun getUserProfile(userId: String): Result<FirestoreUserProfile?> {
        val uid = matchingFirebaseUidOrNull(userId) ?: return Result.success(null)
        val docPath = "users/$uid"
        return try {
            val snap = db.collection("users").document(uid).get().await()
            val profile = if (snap.exists()) {
                snap.toObject(
                    FirestoreUserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else {
                null
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<FirestoreUserProfile?> = flow {
        val uid = matchingFirebaseUidOrNull(userId)
        if (uid == null) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            FirestoreUserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertUserProfile(
        userId: String,
        email: String,
        mobileNumber: String,
        displayName: String,
        themeId: String,
        autoScanOnPaste: Boolean,
        syncedToAdmin: Boolean,
        birthDate: String = "",
        discoverySource: String = "",
        emailSkipped: Boolean = false,
        hasCompletedProfileRotation: Boolean = false,
        authProvider: String = "email"
    ): Result<Unit> {
        val uid = matchingFirebaseUidOrNull(userId) ?: return Result.success(Unit)
        val docPath = "users/$uid"
        return try {
            val cleanEmail = email.trim().lowercase().take(160)
            val cleanMobile = mobileNumber.trim().take(20)
            if (cleanEmail.length < 3 && cleanMobile.length < 10) {
                return Result.success(Unit)
            }
            val cleanName = displayName.trim().take(60)
            val cleanTheme = themeId.trim().ifBlank { "cyber_navy" }.take(40)

            val docRef = db.collection("users").document(uid)
            val existingSnap = docRef.get().await()
            if (!existingSnap.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "email" to cleanEmail,
                    "mobileNumber" to cleanMobile,
                    "displayName" to cleanName,
                    "birthDate" to birthDate.trim().take(40),
                    "discoverySource" to discoverySource.trim().take(120),
                    "emailSkipped" to emailSkipped,
                    "hasCompletedProfileRotation" to hasCompletedProfileRotation,
                    "authProvider" to authProvider.trim().ifBlank { "email" }.take(24),
                    "themeId" to cleanTheme,
                    "autoScanOnPaste" to autoScanOnPaste,
                    "syncedToAdmin" to syncedToAdmin,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "email" to cleanEmail,
                    "mobileNumber" to cleanMobile,
                    "displayName" to cleanName,
                    "birthDate" to birthDate.trim().take(40),
                    "discoverySource" to discoverySource.trim().take(120),
                    "emailSkipped" to emailSkipped,
                    "hasCompletedProfileRotation" to hasCompletedProfileRotation,
                    "authProvider" to authProvider.trim().ifBlank { "email" }.take(24),
                    "syncedToAdmin" to syncedToAdmin,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(userId: String, displayName: String): Result<Unit> {
        val uid = matchingFirebaseUidOrNull(userId) ?: return Result.success(Unit)
        val docPath = "users/$uid"
        return try {
            val clean = displayName.trim().take(60)
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTheme(userId: String, themeId: String): Result<Unit> {
        val uid = matchingFirebaseUidOrNull(userId) ?: return Result.success(Unit)
        val docPath = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "themeId" to themeId.trim().take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAutoScanOnPaste(userId: String, enabled: Boolean): Result<Unit> {
        val uid = matchingFirebaseUidOrNull(userId) ?: return Result.success(Unit)
        val docPath = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "autoScanOnPaste" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSyncedToAdmin(userId: String, synced: Boolean): Result<Unit> {
        val uid = matchingFirebaseUidOrNull(userId) ?: return Result.success(Unit)
        val docPath = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "syncedToAdmin" to synced,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserScans(userId: String): Flow<List<ScanResult>> = flow {
        val uid = matchingFirebaseUidOrNull(userId)
        if (uid == null) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/scans"
        emitAll(
            db.collection("users").document(uid).collection("scans")
                .orderBy("timestampMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreScanRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveScan(userId: String, scanId: String, result: ScanResult): Result<Unit> {
        val uid = matchingFirebaseUidOrNull(userId) ?: return Result.success(Unit)
        val docPath = "users/$uid/scans/$scanId"
        return try {
            require(scanId.isNotBlank() && scanId.length <= 128) { "Invalid scan ID" }
            val boundedFlags = result.redFlags.take(10).map { it.take(300) }
            val rawMap = mutableMapOf<String, Any?>(
                "userId" to uid,
                "snippet" to result.snippet.ifBlank { "Scan" }.take(300),
                "fullInput" to result.fullInput.ifBlank { result.snippet }.ifBlank { "Scan" }.take(8000),
                "category" to result.category.name,
                "riskScore" to result.riskScore.coerceIn(0, 100),
                "verdict" to result.verdict.name,
                "summary" to result.summary.take(1000),
                "redFlags" to boundedFlags,
                "sourceInsight" to result.sourceInsight.take(500),
                "aiAdviceHindi" to result.aiAdviceHindi.take(2500),
                "safeReplyHindi" to result.safeReplyHindi.take(1500),
                "engine" to result.engine.name,
                "fallbackReason" to result.fallbackReason?.takeIf { it.isNotBlank() }?.take(300),
                "timestampMillis" to result.timestampMillis.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawMap.filterValues { it != null } as Map<String, Any>
            db.collection("users").document(uid)
                .collection("scans").document(scanId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteScan(userId: String, scanId: String): Result<Unit> {
        if (scanId.isBlank()) return Result.success(Unit)
        val uid = matchingFirebaseUidOrNull(userId) ?: return Result.success(Unit)
        val docPath = "users/$uid/scans/$scanId"
        return try {
            db.collection("users").document(uid)
                .collection("scans").document(scanId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAllScans(userId: String): Result<Unit> {
        val uid = matchingFirebaseUidOrNull(userId) ?: return Result.success(Unit)
        val colPath = "users/$uid/scans"
        return try {
            val snapshot = db.collection("users").document(uid).collection("scans").get().await()
            val docs = snapshot.documents
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colPath)
            Result.failure(e)
        }
    }
}
