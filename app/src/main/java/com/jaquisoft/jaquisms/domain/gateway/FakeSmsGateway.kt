package com.jaquisoft.jaquisms.domain.gateway

import com.jaquisoft.jaquisms.core.utils.SmsSegmentCalculator
import com.jaquisoft.jaquisms.domain.model.RemoteSmsSubmissionRequest
import com.jaquisoft.jaquisms.domain.model.SmsEncoding
import com.jaquisoft.jaquisms.domain.model.SmsSubmissionRequest
import com.jaquisoft.jaquisms.domain.model.SmsSubmissionResult

/**
 * Test/dev-only gateway. It never touches the radio. Inject it explicitly from
 * tests or controlled harnesses; production always uses [AndroidSmsGateway].
 */
class FakeSmsGateway(
    private var nextResult: SmsSubmissionResult = SmsSubmissionResult.Accepted(
        parts = 1,
        subscriptionId = null,
    ),
) : SmsGateway {

    val submitted = mutableListOf<SmsSubmissionRequest>()

    val submittedRequests: List<SmsSubmissionRequest> get() = submitted

    /** When set, [submit] throws instead of returning a result. */
    var throwOnSubmit: Exception? = null

    fun respondWith(result: SmsSubmissionResult) {
        nextResult = result
    }

    override fun divideMessage(message: String): List<String> {
        if (message.isEmpty()) return emptyList()
        val info = SmsSegmentCalculator.calculate(message)
        val singleLimit = if (info.encoding == SmsEncoding.UCS2) 70 else 160
        val multiLimit = if (info.encoding == SmsEncoding.UCS2) 67 else 153
        val limit = if (info.segments <= 1) singleLimit else multiLimit
        return message.chunked(limit)
    }

    override suspend fun submit(request: SmsSubmissionRequest): SmsSubmissionResult {
        submitted += request
        throwOnSubmit?.let { throw it }
        return nextResult
    }

    val submittedRemote = mutableListOf<RemoteSmsSubmissionRequest>()

    override suspend fun submitRemote(request: RemoteSmsSubmissionRequest): SmsSubmissionResult {
        submittedRemote += request
        throwOnSubmit?.let { throw it }
        return nextResult
    }
}