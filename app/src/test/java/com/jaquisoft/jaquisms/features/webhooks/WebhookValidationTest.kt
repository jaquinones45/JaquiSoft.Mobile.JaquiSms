package com.jaquisoft.jaquisms.features.webhooks

import com.jaquisoft.jaquisms.domain.model.WebhookEvents
import com.jaquisoft.jaquisms.domain.model.WebhookValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebhookValidationTest {

    @Test
    fun `url requires https and a public looking host`() {
        assertTrue(WebhookValidation.isValidUrl("https://api.example.com/hooks/sms"))
        assertFalse(WebhookValidation.isValidUrl("http://api.example.com/hooks"))
        assertFalse(WebhookValidation.isValidUrl("https://localhost/hooks"))
        assertFalse(WebhookValidation.isValidUrl("https://example/hooks"))
        assertFalse(WebhookValidation.isValidUrl("https://api.example.com/a b"))
        assertFalse(WebhookValidation.isValidUrl("https://api.example.com/#fragment"))
        assertFalse(WebhookValidation.isValidUrl("https://user@api.example.com/hook"))
        assertFalse(WebhookValidation.isValidUrl(""))
        assertFalse(WebhookValidation.isValidUrl("https://example.com/" + "a".repeat(2048)))
    }

    @Test
    fun `name must be between one and eighty characters`() {
        assertTrue(WebhookValidation.isValidName("CRM"))
        assertFalse(WebhookValidation.isValidName("   "))
        assertFalse(WebhookValidation.isValidName("a".repeat(81)))
        assertTrue(WebhookValidation.isValidName("a".repeat(80)))
    }

    @Test
    fun `selection must be known events and not empty`() {
        assertTrue(WebhookValidation.isValidSelection(WebhookEvents.RECOMMENDED))
        assertFalse(WebhookValidation.isValidSelection(emptyList()))
        assertFalse(WebhookValidation.isValidSelection(listOf("sms.unknown", "not.an.event")))
    }

    @Test
    fun `recommended events exist in the catalog`() {
        assertTrue(WebhookEvents.RECOMMENDED.all { it in WebhookEvents.ALL })
        assertEquals(17, WebhookEvents.ALL.size)
        assertEquals(WebhookEvents.ALL.size, WebhookEvents.ALL.toSet().size)
    }
}