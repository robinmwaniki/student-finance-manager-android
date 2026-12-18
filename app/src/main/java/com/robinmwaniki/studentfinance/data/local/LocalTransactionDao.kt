package com.robinmwaniki.studentfinance.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalTransactionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: LocalTransactionEntity)

    @Query("SELECT * FROM local_transactions WHERE localId = :localId LIMIT 1")
    suspend fun findByLocalId(localId: String): LocalTransactionEntity?

    @Query("SELECT * FROM local_transactions ORDER BY occurredAtEpochMillis DESC, localId DESC")
    fun observeAll(): Flow<List<LocalTransactionEntity>>

    @Query("DELETE FROM local_transactions WHERE localId = :localId AND syncState IN ('PENDING', 'FAILED', 'CONFLICT')")
    suspend fun deleteUnsubmittedDraft(localId: String): Int

    @Query(
        """
        UPDATE local_transactions
        SET type = :type,
            amount = :amount,
            description = :description,
            syncState = 'PENDING',
            lastSyncError = NULL,
            updatedAtEpochMillis = :updatedAtEpochMillis
        WHERE localId = :localId
          AND serverId IS NULL
          AND syncState IN ('PENDING', 'FAILED')
        """
    )
    suspend fun updateEditableDraft(
        localId: String,
        type: String,
        amount: String,
        description: String,
        updatedAtEpochMillis: Long
    ): Int

    @Query(
        """
        SELECT * FROM local_transactions
        WHERE syncState IN ('PENDING', 'FAILED')
        ORDER BY createdAtEpochMillis ASC, localId ASC
        """
    )
    suspend fun getRetryable(): List<LocalTransactionEntity>

    @Query(
        """
        UPDATE local_transactions
        SET syncState = :state, serverId = :serverId, lastSyncError = :error,
            updatedAtEpochMillis = :updatedAtEpochMillis
        WHERE localId = :localId
        """
    )
    suspend fun updateSyncResult(
        localId: String,
        state: String,
        serverId: String?,
        error: String?,
        updatedAtEpochMillis: Long
    ): Int
}
