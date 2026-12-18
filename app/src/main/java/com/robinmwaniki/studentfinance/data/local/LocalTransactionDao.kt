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

    /**
     * Recovers work claimed by a process that died before recording a result.
     * Only local rows still marked SYNCING and without a server identity can
     * be reset. The caller supplies a cutoff and current timestamp.
     */
    @Query(
        """
        UPDATE local_transactions
        SET syncState = 'FAILED',
            lastSyncError = 'Previous sync attempt was interrupted; safe to retry.',
            updatedAtEpochMillis = :recoveredAtEpochMillis
        WHERE syncState = 'SYNCING'
          AND serverId IS NULL
          AND updatedAtEpochMillis <= :staleBeforeEpochMillis
        """
    )
    suspend fun recoverInterruptedSyncs(
        staleBeforeEpochMillis: Long,
        recoveredAtEpochMillis: Long
    ): Int

    /**
     * Atomically claims a retryable local draft. Only one worker can move a
     * PENDING/FAILED row into SYNCING; server-backed rows are never resubmitted.
     */
    @Query(
        """
        UPDATE local_transactions
        SET syncState = 'SYNCING', lastSyncError = NULL,
            updatedAtEpochMillis = :updatedAtEpochMillis
        WHERE localId = :localId
          AND serverId IS NULL
          AND syncState IN ('PENDING', 'FAILED')
        """
    )
    suspend fun markSyncing(localId: String, updatedAtEpochMillis: Long): Int

    /**
     * A server result may only complete a claimed SYNCING row. Successful
     * responses must include the server identity; failures/conflicts must not.
     */
    @Query(
        """
        UPDATE local_transactions
        SET syncState = :state, serverId = :serverId, lastSyncError = :error,
            updatedAtEpochMillis = :updatedAtEpochMillis
        WHERE localId = :localId
          AND syncState = 'SYNCING'
          AND (
              (:state = 'SYNCED' AND :serverId IS NOT NULL)
              OR (:state IN ('FAILED', 'CONFLICT') AND :serverId IS NULL)
          )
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
