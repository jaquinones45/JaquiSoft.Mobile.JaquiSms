package com.jaquisoft.jaquisms.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jaquisoft.jaquisms.core.database.entity.SmsMessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SmsMessageDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: SmsMessageEntity)

    @Query("SELECT * FROM sms_messages WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): SmsMessageEntity?

    @Query("SELECT * FROM sms_messages WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<SmsMessageEntity?>

    @Query(
        """
        SELECT * FROM sms_messages
        WHERE id = :id
          AND (ownerScope = :scope OR (:scope = 'LOCAL' AND ownerScope IS NULL))
        LIMIT 1
        """,
    )
    fun observeByIdScoped(id: String, scope: String): Flow<SmsMessageEntity?>

    @Query("SELECT * FROM sms_messages WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): SmsMessageEntity?

    @Query("SELECT * FROM sms_messages WHERE status IN (:statuses) ORDER BY updatedAt ASC")
    suspend fun findByStatuses(statuses: List<String>): List<SmsMessageEntity>

    @Query(
        "UPDATE sms_messages SET status = 'QUEUED', queuedAt = :at, updatedAt = :at " +
            "WHERE id = :id AND status = 'CREATED'",
    )
    suspend fun markQueued(id: String, at: Long): Int

    @Query(
        "UPDATE sms_messages SET status = 'PROCESSING', processingAt = :at, updatedAt = :at " +
            "WHERE id = :id AND status = 'QUEUED'",
    )
    suspend fun markProcessing(id: String, at: Long): Int

    @Query(
        "UPDATE sms_messages SET attemptCount = attemptCount + 1, processingAt = :at, updatedAt = :at " +
            "WHERE id = :id AND status = 'PROCESSING'",
    )
    suspend fun recordAttempt(id: String, at: Long): Int

    @Query(
        "UPDATE sms_messages SET status = 'SUBMITTED', submittedAt = :at, updatedAt = :at " +
            "WHERE id = :id AND status = 'PROCESSING'",
    )
    suspend fun markSubmitted(id: String, at: Long): Int

    @Query(
        "UPDATE sms_messages SET status = 'CANCELLED', updatedAt = :at " +
            "WHERE id = :id AND status IN ('CREATED', 'QUEUED', 'PROCESSING')",
    )
    suspend fun markCancelled(id: String, at: Long): Int

    @Query(
        "UPDATE sms_messages SET status = 'QUEUED', processingAt = NULL, updatedAt = :at " +
            "WHERE id = :id AND status = 'PROCESSING'",
    )
    suspend fun requeueInterrupted(id: String, at: Long): Int

    /**
     * Optimistic transition used by the part aggregator. Returns 0 when another
     * writer already moved the message, so callers can re-read and retry.
     */
    @Query(
        "UPDATE sms_messages SET status = :toStatus, " +
            "sentAt = COALESCE(:sentAt, sentAt), " +
            "deliveredAt = COALESCE(:deliveredAt, deliveredAt), " +
            "failedAt = COALESCE(:failedAt, failedAt), " +
            "errorCode = :errorCode, errorMessage = :errorMessage, updatedAt = :updatedAt " +
            "WHERE id = :id AND status = :fromStatus",
    )
    suspend fun applyStatus(
        id: String,
        fromStatus: String,
        toStatus: String,
        sentAt: Long?,
        deliveredAt: Long?,
        failedAt: Long?,
        errorCode: String?,
        errorMessage: String?,
        updatedAt: Long,
    ): Int

    @Query(
        "UPDATE sms_messages SET status = 'UNKNOWN', failedAt = :at, updatedAt = :at, " +
            "errorCode = :errorCode, errorMessage = :errorMessage " +
            "WHERE id = :id AND status IN ('QUEUED', 'PROCESSING', 'SUBMITTED')",
    )
    suspend fun markUncertain(id: String, at: Long, errorCode: String, errorMessage: String?): Int

    @Query(
        "UPDATE sms_messages SET status = 'UNKNOWN', failedAt = :at, updatedAt = :at, " +
            "errorCode = :errorCode, errorMessage = :errorMessage " +
            "WHERE id = :id AND status IN ('PROCESSING', 'SUBMITTED')",
    )
    suspend fun markInterrupted(id: String, at: Long, errorCode: String, errorMessage: String?): Int

    @Query(
        """
        SELECT * FROM sms_messages
        WHERE (:status IS NULL OR status = :status)
          AND (:subscriptionId IS NULL OR subscriptionId = :subscriptionId)
          AND (:query = '' OR phoneNumber LIKE '%' || :query || '%' OR message LIKE '%' || :query || '%')
          AND (:from IS NULL OR createdAt >= :from)
          AND (:to IS NULL OR createdAt <= :to)
          AND (ownerScope = :scope OR (:scope = 'LOCAL' AND ownerScope IS NULL))
        ORDER BY createdAt DESC
        LIMIT :limit OFFSET :offset
        """,
    )
    fun observeFiltered(
        scope: String,
        status: String?,
        subscriptionId: Int?,
        query: String,
        from: Long?,
        to: Long?,
        limit: Int,
        offset: Int,
    ): Flow<List<SmsMessageEntity>>

    @Query(
        "SELECT COUNT(*) FROM sms_messages WHERE " +
            "(ownerScope = :scope OR (:scope = 'LOCAL' AND ownerScope IS NULL))",
    )
    fun observeTotalCount(scope: String): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM sms_messages WHERE createdAt >= :start " +
            "AND (ownerScope = :scope OR (:scope = 'LOCAL' AND ownerScope IS NULL)) " +
            "AND status IN ('SENT', 'PARTIALLY_SENT', 'DELIVERED', 'PARTIALLY_DELIVERED')",
    )
    fun observeSentSince(start: Long, scope: String): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM sms_messages WHERE createdAt >= :start " +
            "AND (ownerScope = :scope OR (:scope = 'LOCAL' AND ownerScope IS NULL)) " +
            "AND status IN ('DELIVERED', 'PARTIALLY_DELIVERED')",
    )
    fun observeDeliveredSince(start: Long, scope: String): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM sms_messages WHERE status IN " +
            "('CREATED', 'QUEUED', 'PROCESSING', 'SUBMITTED', 'SENT', 'PARTIALLY_SENT') " +
            "AND (ownerScope = :scope OR (:scope = 'LOCAL' AND ownerScope IS NULL))",
    )
    fun observePendingCount(scope: String): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM sms_messages WHERE createdAt >= :start AND status = 'FAILED' " +
            "AND (ownerScope = :scope OR (:scope = 'LOCAL' AND ownerScope IS NULL))",
    )
    fun observeFailedSince(start: Long, scope: String): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM sms_messages WHERE createdAt >= :start AND status = 'UNKNOWN' " +
            "AND (ownerScope = :scope OR (:scope = 'LOCAL' AND ownerScope IS NULL))",
    )
    fun observeUnknownSince(start: Long, scope: String): Flow<Int>

    @Query(
        "SELECT COALESCE(SUM(segmentCount), 0) FROM sms_messages WHERE createdAt >= :start " +
            "AND (ownerScope = :scope OR (:scope = 'LOCAL' AND ownerScope IS NULL)) " +
            "AND status IN ('SENT', 'PARTIALLY_SENT', 'DELIVERED', 'PARTIALLY_DELIVERED')",
    )
    fun observeSegmentsSentSince(start: Long, scope: String): Flow<Int>

    @Query(
        "SELECT COALESCE(SUM(segmentCount), 0) FROM sms_messages WHERE createdAt >= :start " +
            "AND (ownerScope = :scope OR (:scope = 'LOCAL' AND ownerScope IS NULL)) " +
            "AND status IN (:statuses)",
    )
    suspend fun segmentsSince(start: Long, statuses: List<String>, scope: String): Int

    @Query(
        "DELETE FROM sms_messages WHERE createdAt < :cutoff " +
            "AND (ownerScope = :scope OR (:scope = 'LOCAL' AND ownerScope IS NULL)) " +
            "AND status IN ('SENT', 'PARTIALLY_SENT', 'DELIVERED', 'PARTIALLY_DELIVERED', " +
            "'FAILED', 'UNKNOWN', 'CANCELLED')",
    )
    suspend fun deleteExpired(cutoff: Long, scope: String): Int

    @Query("DELETE FROM sms_messages")
    suspend fun deleteAll()

    @Query(
        "DELETE FROM sms_messages WHERE " +
            "(ownerScope = :scope OR (:scope = 'LOCAL' AND ownerScope IS NULL)) AND " +
            "status IN " +
            "('SENT', 'PARTIALLY_SENT', 'DELIVERED', 'PARTIALLY_DELIVERED', " +
            "'FAILED', 'UNKNOWN', 'CANCELLED')",
    )
    suspend fun deleteFinishedHistory(scope: String): Int
}