package com.jaquisoft.jaquisms.domain.gateway

import com.jaquisoft.jaquisms.domain.model.RemoteSmsSubmissionRequest
import com.jaquisoft.jaquisms.domain.model.SmsError
import com.jaquisoft.jaquisms.domain.model.SmsErrorCode
import com.jaquisoft.jaquisms.domain.model.SmsSubmissionRequest
import com.jaquisoft.jaquisms.domain.model.SmsSubmissionResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeSmsGatewayTest {

    private fun request(id: String = "id-1") = SmsSubmissionRequest(
        messageId = id,
        phoneNumber = "+573001234567",
        parts = listOf("Hello"),
        partIds = listOf("part-1"),
        callbackCodes = listOf(101),
        subscriptionId = 1,
    )

    @Test
    fun `records requests and returns accepted by default`() = runBlocking {
        val gateway = FakeSmsGateway()
        val result = gateway.submit(request())

        assertTrue(result is SmsSubmissionResult.Accepted)
        assertEquals(1, gateway.submittedRequests.size)
        assertEquals("id-1", gateway.submittedRequests.first().messageId)
    }

    @Test
    fun `returns configured rejection`() = runBlocking {
        val gateway = FakeSmsGateway()
        gateway.respondWith(
            SmsSubmissionResult.Rejected(SmsError(SmsErrorCode.SIM_NOT_AVAILABLE, "no sim")),
        )

        val result = gateway.submit(request("id-2"))

        assertTrue(result is SmsSubmissionResult.Rejected)
        assertEquals(SmsErrorCode.SIM_NOT_AVAILABLE, (result as SmsSubmissionResult.Rejected).error.code)
    }

    @Test
    fun `remote submissions keep job and segment correlation keys`() = runBlocking {
        val gateway = FakeSmsGateway()
        val result = gateway.submitRemote(
            RemoteSmsSubmissionRequest(
                jobId = "job-1",
                attemptId = "attempt-1",
                phoneNumber = "+573001234567",
                parts = listOf("Hello", "World"),
                segmentKeys = listOf("k0", "k1"),
                callbackCodes = listOf(11, 12),
                subscriptionId = 1,
            ),
        )

        assertTrue(result is SmsSubmissionResult.Accepted)
        assertEquals(1, gateway.submittedRemote.size)
        assertEquals(listOf("k0", "k1"), gateway.submittedRemote.first().segmentKeys)
        assertEquals("job-1", gateway.submittedRemote.first().jobId)
    }
}
