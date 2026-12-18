package com.jaquisoft.jaquisms.features.webhooks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.LoadingState
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.domain.model.WebhookDeliveryInfo
import com.jaquisoft.jaquisms.domain.model.WebhookInfo
import com.jaquisoft.jaquisms.features.auth.message

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebhookDetailScreen(
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenSecret: () -> Unit,
    onDeleted: () -> Unit,
    viewModel: WebhookDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var testing by remember { mutableStateOf(false) }
    var testMessage by remember { mutableStateOf("") }
    var rotating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    LifecycleResumeEffect(viewModel) {
        viewModel.load()
        onPauseOrDispose { }
    }

    state.notice?.let { notice ->
        val text = stringResource(notice)
        LaunchedEffect(notice) {
            snackbar.showSnackbar(text)
            viewModel.clearNotice()
        }
    }
    LaunchedEffect(state.goToSecret) {
        if (state.goToSecret) {
            viewModel.consumeSecretNavigation()
            onOpenSecret()
        }
    }
    LaunchedEffect(state.deleted) {
        if (state.deleted) onDeleted()
    }

    Box(Modifier.fillMaxSize()) {
        DetailScaffold(title = stringResource(R.string.webhook_detail_title), onBack = onBack) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.xl),
            ) {
                when {
                    state.loading && state.webhook == null ->
                        LoadingState(label = stringResource(R.string.devices_loading))

                    state.webhook == null -> state.error?.let { error ->
                        Text(
                            text = error.message(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        TextButton(onClick = viewModel::load) {
                            Text(stringResource(R.string.common_retry))
                        }
                    }

                    else -> state.webhook?.let { webhook ->
                        WebhookInfoCard(webhook)
                        Spacer(Modifier.height(Spacing.md))
                        WebhookActions(
                            webhook = webhook,
                            busy = state.busy,
                            canManage = state.canManage,
                            onEdit = onEdit,
                            onTest = { testing = true },
                            onPause = viewModel::pause,
                            onResume = viewModel::resume,
                            onRotate = { rotating = true },
                            onDelete = { deleting = true },
                        )
                        Spacer(Modifier.height(Spacing.md))
                        DeliveriesSection(
                            deliveries = state.deliveries,
                            onOpen = viewModel::openDelivery,
                        )
                    }
                }

                state.error?.let { error ->
                    if (state.webhook != null) {
                        Spacer(Modifier.height(Spacing.md))
                        Text(
                            text = error.message(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Spacer(Modifier.height(Spacing.xl))
            }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(Spacing.lg),
        )
    }

    if (testing) {
        AlertDialog(
            onDismissRequest = { testing = false },
            title = { Text(stringResource(R.string.webhook_test_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.webhook_test_body))
                    Spacer(Modifier.height(Spacing.sm))
                    OutlinedTextField(
                        value = testMessage,
                        onValueChange = { testMessage = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.webhook_test_message)) },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.test(testMessage)
                    testing = false
                    testMessage = ""
                }) {
                    Text(stringResource(R.string.webhook_test_send))
                }
            },
            dismissButton = {
                TextButton(onClick = { testing = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    if (rotating) {
        AlertDialog(
            onDismissRequest = { rotating = false },
            title = { Text(stringResource(R.string.webhook_rotate_confirm_title)) },
            text = { Text(stringResource(R.string.webhook_rotate_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.rotateSecret()
                    rotating = false
                }) {
                    Text(stringResource(R.string.webhook_rotate))
                }
            },
            dismissButton = {
                TextButton(onClick = { rotating = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.webhook_delete_confirm_title)) },
            text = { Text(stringResource(R.string.webhook_delete_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete()
                    deleting = false
                }) {
                    Text(stringResource(R.string.webhook_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    state.deliveryDetail?.let { detail ->
        ModalBottomSheet(onDismissRequest = viewModel::closeDelivery) {
            Column(Modifier.padding(Spacing.lg)) {
                Text(
                    text = stringResource(R.string.webhook_delivery_detail_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(Spacing.sm))
                InfoRow(label = stringResource(R.string.webhook_delivery_event), value = detail.delivery.eventType)
                InfoRow(
                    label = stringResource(R.string.webhook_delivery_status),
                    value = deliveryStatusLabel(detail.delivery.status),
                )
                InfoRow(
                    label = stringResource(R.string.webhook_delivery_attempts),
                    value = "${detail.delivery.attempts}/${detail.delivery.maxAttempts}",
                )
                InfoRow(
                    label = stringResource(R.string.webhook_delivery_http_status),
                    value = detail.delivery.lastHttpStatus?.toString() ?: "—",
                )
                detail.delivery.lastError?.let { error ->
                    InfoRow(label = stringResource(R.string.webhook_delivery_last_error), value = error)
                }
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.webhook_attempts_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                detail.attempts.forEach { attempt ->
                    HorizontalDivider(Modifier.padding(vertical = Spacing.xs))
                    InfoRow(
                        label = stringResource(R.string.webhook_attempt_number, attempt.attemptNumber),
                        value = attempt.result,
                    )
                    InfoRow(
                        label = stringResource(R.string.webhook_delivery_http_status),
                        value = attempt.httpStatus?.toString() ?: "—",
                    )
                }
                if (detail.delivery.status.isRetryable) {
                    Spacer(Modifier.height(Spacing.sm))
                    TextButton(onClick = { viewModel.retryDelivery(detail.delivery.id) }) {
                        Text(stringResource(R.string.webhook_delivery_retry))
                    }
                }
                Spacer(Modifier.height(Spacing.lg))
            }
        }
    }
}

@Composable
private fun WebhookInfoCard(webhook: WebhookInfo) {
    SectionCard(title = webhook.name) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = webhook.url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(Spacing.xs))
            StatusChip(
                text = webhookStatusLabel(webhook.status),
                tone = webhookStatusTone(webhook.status),
            )
        }
        HorizontalDivider(Modifier.padding(vertical = Spacing.sm))
        InfoRow(
            label = stringResource(R.string.webhook_payload_version),
            value = webhook.payloadVersion,
        )
        InfoRow(
            label = stringResource(R.string.webhook_secret_masked),
            value = webhook.secretMasked.ifBlank { "—" },
        )
        InfoRow(
            label = stringResource(R.string.webhook_filter_devices),
            value = if (webhook.deviceIds.isEmpty()) {
                stringResource(R.string.webhook_filter_all)
            } else {
                webhook.deviceIds.joinToString(", ")
            },
        )
        InfoRow(
            label = stringResource(R.string.webhook_filter_api_keys),
            value = if (webhook.apiKeyIds.isEmpty()) {
                stringResource(R.string.webhook_filter_all)
            } else {
                webhook.apiKeyIds.joinToString(", ")
            },
        )
        InfoRow(
            label = stringResource(R.string.webhooks_last_delivery),
            value = webhook.lastDeliveryAt?.let(TimeFormat::isoDateTime)?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.webhooks_never_delivered),
        )
        Spacer(Modifier.height(Spacing.sm))
        Text(
            text = stringResource(R.string.webhook_events_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = webhook.events.joinToString(", "),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun WebhookActions(
    webhook: WebhookInfo,
    busy: Boolean,
    canManage: Boolean,
    onEdit: () -> Unit,
    onTest: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRotate: () -> Unit,
    onDelete: () -> Unit,
) {
    if (!canManage) {
        Text(
            text = stringResource(R.string.webhooks_manage_forbidden),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        TextButton(onClick = onEdit, enabled = !busy) {
            Text(stringResource(R.string.webhook_edit))
        }
        TextButton(onClick = onTest, enabled = !busy && webhook.isActive) {
            Text(stringResource(R.string.webhook_test_send))
        }
        if (webhook.isActive) {
            TextButton(onClick = onPause, enabled = !busy) {
                Text(stringResource(R.string.device_pause))
            }
        } else {
            TextButton(onClick = onResume, enabled = !busy) {
                Text(stringResource(R.string.device_resume))
            }
        }
        TextButton(onClick = onRotate, enabled = !busy) {
            Text(stringResource(R.string.webhook_rotate))
        }
        TextButton(onClick = onDelete, enabled = !busy) {
            Text(
                text = stringResource(R.string.webhook_delete),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun DeliveriesSection(
    deliveries: List<WebhookDeliveryInfo>,
    onOpen: (String) -> Unit,
) {
    SectionCard(title = stringResource(R.string.webhook_deliveries_title)) {
        if (deliveries.isEmpty()) {
            Text(
                text = stringResource(R.string.webhook_deliveries_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            deliveries.forEach { delivery ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(delivery.id) }
                        .padding(vertical = Spacing.xs),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(delivery.eventType, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = delivery.createdAt?.let(TimeFormat::isoDateTime).orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusChip(
                            text = deliveryStatusLabel(delivery.status),
                            tone = deliveryStatusTone(delivery.status),
                        )
                    }
                    HorizontalDivider(Modifier.padding(top = Spacing.xs))
                }
            }
        }
    }
}