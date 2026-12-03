package com.jaquisoft.jaquisms.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Local lifecycle of a remote job. Never derived from the device clock alone. */
object RemoteSmsJobStatus {
    const val CLAIMED = "CLAIMED"
    const val ACCEPTED = "ACCEPTED"
    const val STARTED = "STARTED"
    const val SENT = "SENT"
    const val DELIVERED = "DELIVERED"
    const val FAILED = "FAILED"
    const val UNKNOWN = "UNKNOWN"
    const val REJECTED = "REJECTED"
    const val EXPIRED = "EXPIRED"
    const val CANCELLED = "CANCELLED"

    val active: List<String> = listOf(CLAIMED, ACCEPTED, STARTED)
    val finished: List<String> = listOf(SENT, DELIVERED, FAILED, UNKNOWN, REJECTED, EXPIRED, CANCELLED)
}

/**
 * Snapshot of a job claimed from the server. The body and full recipient are
 * kept only to execute the authorized send and are purged afterwards; no
 * execution token is ever persisted.
 */
@Entity(
    tableName = "remote_sms_jobs",
    indices = [Index("status"), Index("createdAt")],
)
data class RemoteSmsJobEntity(
    @PrimaryKey val jobId: String,
    val attemptId: String? = null,
    val attemptNumber: Int = 0,
    val reservationId: String? = null,
    val reservationExpiresAt: Long? = null,
    val simId: String? = null,
    val phoneNumber: String,
    val phoneMasked: String,
    val message: String,
    val encoding: String = "GSM7",
    val estimatedSegments: Int = 1,
    val actualSegments: Int? = null,
    val status: String,
    val serverStatus: String? = null,
    val createdAt: Long,
    val expiresAt: Long,
    val acceptedAt: Long? = null,
    val startedAt: Long? = null,
    val completedAt: Long? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val contentPurged: Boolean = false,
    val updatedAt: Long,
)

@Entity(
    tableName = "remote_sms_attempts",
    primaryKeys = ["jobId", "attemptId"],
    indices = [Index("attemptId"), Index("status")],
)
data class RemoteSmsAttemptEntity(
    val jobId: String,
    val attemptId: String,
    val attemptNumber: Int,
    val simId: String? = null,
    val subscriptionId: Int? = null,
    val status: String,
    val reservedAt: Long,
    val reservationExpiresAt: Long,
    val acceptedAt: Long? = null,
    val startedAt: Long? = null,
    val completedAt: Long? = null,
    val errorCode: String? = null,
    val updatedAt: Long,
)

object RemoteSmsSegmentStatus {
    const val PENDING = "PENDING"
    const val SUBMITTED = "SUBMITTED"
    const val SENT = "SENT"
    const val DELIVERED = "DELIVERED"
    const val FAILED = "FAILED"
    const val UNKNOWN = "UNKNOWN"

    val terminal: List<String> = listOf(SENT, DELIVERED, FAILED, UNKNOWN)
}

@Entity(
    tableName = "remote_sms_segments",
    indices = [Index("jobId"), Index("status"), Index(value = ["callbackCode"], unique = true)],
)
data class RemoteSmsSegmentEntity(
    @PrimaryKey val segmentKey: String,
    val jobId: String,
    val attemptId: String,
    val index: Int,
    val total: Int,
    val status: String = RemoteSmsSegmentStatus.PENDING,
    /** Unique PendingIntent request code for this job/attempt/segment. */
    val callbackCode: Int = 0,
    val nativeResultCode: Int? = null,
    val submittedAt: Long? = null,
    val sentAt: Long? = null,
    val deliveredAt: Long? = null,
    val failedAt: Long? = null,
    val errorCode: String? = null,
    val updatedAt: Long,
)

object RemoteSmsEventState {
    const val PENDING = "PENDING"
    const val SYNCING = "SYNCING"
    const val SYNCED = "SYNCED"
    const val FAILED = "FAILED"
    const val DISCARDED = "DISCARDED"
}

/**
 * Durable outbox of results reported by the radio. The event id is generated on
 * the device and reused across retries so the server can deduplicate.
 */
@Entity(
    tableName = "remote_sms_events",
    indices = [Index("jobId"), Index("state"), Index("nextAttemptAt")],
)
data class RemoteSmsEventEntity(
    @PrimaryKey val eventId: String,
    val jobId: String,
    val attemptId: String,
    val status: String,
    val segmentsJson: String,
    val occurredAt: Long,
    val state: String = RemoteSmsEventState.PENDING,
    val attempts: Int = 0,
    val nextAttemptAt: Long = 0,
    val lastError: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Single-row (id = 1) summary of the last remote synchronization. */
@Entity(tableName = "remote_sms_sync_state")
data class RemoteSmsSyncStateEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val lastJobsAt: Long? = null,
    val lastClaimAt: Long? = null,
    val lastResultSyncAt: Long? = null,
    val lastHintAt: Long? = null,
    val pendingCount: Int = 0,
    val lastErrorCode: String? = null,
    val lastErrorAt: Long? = null,
    val updatedAt: Long = 0,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

/**
 * Local execution policy. Remote authorization always requires this explicit
 * local opt-in, even when the server enables the gateway.
 */
@Entity(tableName = "remote_sms_settings")
data class RemoteSmsSettingsEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val executionAuthorized: Boolean = false,
    val sendWindowEnabled: Boolean = false,
    val sendWindowStartHour: Int = 8,
    val sendWindowEndHour: Int = 20,
    val maxSegmentsPerMessage: Int = 3,
    val dailySegmentLimit: Int = 100,
    val monthlySegmentLimit: Int = 1000,
    val allowInternationalSms: Boolean = false,
    val serverGatewayEnabled: Boolean = false,
    val serverRemoteSmsAvailable: Boolean = false,
    val serverSettingsAt: Long? = null,
    val updatedAt: Long = 0,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
