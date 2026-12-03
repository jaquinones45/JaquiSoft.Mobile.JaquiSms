package com.jaquisoft.jaquisms.domain.gateway

import com.jaquisoft.jaquisms.domain.model.RemoteSmsSubmissionRequest
import com.jaquisoft.jaquisms.domain.model.SmsSubmissionRequest
import com.jaquisoft.jaquisms.domain.model.SmsSubmissionResult

interface SmsGateway {
    /** Uses the platform divider so persisted parts match what the radio sends. */
    fun divideMessage(message: String): List<String>

    suspend fun submit(request: SmsSubmissionRequest): SmsSubmissionResult

    /** Remote variant; callbacks carry the job/attempt/segment correlation keys. */
    suspend fun submitRemote(request: RemoteSmsSubmissionRequest): SmsSubmissionResult
}
