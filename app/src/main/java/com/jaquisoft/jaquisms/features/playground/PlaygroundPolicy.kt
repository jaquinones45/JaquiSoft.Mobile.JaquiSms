package com.jaquisoft.jaquisms.features.playground

import kotlinx.serialization.json.Json

enum class PlaygroundEndpoint(val method: String, val pathTemplate: String) {
    VALIDATE("POST", "integrations/validate"),
    DEVICES("GET", "integrations/devices"),
    DEVICE_STATUS("GET", "integrations/devices/{deviceId}/status"),
    ESTIMATE("POST", "sms/estimate"),
    SEND("POST", "sms/send"),
    MESSAGE("GET", "sms/{messageId}"),
    MESSAGE_EVENTS("GET", "sms/{messageId}/events"),
    USAGE("GET", "sms/usage"),
    ;

    val needsDeviceId: Boolean get() = pathTemplate.contains("{deviceId}")
    val needsMessageId: Boolean get() = pathTemplate.contains("{messageId}")
    val sendsSms: Boolean get() = this == SEND
    val hasJsonBody: Boolean get() = this == SEND || this == ESTIMATE
}

enum class PlaygroundValidationError {
    INVALID_KEY,
    MISSING_DEVICE,
    MISSING_MESSAGE,
    EMPTY_BODY,
    BODY_TOO_LARGE,
    INVALID_JSON,
}

object PlaygroundPolicy {
    private const val MAX_BODY_BYTES = 16_384

    fun buildUrl(baseUrl: String, endpoint: PlaygroundEndpoint, deviceId: String, messageId: String): String {
        val path = endpoint.pathTemplate
            .replace("{deviceId}", deviceId.trim())
            .replace("{messageId}", messageId.trim())
        return "${baseUrl.trimEnd('/')}/${path.trimStart('/')}"
    }

    /** Returns a validation error when the request cannot be built safely. */
    fun validate(
        endpoint: PlaygroundEndpoint,
        apiKey: String,
        deviceId: String,
        messageId: String,
        body: String,
        json: Json,
    ): PlaygroundValidationError? {
        if (!apiKey.trim().startsWith("jqs_")) return PlaygroundValidationError.INVALID_KEY
        if (endpoint.needsDeviceId && deviceId.isBlank()) return PlaygroundValidationError.MISSING_DEVICE
        if (endpoint.needsMessageId && messageId.isBlank()) return PlaygroundValidationError.MISSING_MESSAGE
        if (endpoint.hasJsonBody) {
            if (body.isBlank()) return PlaygroundValidationError.EMPTY_BODY
            if (body.toByteArray().size > MAX_BODY_BYTES) return PlaygroundValidationError.BODY_TOO_LARGE
            runCatching { json.parseToJsonElement(body) }
                .onFailure { return PlaygroundValidationError.INVALID_JSON }
        }
        return null
    }

    /** cURL for documentation only; the key is always masked. */
    fun toCurl(
        endpoint: PlaygroundEndpoint,
        baseUrl: String,
        deviceId: String,
        messageId: String,
        body: String,
    ): String {
        val url = buildUrl(baseUrl, endpoint, deviceId, messageId)
        val lines = mutableListOf("curl -X ${endpoint.method} \"$url\" \\")
        lines += "  -H \"X-API-Key: YOUR_API_KEY\" \\"
        if (endpoint.sendsSms) lines += "  -H \"Idempotency-Key: YOUR_REQUEST_ID\" \\"
        if (endpoint.hasJsonBody) {
            lines += "  -H \"Content-Type: application/json\" \\"
            lines += "  -d '${body.replace("'", "'\\''")}'"
        } else {
            lines[lines.lastIndex] = lines.last().removeSuffix(" \\")
        }
        return lines.joinToString("\n")
    }

    fun defaultBody(): String =
        """
        {
          "deviceId": "jqs_dev_example",
          "phoneNumber": "+573001234567",
          "message": "Prueba desde el Playground"
        }
        """.trimIndent()

    fun estimateBody(): String =
        """
        {
          "phoneNumber": "+573001234567",
          "message": "Prueba de segmentos"
        }
        """.trimIndent()
}
