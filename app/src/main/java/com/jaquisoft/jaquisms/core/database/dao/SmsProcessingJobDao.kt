package com.jaquisoft.jaquisms.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jaquisoft.jaquisms.core.database.entity.SmsProcessingJobEntity

@Dao
interface SmsProcessingJobDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(job: SmsProcessingJobEntity)

    @Query(
        """
        SELECT j.* FROM sms_processing_jobs j
        INNER JOIN sms_messages m ON m.id = j.messageId
        WHERE j.state = 'PENDING'
          AND (m.ownerScope = :scope OR (:scope = 'LOCAL' AND m.ownerScope IS NULL))
        ORDER BY j.createdAt ASC
        LIMIT 1
        """,
    )
    suspend fun nextPendingForScope(scope: String): SmsProcessingJobEntity?

    @Query("SELECT * FROM sms_processing_jobs WHERE messageId = :messageId LIMIT 1")
    suspend fun find(messageId: String): SmsProcessingJobEntity?

    @Query("SELECT * FROM sms_processing_jobs ORDER BY createdAt ASC")
    suspend fun all(): List<SmsProcessingJobEntity>

    @Query(
        "UPDATE sms_processing_jobs SET state = 'CLAIMED', claimedAt = :at, " +
            "attemptCount = attemptCount + 1, updatedAt = :at " +
            "WHERE messageId = :messageId AND state = 'PENDING'",
    )
    suspend fun claim(messageId: String, at: Long): Int

    @Query(
        "UPDATE sms_processing_jobs SET state = :state, updatedAt = :at " +
            "WHERE messageId = :messageId",
    )
    suspend fun setState(messageId: String, state: String, at: Long): Int

    @Query(
        "UPDATE sms_processing_jobs SET state = 'PENDING', claimedAt = NULL, updatedAt = :at " +
            "WHERE messageId = :messageId",
    )
    suspend fun reset(messageId: String, at: Long): Int

    @Query("DELETE FROM sms_processing_jobs WHERE messageId = :messageId")
    suspend fun delete(messageId: String): Int

    @Query(
        "UPDATE sms_processing_jobs SET state = 'PENDING', claimedAt = NULL, updatedAt = :at " +
            "WHERE state = 'CLAIMED' AND updatedAt < :cutoff",
    )
    suspend fun resetStale(cutoff: Long, at: Long): Int

    @Query("DELETE FROM sms_processing_jobs")
    suspend fun deleteAll(): Int
}