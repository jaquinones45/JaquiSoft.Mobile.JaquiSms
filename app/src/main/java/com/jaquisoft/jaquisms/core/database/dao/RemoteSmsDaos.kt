package com.jaquisoft.jaquisms.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsAttemptEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsEventEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsJobEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSegmentEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSettingsEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSyncStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RemoteSmsJobDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(job: RemoteSmsJobEntity)

    @Query("SELECT * FROM remote_sms_jobs WHERE jobId = :jobId LIMIT 1")
    suspend fun find(jobId: String): RemoteSmsJobEntity?

    @Query("SELECT * FROM remote_sms_jobs WHERE jobId = :jobId LIMIT 1")
    fun observe(jobId: String): Flow<RemoteSmsJobEntity?>

    @Query("SELECT * FROM remote_sms_jobs ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<RemoteSmsJobEntity>>

    @Query(
        "SELECT * FROM remote_sms_jobs WHERE status IN ('CLAIMED', 'ACCEPTED', 'STARTED') " +
            "ORDER BY createdAt ASC",
    )
    suspend fun active(): List<RemoteSmsJobEntity>

    @Query("SELECT * FROM remote_sms_jobs WHERE status IN (:statuses) ORDER BY updatedAt ASC")
    suspend fun findByStatuses(statuses: List<String>): List<RemoteSmsJobEntity>

    @Query(
        "UPDATE remote_sms_jobs SET status = :status, serverStatus = COALESCE(:serverStatus, serverStatus), " +
            "acceptedAt = COALESCE(:acceptedAt, acceptedAt), startedAt = COALESCE(:startedAt, startedAt), " +
            "updatedAt = :at WHERE jobId = :jobId",
    )
    suspend fun markProgress(
        jobId: String,
        status: String,
        serverStatus: String?,
        acceptedAt: Long?,
        startedAt: Long?,
        at: Long,
    ): Int

    @Query(
        "UPDATE remote_sms_jobs SET status = :status, completedAt = :at, updatedAt = :at, " +
            "errorCode = :errorCode, errorMessage = :errorMessage, actualSegments = :actualSegments " +
            "WHERE jobId = :jobId",
    )
    suspend fun markCompleted(
        jobId: String,
        status: String,
        at: Long,
        errorCode: String?,
        errorMessage: String?,
        actualSegments: Int?,
    ): Int

    @Query(
        "UPDATE remote_sms_jobs SET status = :status, serverStatus = :serverStatus, " +
            "actualSegments = :actualSegments, updatedAt = :at WHERE jobId = :jobId",
    )
    suspend fun updateServerStatus(
        jobId: String,
        status: String,
        serverStatus: String?,
        actualSegments: Int?,
        at: Long,
    ): Int

    @Query(
        "UPDATE remote_sms_jobs SET simId = :simId, updatedAt = :at WHERE jobId = :jobId",
    )
    suspend fun setSim(jobId: String, simId: String?, at: Long): Int

    /** Discards the recipient and body once the send no longer needs them. */
    @Query(
        "UPDATE remote_sms_jobs SET phoneNumber = '', message = '', contentPurged = 1, " +
            "updatedAt = :at WHERE jobId = :jobId",
    )
    suspend fun purgeContent(jobId: String, at: Long): Int

    @Query(
        "DELETE FROM remote_sms_jobs WHERE status IN " +
            "('SENT', 'DELIVERED', 'FAILED', 'UNKNOWN', 'REJECTED', 'EXPIRED', 'CANCELLED') " +
            "AND updatedAt < :cutoff",
    )
    suspend fun deleteFinishedBefore(cutoff: Long): Int

    @Query("DELETE FROM remote_sms_jobs")
    suspend fun deleteAll(): Int
}

