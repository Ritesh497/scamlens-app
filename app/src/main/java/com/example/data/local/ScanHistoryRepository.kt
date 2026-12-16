package com.example.data.local

import android.content.Context
import com.example.model.ScanResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class ScanHistoryRepository(
    private val scanDao: ScanDao,
    private val appContext: Context
) {
    fun observeScansForUser(userId: String): Flow<List<ScanResult>> {
        return scanDao.getScansForUser(userId).map { list ->
            list.map { it.toDomain() }
        }
    }

    suspend fun saveScanForUser(userId: String, result: ScanResult): Long {
        ensureUserSpaceDir(userId)
        return scanDao.insertScan(ScanRecordEntity.fromDomain(result, userId))
    }

    suspend fun reconcileCloudScans(userId: String, cloudScans: List<ScanResult>) {
        if (cloudScans.isEmpty()) return
        ensureUserSpaceDir(userId)
        val missing = cloudScans.filter { scan ->
            scan.cloudDocId.isNotBlank() && !scanDao.existsByCloudDocId(userId, scan.cloudDocId)
        }
        if (missing.isNotEmpty()) {
            scanDao.insertAll(missing.map { ScanRecordEntity.fromDomain(it.copy(id = 0L), userId) })
        }
    }

    suspend fun deleteScanForUser(id: Long, userId: String) {
        scanDao.deleteScanByIdForUser(id, userId)
    }

    suspend fun clearAllForUser(userId: String) {
        scanDao.clearAllForUser(userId)
    }

    private suspend fun ensureUserSpaceDir(userId: String) = withContext(Dispatchers.IO) {
        val safeId = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val userDir = File(appContext.filesDir, "users/$safeId")
        if (!userDir.exists()) {
            userDir.mkdirs()
        }
    }
}
