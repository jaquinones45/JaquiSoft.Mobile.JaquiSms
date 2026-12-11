package com.jaquisoft.jaquisms.core.websocket

import com.jaquisoft.jaquisms.core.utils.TimeFormat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GatewayWebSocketClientTest {

    private lateinit var server: MockWebServer
    private val json = Json { ignoreUnknownKeys = true }
    private var client: GatewayWebSocketClient? = null

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        client?.disconnect()
        runCatching { server.shutdown() }
    }

    private fun newClient(): GatewayWebSocketClient =
        GatewayWebSocketClient(OkHttpClient(), json).also { client = it }

    @Test
    fun `buildUrl converts http to ws and never includes credentials`() {
        assertEquals(
            "ws://10.0.2.2:3000/gateway",
            GatewayWebSocketClient.buildUrl("http://10.0.2.2:3000/", "gateway"),
        )
        assertEquals(
            "wss://api.example.com/gateway",
            GatewayWebSocketClient.buildUrl("https://api.example.com/", "/gateway"),
        )
    }

    @Test
    fun `buildUrl ignores a pasted api v1 suffix in the base`() {
        assertEquals(
            "wss://api.example.com/gateway",
            GatewayWebSocketClient.buildUrl("https://api.example.com/api/v1/", "/gateway"),
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `receives connection ready envelope`() = runBlocking {
        server.enqueue(
            MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    webSocket.send(
                        """{"type":"connection:ready","requestId":"11111111-1111-1111-1111-111111111111","timestamp":"2026-01-01T00:00:00Z","payload":{}}""",
                    )
                }
            }),
        )

        val socketClient = newClient()
        val subscribed = CompletableDeferred<Unit>()
        val ready = async(Dispatchers.Default) {
            withTimeout(5_000) {
                socketClient.messages
                    .onSubscription { subscribed.complete(Unit) }
                    .first()
            }
        }
        withTimeout(5_000) { subscribed.await() }
        socketClient.connect(server.url("/").toString(), "/gateway", "token")

        val envelope = ready.await()
        assertEquals(GatewayWebSocketClient.EVENT_READY, envelope.type)
        withTimeout(5_000) {
            while (socketClient.state.value != ConnectionState.CONNECTED) delay(20)
        }
    }

    @Test
    fun `sends heartbeat ping and reports disconnected after close`() = runBlocking {
        val pingReceived = CompletableDeferred<String>()
        server.enqueue(
            MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (text.contains(GatewayWebSocketClient.EVENT_PING)) {
                        pingReceived.complete(text)
                    }
                }
            }),
        )

        val socketClient = newClient()
        socketClient.connect(server.url("/").toString(), "/gateway", "token")
        withTimeout(5_000) {
            while (socketClient.state.value != ConnectionState.CONNECTED) delay(20)
        }

        socketClient.sendPing()
        val ping = withTimeout(5_000) { pingReceived.await() }
        assertTrue(ping.contains("connection:ping"))

        socketClient.disconnect()
        assertEquals(ConnectionState.DISCONNECTED, socketClient.state.value)
    }

    @Test
    fun `timestamp formatter is stable`() {
        val formatted = TimeFormat.dateTime(0)
        assertTrue(formatted.contains("1970") || formatted.contains("1969"))
    }
}