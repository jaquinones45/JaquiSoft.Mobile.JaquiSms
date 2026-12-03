package com.jaquisoft.jaquisms.data.engine

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import com.jaquisoft.jaquisms.MainActivity
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.database.JaquiSmsDatabase
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsAttemptDao
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsEventDao
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsJobDao
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsSegmentDao
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsEventEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsJobEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsJobStatus
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSegmentEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSegmentStatus
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.network.devices.ClaimedJobDto
import com.jaquisoft.jaquisms.core.network.devices.ResultSegmentRequest
import com.jaquisoft.jaquisms.core.permissions.SimProvider
import com.jaquisoft.jaquisms.core.utils.AppClock
import com.jaquisoft.jaquisms.core.utils.IdGenerator
import com.jaquisoft.jaquisms.data.repository.DeviceAuthRepository
import com.jaquisoft.jaquisms.data.repository.DeviceDetailResult
import com.jaquisoft.jaquisms.data.repository.JobSyncOutcome
import com.jaquisoft.jaquisms.data.repository.RemoteSmsRepository
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.domain.gateway.SmsGateway
import com.jaquisoft.jaquisms.domain.model.DeviceSim
import com.jaquisoft.jaquisms.domain.model.RemoteResultAggregator
import com.jaquisoft.jaquisms.domain.model.RemoteSmsSubmissionRequest
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import com.jaquisoft.jaquisms.domain.model.SmsErrorMapper
import com.jaquisoft.jaquisms.domain.model.SmsSubmissionResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class RemoteProcessSummary(
    val blockedReason: RemoteBlockReason = RemoteBlockReason.NONE,
    val claimed: Int = 0,
    val executed: Int = 0,
    val failed: Int = 0,
    val synced: Int = 0,
    val error: String? = null,
) {
    val blocked: Boolean get() = blockedReason != RemoteBlockReason.NONE
}

private sealed interface SimResolution {
    data class Ready(val serverSimId: String?, val subscriptionId: Int) : SimResolution
    data class Blocked(val reason: RemoteBlockReason) : SimResolution
}

/**
 * Executes remote jobs: claim over HTTPS, local execution authorization, native
 * submission per SIM and durable result callbacks. Every physical send is
 * preceded by a fresh guard evaluation; a job that may have reached the radio is
 * never resubmitted and is reported as UNKNOWN instead.
 */
