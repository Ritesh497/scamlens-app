package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanDao {
    @Query("SELECT * FROM scan_records WHERE userId = :userId ORDER BY timestampMillis DESC")
    fun getScansForUser(userId: String): Flow<List<ScanRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScan(record: ScanRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<ScanRecordEntity>)

    @Query("SELECT EXISTS(SELECT 1 FROM scan_records WHERE userId = :userId AND cloudDocId = :cloudDocId)")
    suspend fun existsByCloudDocId(userId: String, cloudDocId: String): Boolean

    @Query("DELETE FROM scan_records WHERE id = :id AND userId = :userId")
    suspend fun deleteScanByIdForUser(id: Long, userId: String)

    @Query("DELETE FROM scan_records WHERE cloudDocId = :cloudDocId AND userId = :userId")
    suspend fun deleteScanByCloudIdForUser(cloudDocId: String, userId: String)

    @Query("DELETE FROM scan_records WHERE userId = :userId")
    suspend fun clearAllForUser(userId: String)
}
