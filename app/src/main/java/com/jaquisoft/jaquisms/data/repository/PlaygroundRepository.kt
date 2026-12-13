package com.jaquisoft.jaquisms.data.repository

import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.features.playground.PlaygroundEndpoint
import com.jaquisoft.jaquisms.features.playground.PlaygroundPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class PlaygroundResult(
    val statusCode: Int?,
    val durationMs: Long,
    val body: String,
    val error: String? = null,
)

/**
 * Executes predefined public-API calls with an ephemeral API Key. The key is
 * held only for the duration of the request and never persisted or logged.
 */
@Singleton
class PlaygroundRepository @Inject constructor(
    private val client: OkHttpClient,
) {
    suspend fun execute(
        baseUrl: String,
        endpoint: PlaygroundEndpoint,
        apiKey: String,
        deviceId: String,
        messageId: String,
        body: String,
    ): PlaygroundResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val url = PlaygroundPolicy.buildUrl(baseUrl, endpoint, deviceId, messageId)
        val builder = Request.Builder()
            .url(url)
            .header("X-API-Key", apiKey.trim())
        if (endpoint.sendsSms) builder.header("Idempotency-Key", UUID.randomUUID().toString())
        when (endpoint.method) {
            "POST" -> {
                val payload = if (endpoint.hasJsonBody) body else "{}"
                builder.post(payload.toRequestBody(JSON_MEDIA_TYPE))
            }
            else -> builder.get()
        }
        try {
            client.newCall(builder.build()).execute().use { response ->
                val text = response.body?.string().orEmpty().take(MAX_RESPONSE_CHARS)
                PlaygroundResult(
                    statusCode = response.code,
                    durationMs = System.currentTimeMillis() - started,
                    body = text,
                )
            }
        } catch (error: IOException) {
            PlaygroundResult(
                statusCode = null,
                durationMs = System.currentTimeMillis() - started,
                body = "",
                error = error.message ?: "network_error",
            )
        }
    }

    companion object {
        private const val MAX_RESPONSE_CHARS = 16_384
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
