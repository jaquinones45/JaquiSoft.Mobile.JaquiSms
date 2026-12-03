package com.jaquisoft.jaquisms.features.webhooks

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.domain.model.DeliveryStatus
import com.jaquisoft.jaquisms.domain.model.WebhookStatus

fun webhookStatusTone(status: WebhookStatus): StatusTone = when (status) {
    WebhookStatus.ACTIVE -> StatusTone.SUCCESS
    WebhookStatus.PAUSED -> StatusTone.WARNING
    WebhookStatus.DISABLED -> StatusTone.ERROR
}

@Composable
fun webhookStatusLabel(status: WebhookStatus): String = when (status) {
    WebhookStatus.ACTIVE -> stringResource(R.string.webhook_status_active)
    WebhookStatus.PAUSED -> stringResource(R.string.webhook_status_paused)
    WebhookStatus.DISABLED -> stringResource(R.string.webhook_status_disabled)
}

fun deliveryStatusTone(status: DeliveryStatus): StatusTone = when (status) {
    DeliveryStatus.DELIVERED -> StatusTone.SUCCESS
    DeliveryStatus.PENDING, DeliveryStatus.PROCESSING, DeliveryStatus.RETRY_SCHEDULED -> StatusTone.WARNING
    DeliveryStatus.FAILED, DeliveryStatus.DEAD_LETTER -> StatusTone.ERROR
    DeliveryStatus.CANCELLED -> StatusTone.NEUTRAL
}

@Composable
fun deliveryStatusLabel(status: DeliveryStatus): String = when (status) {
    DeliveryStatus.PENDING -> stringResource(R.string.webhook_delivery_status_pending)
    DeliveryStatus.PROCESSING -> stringResource(R.string.webhook_delivery_status_processing)
    DeliveryStatus.RETRY_SCHEDULED -> stringResource(R.string.webhook_delivery_status_retry)
    DeliveryStatus.DELIVERED -> stringResource(R.string.webhook_delivery_status_delivered)
    DeliveryStatus.FAILED -> stringResource(R.string.webhook_delivery_status_failed)
    DeliveryStatus.CANCELLED -> stringResource(R.string.webhook_delivery_status_cancelled)
    DeliveryStatus.DEAD_LETTER -> stringResource(R.string.webhook_delivery_status_dead)
}