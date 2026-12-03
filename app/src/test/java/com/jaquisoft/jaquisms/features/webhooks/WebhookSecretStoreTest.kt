package com.jaquisoft.jaquisms.features.webhooks

import com.jaquisoft.jaquisms.domain.model.IssuedWebhookSecret
import com.jaquisoft.jaquisms.domain.model.WebhookInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebhookSecretStoreTest {

    @Test
    fun `store keeps the secret only until it is cleared`() {
        val store = WebhookSecretStore()
        assertNull(store.issued.value)

        store.put(IssuedWebhookSecret(WebhookInfo(id = "jqs_wh_1", name = "CRM"), "jqs_whsec_1", "once"))
        assertEquals("jqs_whsec_1", store.issued.value?.secret)

        store.clear()
        assertNull(store.issued.value)
    }
}