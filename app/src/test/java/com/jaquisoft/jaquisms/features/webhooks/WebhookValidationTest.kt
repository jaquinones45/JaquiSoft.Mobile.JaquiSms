package com.jaquisoft.jaquisms.features.webhooks

import com.jaquisoft.jaquisms.domain.model.ApiKeyEnvironment
import com.jaquisoft.jaquisms.domain.model.ApiKeyInfo
import com.jaquisoft.jaquisms.domain.model.ApiKeyScopes
import com.jaquisoft.jaquisms.domain.model.ApiKeyStatus
import com.jaquisoft.jaquisms.domain.model.WebhookEvents
import com.jaquisoft.jaquisms.domain.model.WebhookSmsScope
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

    @Test
    fun `sms read grants only cover selected mutable keys without the scope`() {
        val withoutScope = key("jqs_key_1", ApiKeyStatus.ACTIVE, scopes = listOf(ApiKeyScopes.SMS_SEND))
        val withScope = key("jqs_key_2", ApiKeyStatus.PAUSED, scopes = listOf(ApiKeyScopes.SMS_READ))
        val revoked = key("jqs_key_3", ApiKeyStatus.REVOKED, scopes = emptyList())
        val unselected = key("jqs_key_4", ApiKeyStatus.ACTIVE, scopes = emptyList())

        val missing = WebhookSmsScope.missingSmsRead(
            keys = listOf(withoutScope, withScope, revoked, unselected),
            selectedIds = setOf(withScope.id, revoked.id, withoutScope.id),
        )

        assertEquals(listOf(withoutScope.id), missing.map { it.id })
    }

    private fun key(
        id: String,
        status: ApiKeyStatus,
        scopes: List<String>,
    ) = ApiKeyInfo(
        id = id,
        name = id,
        environment = ApiKeyEnvironment.LIVE,
        status = status,
        maskedKey = "jqs_key_****",
        scopes = scopes,
    )
}