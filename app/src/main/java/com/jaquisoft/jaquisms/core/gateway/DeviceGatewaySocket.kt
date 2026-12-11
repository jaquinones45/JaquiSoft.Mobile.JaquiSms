package com.jaquisoft.jaquisms.core.gateway

import com.jaquisoft.jaquisms.core.network.hostRoot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thin WebSocket transport for the gateway. Authentication always travels in
 * the `Authorization` header; the token is never added to the URL.
 */
@Singleton
class DeviceGatewaySocket @Inject constructor(
    baseClient: OkHttpClient,
    private val json: Json,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // A websocket lives as long as the socket, so timeouts are disabled here;
    // ping/pong liveness is handled at the application protocol level.
    private val client: OkHttpClient = baseClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    interface Listener {
        fun onOpen()
        fun onEnvelope(envelope: GatewayEnvelope)
        fun onClosed(code: Int, reason: String)
        fun onFailure(error: Throwable)
    }

    fun open(apiBaseUrl: String, path: String, token: String, listener: Listener): WebSocket? {
        val url = runCatching { buildUrl(apiBaseUrl, path) }.getOrNull() ?: return null
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .build()
        return client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    scope.launch { listener.onOpen() }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    val envelope = runCatching {
                        json.decodeFromString(GatewayEnvelope.serializer(), text)
                    }.getOrNull() ?: return
                    scope.launch { listener.onEnvelope(envelope) }
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    scope.launch { listener.onClosed(code, reason) }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    scope.launch { listener.onFailure(t) }
                }
            },
        )
    }

    fun send(socket: WebSocket?, envelope: GatewayEnvelope): Boolean {
        val payload = runCatching {
            json.encodeToString(GatewayEnvelope.serializer(), envelope)
        }.getOrNull() ?: return false
        return socket?.send(payload) == true
    }

    fun close(socket: WebSocket?, code: Int = GatewayCloseCodes.NORMAL, reason: String = "client_disconnect") {
        runCatching { socket?.close(code, reason) }
    }

    companion object {
        internal fun buildUrl(apiBaseUrl: String, path: String): String {
            val trimmed = hostRoot(apiBaseUrl)
            val wsBase = when {
                trimmed.startsWith("https://") -> "wss://" + trimmed.removePrefix("https://")
                trimmed.startsWith("http://") -> "ws://" + trimmed.removePrefix("http://")
                trimmed.startsWith("wss://") || trimmed.startsWith("ws://") -> trimmed
                else -> throw IllegalArgumentException("apiBaseUrl no es válida.")
            }
            val normalizedPath = if (path.startsWith("/")) path else "/$path"
            // Query strings are rejected by design: credentials never travel in the URL.
            return "$wsBase$normalizedPath"
        }
    }
}
