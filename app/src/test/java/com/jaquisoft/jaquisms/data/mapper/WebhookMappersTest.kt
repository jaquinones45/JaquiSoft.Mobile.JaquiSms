package com.jaquisoft.jaquisms.data.mapper

import com.jaquisoft.jaquisms.core.network.webhooks.WebhookAttemptDto
import com.jaquisoft.jaquisms.core.network.webhooks.WebhookDeliveryDto
import com.jaquisoft.jaquisms.core.network.webhooks.WebhookDto
import com.jaquisoft.jaquisms.core.network.webhooks.WebhookIssuedResponse
import com.jaquisoft.jaquisms.domain.model.DeliveryStatus
import com.jaquisoft.jaquisms.domain.model.WebhookStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebhookMappersTest {

    private val dto = WebhookDto(
        id = "jqs_wh_1",
        name = "CRM",
        url = "https://example.com/hooks",
        events = listOf("sms.delivered"),
        status = "PAUSED",
        secretMasked = "jqs_whsec_••••",
        payloadVersion = "1.0",
    )

    @Test
    fun `subscription maps status and metadata`() {
        val info = dto.toDomain()
        assertEquals("jqs_wh_1", info.id)
        assertEquals(WebhookStatus.PAUSED, info.status)
        assertFalse(info.isActive)
        assertEquals(listOf("sms.delivered"), info.events)
        assertEquals("1.0", info.payloadVersion)
    }

    @Test
    fun `unknown status falls back to active`() {
        assertEquals(WebhookStatus.ACTIVE, WebhookDto(id = "x", name = "n", status = "WHATEVER").toDomain().status)
    }

    @Test
    fun `issued secret is exposed only through the create response`() {
        val issued = WebhookIssuedResponse(
            webhook = dto,
            signingSecret = "jqs_whsec_once",
            warning = "shown once",
        ).toDomain()
        assertEquals("jqs_whsec_once", issued.secret)
        assertEquals("jqs_wh_1", issued.webhook.id)
    }

    @Test
    fun `delivery maps status and retryability`() {
        val pending = WebhookDeliveryDto(id = "jqs_dlv_1", status = "PENDING").toDomain()
        assertEquals(DeliveryStatus.PENDING, pending.status)
        assertFalse(pending.status.isRetryable)

        val failed = WebhookDeliveryDto(id = "jqs_dlv_2", status = "FAILED").toDomain()
        assertTrue(failed.status.isRetryable)

        val dead = WebhookDeliveryDto(id = "jqs_dlv_3", status = "DEAD_LETTER").toDomain()
        assertTrue(dead.status.isRetryable)

        val retry = WebhookDeliveryDto(id = "jqs_dlv_4", status = "RETRY_SCHEDULED").toDomain()
        assertEquals(DeliveryStatus.RETRY_SCHEDULED, retry.status)
        assertFalse(retry.status.isRetryable)
    }

    @Test
    fun `attempt keeps sanitized result fields`() {
        val attempt = WebhookAttemptDto(
            attemptNumber = 2,
            httpStatus = 500,
            result = "RETRY",
            error = "server error",
        ).toDomain()
        assertEquals(2, attempt.attemptNumber)
        assertEquals(500, attempt.httpStatus)
        assertEquals("RETRY", attempt.result)
    }
}