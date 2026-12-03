package com.jaquisoft.jaquisms.core.network.webhooks

import kotlinx.serialization.Serializable

@Serializable
data class WebhookDto(
    val id: String,
    val name: String,
    val description: String = "",
    val url: String = "",
    val events: List<String> = emptyList(),
    val deviceIds: List<String> = emptyList(),
    val apiKeyIds: List<String> = emptyList(),
    val status: String = "ACTIVE",
    val payloadVersion: String = "1.0",
    val secretMasked: String = "",
    val secretVersion: Int = 1,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val lastDeliveryAt: String? = null,
    val pausedAt: String? = null,
)

@Serializable
data class WebhooksResponse(val webhooks: List<WebhookDto> = emptyList())

@Serializable
data class WebhookEnvelope(val webhook: WebhookDto)

@Serializable
data class WebhookIssuedResponse(
    val webhook: WebhookDto,
    val signingSecret: String,
    val warning: String = "",
)

@Serializable
data class CreateWebhookRequest(
    val name: String,
    val description: String? = null,
    val url: String,
    val events: List<String>,
    val deviceIds: List<String> = emptyList(),
    val apiKeyIds: List<String> = emptyList(),
)

@Serializable
data class UpdateWebhookRequest(
    val name: String? = null,
    val description: String? = null,
    val url: String? = null,
    val events: List<String>? = null,
    val deviceIds: List<String>? = null,
    val apiKeyIds: List<String>? = null,
)

@Serializable
data class TestWebhookRequest(val message: String? = null)

@Serializable
data class TestWebhookResponse(
    val eventId: String,
    val deliveryId: String = "",
)

@Serializable
data class WebhookDeliveryDto(
    val id: String,
    val subscriptionId: String = "",
    val eventId: String = "",
    val eventType: String = "",
    val status: String = "PENDING",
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

@Serializable
data class WebhookDeliveriesResponse(
    val items: List<WebhookDeliveryDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val limit: Int = 25,
)

@Serializable
data class WebhookAttemptDto(
    val attemptNumber: Int = 0,
    val startedAt: String? = null,
    val finishedAt: String? = null,
    val durationMs: Int? = null,
    val httpStatus: Int? = null,
    val result: String = "",
    val error: String? = null,
    val responseSnippet: String? = null,
    val nextAttemptAt: String? = null,
)

@Serializable
data class WebhookDeliveryDetailResponse(
    val delivery: WebhookDeliveryDto,
    val attempts: List<WebhookAttemptDto> = emptyList(),
)

@Serializable
data class WebhookAttemptsResponse(val attempts: List<WebhookAttemptDto> = emptyList())

@Serializable
data class WebhookDeletedResponse(
    val deleted: Boolean = false,
    val id: String = "",
)

@Serializable
data class WebhookRetriedResponse(
    val retried: Boolean = false,
    val deliveryId: String = "",
)