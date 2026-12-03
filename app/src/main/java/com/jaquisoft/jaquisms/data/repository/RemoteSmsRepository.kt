package com.jaquisoft.jaquisms.data.repository

import androidx.room.withTransaction
import com.jaquisoft.jaquisms.core.database.JaquiSmsDatabase
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsAttemptDao
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsEventDao
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsJobDao
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsSegmentDao
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsSettingsDao
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsSyncStateDao
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsAttemptEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsEventEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsEventState
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsJobEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsJobStatus
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSegmentEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSettingsEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSyncStateEntity
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.apiCall
import com.jaquisoft.jaquisms.core.network.devices.AcceptJobRequest
import com.jaquisoft.jaquisms.core.network.devices.AcceptJobResponse
import com.jaquisoft.jaquisms.core.network.devices.ClaimedJobDto
import com.jaquisoft.jaquisms.core.network.devices.JobStatusResponse
import com.jaquisoft.jaquisms.core.network.devices.PendingJobsResponse
import com.jaquisoft.jaquisms.core.network.devices.RejectJobRequest
import com.jaquisoft.jaquisms.core.network.devices.RejectJobResponse
import com.jaquisoft.jaquisms.core.network.devices.StartJobRequest
import com.jaquisoft.jaquisms.core.network.devices.StartJobResponse
import com.jaquisoft.jaquisms.core.network.devices.SyncResultsRequest
import com.jaquisoft.jaquisms.core.network.devices.SyncResultsResponse
import com.jaquisoft.jaquisms.core.utils.PhoneNumberValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

data class JobSyncOutcome(
    val processed: Int = 0,
    val synced: Int = 0,
    val discarded: Int = 0,
    val retried: Int = 0,
    val error: AppErrorCode? = null,
)

/**
 * Persistence and HTTPS access for remote jobs. The execution token is never
 * stored here: it only lives in memory for the single attempt being executed.
 */
