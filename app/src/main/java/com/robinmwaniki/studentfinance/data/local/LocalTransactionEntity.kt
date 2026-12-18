package com.robinmwaniki.studentfinance.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Local transaction record. Pending rows are drafts until the user confirms
 * submission and the server accepts them. Amounts are decimal strings to avoid
 * floating-point rounding; the server remains authoritative for ledger values.
 */
@Entity(
    tableName = "local_transactions",
    indices = [
        Index(value = ["syncState", "createdAtEpochMillis"]),
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["serverId"])
    ]
)
data class LocalTransactionEntity(
    @PrimaryKey
    val localId: String,
    val serverId: String? = null,
    val type: String,
    val amount: String,
    val currencyCode: String,
    val description: String,
    val occurredAtEpochMillis: Long,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val idempotencyKey: String,
    val syncState: String = SyncState.PENDING.name,
    val lastSyncError: String? = null
)

enum class SyncState(val canBeDiscarded: Boolean) {
    PENDING(true),
    SYNCING(false),
    SYNCED(false),
    CONFLICT(true),
    FAILED(true)
}
