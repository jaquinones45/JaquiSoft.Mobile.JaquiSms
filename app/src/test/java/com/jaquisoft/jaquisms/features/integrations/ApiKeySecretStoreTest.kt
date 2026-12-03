package com.jaquisoft.jaquisms.features.integrations

import com.jaquisoft.jaquisms.domain.model.ApiKeyEnvironment
import com.jaquisoft.jaquisms.domain.model.ApiKeyInfo
import com.jaquisoft.jaquisms.domain.model.ApiKeyStatus
import com.jaquisoft.jaquisms.domain.model.IssuedApiKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApiKeySecretStoreTest {

    private fun issued(value: String) = IssuedApiKey(
        apiKey = ApiKeyInfo(
            id = "key_1",
            name = "JaquiLead",
            environment = ApiKeyEnvironment.LIVE,
            status = ApiKeyStatus.ACTIVE,
            maskedKey = "jqs_live_••••abcd",
            allowedDeviceIds = listOf("dev_1"),
            allowedSimIds = listOf("sim_1"),
        ),
        value = value,
        warning = "shown once",
    )

    @Test
    fun `starts without a secret`() {
        assertNull(ApiKeySecretStore().issued.value)
    }

    @Test
    fun `exposes the full key until it is cleared`() {
        val store = ApiKeySecretStore()
        store.put(issued("jqs_live_fullsecret"))
        assertEquals("jqs_live_fullsecret", store.issued.value?.value)

        store.clear()
        assertNull(store.issued.value)
    }

    @Test
    fun `new issuance replaces the previous secret`() {
        val store = ApiKeySecretStore()
        store.put(issued("jqs_live_first"))
        store.put(issued("jqs_live_second"))
        assertEquals("jqs_live_second", store.issued.value?.value)
    }

    @Test
    fun `json config carries provider, url, key, device and sim`() {
        val json = apiKeyJsonConfig(issued("jqs_live_fullsecret"), "https://api.example.com/api/v1")
        assertEquals(
            "{\"provider\":\"jaquisms\",\"baseUrl\":\"https://api.example.com/api/v1\"," +
                "\"apiKey\":\"jqs_live_fullsecret\",\"deviceId\":\"dev_1\",\"simId\":\"sim_1\"}",
            json,
        )
    }

    @Test
    fun `json config omits missing device and sim`() {
        val key = issued("jqs_test_secret")
        val json = apiKeyJsonConfig(
            key.copy(apiKey = key.apiKey.copy(allowedDeviceIds = emptyList(), allowedSimIds = emptyList())),
            "https://api.example.com/api/v1",
        )
        assertEquals(
            "{\"provider\":\"jaquisms\",\"baseUrl\":\"https://api.example.com/api/v1\"," +
                "\"apiKey\":\"jqs_test_secret\"}",
            json,
        )
    }
}
