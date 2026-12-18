package com.jaquisoft.jaquisms.domain.model

enum class WebhookStatus {
    ACTIVE,
    PAUSED,
    DISABLED,
    ;

    companion object {
        fun fromStorage(value: String?): WebhookStatus = when (value?.uppercase()) {
            "PAUSED" -> PAUSED
            "DISABLED" -> DISABLED
            else -> ACTIVE
        }
    }
}

enum class DeliveryStatus {
    PENDING,
    PROCESSING,
    RETRY_SCHEDULED,
    DELIVERED,
    FAILED,
    CANCELLED,
    DEAD_LETTER,
    ;

    val isRetryable: Boolean
        get() = this == FAILED || this == DEAD_LETTER || this == CANCELLED

    companion object {
        fun fromStorage(value: String?): DeliveryStatus = when (value?.uppercase()) {
            "PROCESSING" -> PROCESSING
            "RETRY_SCHEDULED" -> RETRY_SCHEDULED
            "DELIVERED" -> DELIVERED
            "FAILED" -> FAILED
            "CANCELLED" -> CANCELLED
            "DEAD_LETTER" -> DEAD_LETTER
            else -> PENDING
        }
    }
}

data class WebhookInfo(
    val id: String,
    val name: String,
    val description: String = "",
    val url: String = "",
    val events: List<String> = emptyList(),
    val deviceIds: List<String> = emptyList(),
    val apiKeyIds: List<String> = emptyList(),
    val status: WebhookStatus = WebhookStatus.ACTIVE,
    val payloadVersion: String = "1.0",
    val secretMasked: String = "",
    val secretVersion: Int = 1,
    val createdAt: String? = null,
    val lastDeliveryAt: String? = null,
    val pausedAt: String? = null,
) {
    val isActive: Boolean get() = status == WebhookStatus.ACTIVE
}

/** Signing secret returned only by create and rotate. Never persisted. */
data class IssuedWebhookSecret(
    val webhook: WebhookInfo,
    val secret: String,
    val warning: String,
)

data class WebhookDeliveryInfo(
    val id: String,
    val subscriptionId: String = "",
    val eventId: String = "",
    val eventType: String = "",
    val status: DeliveryStatus = DeliveryStatus.PENDING,
    val attempts: Int = 0,
    val maxAttempts: Int = 8,
    val manualRetries: Int = 0,
    val nextAttemptAt: String? = null,
    val lastAttemptAt: String? = null,
    val lastHttpStatus: Int? = null,
    val lastError: String? = null,
    val deliveredAt: String? = null,
    val createdAt: String? = null,
)

data class WebhookAttemptInfo(
    val attemptNumber: Int,
    val startedAt: String?,
    val durationMs: Int?,
    val httpStatus: Int?,
    val result: String,
    val error: String?,
    val nextAttemptAt: String?,
)

data class WebhookDeliveryDetail(
    val delivery: WebhookDeliveryInfo,
    val attempts: List<WebhookAttemptInfo> = emptyList(),
)

object WebhookEvents {
    val ALL = listOf(
        "sms.queued",
        "sms.processing",
        "sms.submitted",
        "sms.sent",
        "sms.partially_sent",
        "sms.delivered",
        "sms.partially_delivered",
        "sms.failed",
        "sms.cancelled",
        "sms.expired",
        "sms.unknown",
        "device.connected",
        "device.disconnected",
        "device.paused",
        "device.resumed",
        "usage.limit_reached",
        "webhook.test",
    )

    /** The subset selected by default when creating a subscription. */
    val RECOMMENDED = listOf("sms.delivered", "sms.failed", "sms.unknown")
}

/** Pure validation used by the wizard so the rules are unit-testable. */
object WebhookValidation {
    fun isValidUrl(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.length < 8 || trimmed.length > 2048) return false
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        if (trimmed.contains(' ') || trimmed.contains('#')) return false
        val afterScheme = trimmed.substringAfter("://")
        val host = afterScheme.substringBefore('/').substringBefore('?')
        if (host.isBlank() || !host.contains('.')) return false
        if (host.contains('@')) return false
        return true
    }

    fun isValidName(value: String): Boolean = value.trim().length in 1..80

    fun isValidSelection(events: Collection<String>): Boolean =
        events.isNotEmpty() && events.all { it in WebhookEvents.ALL }
}

/**
 * API Keys linked to a webhook that should also allow reading SMS status
 * (`sms:read`) so the receiver can poll message state without a 403.
 */
object WebhookSmsScope {
    fun missingSmsRead(keys: List<ApiKeyInfo>, selectedIds: Set<String>): List<ApiKeyInfo> =
        keys.filter {
            it.id in selectedIds &&
                it.isMutable &&
                ApiKeyScopes.SMS_READ !in it.scopes
        }
}