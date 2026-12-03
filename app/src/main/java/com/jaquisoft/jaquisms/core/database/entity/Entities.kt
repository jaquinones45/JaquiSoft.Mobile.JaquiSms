package com.jaquisoft.jaquisms.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Persisted SMS message. The message and its parts are the source of truth for
 * every status shown in the UI; broadcasts only confirm what was already saved.
 */
@Entity(
    tableName = "sms_messages",
    indices = [
        Index("status"),
        Index("createdAt"),
        Index("subscriptionId"),
        Index("ownerScope"),
        Index(value = ["idempotencyKey"], unique = true),
    ],
)
data class SmsMessageEntity(
    @PrimaryKey val id: String,
    val externalReference: String? = null,
    val idempotencyKey: String,
    val source: String,
    val phoneNumber: String,
    val message: String,
    val subscriptionId: Int? = null,
    val encoding: String,
    val segmentCount: Int,
    val characterCount: Int = 0,
    val status: String,
    /** "LOCAL" before sign-in, "USR:<userId>" or "ACC:<accountId>" afterwards. */
    val ownerScope: String? = null,
    val createdAt: Long,
    val queuedAt: Long? = null,
    val processingAt: Long? = null,
    val submittedAt: Long? = null,
    val sentAt: Long? = null,
    val deliveredAt: Long? = null,
    val failedAt: Long? = null,
    val updatedAt: Long,
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val attemptCount: Int = 0,
)

@Entity(
    tableName = "sms_message_parts",
    foreignKeys = [
        ForeignKey(
            entity = SmsMessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["messageId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("messageId"),
        Index("status"),
        Index(value = ["messageId", "partIndex"], unique = true),
    ],
)
data class SmsMessagePartEntity(
    @PrimaryKey val id: String,
    val messageId: String,
    val partIndex: Int,
    val totalParts: Int,
    val status: String,
    /** SQLite row id used as unique PendingIntent request code. */
    val callbackCode: Int = 0,
    val submittedAt: Long? = null,
    val sentAt: Long? = null,
    val deliveredAt: Long? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val updatedAt: Long,
)

@Entity(
    tableName = "sms_events",
    foreignKeys = [
        ForeignKey(
            entity = SmsMessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["messageId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("messageId"), Index("createdAt"), Index("type")],
)
data class SmsEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageId: String,
    val partId: String? = null,
    val type: String,
    val createdAt: Long,
    val errorCode: String? = null,
    val metadata: String? = null,
)

@Entity(
    tableName = "sms_processing_jobs",
    indices = [Index("state"), Index("createdAt")],
)
data class SmsProcessingJobEntity(
    @PrimaryKey val messageId: String,
    val state: String,
    val attemptCount: Int = 0,
    val createdAt: Long,
    val claimedAt: Long? = null,
    val updatedAt: Long,
)

@Entity(tableName = "gateway_settings")
data class GatewaySettingsEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val themeMode: String = "SYSTEM",
    val language: String = "SYSTEM",
    val apiBaseUrl: String = "",
    val onboardingCompleted: Boolean = false,
    val selectedSubscriptionId: Int? = null,
    val lastDiagnosticAt: Long? = null,
    val engineEnabled: Boolean = true,
    val dailySegmentLimit: Int = 100,
    val monthlySegmentLimit: Int = 1000,
    val maxSegmentsPerMessage: Int = 5,
    val confirmManualSend: Boolean = true,
    val historyRetentionDays: Int = 14,
    val selectedCountryIso: String = "CO",
    val allowSpecialDestinations: Boolean = false,
    val lastRecoveryAt: Long? = null,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}