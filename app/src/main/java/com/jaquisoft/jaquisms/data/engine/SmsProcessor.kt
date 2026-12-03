package com.jaquisoft.jaquisms.data.engine

import androidx.room.withTransaction
import com.jaquisoft.jaquisms.core.auth.LocalScopeProvider
import com.jaquisoft.jaquisms.core.database.JaquiSmsDatabase
import com.jaquisoft.jaquisms.core.database.dao.SmsEventDao
import com.jaquisoft.jaquisms.core.database.dao.SmsMessageDao
import com.jaquisoft.jaquisms.core.database.dao.SmsMessagePartDao
import com.jaquisoft.jaquisms.core.database.dao.SmsProcessingJobDao
import com.jaquisoft.jaquisms.core.database.entity.SmsEventEntity
import com.jaquisoft.jaquisms.core.database.entity.SmsMessageEntity
import com.jaquisoft.jaquisms.core.database.entity.SmsMessagePartEntity
import com.jaquisoft.jaquisms.core.database.entity.SmsProcessingJobEntity
import com.jaquisoft.jaquisms.core.di.IoDispatcher
import com.jaquisoft.jaquisms.core.permissions.SimProvider
import com.jaquisoft.jaquisms.core.permissions.SimSelection
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionChecker
import com.jaquisoft.jaquisms.core.utils.AppClock
import com.jaquisoft.jaquisms.core.utils.IdGenerator
import com.jaquisoft.jaquisms.core.utils.PhoneNumberValidator
import com.jaquisoft.jaquisms.core.utils.SmsSegmentCalculator
import com.jaquisoft.jaquisms.data.mapper.AppSettings
import com.jaquisoft.jaquisms.data.mapper.toDomain
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.domain.gateway.SmsGateway
import com.jaquisoft.jaquisms.domain.model.SmsError
import com.jaquisoft.jaquisms.domain.model.SmsErrorCode
import com.jaquisoft.jaquisms.domain.model.SmsErrorMapper
import com.jaquisoft.jaquisms.domain.model.SmsEventType
import com.jaquisoft.jaquisms.domain.model.SmsPartAggregator
import com.jaquisoft.jaquisms.domain.model.SmsPartStatus
import com.jaquisoft.jaquisms.domain.model.SmsRequest
import com.jaquisoft.jaquisms.domain.model.SmsStateMachine
import com.jaquisoft.jaquisms.domain.model.SmsStatus
import com.jaquisoft.jaquisms.domain.model.SmsSubmissionRequest
import com.jaquisoft.jaquisms.domain.model.SmsSubmissionResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SmsEnqueueOutcome {
    data class Queued(
        val messageId: String,
        val segments: Int,
        val status: SmsStatus,
    ) : SmsEnqueueOutcome

    data class Failed(val messageId: String?, val error: SmsError) : SmsEnqueueOutcome

    data class Duplicate(val messageId: String) : SmsEnqueueOutcome
}

/**
 * Single sequential SMS processor. Room is the source of truth; nothing leaves
 * the device until the intent (message + parts) is committed. The mutex makes
 * processing order deterministic inside this process and the persisted job
 * claim prevents two processors from submitting the same message.
 */
