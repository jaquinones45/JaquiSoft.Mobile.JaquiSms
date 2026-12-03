package com.jaquisoft.jaquisms.data.repository

import com.jaquisoft.jaquisms.core.auth.LocalScopeProvider
import com.jaquisoft.jaquisms.core.database.dao.SmsEventDao
import com.jaquisoft.jaquisms.core.database.dao.SmsMessageDao
import com.jaquisoft.jaquisms.core.database.dao.SmsMessagePartDao
import com.jaquisoft.jaquisms.core.di.IoDispatcher
import com.jaquisoft.jaquisms.data.engine.SmsEnqueueOutcome
import com.jaquisoft.jaquisms.data.engine.SmsProcessor
import com.jaquisoft.jaquisms.data.mapper.toDomain
import com.jaquisoft.jaquisms.domain.model.SmsError
import com.jaquisoft.jaquisms.domain.model.SmsEvent
import com.jaquisoft.jaquisms.domain.model.SmsMessage
import com.jaquisoft.jaquisms.domain.model.SmsMessagePart
import com.jaquisoft.jaquisms.domain.model.SmsRequest
import com.jaquisoft.jaquisms.domain.model.SmsStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class SmsHistoryFilter(
    val query: String = "",
    val status: SmsStatus? = null,
    val subscriptionId: Int? = null,
    val from: Long? = null,
    val to: Long? = null,
)

data class SmsMessageDetail(
    val message: SmsMessage,
    val parts: List<SmsMessagePart>,
    val events: List<SmsEvent>,
)

data class SmsStats(
    val sentToday: Int = 0,
    val deliveredToday: Int = 0,
    val pending: Int = 0,
    val failedToday: Int = 0,
    val unknownToday: Int = 0,
    val segmentsToday: Int = 0,
)

sealed interface SmsSendOutcome {
    data class Queued(
        val messageId: String,
        val segments: Int,
        val status: SmsStatus,
    ) : SmsSendOutcome

    data class Failed(val messageId: String?, val error: SmsError) : SmsSendOutcome

    data class Duplicate(val messageId: String) : SmsSendOutcome
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class SmsRepository @Inject constructor(
    private val messageDao: SmsMessageDao,
    private val partDao: SmsMessagePartDao,
    private val eventDao: SmsEventDao,
    private val processor: SmsProcessor,
    private val scopeProvider: LocalScopeProvider,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private fun scopes(): Flow<String> = scopeProvider.scope

    val history: Flow<List<SmsMessage>> = observeHistory(SmsHistoryFilter())

    fun observeHistory(
        filter: SmsHistoryFilter,
        limit: Int = DEFAULT_LIMIT,
        offset: Int = 0,
    ): Flow<List<SmsMessage>> = scopes().flatMapLatest { scope ->
        messageDao.observeFiltered(
            scope = scope,
            status = filter.status?.name,
            subscriptionId = filter.subscriptionId,
            query = filter.query.trim(),
            from = filter.from,
            to = filter.to,
            limit = limit,
            offset = offset,
        )
    }.map { list -> list.map { it.toDomain() } }

    fun observeTotalCount(): Flow<Int> =
        scopes().flatMapLatest { scope -> messageDao.observeTotalCount(scope) }

    fun observeStats(dayStart: Long): Flow<SmsStats> = scopes().flatMapLatest { scope ->
        combine(
            listOf(
                messageDao.observeSentSince(dayStart, scope),
                messageDao.observeDeliveredSince(dayStart, scope),
                messageDao.observePendingCount(scope),
                messageDao.observeFailedSince(dayStart, scope),
                messageDao.observeUnknownSince(dayStart, scope),
                messageDao.observeSegmentsSentSince(dayStart, scope),
            ),
        ) { values ->
            SmsStats(
                sentToday = values[0],
                deliveredToday = values[1],
                pending = values[2],
                failedToday = values[3],
                unknownToday = values[4],
                segmentsToday = values[5],
            )
        }
    }

    fun observeDetail(messageId: String): Flow<SmsMessageDetail?> = scopes().flatMapLatest { scope ->
        combine(
            messageDao.observeByIdScoped(messageId, scope),
            partDao.observeByMessage(messageId),
            eventDao.observeForMessage(messageId),
        ) { message, parts, events ->
            message?.let {
                SmsMessageDetail(
                    message = it.toDomain(),
                    parts = parts.map { part -> part.toDomain() },
                    events = events.map { event -> event.toDomain() },
                )
            }
        }
    }

    suspend fun send(request: SmsRequest): SmsSendOutcome = withContext(ioDispatcher) {
        when (val outcome = processor.enqueue(request)) {
            is SmsEnqueueOutcome.Queued -> SmsSendOutcome.Queued(
                outcome.messageId,
                outcome.segments,
                outcome.status,
            )

            is SmsEnqueueOutcome.Failed -> SmsSendOutcome.Failed(
                outcome.messageId,
                outcome.error,
            )

            is SmsEnqueueOutcome.Duplicate -> SmsSendOutcome.Duplicate(outcome.messageId)
        }
    }

    suspend fun cancel(messageId: String): Boolean = processor.cancel(messageId)

    suspend fun onPartSent(messageId: String, partId: String, resultCode: Int) =
        processor.onPartSent(messageId, partId, resultCode)

    suspend fun onPartDelivered(messageId: String, partId: String, resultCode: Int) =
        processor.onPartDelivered(messageId, partId, resultCode)

    suspend fun recover() = withContext(ioDispatcher) { processor.recover() }

    suspend fun clearHistory() = withContext(ioDispatcher) {
        messageDao.deleteFinishedHistory(scopeProvider.current())
    }

    suspend fun deleteExpired(retentionDays: Int) = processor.deleteExpired(retentionDays)

    suspend fun parts(messageId: String): List<SmsMessagePart> = withContext(ioDispatcher) {
        partDao.findByMessage(messageId).map { it.toDomain() }
    }

    companion object {
        const val DEFAULT_LIMIT = 100

        /** Value of android.app.Activity.RESULT_OK, kept Android-free for unit tests. */
        const val RESULT_OK = -1
    }
}