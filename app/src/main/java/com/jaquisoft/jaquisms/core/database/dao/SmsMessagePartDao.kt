package com.jaquisoft.jaquisms.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jaquisoft.jaquisms.core.database.entity.SmsMessagePartEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SmsMessagePartDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(part: SmsMessagePartEntity): Long

    @Query("UPDATE sms_message_parts SET callbackCode = :code WHERE id = :id")
    suspend fun setCallbackCode(id: String, code: Int)

    @Query("SELECT * FROM sms_message_parts WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): SmsMessagePartEntity?

    @Query("SELECT * FROM sms_message_parts WHERE messageId = :messageId ORDER BY partIndex ASC")
    suspend fun findByMessage(messageId: String): List<SmsMessagePartEntity>

    @Query("SELECT * FROM sms_message_parts WHERE messageId = :messageId ORDER BY partIndex ASC")
    fun observeByMessage(messageId: String): Flow<List<SmsMessagePartEntity>>

    @Query(
        "UPDATE sms_message_parts SET status = 'SUBMITTED', submittedAt = :at, updatedAt = :at " +
            "WHERE messageId = :messageId AND status = 'PENDING'",
    )
    suspend fun markSubmitted(messageId: String, at: Long): Int

    @Query(
        "UPDATE sms_message_parts SET status = 'SENT', sentAt = COALESCE(sentAt, :at), " +
            "updatedAt = :at, errorCode = NULL, errorMessage = NULL " +
            "WHERE id = :id AND status NOT IN ('SENT', 'DELIVERED')",
    )
    suspend fun markSent(id: String, at: Long): Int

    @Query(
        "UPDATE sms_message_parts SET status = 'FAILED', errorCode = :errorCode, " +
            "errorMessage = :errorMessage, updatedAt = :at " +
            "WHERE id = :id AND status NOT IN ('SENT', 'DELIVERED', 'FAILED')",
    )
    suspend fun markFailed(id: String, at: Long, errorCode: String, errorMessage: String?): Int

    @Query(
        "UPDATE sms_message_parts SET status = 'DELIVERED', deliveredAt = :at, " +
            "updatedAt = :at, errorCode = NULL, errorMessage = NULL " +
            "WHERE id = :id AND status IN ('PENDING', 'SUBMITTED', 'SENT', 'UNKNOWN')",
    )
    suspend fun markDelivered(id: String, at: Long): Int

    @Query(
        "UPDATE sms_message_parts SET status = 'UNKNOWN', errorCode = :errorCode, " +
            "errorMessage = :errorMessage, updatedAt = :at " +
            "WHERE id = :id AND status IN ('PENDING', 'SUBMITTED', 'SENT', 'UNKNOWN')",
    )
    suspend fun markUnknown(id: String, at: Long, errorCode: String, errorMessage: String?): Int

    @Query(
        "UPDATE sms_message_parts SET status = 'UNKNOWN', errorCode = :errorCode, " +
            "errorMessage = :errorMessage, updatedAt = :at " +
            "WHERE messageId = :messageId AND status IN ('PENDING', 'SUBMITTED', 'SENT')",
    )
    suspend fun markAllUnknown(
        messageId: String,
        at: Long,
        errorCode: String,
        errorMessage: String?,
    ): Int
}