@Singleton
class RemoteSmsRepository @Inject constructor(
    private val db: JaquiSmsDatabase,
    private val jobDao: RemoteSmsJobDao,
    private val attemptDao: RemoteSmsAttemptDao,
    private val segmentDao: RemoteSmsSegmentDao,
    private val eventDao: RemoteSmsEventDao,
    private val syncStateDao: RemoteSmsSyncStateDao,
    private val settingsDao: RemoteSmsSettingsDao,
    private val provider: AuthApiProvider,
    private val json: Json,
) {
    fun observeJobs(limit: Int = 50): Flow<List<RemoteSmsJobEntity>> = jobDao.observeRecent(limit)

    fun observeJob(jobId: String): Flow<RemoteSmsJobEntity?> = jobDao.observe(jobId)

    fun observeEvents(jobId: String, limit: Int = 20): Flow<List<RemoteSmsEventEntity>> =
        eventDao.observeForJob(jobId, limit)

    fun observePendingEvents(): Flow<Int> = eventDao.observePendingCount()

    fun observeSettings(): Flow<RemoteSmsSettingsEntity> = settingsDao.observe().map {
        it ?: RemoteSmsSettingsEntity()
    }

    fun observeSyncState(): Flow<RemoteSmsSyncStateEntity> = syncStateDao.observe().map {
        it ?: RemoteSmsSyncStateEntity()
    }

    suspend fun settings(): RemoteSmsSettingsEntity = settingsDao.get() ?: RemoteSmsSettingsEntity()

    suspend fun updateSettings(now: Long, transform: (RemoteSmsSettingsEntity) -> RemoteSmsSettingsEntity) {
        val current = settings()
        settingsDao.upsert(transform(current).copy(id = RemoteSmsSettingsEntity.SINGLETON_ID, updatedAt = now))
    }

    suspend fun applyServerSettings(
        gatewayEnabled: Boolean,
        remoteSmsAvailable: Boolean,
        sendWindowEnabled: Boolean?,
        sendWindowStartHour: Int?,
        sendWindowEndHour: Int?,
        maxSegmentsPerMessage: Int?,
        dailySegmentLimit: Int?,
        monthlySegmentLimit: Int?,
        allowInternationalSms: Boolean?,
        now: Long,
    ) {
        updateSettings(now) { current ->
            current.copy(
                serverGatewayEnabled = gatewayEnabled,
                serverRemoteSmsAvailable = remoteSmsAvailable,
                sendWindowEnabled = sendWindowEnabled ?: current.sendWindowEnabled,
                sendWindowStartHour = sendWindowStartHour ?: current.sendWindowStartHour,
                sendWindowEndHour = sendWindowEndHour ?: current.sendWindowEndHour,
                maxSegmentsPerMessage = maxSegmentsPerMessage ?: current.maxSegmentsPerMessage,
                dailySegmentLimit = dailySegmentLimit ?: current.dailySegmentLimit,
                monthlySegmentLimit = monthlySegmentLimit ?: current.monthlySegmentLimit,
                allowInternationalSms = allowInternationalSms ?: current.allowInternationalSms,
                serverSettingsAt = now,
            )
        }
    }

    suspend fun recordHint(now: Long, pendingCount: Int?) {
        val current = syncStateDao.get() ?: RemoteSmsSyncStateEntity()
        syncStateDao.upsert(
            current.copy(
                lastHintAt = now,
                pendingCount = pendingCount ?: current.pendingCount,
                updatedAt = now,
            ),
        )
    }

    suspend fun recordSyncResult(now: Long, error: AppErrorCode? = null) {
        val current = syncStateDao.get() ?: RemoteSmsSyncStateEntity()
        syncStateDao.upsert(
            current.copy(
                lastResultSyncAt = if (error == null) now else current.lastResultSyncAt,
                lastErrorCode = error?.name ?: current.lastErrorCode,
                lastErrorAt = if (error != null) now else current.lastErrorAt,
                pendingCount = eventDao.pendingCount(),
                updatedAt = now,
            ),
        )
    }

    suspend fun listPending(): ApiResult<PendingJobsResponse> {
        val api = provider.remoteSmsApi()
        return apiCall(json) { api.listPending() }
    }

    suspend fun claim(): ApiResult<List<ClaimedJobDto>> {
        val api = provider.remoteSmsApi()
        return when (val result = apiCall(json) { api.claim() }) {
            is ApiResult.Success -> ApiResult.Success(result.value.jobs)
            is ApiResult.Failure -> result
        }
    }

    suspend fun accept(
        jobId: String,
        attemptId: String,
        executionToken: String,
        simId: String?,
    ): ApiResult<AcceptJobResponse> {
        val api = provider.remoteSmsApi()
        return apiCall(json) {
            api.accept(jobId, AcceptJobRequest(attemptId, executionToken, simId))
        }
    }

    suspend fun start(
        jobId: String,
        attemptId: String,
        executionToken: String,
    ): ApiResult<StartJobResponse> {
        val api = provider.remoteSmsApi()
        return apiCall(json) {
            api.start(jobId, StartJobRequest(attemptId, executionToken))
        }
    }

    suspend fun reject(
        jobId: String,
        attemptId: String,
        executionToken: String,
        reason: String,
    ): ApiResult<RejectJobResponse> {
        val api = provider.remoteSmsApi()
        return apiCall(json) {
            api.reject(jobId, RejectJobRequest(attemptId, executionToken, reason))
        }
    }

    suspend fun fetchJob(jobId: String): ApiResult<JobStatusResponse> {
        val api = provider.remoteSmsApi()
        return apiCall(json) { api.getJob(jobId) }
    }

    /** Dashboard test send; same engine as the public API, no API Key secret involved. */
    suspend fun sendRemoteTest(
        deviceId: String,
        phoneNumber: String,
        message: String,
        simId: String? = null,
    ): ApiResult<com.jaquisoft.jaquisms.core.network.devices.TestSmsResponse> {
        val api = provider.deviceApi()
        return apiCall(json) {
            api.testSms(
                deviceId,
                com.jaquisoft.jaquisms.core.network.devices.TestSmsRequest(
                    phoneNumber = phoneNumber,
                    message = message,
                    simId = simId,
                ),
            )
        }
    }

    /** Stores a claim and its reservation. A repeated claim of the same attempt is a no-op. */
    suspend fun storeClaimedJob(
        claim: ClaimedJobDto,
        subscriptionId: Int?,
        now: Long,
    ): RemoteSmsJobEntity = db.withTransaction {
        val existing = jobDao.find(claim.jobId)
        if (existing != null && existing.attemptId == claim.attemptId &&
            existing.status in RemoteSmsJobStatus.active
        ) {
            return@withTransaction existing
        }
        val job = RemoteSmsJobEntity(
            jobId = claim.jobId,
            attemptId = claim.attemptId,
            attemptNumber = claim.attemptNumber,
            reservationId = claim.reservationId,
            reservationExpiresAt = claim.reservationExpiresAt.toEpochMillis(),
            simId = claim.simId,
            phoneNumber = claim.phoneNumber,
            phoneMasked = PhoneNumberValidator.mask(claim.phoneNumber),
            message = claim.message,
            encoding = claim.encoding,
            estimatedSegments = claim.estimatedSegments.coerceAtLeast(1),
            status = RemoteSmsJobStatus.CLAIMED,
            createdAt = now,
            expiresAt = claim.expiresAt.toEpochMillis() ?: now,
            updatedAt = now,
        )
        jobDao.upsert(job)
        attemptDao.upsert(
            RemoteSmsAttemptEntity(
                jobId = claim.jobId,
                attemptId = claim.attemptId,
                attemptNumber = claim.attemptNumber,
                simId = claim.simId,
                subscriptionId = subscriptionId,
                status = "RESERVED",
                reservedAt = now,
                reservationExpiresAt = job.reservationExpiresAt ?: now,
                updatedAt = now,
            ),
        )
        job
    }

    suspend fun enqueueEvent(event: RemoteSmsEventEntity) {
        eventDao.insert(event)
    }

    /**
     * Uploads every due event once, reusing the same eventId on retries. The
     * server deduplicates by eventId, so a lost response never duplicates data.
     */
    suspend fun syncPendingResults(now: Long, limit: Int = MAX_SYNC_BATCH): JobSyncOutcome {
        val pending = eventDao.pending(now, limit)
        if (pending.isEmpty()) return JobSyncOutcome()

        var synced = 0
        var discarded = 0
        var retried = 0
        var error: AppErrorCode? = null

        val request = SyncResultsRequest(
            results = pending.map { event ->
                com.jaquisoft.jaquisms.core.network.devices.SmsResultRequest(
                    eventId = event.eventId,
                    messageId = event.jobId,
                    attemptId = event.attemptId,
                    status = event.status,
                    occurredAt = Instant.ofEpochMilli(event.occurredAt).toString(),
                    segments = json.decodeFromString(
                        kotlinx.serialization.builtins.ListSerializer(
                            com.jaquisoft.jaquisms.core.network.devices.ResultSegmentRequest.serializer(),
                        ),
                        event.segmentsJson,
                    ),
                )
            },
        )
        pending.forEach { eventDao.markSyncing(it.eventId, now) }

        val api = provider.remoteSmsApi()
        val response = apiCall(json) { api.syncResults(request) }
        when (response) {
            is ApiResult.Success -> {
                val outcomes = response.value.results.associateBy { it.eventId }
                pending.forEach { event ->
                    val outcome = outcomes[event.eventId]
                    if (outcome != null) {
                        eventDao.markSynced(event.eventId, now)
                        synced += 1
                        if (outcome.status != null) updateJobFromServerStatus(event.jobId, outcome.status, now)
                    } else {
                        retryEvent(event, now, "missing_outcome")
                        retried += 1
                    }
                }
            }

            is ApiResult.Failure -> {
                error = response.error.code
                pending.forEach { event ->
                    if (isPermanent(response.error)) {
                        eventDao.markDiscarded(event.eventId, response.error.code.name, now)
                        discarded += 1
                    } else {
                        retryEvent(event, now, response.error.code.name)
                        retried += 1
                    }
                }
            }
        }

        recordSyncResult(now, error)
        return JobSyncOutcome(
            processed = pending.size,
            synced = synced,
            discarded = discarded,
            retried = retried,
            error = error,
        )
    }

    suspend fun recoverInterruptedSync(now: Long) {
        eventDao.resetSyncing(now)
    }

    suspend fun getJob(jobId: String): RemoteSmsJobEntity? = jobDao.find(jobId)

    suspend fun segments(jobId: String): List<RemoteSmsSegmentEntity> = segmentDao.findByJob(jobId)

    suspend fun getAttempt(jobId: String): RemoteSmsAttemptEntity? = attemptDao.latest(jobId)

    suspend fun updateJobFromServerStatus(jobId: String, serverStatus: String, now: Long) {
        val mapped = when (serverStatus) {
            "SENT", "PARTIALLY_SENT" -> RemoteSmsJobStatus.SENT
            "DELIVERED", "PARTIALLY_DELIVERED" -> RemoteSmsJobStatus.DELIVERED
            "FAILED" -> RemoteSmsJobStatus.FAILED
            "UNKNOWN" -> RemoteSmsJobStatus.UNKNOWN
            "CANCELLED" -> RemoteSmsJobStatus.CANCELLED
            "EXPIRED" -> RemoteSmsJobStatus.EXPIRED
            else -> null
        }
        if (mapped == null) return
        val current = jobDao.find(jobId) ?: return
        if (current.status == mapped) return
        jobDao.updateServerStatus(
            jobId = jobId,
            status = mapped,
            serverStatus = serverStatus,
            actualSegments = current.actualSegments,
            at = now,
        )
    }

    suspend fun purgeHistory(cutoff: Long) {
        jobDao.deleteFinishedBefore(cutoff)
        attemptDao.deleteOrphaned(cutoff)
        eventDao.deleteSyncedBefore(cutoff)
    }

    private suspend fun retryEvent(event: RemoteSmsEventEntity, now: Long, error: String?) {
        val delayMillis = minOf(60_000L * (1L shl event.attempts.coerceAtMost(5)), MAX_RETRY_MS)
        eventDao.markRetry(event.eventId, now + delayMillis, error, now)
    }

    private fun isPermanent(error: com.jaquisoft.jaquisms.core.network.auth.AppError): Boolean =
        error.code == AppErrorCode.SMS_JOB_NOT_FOUND ||
            error.code == AppErrorCode.NOT_FOUND ||
            error.code == AppErrorCode.VALIDATION_ERROR ||
            error.code == AppErrorCode.SMS_EXECUTION_NOT_AUTHORIZED

    private companion object {
        const val MAX_SYNC_BATCH = 50
        const val MAX_RETRY_MS = 15 * 60_000L
    }
}

fun String?.toEpochMillis(): Long? =
    this?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
