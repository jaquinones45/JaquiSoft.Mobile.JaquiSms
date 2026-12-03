package com.jaquisoft.jaquisms.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.jaquisoft.jaquisms.core.database.entity.SmsEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SmsEventDao {

    @Insert
    suspend fun insert(event: SmsEventEntity): Long

    @Query("SELECT * FROM sms_events WHERE messageId = :messageId ORDER BY id ASC")
    fun observeForMessage(messageId: String): Flow<List<SmsEventEntity>>

    @Query("SELECT * FROM sms_events WHERE messageId = :messageId ORDER BY id ASC")
    suspend fun findByMessage(messageId: String): List<SmsEventEntity>

    @Query("DELETE FROM sms_events WHERE createdAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long): Int
}