@Singleton
class SmsProcessor @Inject constructor(
    private val db: JaquiSmsDatabase,
    private val messageDao: SmsMessageDao,
    private val partDao: SmsMessagePartDao,
    private val eventDao: SmsEventDao,
    private val jobDao: SmsProcessingJobDao,
    private val gateway: SmsGateway,
    private val simProvider: SimProvider,
    private val permissions: SmsPermissionChecker,
    private val settingsRepository: SettingsRepository,
    private val scopeProvider: LocalScopeProvider,
    private val clock: AppClock,
    private val ids: IdGenerator,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private val processingMutex = Mutex()

    suspend fun enqueue(request: SmsRequest): SmsEnqueueOutcome = withContext(ioDispatcher) {
        messageDao.findByIdempotencyKey(request.idempotencyKey)?.let {
            return@withContext SmsEnqueueOutcome.Duplicate(it.id)
        }
        messageDao.findById(request.messageId)?.let {
            return@withContext SmsEnqueueOutcome.Duplicate(it.id)
        }

        val settings = settingsRepository.current()
        val segmentInfo = SmsSegmentCalculator.calculate(request.message)
        val prepared = validate(settings, request)

        if (prepared.error != null) {
            return@withContext try {
                persistRejected(request, segmentInfo.segments, segmentInfo.characters, prepared.error)
                SmsEnqueueOutcome.Failed(request.messageId, prepared.error)
            } catch (_: Exception) {
                duplicateFor(request)
            }
        }

        val now = clock.now()
        try {
            db.withTransaction {
                messageDao.insert(
                    SmsMessageEntity(
                        id = request.messageId,
                        externalReference = request.externalReference,
                        idempotencyKey = request.idempotencyKey,
                        source = request.source.name,
                        phoneNumber = request.phoneNumber,
                        message = request.message,
                        subscriptionId = prepared.subscriptionId,
                        encoding = segmentInfo.encoding.name,
                        segmentCount = segmentInfo.segments,
                        characterCount = segmentInfo.characters,
                        status = SmsStatus.CREATED.name,
                        ownerScope = scopeProvider.current(),
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
                logEvent(request.messageId, SmsEventType.MESSAGE_CREATED)
                messageDao.markQueued(request.messageId, now)
                jobDao.upsert(
                    SmsProcessingJobEntity(
                        messageId = request.messageId,
                        state = STATE_PENDING,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
                logEvent(request.messageId, SmsEventType.MESSAGE_QUEUED)
            }
        } catch (_: Exception) {
            return@withContext duplicateFor(request)
        }

        processPending()

        val stored = messageDao.findById(request.messageId)
            ?: return@withContext SmsEnqueueOutcome.Failed(
                request.messageId,
                SmsError(SmsErrorCode.INTERNAL_ERROR, "Message was not persisted"),
            )
        if (stored.status == SmsStatus.FAILED.name) {
            return@withContext SmsEnqueueOutcome.Failed(
                stored.id,
                SmsError(
                    SmsErrorCode.fromStorage(stored.errorCode) ?: SmsErrorCode.INTERNAL_ERROR,
                    stored.errorMessage,
                ),
            )
        }
        SmsEnqueueOutcome.Queued(
            messageId = stored.id,
            segments = stored.segmentCount,
            status = SmsStatus.fromStorage(stored.status),
        )
    }

    suspend fun processPending() = processingMutex.withLock {
        processPendingLocked()
    }

    private suspend fun processPendingLocked() {
        while (true) {
            // Only jobs of the active local scope are claimed: switching account
            // pauses work for the previous context instead of sending it.
            val job = jobDao.nextPendingForScope(scopeProvider.current()) ?: break
            val now = clock.now()
            if (jobDao.claim(job.messageId, now) == 0) continue
            try {
                process(job.messageId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                markUncertain(
                    job.messageId,
                    SmsErrorCode.INTERNAL_ERROR,
                    "Unhandled error while processing the message",
                )
            } finally {
                jobDao.setState(job.messageId, STATE_DONE, clock.now())
            }
        }
    }

    private suspend fun process(messageId: String) {
        val message = messageDao.findById(messageId) ?: return
        if (message.status != SmsStatus.QUEUED.name) return

        val startAt = clock.now()
        if (messageDao.markProcessing(messageId, startAt) == 0) return

        val settings = settingsRepository.current()
        val request = message.toRequest()
        val prepared = validate(settings, request)
        if (prepared.error != null) {
            fail(messageId, prepared.error)
            return
        }

        val partTexts = gateway.divideMessage(message.message)
        if (partTexts.isEmpty()) {
            fail(messageId, SmsError(SmsErrorCode.EMPTY_MESSAGE, "Message has no content"))
            return
        }

        if (partDao.findByMessage(messageId).isNotEmpty()) {
            // Parts persisted by a previous attempt: submission may have happened.
            markUncertain(
                messageId,
                SmsErrorCode.UNKNOWN_RESULT,
                "Message already had parts persisted",
            )
            return
        }

        val now = clock.now()
        val partRefs = ArrayList<PartRef>(partTexts.size)
        db.withTransaction {
            partTexts.forEachIndexed { index, _ ->
                val partId = ids.newId()
                val rowId = partDao.insert(
                    SmsMessagePartEntity(
                        id = partId,
                        messageId = messageId,
                        partIndex = index,
                        totalParts = partTexts.size,
                        status = SmsPartStatus.PENDING.name,
                        callbackCode = 0,
                        updatedAt = now,
                    ),
                )
                val callbackCode = (rowId and 0x7FFFFFFF).toInt()
                partDao.setCallbackCode(partId, callbackCode)
                partRefs += PartRef(partId, callbackCode)
            }
            messageDao.recordAttempt(messageId, now)
        }

        val current = messageDao.findById(messageId) ?: return
        if (current.status != SmsStatus.PROCESSING.name) {
            // Cancelled between preparation and submission: never handed to radio.
            return
        }

        val submission = SmsSubmissionRequest(
            messageId = messageId,
            phoneNumber = current.phoneNumber,
            parts = partTexts,
            partIds = partRefs.map { it.partId },
            callbackCodes = partRefs.map { it.callbackCode },
            subscriptionId = current.subscriptionId,
        )

        val result = try {
            gateway.submit(submission)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            markUncertain(
                messageId,
                SmsErrorCode.UNKNOWN_RESULT,
                error.message ?: "Submission result is unknown",
            )
            return
        }

        when (result) {
            is SmsSubmissionResult.Accepted -> markSubmitted(messageId, partRefs, result)
            is SmsSubmissionResult.Rejected -> fail(messageId, result.error)
        }
    }

    private suspend fun markSubmitted(
        messageId: String,
        parts: List<PartRef>,
        result: SmsSubmissionResult.Accepted,
    ) {
        val now = clock.now()
        db.withTransaction {
            partDao.markSubmitted(messageId, now)
            messageDao.markSubmitted(messageId, now)
            logEvent(
                messageId,
                SmsEventType.SUBMITTED_TO_ANDROID,
                metadata = "parts=${parts.size};subscription=${result.subscriptionId ?: "default"}",
            )
        }
    }

    private suspend fun fail(messageId: String, error: SmsError) {
        val now = clock.now()
        db.withTransaction {
            val message = messageDao.findById(messageId) ?: return@withTransaction
            if (!SmsStateMachine.canTransition(
                    SmsStatus.fromStorage(message.status),
                    SmsStatus.FAILED,
                )
            ) {
                return@withTransaction
            }
            partDao.findByMessage(messageId).forEach { part ->
                partDao.markFailed(part.id, now, error.code.name, error.message)
            }
            messageDao.applyStatus(
                id = messageId,
                fromStatus = message.status,
                toStatus = SmsStatus.FAILED.name,
                sentAt = null,
                deliveredAt = null,
                failedAt = now,
                errorCode = error.code.name,
                errorMessage = error.message,
                updatedAt = now,
            )
            logEvent(
                messageId,
                SmsEventType.MESSAGE_FAILED,
                errorCode = error.code.name,
                metadata = error.message,
            )
        }
    }

    private suspend fun markUncertain(messageId: String, code: SmsErrorCode, detail: String?) {
        val now = clock.now()
        db.withTransaction {
            val message = messageDao.findById(messageId) ?: return@withTransaction
            val status = SmsStatus.fromStorage(message.status)
            if (status.isTerminal) return@withTransaction

            partDao.markAllUnknown(messageId, now, code.name, detail)
            val updated = if (messageDao.markInterrupted(messageId, now, code.name, detail) == 0) {
                messageDao.markUncertain(messageId, now, code.name, detail)
            } else {
                1
            }
            if (updated > 0) {
                logEvent(
                    messageId,
                    SmsEventType.MESSAGE_UNKNOWN,
                    errorCode = code.name,
                    metadata = detail,
                )
            }
        }
    }

    suspend fun onPartSent(messageId: String, partId: String, resultCode: Int) {
        withContext(ioDispatcher) {
            db.withTransaction {
                val part = partDao.findById(partId) ?: return@withTransaction
                if (part.messageId != messageId) return@withTransaction
                val message = messageDao.findById(messageId) ?: return@withTransaction
                if (message.status == SmsStatus.CANCELLED.name) return@withTransaction
                if (part.status == SmsPartStatus.SENT.name ||
                    part.status == SmsPartStatus.DELIVERED.name
                ) {
                    // Duplicate sent report; reconciliation may already be applied.
                    return@withTransaction
                }

                val now = clock.now()
                if (SmsErrorMapper.isSuccess(resultCode)) {
                    if (partDao.markSent(partId, now) > 0) {
                        logEvent(messageId, SmsEventType.PART_SENT, partId = partId)
                    }
                } else {
                    val code = SmsErrorMapper.fromSentResult(resultCode)
                    if (partDao.markFailed(
                            partId,
                            now,
                            code.name,
                            "Sent result code $resultCode",
                        ) > 0
                    ) {
                        logEvent(
                            messageId,
                            SmsEventType.PART_FAILED,
                            partId = partId,
                            errorCode = code.name,
                            metadata = "result=$resultCode",
                        )
                    }
                }
                reconcile(messageId, now)
            }
        }
    }

    suspend fun onPartDelivered(messageId: String, partId: String, resultCode: Int) {
        withContext(ioDispatcher) {
            db.withTransaction {
                val part = partDao.findById(partId) ?: return@withTransaction
                if (part.messageId != messageId) return@withTransaction
                val message = messageDao.findById(messageId) ?: return@withTransaction
                if (message.status == SmsStatus.CANCELLED.name) return@withTransaction
                if (part.status == SmsPartStatus.DELIVERED.name ||
                    part.status == SmsPartStatus.FAILED.name
                ) {
                    return@withTransaction
                }

                val now = clock.now()
                if (SmsErrorMapper.isSuccess(resultCode)) {
                    if (partDao.markDelivered(partId, now) > 0) {
                        logEvent(messageId, SmsEventType.PART_DELIVERED, partId = partId)
                    }
                } else {
                    val code = SmsErrorMapper.fromDeliveryResult(resultCode)
                    if (partDao.markUnknown(
                            partId,
                            now,
                            code.name,
                            "Delivery result code $resultCode",
                        ) > 0
                    ) {
                        logEvent(
                            messageId,
                            SmsEventType.PART_DELIVERY_UNKNOWN,
                            partId = partId,
                            errorCode = code.name,
                            metadata = "result=$resultCode",
                        )
                    }
                }
                reconcile(messageId, now)
            }
        }
    }

    /** Recomputes the message status from all persisted parts inside the transaction. */
    private suspend fun reconcile(messageId: String, now: Long) {
        val message = messageDao.findById(messageId) ?: return
        val from = SmsStatus.fromStorage(message.status)
        val parts = partDao.findByMessage(messageId).map { it.toDomain() }
        if (parts.isEmpty()) return

        val aggregate = SmsPartAggregator.aggregate(parts)
        if (aggregate.status == from || aggregate.status == SmsStatus.SUBMITTED) return
        if (!SmsStateMachine.canTransition(from, aggregate.status)) return

        val sentStatuses = setOf(
            SmsStatus.SENT,
            SmsStatus.PARTIALLY_SENT,
            SmsStatus.DELIVERED,
            SmsStatus.PARTIALLY_DELIVERED,
        )
        val deliveredStatuses = setOf(SmsStatus.DELIVERED, SmsStatus.PARTIALLY_DELIVERED)
        val failedStatuses = setOf(SmsStatus.FAILED, SmsStatus.UNKNOWN)

        val failureMessage = parts
            .firstOrNull { it.status == SmsPartStatus.FAILED || it.status == SmsPartStatus.UNKNOWN }
            ?.errorCode

        val updated = messageDao.applyStatus(
            id = messageId,
            fromStatus = from.name,
            toStatus = aggregate.status.name,
            sentAt = if (aggregate.status in sentStatuses) message.sentAt ?: now else null,
            deliveredAt = if (aggregate.status in deliveredStatuses) {
                message.deliveredAt ?: now
            } else {
                null
            },
            failedAt = if (aggregate.status in failedStatuses) message.failedAt ?: now else null,
            errorCode = aggregate.errorCode?.name ?: failureMessage,
            errorMessage = message.errorMessage,
            updatedAt = now,
        )
        if (updated == 0) return

        val event = when (aggregate.status) {
            SmsStatus.SENT -> SmsEventType.MESSAGE_SENT
            SmsStatus.PARTIALLY_SENT -> SmsEventType.MESSAGE_PARTIALLY_SENT
            SmsStatus.DELIVERED -> SmsEventType.MESSAGE_DELIVERED
            SmsStatus.PARTIALLY_DELIVERED -> SmsEventType.MESSAGE_PARTIALLY_DELIVERED
            SmsStatus.FAILED -> SmsEventType.MESSAGE_FAILED
            SmsStatus.UNKNOWN -> SmsEventType.MESSAGE_UNKNOWN
            else -> null
        }
        if (event != null) {
            logEvent(messageId, event, errorCode = aggregate.errorCode?.name)
        }
    }

    /** Cancellation only succeeds while the message has not been handed to the radio. */
    suspend fun cancel(messageId: String): Boolean = processingMutex.withLock {
        withContext(ioDispatcher) {
            val now = clock.now()
            db.withTransaction {
                val updated = messageDao.markCancelled(messageId, now)
                if (updated > 0) {
                    jobDao.delete(messageId)
                    partDao.findByMessage(messageId).forEach { part ->
                        partDao.markUnknown(
                            part.id,
                            now,
                            SmsErrorCode.INTERNAL_ERROR.name,
                            "Cancelled before submission",
                        )
                    }
                    logEvent(messageId, SmsEventType.MESSAGE_CANCELLED)
                }
                updated > 0
            }
        }
    }

    /**
     * Crash recovery. Messages that never reached the radio are queued again;
     * messages that may have been handed to the radio are marked UNKNOWN and are
     * never resent automatically.
     */
    suspend fun recover() = processingMutex.withLock {
        withContext(ioDispatcher) {
            recoverLocked()
        }
    }

    private suspend fun recoverLocked() {
        val now = clock.now()
        jobDao.resetStale(now - STALE_JOB_MS, now)

        messageDao.findByStatuses(listOf(SmsStatus.PROCESSING.name)).forEach { message ->
            val parts = partDao.findByMessage(message.id)
            if (parts.isEmpty()) {
                if (messageDao.requeueInterrupted(message.id, now) > 0) {
                    jobDao.upsert(
                        SmsProcessingJobEntity(
                            messageId = message.id,
                            state = STATE_PENDING,
                            createdAt = now,
                            updatedAt = now,
                        ),
                    )
                    logEvent(
                        message.id,
                        SmsEventType.MESSAGE_QUEUED,
                        metadata = "recovered before submission",
                    )
                }
            } else {
                markUncertain(
                    message.id,
                    SmsErrorCode.UNKNOWN_RESULT,
                    "Process interrupted while the parts were being submitted",
                )
            }
        }

        messageDao.findByStatuses(listOf(SmsStatus.SUBMITTED.name)).forEach { message ->
            val submittedAt = message.submittedAt ?: message.updatedAt
            if (now - submittedAt >= SUBMITTED_TIMEOUT_MS) {
                markUncertain(
                    message.id,
                    SmsErrorCode.DELIVERY_TIMEOUT,
                    "No send confirmation within the expected window",
                )
            }
        }

        messageDao.findByStatuses(listOf(SmsStatus.QUEUED.name)).forEach { message ->
            if (jobDao.find(message.id) == null) {
                jobDao.upsert(
                    SmsProcessingJobEntity(
                        messageId = message.id,
                        state = STATE_PENDING,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            }
        }

        jobDao.all().forEach { job ->
            val message = messageDao.findById(job.messageId)
            val status = message?.let { SmsStatus.fromStorage(it.status) }
            if (status == null || status.isTerminal ||
                (status != SmsStatus.QUEUED && status != SmsStatus.PROCESSING)
            ) {
                jobDao.setState(job.messageId, STATE_DONE, now)
            }
        }

        settingsRepository.recordRecovery(now)
        processPendingLocked()
    }

    suspend fun deleteExpired(retentionDays: Int) = withContext(ioDispatcher) {
        val cutoff = clock.now() - retentionDays.toLong() * DAY_MS
        db.withTransaction {
            eventDao.deleteOlderThan(cutoff)
            messageDao.deleteExpired(cutoff, scopeProvider.current())
        }
    }

    private suspend fun validate(settings: AppSettings, request: SmsRequest): Prepared {
        if (!settings.engineEnabled) {
            return Prepared(error = SmsError(SmsErrorCode.ENGINE_PAUSED, "Engine is paused"))
        }
        if (!permissions.isTelephonyAvailable()) {
            return Prepared(
                error = SmsError(SmsErrorCode.SMS_NOT_SUPPORTED, "Telephony is not available"),
            )
        }
        if (!permissions.canSendSms()) {
            return Prepared(
                error = SmsError(SmsErrorCode.SMS_PERMISSION_DENIED, "SEND_SMS not granted"),
            )
        }
        if (!permissions.canReadPhoneState()) {
            return Prepared(
                error = SmsError(
                    SmsErrorCode.SMS_PERMISSION_DENIED,
                    "READ_PHONE_STATE is required to select the SIM",
                ),
            )
        }
        if (request.message.isBlank()) {
            return Prepared(error = SmsError(SmsErrorCode.EMPTY_MESSAGE, "Message is empty"))
        }

        val segmentInfo = SmsSegmentCalculator.calculate(request.message)
        if (segmentInfo.segments == 0) {
            return Prepared(error = SmsError(SmsErrorCode.EMPTY_MESSAGE, "Message is empty"))
        }
        if (!PhoneNumberValidator.isValidNumber(request.phoneNumber)) {
            return Prepared(
                error = SmsError(SmsErrorCode.INVALID_PHONE_NUMBER, "Invalid recipient number"),
            )
        }
        if (segmentInfo.segments > settings.maxSegmentsPerMessage) {
            return Prepared(
                error = SmsError(
                    SmsErrorCode.TOO_MANY_SEGMENTS,
                    "Message needs ${segmentInfo.segments} segments and the limit is " +
                        settings.maxSegmentsPerMessage,
                ),
            )
        }

        val now = clock.now()
        val countedStatuses = COUNTED_STATUSES
        if (settings.dailySegmentLimit > 0) {
            val used = messageDao.segmentsSince(startOfDay(now), countedStatuses, scopeProvider.current())
            if (used + segmentInfo.segments > settings.dailySegmentLimit) {
                return Prepared(
                    error = SmsError(SmsErrorCode.LIMIT_REACHED, "Daily segment limit reached"),
                )
            }
        }
        if (settings.monthlySegmentLimit > 0) {
            val used = messageDao.segmentsSince(
                startOfMonth(now),
                countedStatuses,
                scopeProvider.current(),
            )
            if (used + segmentInfo.segments > settings.monthlySegmentLimit) {
                return Prepared(
                    error = SmsError(SmsErrorCode.LIMIT_REACHED, "Monthly segment limit reached"),
                )
            }
        }

        return when (val selection = simProvider.select(request.subscriptionId)) {
            is SimSelection.Selected -> Prepared(subscriptionId = selection.subscription.subscriptionId)
            SimSelection.NoSims -> Prepared(
                error = SmsError(SmsErrorCode.SIM_NOT_AVAILABLE, "No active SIM card"),
            )
            is SimSelection.Missing -> Prepared(
                error = SmsError(
                    SmsErrorCode.SIM_NOT_AVAILABLE,
                    "The selected SIM ${selection.subscriptionId} is no longer available",
                ),
            )
            SimSelection.NotSelected -> Prepared(
                error = SmsError(SmsErrorCode.SIM_NOT_SELECTED, "No SIM has been selected"),
            )
        }
    }

    private suspend fun persistRejected(
        request: SmsRequest,
        segments: Int,
        characters: Int,
        error: SmsError,
    ) {
        val now = clock.now()
        val segmentInfo = SmsSegmentCalculator.calculate(request.message)
        db.withTransaction {
            messageDao.insert(
                SmsMessageEntity(
                    id = request.messageId,
                    externalReference = request.externalReference,
                    idempotencyKey = request.idempotencyKey,
                    source = request.source.name,
                    phoneNumber = request.phoneNumber,
                    message = request.message,
                    subscriptionId = request.subscriptionId,
                    encoding = segmentInfo.encoding.name,
                    segmentCount = segments,
                    characterCount = characters,
                    status = SmsStatus.FAILED.name,
                    ownerScope = scopeProvider.current(),
                    createdAt = now,
                    updatedAt = now,
                    failedAt = now,
                    errorCode = error.code.name,
                    errorMessage = error.message,
                ),
            )
            logEvent(request.messageId, SmsEventType.MESSAGE_CREATED)
            logEvent(
                request.messageId,
                SmsEventType.MESSAGE_FAILED,
                errorCode = error.code.name,
                metadata = error.message,
            )
        }
    }

    private suspend fun duplicateFor(request: SmsRequest): SmsEnqueueOutcome {
        val existing = messageDao.findByIdempotencyKey(request.idempotencyKey)
            ?: messageDao.findById(request.messageId)
        return if (existing != null) {
            SmsEnqueueOutcome.Duplicate(existing.id)
        } else {
            SmsEnqueueOutcome.Failed(
                request.messageId,
                SmsError(SmsErrorCode.INTERNAL_ERROR, "Could not persist the message"),
            )
        }
    }

    private suspend fun logEvent(
        messageId: String,
        type: SmsEventType,
        partId: String? = null,
        errorCode: String? = null,
        metadata: String? = null,
    ) {
        eventDao.insert(
            SmsEventEntity(
                messageId = messageId,
                partId = partId,
                type = type.name,
                createdAt = clock.now(),
                errorCode = errorCode,
                metadata = metadata,
            ),
        )
    }

    private fun SmsMessageEntity.toRequest(): SmsRequest = SmsRequest(
        messageId = id,
        idempotencyKey = idempotencyKey,
        phoneNumber = phoneNumber,
        message = message,
        subscriptionId = subscriptionId,
        segmentCount = segmentCount,
        source = com.jaquisoft.jaquisms.domain.model.SmsSource.fromStorage(source),
        externalReference = externalReference,
        encoding = if (encoding == "UCS2") {
            com.jaquisoft.jaquisms.domain.model.SmsEncoding.UCS2
        } else {
            com.jaquisoft.jaquisms.domain.model.SmsEncoding.GSM7
        },
    )

    private data class Prepared(
        val error: SmsError? = null,
        val subscriptionId: Int? = null,
    )

    private data class PartRef(val partId: String, val callbackCode: Int)

    private companion object {
        const val STATE_PENDING = "PENDING"
        const val STATE_DONE = "DONE"
        const val DAY_MS = 24L * 60 * 60 * 1000
        const val STALE_JOB_MS = 10L * 60 * 1000
        const val SUBMITTED_TIMEOUT_MS = 30L * 60 * 1000

        val COUNTED_STATUSES = listOf(
            SmsStatus.SUBMITTED.name,
            SmsStatus.SENT.name,
            SmsStatus.PARTIALLY_SENT.name,
            SmsStatus.DELIVERED.name,
            SmsStatus.PARTIALLY_DELIVERED.name,
            SmsStatus.UNKNOWN.name,
        )

        fun startOfDay(now: Long): Long = Instant.ofEpochMilli(now)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        fun startOfMonth(now: Long): Long = Instant.ofEpochMilli(now)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .withDayOfMonth(1)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }
}