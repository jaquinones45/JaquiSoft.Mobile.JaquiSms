package com.jaquisoft.jaquisms.data.mapper

import com.jaquisoft.jaquisms.core.network.webhooks.WebhookAttemptDto
import com.jaquisoft.jaquisms.core.network.webhooks.WebhookDeliveryDetailResponse
import com.jaquisoft.jaquisms.core.network.webhooks.WebhookDeliveryDto
import com.jaquisoft.jaquisms.core.network.webhooks.WebhookDto
import com.jaquisoft.jaquisms.core.network.webhooks.WebhookIssuedResponse
import com.jaquisoft.jaquisms.domain.model.DeliveryStatus
import com.jaquisoft.jaquisms.domain.model.IssuedWebhookSecret
import com.jaquisoft.jaquisms.domain.model.WebhookAttemptInfo
import com.jaquisoft.jaquisms.domain.model.WebhookDeliveryDetail
import com.jaquisoft.jaquisms.domain.model.WebhookDeliveryInfo
import com.jaquisoft.jaquisms.domain.model.WebhookInfo
import com.jaquisoft.jaquisms.domain.model.WebhookStatus

fun WebhookDto.toDomain(): WebhookInfo = WebhookInfo(
    id = id,
    name = name,
    description = description,
    url = url,
    events = events,
    deviceIds = deviceIds,
    apiKeyIds = apiKeyIds,
    status = WebhookStatus.fromStorage(status),
    payloadVersion = payloadVersion,
    secretMasked = secretMasked,
    secretVersion = secretVersion,
    createdAt = createdAt,
    lastDeliveryAt = lastDeliveryAt,
    pausedAt = pausedAt,
)

fun WebhookIssuedResponse.toDomain(): IssuedWebhookSecret = IssuedWebhookSecret(
    webhook = webhook.toDomain(),
    secret = signingSecret,
    warning = warning,
)

fun WebhookDeliveryDto.toDomain(): WebhookDeliveryInfo = WebhookDeliveryInfo(
    id = id,
    subscriptionId = subscriptionId,
    eventId = eventId,
    eventType = eventType,
    status = DeliveryStatus.fromStorage(status),
    attempts = attempts,
    maxAttempts = maxAttempts,
    manualRetries = manualRetries,
    nextAttemptAt = nextAttemptAt,
    lastAttemptAt = lastAttemptAt,
    lastHttpStatus = lastHttpStatus,
    lastError = lastError,
    deliveredAt = deliveredAt,
    createdAt = createdAt,
)

fun WebhookAttemptDto.toDomain(): WebhookAttemptInfo = WebhookAttemptInfo(
    attemptNumber = attemptNumber,
    startedAt = startedAt,
    durationMs = durationMs,
    httpStatus = httpStatus,
    result = result,
    error = error,
    nextAttemptAt = nextAttemptAt,
)

fun WebhookDeliveryDetailResponse.toDomain(): WebhookDeliveryDetail = WebhookDeliveryDetail(
    delivery = delivery.toDomain(),
    attempts = attempts.map { it.toDomain() },
)