@Dao
interface RemoteSmsAttemptDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(attempt: RemoteSmsAttemptEntity)

    @Query(
        "SELECT * FROM remote_sms_attempts WHERE jobId = :jobId " +
            "ORDER BY attemptNumber DESC LIMIT 1",
    )
    suspend fun latest(jobId: String): RemoteSmsAttemptEntity?

    @Query(
        "SELECT * FROM remote_sms_attempts WHERE attemptId = :attemptId LIMIT 1",
    )
    suspend fun find(attemptId: String): RemoteSmsAttemptEntity?

    @Query(
        "UPDATE remote_sms_attempts SET status = :status, updatedAt = :at, " +
            "acceptedAt = COALESCE(:acceptedAt, acceptedAt), " +
            "startedAt = COALESCE(:startedAt, startedAt), " +
            "completedAt = COALESCE(:completedAt, completedAt), " +
            "subscriptionId = COALESCE(:subscriptionId, subscriptionId), " +
            "errorCode = COALESCE(:errorCode, errorCode) " +
            "WHERE jobId = :jobId AND attemptId = :attemptId",
    )
    suspend fun markStatus(
        jobId: String,
        attemptId: String,
        status: String,
        at: Long,
        acceptedAt: Long? = null,
        startedAt: Long? = null,
        completedAt: Long? = null,
        subscriptionId: Int? = null,
        errorCode: String? = null,
    ): Int

    @Query(
        "SELECT * FROM remote_sms_attempts WHERE status IN ('RESERVED', 'ACCEPTED') " +
            "AND reservationExpiresAt < :now",
    )
    suspend fun expiredReservations(now: Long): List<RemoteSmsAttemptEntity>

    @Query(
        "DELETE FROM remote_sms_attempts WHERE jobId IN " +
            "(SELECT jobId FROM remote_sms_jobs WHERE updatedAt < :cutoff AND status NOT IN " +
            "('CLAIMED', 'ACCEPTED', 'STARTED'))",
    )
    suspend fun deleteOrphaned(cutoff: Long): Int

    @Query("DELETE FROM remote_sms_attempts")
    suspend fun deleteAll(): Int
}

@Dao
interface RemoteSmsSegmentDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(segments: List<RemoteSmsSegmentEntity>): List<Long>

    @Query(
        "SELECT * FROM remote_sms_segments WHERE jobId = :jobId AND attemptId = :attemptId " +
            "ORDER BY `index` ASC",
    )
    suspend fun findByAttempt(jobId: String, attemptId: String): List<RemoteSmsSegmentEntity>

    @Query("SELECT * FROM remote_sms_segments WHERE jobId = :jobId ORDER BY `index` ASC")
    suspend fun findByJob(jobId: String): List<RemoteSmsSegmentEntity>

    @Query("SELECT COALESCE(MAX(rowid), 0) FROM remote_sms_segments")
    suspend fun maxRowId(): Long

    @Query("SELECT * FROM remote_sms_segments WHERE segmentKey = :segmentKey LIMIT 1")
    suspend fun find(segmentKey: String): RemoteSmsSegmentEntity?

    @Query("SELECT * FROM remote_sms_segments WHERE callbackCode = :code LIMIT 1")
    suspend fun findByCallbackCode(code: Int): RemoteSmsSegmentEntity?

    @Query(
        "SELECT COUNT(*) FROM remote_sms_segments WHERE jobId = :jobId AND attemptId = :attemptId",
    )
    suspend fun count(jobId: String, attemptId: String): Int

    @Query(
        "UPDATE remote_sms_segments SET status = 'SUBMITTED', submittedAt = :at, updatedAt = :at " +
            "WHERE jobId = :jobId AND attemptId = :attemptId AND status = 'PENDING'",
    )
    suspend fun markAllSubmitted(jobId: String, attemptId: String, at: Long): Int

    @Query(
        "UPDATE remote_sms_segments SET status = 'SENT', sentAt = COALESCE(sentAt, :at), " +
            "nativeResultCode = :code, updatedAt = :at " +
            "WHERE segmentKey = :segmentKey AND status NOT IN ('DELIVERED', 'FAILED')",
    )
    suspend fun markSent(segmentKey: String, code: Int, at: Long): Int

    @Query(
        "UPDATE remote_sms_segments SET status = 'DELIVERED', deliveredAt = :at, " +
            "nativeResultCode = :code, updatedAt = :at " +
            "WHERE segmentKey = :segmentKey AND status != 'DELIVERED'",
    )
    suspend fun markDelivered(segmentKey: String, code: Int, at: Long): Int

    @Query(
        "UPDATE remote_sms_segments SET status = 'FAILED', failedAt = :at, " +
            "nativeResultCode = :code, errorCode = :errorCode, updatedAt = :at " +
            "WHERE segmentKey = :segmentKey AND status NOT IN ('DELIVERED', 'FAILED')",
    )
    suspend fun markFailed(segmentKey: String, code: Int, errorCode: String, at: Long): Int

    @Query(
        "UPDATE remote_sms_segments SET status = 'UNKNOWN', errorCode = :errorCode, " +
            "updatedAt = :at WHERE segmentKey = :segmentKey " +
            "AND status IN ('PENDING', 'SUBMITTED', 'SENT')",
    )
    suspend fun markUnknown(segmentKey: String, errorCode: String, at: Long): Int

    @Query(
        "UPDATE remote_sms_segments SET status = 'UNKNOWN', errorCode = :errorCode, " +
            "updatedAt = :at WHERE jobId = :jobId AND attemptId = :attemptId " +
            "AND status IN ('PENDING', 'SUBMITTED', 'SENT')",
    )
    suspend fun markAllUnknown(
        jobId: String,
        attemptId: String,
        errorCode: String,
        at: Long,
    ): Int

    @Query(
        "SELECT * FROM remote_sms_segments WHERE status = 'SUBMITTED' " +
            "AND submittedAt IS NOT NULL AND submittedAt < :cutoff",
    )
    suspend fun submittedBefore(cutoff: Long): List<RemoteSmsSegmentEntity>

    @Query("DELETE FROM remote_sms_segments")
    suspend fun deleteAll(): Int
}

