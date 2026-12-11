package com.jaquisoft.jaquisms.core.websocket

import com.jaquisoft.jaquisms.core.network.hostRoot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min
import kotlin.random.Random

/**
 * Diagnostic WebSocket client with exponential backoff + jitter and an
 * application-level heartbeat. It never triggers SMS sends in phase 01.
 */
@Singleton
class GatewayWebSocketClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(ConnectionState.DISCONNECTED)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<WsEnvelope>(extraBufferCapacity = 16)
    val messages: SharedFlow<WsEnvelope> = _messages.asSharedFlow()

    private var webSocket: WebSocket? = null
    private var intentActive = false
    private var reconnectJob: Job? = null
    private var heartbeatJob: Job? = null
    private var attempts = 0
    private var currentBaseUrl = ""
    private var currentPath = ""
    private var currentToken = ""

    @Synchronized
    fun connect(apiBaseUrl: String, path: String, token: String) {
        if (apiBaseUrl.isBlank()) return
        if (intentActive && webSocket != null &&
            apiBaseUrl == currentBaseUrl && path == currentPath && token == currentToken
        ) {
            return
        }

        closeCurrentSocket()
        intentActive = true
        currentBaseUrl = apiBaseUrl
        currentPath = path
        currentToken = token
        attempts = 0
        openSocket()
    }

    @Synchronized
    fun disconnect() {
        intentActive = false
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        closeCurrentSocket()
        _state.value = ConnectionState.DISCONNECTED
    }

    private fun closeCurrentSocket() {
        webSocket?.close(NORMAL_CLOSURE, "client_disconnect")
        webSocket = null
    }

    private fun openSocket() {
        if (!intentActive) return

        _state.value = if (attempts == 0) ConnectionState.CONNECTING else ConnectionState.RECONNECTING

        val url = runCatching { buildUrl(currentBaseUrl, currentPath) }
            .getOrElse {
                _state.value = ConnectionState.ERROR
                return
            }

        // The diagnostic token travels in a header, never in the URL/query.
        val request = Request.Builder()
            .url(url)
            .apply {
                if (currentToken.isNotBlank()) header("X-Diagnostic-Token", currentToken)
            }
            .build()
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (webSocket !== this@GatewayWebSocketClient.webSocket) return
                attempts = 0
                _state.value = ConnectionState.CONNECTED
                startHeartbeat()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (webSocket !== this@GatewayWebSocketClient.webSocket) return
                val envelope = runCatching { json.decodeFromString<WsEnvelope>(text) }.getOrNull()
                    ?: return
                _messages.tryEmit(envelope)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket !== this@GatewayWebSocketClient.webSocket) return
                this@GatewayWebSocketClient.webSocket = null
                heartbeatJob?.cancel()
                if (intentActive) {
                    _state.value = ConnectionState.ERROR
                    scheduleReconnect()
                } else {
                    _state.value = ConnectionState.DISCONNECTED
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket !== this@GatewayWebSocketClient.webSocket) return
                this@GatewayWebSocketClient.webSocket = null
                heartbeatJob?.cancel()
                if (intentActive) {
                    scheduleReconnect()
                } else {
                    _state.value = ConnectionState.DISCONNECTED
                }
            }
        }

        webSocket = okHttpClient.newWebSocket(request, listener)
    }

    @Synchronized
    private fun scheduleReconnect() {
        if (!intentActive) return
        if (reconnectJob?.isActive == true) return

        _state.value = ConnectionState.RECONNECTING
        val delayMs = backoffDelay(attempts)
        attempts += 1

        reconnectJob = scope.launch {
            delay(delayMs)
            if (intentActive) openSocket()
        }
    }

    private fun backoffDelay(attempt: Int): Long {
        val exponential = BASE_DELAY_MS shl min(attempt, 5)
        val capped = exponential.coerceAtMost(MAX_DELAY_MS)
        return capped + Random.nextLong(0, JITTER_MS)
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && intentActive) {
                delay(HEARTBEAT_INTERVAL_MS)
                if (_state.value == ConnectionState.CONNECTED) {
                    sendPing()
                }
            }
        }
    }

    fun sendPing() {
        val socket = webSocket ?: return
        val envelope = WsEnvelope(
            type = EVENT_PING,
            requestId = UUID.randomUUID().toString(),
            timestamp = Instant.now().toString(),
            payload = buildJsonObject { },
        )
        socket.send(json.encodeToString(WsEnvelope.serializer(), envelope))
    }

    companion object {
        const val EVENT_READY = "connection:ready"
        const val EVENT_PING = "connection:ping"
        const val EVENT_PONG = "connection:pong"
        const val EVENT_ERROR = "connection:error"

        private const val NORMAL_CLOSURE = 1000
        private const val BASE_DELAY_MS = 1_000L
        private const val MAX_DELAY_MS = 30_000L
        private const val JITTER_MS = 500L
        private const val HEARTBEAT_INTERVAL_MS = 30_000L

        internal fun buildUrl(apiBaseUrl: String, path: String): String {
            val trimmed = hostRoot(apiBaseUrl)
            val wsBase = when {
                trimmed.startsWith("https://") -> "wss://" + trimmed.removePrefix("https://")
                trimmed.startsWith("http://") -> "ws://" + trimmed.removePrefix("http://")
                else -> trimmed
            }
            val normalizedPath = if (path.startsWith("/")) path else "/$path"
            return "$wsBase$normalizedPath"
        }
    }
}