@Singleton
class RemoteSmsJobManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: JaquiSmsDatabase,
    private val jobDao: RemoteSmsJobDao,
    private val attemptDao: RemoteSmsAttemptDao,
    private val segmentDao: RemoteSmsSegmentDao,
    private val eventDao: RemoteSmsEventDao,
    private val repository: RemoteSmsRepository,
    private val deviceAuthRepository: DeviceAuthRepository,
    private val guard: RemoteSmsExecutionGuard,
    private val gateway: SmsGateway,
    private val simProvider: SimProvider,
    private val settingsRepository: SettingsRepository,
    private val clock: AppClock,
    private val ids: IdGenerator,
    private val json: Json,
) {
    private val processMutex = Mutex()

    /** Execution tokens live only in memory for the attempt being executed. */
    private val executionTokens = ConcurrentHashMap<String, String>()

    suspend fun processPending(): RemoteProcessSummary = processMutex.withLock {
        val decision = guard.evaluate()
        if (!decision.allowed) {
            return RemoteProcessSummary(blockedReason = decision.reason)
        }
        refreshServerSettings() ?: return RemoteProcessSummary(
            blockedReason = RemoteBlockReason.NONE,
            error = "device_me_failed",
        )

        var synced = 0
        runCatching { repository.syncPendingResults(clock.now()) }
            .onSuccess { synced = it.synced }

        var claimed = 0
        var executed = 0
        var failed = 0
        var rounds = 0
        while (rounds < MAX_JOBS_PER_CYCLE) {
            rounds += 1
            val jobs = when (val result = repository.claim()) {
                is ApiResult.Success -> result.value
                is ApiResult.Failure -> {
                    return RemoteProcessSummary(
                        claimed = claimed,
                        executed = executed,
                        failed = failed,
                        synced = synced,
                        error = result.error.code.name,
                    )
                }
            }
            if (jobs.isEmpty()) break
            claimed += jobs.size
            for (claim in jobs) {
                when (executeClaim(claim)) {
                    true -> executed += 1
                    false -> failed += 1
                }
            }
        }

        val syncAfter = runCatching { repository.syncPendingResults(clock.now()) }
            .getOrNull()
        return RemoteProcessSummary(
            claimed = claimed,
            executed = executed,
            failed = failed,
            synced = synced + (syncAfter?.synced ?: 0),
        )
    }

    /** Uploads due results without claiming; safe even while the gateway is stopped. */
    suspend fun syncResults(): JobSyncOutcome =
        runCatching { repository.syncPendingResults(clock.now()) }
            .getOrDefault(JobSyncOutcome(error = AppErrorCode.NETWORK_ERROR))

    suspend fun refreshServerSettings(): DeviceDetailResult? {
        val result = deviceAuthRepository.me()
        val detail = (result as? ApiResult.Success)?.value ?: return null
        val settings = detail.device.settings
        repository.applyServerSettings(
            gatewayEnabled = settings.gatewayEnabled,
            remoteSmsAvailable = detail.device.remoteSmsAvailable,
            sendWindowEnabled = settings.sendWindowEnabled,
            sendWindowStartHour = settings.sendWindowStartHour,
            sendWindowEndHour = settings.sendWindowEndHour,
            maxSegmentsPerMessage = settings.maxSegmentsPerMessage,
            dailySegmentLimit = settings.dailySegmentLimit,
            monthlySegmentLimit = settings.monthlySegmentLimit,
            allowInternationalSms = settings.allowInternationalSms,
            now = clock.now(),
        )
        return detail
    }

    // ------------------------------------------------------------ execution

    private suspend fun executeClaim(claim: ClaimedJobDto): Boolean {
        val now = clock.now()
        val remoteSettings = repository.settings()
        if (claim.estimatedSegments > remoteSettings.maxSegmentsPerMessage) {
            repository.storeClaimedJob(claim, null, now)
            rejectClaim(claim, "MESSAGE_TOO_LARGE")
            return false
        }

        val detail = refreshServerSettings()
        val sims = detail?.sims ?: emptyList()
        val defaultSimId = detail?.device?.settings?.defaultSimId
            ?: sims.firstOrNull { it.isDefault }?.id
        val localSubs = runCatching { simProvider.subscriptions() }.getOrDefault(emptyList())
        val resolution = resolveSim(claim, sims, defaultSimId, localSubs)
        if (resolution is SimResolution.Blocked) {
            repository.storeClaimedJob(claim, null, now)
            rejectClaim(claim, resolution.reason.name)
            return false
        }
        val ready = resolution as SimResolution.Ready
        val stored = repository.storeClaimedJob(claim, ready.subscriptionId, now)
        if (stored.status != RemoteSmsJobStatus.CLAIMED) return false

        executionTokens[tokenKey(claim.jobId, claim.attemptId)] = claim.executionToken

        val accepted = repository.accept(
            claim.jobId,
            claim.attemptId,
            claim.executionToken,
            ready.serverSimId,
        )
        if (accepted is ApiResult.Failure) {
            finishFailedClaim(claim, accepted.error.code)
            return false
        }

        // Re-check the local policy after acceptance: the user may have stopped
        // the gateway while the request was in flight.
        val decision = guard.evaluate()
        if (!decision.allowed) {
            rejectClaim(claim, decision.reason.name)
            return false
        }

        val started = repository.start(claim.jobId, claim.attemptId, claim.executionToken)
        if (started is ApiResult.Failure) {
            finishFailedClaim(claim, started.error.code)
            return false
        }
        executionTokens.remove(tokenKey(claim.jobId, claim.attemptId))
        val payload = (started as ApiResult.Success).value
        val commitAt = clock.now()
        db.withTransaction {
            jobDao.markProgress(
                jobId = claim.jobId,
                status = RemoteSmsJobStatus.STARTED,
                serverStatus = "SENDING",
                acceptedAt = commitAt,
                startedAt = commitAt,
                at = commitAt,
            )
            attemptDao.markStatus(
                jobId = claim.jobId,
                attemptId = claim.attemptId,
                status = "STARTED",
                at = commitAt,
                acceptedAt = commitAt,
                startedAt = commitAt,
                subscriptionId = ready.subscriptionId,
            )
            jobDao.setSim(claim.jobId, ready.serverSimId ?: payload.simId, commitAt)
        }

        return submitJob(claim, payload.message, ready.subscriptionId, commitAt)
    }

    private suspend fun submitJob(
        claim: ClaimedJobDto,
        message: String,
        subscriptionId: Int,
        now: Long,
    ): Boolean {
        val existing = segmentDao.count(claim.jobId, claim.attemptId)
        if (existing > 0) {
            // Persisted segments mean submission may have happened. Never resend.
            markUnknownAfterInterruption(claim.jobId, claim.attemptId)
            return false
        }

        val parts = gateway.divideMessage(message)
        if (parts.isEmpty()) {
            finishWithFailure(claim, "EMPTY_MESSAGE")
            return false
        }

        val segmentKeys = parts.indices.map { segmentKey(claim.jobId, claim.attemptId, it) }
        val callbackCodes = try {
            db.withTransaction {
                val base = segmentDao.maxRowId()
                val codes = parts.indices.map { index ->
                    ((base + 1 + index) and 0x7FFFFFFF).toInt()
                }
                segmentDao.insertAll(
                    parts.indices.map { index ->
                        RemoteSmsSegmentEntity(
                            segmentKey = segmentKeys[index],
                            jobId = claim.jobId,
                            attemptId = claim.attemptId,
                            index = index,
                            total = parts.size,
                            status = RemoteSmsSegmentStatus.PENDING,
                            callbackCode = codes[index],
                            updatedAt = now,
                        )
                    },
                )
                codes
            }
        } catch (_: Exception) {
            markUnknownAfterInterruption(claim.jobId, claim.attemptId)
            return false
        }

        val job = jobDao.find(claim.jobId)
        val phoneNumber = job?.phoneNumber?.takeIf { it.isNotBlank() }
        if (phoneNumber == null) {
            finishWithFailure(claim, "CONTENT_UNAVAILABLE")
            return false
        }

        val result = try {
            gateway.submitRemote(
                RemoteSmsSubmissionRequest(
                    jobId = claim.jobId,
                    attemptId = claim.attemptId,
                    phoneNumber = phoneNumber,
                    parts = parts,
                    segmentKeys = segmentKeys,
                    callbackCodes = callbackCodes,
                    subscriptionId = subscriptionId,
                ),
            )
        } catch (_: Throwable) {
            markUnknownAfterInterruption(claim.jobId, claim.attemptId)
            return false
        }

        val submittedAt = clock.now()
        return when (result) {
            is SmsSubmissionResult.Accepted -> {
                db.withTransaction {
                    segmentDao.markAllSubmitted(claim.jobId, claim.attemptId, submittedAt)
                    jobDao.purgeContent(claim.jobId, submittedAt)
                }
                true
            }

            is SmsSubmissionResult.Rejected -> {
                finishWithFailure(claim, result.error.code.name)
                false
            }
        }
    }

    // ------------------------------------------------------------- callbacks

    suspend fun onSegmentCallback(
        jobId: String,
        attemptId: String,
        segmentKey: String,
        delivered: Boolean,
        resultCode: Int,
    ) {
        val now = clock.now()
        val segment = segmentDao.find(segmentKey) ?: return
        if (segment.jobId != jobId || segment.attemptId != attemptId) return
        val job = jobDao.find(jobId) ?: return
        if (job.status in RemoteSmsJobStatus.finished) return

        val updated = if (delivered) {
            if (SmsErrorMapper.isSuccess(resultCode)) {
                segmentDao.markDelivered(segmentKey, resultCode, now)
            } else {
                segmentDao.markUnknown(segmentKey, "DELIVERY_${resultCode}", now)
            }
        } else if (SmsErrorMapper.isSuccess(resultCode)) {
            segmentDao.markSent(segmentKey, resultCode, now)
        } else {
            segmentDao.markFailed(
                segmentKey,
                resultCode,
                SmsErrorMapper.fromSentResult(resultCode).name,
                now,
            )
        }
        if (updated == 0) return

        val evidence = when {
            delivered && SmsErrorMapper.isSuccess(resultCode) -> "DELIVERED"
            delivered -> "UNKNOWN"
            SmsErrorMapper.isSuccess(resultCode) -> "SENT"
            else -> "FAILED"
        }
        enqueueSnapshot(jobId, attemptId, evidence, now)
        reconcileJob(job, attemptId, now)
        runCatching { repository.syncPendingResults(clock.now()) }
        notifyResult(job, evidence)
    }

    // -------------------------------------------------------------- recovery

    suspend fun recover() {
        val now = clock.now()
        repository.recoverInterruptedSync(now)

        attemptDao.expiredReservations(now).forEach { attempt ->
            attemptDao.markStatus(
                jobId = attempt.jobId,
                attemptId = attempt.attemptId,
                status = "EXPIRED",
                at = now,
                completedAt = now,
                errorCode = "RESERVATION_EXPIRED",
            )
            val job = jobDao.find(attempt.jobId) ?: return@forEach
            if (job.status == RemoteSmsJobStatus.CLAIMED || job.status == RemoteSmsJobStatus.ACCEPTED) {
                jobDao.markCompleted(
                    job.jobId,
                    RemoteSmsJobStatus.EXPIRED,
                    now,
                    "RESERVATION_EXPIRED",
                    null,
                    null,
                )
            }
        }

        val timedOut = segmentDao.submittedBefore(now - SEGMENT_TIMEOUT_MS)
            .filter { it.status == RemoteSmsSegmentStatus.SUBMITTED }
        timedOut.forEach { segmentDao.markUnknown(it.segmentKey, "NO_CALLBACK", now) }
        timedOut.groupBy { it.jobId to it.attemptId }.forEach { (key, _) ->
            val job = jobDao.find(key.first) ?: return@forEach
            enqueueSnapshot(job.jobId, key.second, "UNKNOWN", now)
            reconcileJob(job, key.second, now)
        }

        jobDao.active().forEach { job ->
            val attemptId = job.attemptId ?: return@forEach
            val attempt = attemptDao.find(attemptId) ?: return@forEach
            if (attempt.status != "STARTED") return@forEach
            val segments = segmentDao.findByAttempt(job.jobId, attemptId)
            if (segments.isEmpty()) {
                // The attempt was authorized but no segment survived: the send may
                // have reached the radio. Report UNKNOWN, never resend.
                enqueueSnapshot(job.jobId, attemptId, "UNKNOWN", now)
                finishAsUnknown(job, attemptId, "INTERRUPTED_AFTER_START", now)
                return@forEach
            }
            if (segments.any { it.status !in RemoteSmsSegmentStatus.terminal }) {
                val pending = segments.filter { it.status !in RemoteSmsSegmentStatus.terminal }
                if (pending.all { it.status == RemoteSmsSegmentStatus.SUBMITTED || it.sentAt != null }) {
                    segmentDao.markAllUnknown(job.jobId, attemptId, "NO_CALLBACK", now)
                } else {
                    segmentDao.markAllUnknown(job.jobId, attemptId, "INTERRUPTED", now)
                }
                enqueueSnapshot(job.jobId, attemptId, "UNKNOWN", now)
                finishAsUnknown(job, attemptId, "INTERRUPTED", now)
            }
        }

        runCatching { repository.syncPendingResults(now) }
    }

    // --------------------------------------------------------------- helpers

    /**
     * Maps the server SIM (identified by id) to the local subscription by slot.
     * There is no arbitrary fallback: if the requested SIM is not active on this
     * device the job is rejected instead of being sent through another SIM.
     */
    private suspend fun resolveSim(
        claim: ClaimedJobDto,
        serverSims: List<DeviceSim>,
        defaultSimId: String?,
        local: List<SimSubscription>,
    ): SimResolution {
        if (local.isEmpty()) return SimResolution.Blocked(RemoteBlockReason.NO_SIM)
        val requested = claim.simId ?: defaultSimId
        if (requested != null) {
            val serverSim = serverSims.firstOrNull { it.id == requested }
                ?: return SimResolution.Blocked(RemoteBlockReason.NO_SIM)
            val subscription = local.firstOrNull {
                it.slotIndex == serverSim.slotIndex && it.isActive
            } ?: return SimResolution.Blocked(RemoteBlockReason.NO_SIM)
            return SimResolution.Ready(requested, subscription.subscriptionId)
        }
        val selected = settingsRepository.current().selectedSubscriptionId
            ?: local.firstOrNull { it.isDefaultForSms }?.subscriptionId
            ?: local.singleOrNull()?.subscriptionId
            ?: return SimResolution.Blocked(RemoteBlockReason.NO_SIM)
        val subscription = local.firstOrNull { it.subscriptionId == selected }
            ?: return SimResolution.Blocked(RemoteBlockReason.NO_SIM)
        val serverSim = serverSims.firstOrNull { it.slotIndex == subscription.slotIndex }
        return SimResolution.Ready(serverSim?.id, subscription.subscriptionId)
    }

    private suspend fun rejectClaim(claim: ClaimedJobDto, reason: String) {
        val now = clock.now()
        runCatching {
            repository.reject(claim.jobId, claim.attemptId, claim.executionToken, reason.take(80))
        }
        executionTokens.remove(tokenKey(claim.jobId, claim.attemptId))
        jobDao.markCompleted(
            claim.jobId,
            RemoteSmsJobStatus.REJECTED,
            now,
            "SMS_JOB_REJECTED",
            reason,
            null,
        )
        attemptDao.markStatus(
            jobId = claim.jobId,
            attemptId = claim.attemptId,
            status = "REJECTED",
            at = now,
            completedAt = now,
            errorCode = reason,
        )
    }

    private suspend fun finishFailedClaim(claim: ClaimedJobDto, code: AppErrorCode) {
        val now = clock.now()
        executionTokens.remove(tokenKey(claim.jobId, claim.attemptId))
        val status = when (code) {
            AppErrorCode.SMS_MESSAGE_NOT_CANCELLABLE -> RemoteSmsJobStatus.CANCELLED
            AppErrorCode.SMS_MESSAGE_EXPIRED -> RemoteSmsJobStatus.EXPIRED
            AppErrorCode.SMS_RESERVATION_EXPIRED -> RemoteSmsJobStatus.EXPIRED
            AppErrorCode.SMS_EXECUTION_NOT_AUTHORIZED -> RemoteSmsJobStatus.REJECTED
            AppErrorCode.SMS_ALREADY_STARTED -> RemoteSmsJobStatus.UNKNOWN
            else -> RemoteSmsJobStatus.REJECTED
        }
        jobDao.markCompleted(claim.jobId, status, now, code.name, null, null)
        attemptDao.markStatus(
            jobId = claim.jobId,
            attemptId = claim.attemptId,
            status = if (status == RemoteSmsJobStatus.UNKNOWN) "UNKNOWN" else "REJECTED",
            at = now,
            completedAt = now,
            errorCode = code.name,
        )
        if (status == RemoteSmsJobStatus.UNKNOWN) {
            enqueueSnapshot(claim.jobId, claim.attemptId, "UNKNOWN", now)
        }
    }

    private suspend fun finishWithFailure(claim: ClaimedJobDto, errorCode: String) {
        val now = clock.now()
        val segments = segmentDao.findByAttempt(claim.jobId, claim.attemptId)
        segments.forEach { segmentDao.markFailed(it.segmentKey, -1, errorCode, now) }
        jobDao.markCompleted(
            claim.jobId,
            RemoteSmsJobStatus.FAILED,
            now,
            errorCode,
            null,
            segments.size.takeIf { it > 0 },
        )
        attemptDao.markStatus(
            jobId = claim.jobId,
            attemptId = claim.attemptId,
            status = "FAILED",
            at = now,
            completedAt = now,
            errorCode = errorCode,
        )
        enqueueSnapshot(claim.jobId, claim.attemptId, "FAILED", now)
        jobDao.purgeContent(claim.jobId, now)
        runCatching { repository.syncPendingResults(clock.now()) }
    }

    private suspend fun markUnknownAfterInterruption(jobId: String, attemptId: String) {
        val now = clock.now()
        segmentDao.markAllUnknown(jobId, attemptId, "INTERRUPTED", now)
        val job = jobDao.find(jobId) ?: return
        finishAsUnknown(job, attemptId, "INTERRUPTED", now)
        enqueueSnapshot(jobId, attemptId, "UNKNOWN", now)
        runCatching { repository.syncPendingResults(clock.now()) }
    }

    private suspend fun finishAsUnknown(
        job: RemoteSmsJobEntity,
        attemptId: String,
        errorCode: String,
        now: Long,
    ) {
        jobDao.markCompleted(
            job.jobId,
            RemoteSmsJobStatus.UNKNOWN,
            now,
            errorCode,
            null,
            null,
        )
        attemptDao.markStatus(
            jobId = job.jobId,
            attemptId = attemptId,
            status = "UNKNOWN",
            at = now,
            completedAt = now,
            errorCode = errorCode,
        )
        jobDao.purgeContent(job.jobId, now)
    }

    private suspend fun reconcileJob(job: RemoteSmsJobEntity, attemptId: String, now: Long) {
        val segments = segmentDao.findByAttempt(job.jobId, attemptId)
        if (segments.isEmpty()) return
        val allTerminal = segments.all { it.status in RemoteSmsSegmentStatus.terminal }
        val target = RemoteResultAggregator.nextStatus(segments.map { it.status }) ?: return
        if (job.status == target) return
        val failedSegment = segments.firstOrNull { it.status == RemoteSmsSegmentStatus.FAILED }
        if (allTerminal) {
            jobDao.markCompleted(
                job.jobId,
                target,
                now,
                failedSegment?.errorCode,
                null,
                segments.size,
            )
            attemptDao.markStatus(
                jobId = job.jobId,
                attemptId = attemptId,
                status = when (target) {
                    RemoteSmsJobStatus.FAILED -> "FAILED"
                    RemoteSmsJobStatus.UNKNOWN -> "UNKNOWN"
                    else -> "COMPLETED"
                },
                at = now,
                completedAt = now,
            )
        } else {
            jobDao.markProgress(
                jobId = job.jobId,
                status = target,
                serverStatus = "SENDING",
                acceptedAt = null,
                startedAt = null,
                at = now,
            )
        }
    }

    private suspend fun enqueueSnapshot(
        jobId: String,
        attemptId: String,
        evidence: String,
        now: Long,
    ) {
        val segments = segmentDao.findByAttempt(jobId, attemptId)
        val payload = segments
            .filter { it.status in RemoteSmsSegmentStatus.terminal }
            .map { ResultSegmentRequest(it.index, it.status, it.nativeResultCode) }
        val event = RemoteSmsEventEntity(
            eventId = ids.newId(),
            jobId = jobId,
            attemptId = attemptId,
            status = evidence,
            segmentsJson = json.encodeToString(
                ListSerializer(ResultSegmentRequest.serializer()),
                payload,
            ),
            occurredAt = now,
            createdAt = now,
            updatedAt = now,
        )
        repository.enqueueEvent(event)
    }

    private fun tokenKey(jobId: String, attemptId: String): String = "$jobId:$attemptId"

    private fun segmentKey(jobId: String, attemptId: String, index: Int): String =
        "$jobId:$attemptId:$index"

    private fun notifyResult(job: RemoteSmsJobEntity, evidence: String) {
        if (evidence == "SENT") return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.remote_sms_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val text = when (evidence) {
                "DELIVERED" -> R.string.remote_sms_notification_delivered
                "FAILED" -> R.string.remote_sms_notification_failed
                else -> R.string.remote_sms_notification_unknown
            }
            manager.notify(
                NOTIFICATION_ID,
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_gateway)
                    .setContentTitle(context.getString(R.string.remote_sms_notification_title))
                    .setContentText(context.getString(text, job.phoneMasked))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .build(),
            )
        }
    }

    private companion object {
        const val MAX_JOBS_PER_CYCLE = 3
        const val SEGMENT_TIMEOUT_MS = 10 * 60_000L
        const val CHANNEL_ID = "jaquisms_remote_sms"
        const val NOTIFICATION_ID = 5206
    }
}