@Dao
interface RemoteSmsEventDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: RemoteSmsEventEntity): Long

    @Query(
        "SELECT * FROM remote_sms_events WHERE state = 'PENDING' AND nextAttemptAt <= :now " +
            "ORDER BY createdAt ASC LIMIT :limit",
    )
    suspend fun pending(now: Long, limit: Int): List<RemoteSmsEventEntity>

    @Query("SELECT COUNT(*) FROM remote_sms_events WHERE state = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM remote_sms_events WHERE state = 'PENDING'")
    suspend fun pendingCount(): Int

    @Query("SELECT * FROM remote_sms_events WHERE jobId = :jobId ORDER BY createdAt DESC LIMIT :limit")
    fun observeForJob(jobId: String, limit: Int): Flow<List<RemoteSmsEventEntity>>

    @Query(
        "UPDATE remote_sms_events SET state = 'SYNCING', attempts = attempts + 1, " +
            "updatedAt = :at WHERE eventId = :eventId AND state = 'PENDING'",
    )
    suspend fun markSyncing(eventId: String, at: Long): Int

    @Query(
        "UPDATE remote_sms_events SET state = 'SYNCED', lastError = NULL, updatedAt = :at " +
            "WHERE eventId = :eventId",
    )
    suspend fun markSynced(eventId: String, at: Long): Int

    @Query(
        "UPDATE remote_sms_events SET state = 'PENDING', nextAttemptAt = :nextAt, " +
            "lastError = :error, updatedAt = :at WHERE eventId = :eventId",
    )
    suspend fun markRetry(eventId: String, nextAt: Long, error: String?, at: Long): Int

    @Query(
        "UPDATE remote_sms_events SET state = 'DISCARDED', lastError = :error, updatedAt = :at " +
            "WHERE eventId = :eventId",
    )
    suspend fun markDiscarded(eventId: String, error: String?, at: Long): Int

    @Query(
        "UPDATE remote_sms_events SET state = 'PENDING', updatedAt = :at WHERE state = 'SYNCING'",
    )
    suspend fun resetSyncing(at: Long): Int

    @Query("DELETE FROM remote_sms_events WHERE state = 'SYNCED' AND updatedAt < :cutoff")
    suspend fun deleteSyncedBefore(cutoff: Long): Int

    @Query("DELETE FROM remote_sms_events")
    suspend fun deleteAll(): Int
}

@Dao
interface RemoteSmsSyncStateDao {

    @Query("SELECT * FROM remote_sms_sync_state WHERE id = 1 LIMIT 1")
    suspend fun get(): RemoteSmsSyncStateEntity?

    @Query("SELECT * FROM remote_sms_sync_state WHERE id = 1 LIMIT 1")
    fun observe(): Flow<RemoteSmsSyncStateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: RemoteSmsSyncStateEntity)
}

@Dao
interface RemoteSmsSettingsDao {

    @Query("SELECT * FROM remote_sms_settings WHERE id = 1 LIMIT 1")
    suspend fun get(): RemoteSmsSettingsEntity?

    @Query("SELECT * FROM remote_sms_settings WHERE id = 1 LIMIT 1")
    fun observe(): Flow<RemoteSmsSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: RemoteSmsSettingsEntity)
}
