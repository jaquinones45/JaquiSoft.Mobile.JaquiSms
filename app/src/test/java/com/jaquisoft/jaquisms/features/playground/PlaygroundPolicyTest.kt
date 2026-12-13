package com.jaquisoft.jaquisms.features.playground

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaygroundPolicyTest {

    private val json = Json

    @Test
    fun `rejects keys without the jqs prefix`() {
        val error = PlaygroundPolicy.validate(
            PlaygroundEndpoint.VALIDATE, "abc", "", "", "", json,
        )
        assertEquals(PlaygroundValidationError.INVALID_KEY, error)
    }

    @Test
    fun `requires a device id only for device templates`() {
        val missing = PlaygroundPolicy.validate(
            PlaygroundEndpoint.DEVICE_STATUS, "jqs_test_1", "", "", "", json,
        )
        assertEquals(PlaygroundValidationError.MISSING_DEVICE, missing)

        val notRequired = PlaygroundPolicy.validate(
            PlaygroundEndpoint.VALIDATE, "jqs_test_1", "", "", "", json,
        )
        assertNull(notRequired)
    }

    @Test
    fun `requires a message id only for message templates`() {
        val missing = PlaygroundPolicy.validate(
            PlaygroundEndpoint.MESSAGE, "jqs_test_1", "", "", "", json,
        )
        assertEquals(PlaygroundValidationError.MISSING_MESSAGE, missing)
    }

    @Test
    fun `rejects blank and invalid json bodies`() {
        val empty = PlaygroundPolicy.validate(
            PlaygroundEndpoint.SEND, "jqs_test_1", "", "", "  ", json,
        )
        assertEquals(PlaygroundValidationError.EMPTY_BODY, empty)

        val invalid = PlaygroundPolicy.validate(
            PlaygroundEndpoint.SEND, "jqs_test_1", "", "", "{oops", json,
        )
        assertEquals(PlaygroundValidationError.INVALID_JSON, invalid)
    }

    @Test
    fun `rejects bodies above sixteen kilobytes`() {
        val oversized = "{\"x\":\"" + "a".repeat(16_400) + "\"}"
        val error = PlaygroundPolicy.validate(
            PlaygroundEndpoint.ESTIMATE, "jqs_test_1", "", "", oversized, json,
        )
        assertEquals(PlaygroundValidationError.BODY_TOO_LARGE, error)
    }

    @Test
    fun `builds urls without duplicated slashes`() {
        val url = PlaygroundPolicy.buildUrl(
            "https://api.example.com/api/v1/", PlaygroundEndpoint.DEVICE_STATUS, "dev_1", "",
        )
        assertEquals("https://api.example.com/api/v1/integrations/devices/dev_1/status", url)
    }

    @Test
    fun `curl template never contains the real key`() {
        val curl = PlaygroundPolicy.toCurl(
            PlaygroundEndpoint.SEND, "https://api.example.com/api/v1", "", "", "{}",
        )
        assertTrue(curl.contains("X-API-Key: YOUR_API_KEY"))
        assertTrue(curl.contains("Idempotency-Key: YOUR_REQUEST_ID"))
        assertTrue(!curl.contains("jqs_"))
    }

    @Test
    fun `get requests do not emit a body`() {
        val curl = PlaygroundPolicy.toCurl(
            PlaygroundEndpoint.DEVICES, "https://api.example.com/api/v1", "", "", "",
        )
        assertTrue(!curl.contains("-d "))
        assertTrue(!curl.contains("Content-Type"))
    }
}
