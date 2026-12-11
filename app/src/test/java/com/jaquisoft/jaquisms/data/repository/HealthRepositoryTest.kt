package com.jaquisoft.jaquisms.data.repository

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class HealthRepositoryTest {

    private lateinit var server: MockWebServer
    private val json = Json { ignoreUnknownKeys = true }
    private val repository = HealthRepository(OkHttpClient(), json)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    @Test
    fun `reports reachable backend with health status and version`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("""{"status":"ok","timestamp":"2026-01-01T00:00:00.000Z","checks":{}}"""),
        )
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("""{"name":"JaquiSMS Gateway","version":"0.1.0","status":"operational"}"""),
        )

        val result = repository.check(server.url("/").toString())

        assertTrue(result.reachable)
        assertEquals("ok", result.status)
        assertEquals("0.1.0", result.version)
        assertEquals("/api/v1/health", server.takeRequest().path)
        assertEquals("/api/v1/info", server.takeRequest().path)
    }

    @Test
    fun `base url with a pasted api v1 suffix still reaches the canonical paths`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("""{"status":"ok","timestamp":"2026-01-01T00:00:00.000Z","checks":{}}"""),
        )
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("""{"name":"JaquiSMS Gateway","version":"0.1.0","status":"operational"}"""),
        )

        val result = repository.check(server.url("/api/v1/").toString())

        assertTrue(result.reachable)
        assertEquals("ok", result.status)
        assertEquals("/api/v1/health", server.takeRequest().path)
        assertEquals("/api/v1/info", server.takeRequest().path)
    }

    @Test
    fun `reports unreachable when the backend is down`() = runBlocking {
        val url = server.url("/").toString()
        server.shutdown()

        val result = repository.check(url)

        assertFalse(result.reachable)
        assertEquals(null, result.status)
    }
}