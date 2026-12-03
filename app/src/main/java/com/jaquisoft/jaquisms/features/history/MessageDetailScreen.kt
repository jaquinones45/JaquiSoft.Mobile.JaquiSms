package com.jaquisoft.jaquisms.features.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.LoadingState
import com.jaquisoft.jaquisms.core.designsystem.PendingNotice
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.utils.PhoneNumberValidator
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.data.repository.SmsMessageDetail
import com.jaquisoft.jaquisms.domain.model.ServerMessage
import com.jaquisoft.jaquisms.domain.model.ServerMessageEvent
import com.jaquisoft.jaquisms.domain.model.SmsErrorCode
import com.jaquisoft.jaquisms.domain.model.SmsEvent
import com.jaquisoft.jaquisms.domain.model.SmsMessage
import com.jaquisoft.jaquisms.domain.model.SmsMessagePart
import com.jaquisoft.jaquisms.domain.model.SmsPartStatus
import com.jaquisoft.jaquisms.domain.model.SmsStateMachine
import com.jaquisoft.jaquisms.domain.model.SmsStatus
import com.jaquisoft.jaquisms.features.sms.smsEncodingLabel
import com.jaquisoft.jaquisms.features.sms.smsErrorText
import com.jaquisoft.jaquisms.features.sms.smsEventLabel
import com.jaquisoft.jaquisms.features.sms.smsSourceLabel
import com.jaquisoft.jaquisms.features.sms.smsStatusLabel
import com.jaquisoft.jaquisms.features.sms.smsStatusTone

@Composable
fun MessageDetailScreen(
    onBack: () -> Unit,
    viewModel: MessageDetailViewModel = hiltViewModel(),
) {
    val detail by viewModel.detail.collectAsStateWithLifecycle()
    val server by viewModel.server.collectAsStateWithLifecycle()
    var showCancelDialog by rememberSaveable { mutableStateOf(false) }
    var cancelServerTarget by rememberSaveable { mutableStateOf(false) }

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text(stringResource(R.string.detail_cancel_title)) },
            text = { Text(stringResource(R.string.detail_cancel_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (cancelServerTarget) {
                            viewModel.cancelServer()
                        } else {
                            viewModel.cancel()
                        }
                        showCancelDialog = false
                    },
                ) {
                    Text(stringResource(R.string.detail_cancel_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    DetailScaffold(title = stringResource(R.string.detail_title), onBack = onBack) { padding ->
        val current = detail
        if (current == null && server.loading) {
            LoadingState(
                label = stringResource(R.string.detail_loading),
                modifier = Modifier.padding(padding),
            )
        } else if (current == null && server.message == null) {
            Column(modifier = Modifier.fillMaxSize().padding(padding).padding(Spacing.lg)) {
                PendingNotice(text = stringResource(R.string.detail_server_unavailable))
                server.error?.let {
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(Spacing.md))
                OutlinedButton(onClick = viewModel::loadServer, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.common_retry))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.lg),
            ) {
                if (current != null) {
                    MessageHeader(current)
                    Spacer(Modifier.height(Spacing.md))
                    SectionCard(title = stringResource(R.string.detail_message)) {
                        Text(
                            text = current.message.message,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    if (current.message.status == SmsStatus.UNKNOWN) {
                        Spacer(Modifier.height(Spacing.md))
                        PendingNotice(text = stringResource(R.string.detail_unknown_note))
                    }

                    if (current.parts.isNotEmpty()) {
                        Spacer(Modifier.height(Spacing.md))
                        SectionCard(title = stringResource(R.string.detail_parts)) {
                            current.parts.sortedBy { it.partIndex }.forEach { part ->
                                PartRow(part)
                            }
                        }
                    }

                    Spacer(Modifier.height(Spacing.md))
                    SectionCard(title = stringResource(R.string.detail_timeline)) {
                        if (current.events.isEmpty()) {
                            Text(
                                text = stringResource(R.string.detail_timeline_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            current.events.sortedBy { it.createdAt }.forEach { event ->
                                EventRow(event)
                            }
                        }
                    }

                    Spacer(Modifier.height(Spacing.md))
                    SectionCard(title = stringResource(R.string.detail_timestamps)) {
                        TimestampRows(current.message)
                    }

                    if (SmsStateMachine.isCancellable(current.message.status)) {
                        Spacer(Modifier.height(Spacing.lg))
                        OutlinedButton(
                            onClick = {
                                cancelServerTarget = false
                                showCancelDialog = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.detail_cancel))
                        }
                    }
                }

                server.message?.let { message ->
                    Spacer(Modifier.height(Spacing.md))
                    ServerHeader(message)
                    Spacer(Modifier.height(Spacing.md))
                    SectionCard(title = stringResource(R.string.detail_server_segments)) {
                        if (message.segments.isEmpty()) {
                            Text(
                                text = stringResource(R.string.detail_timeline_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            message.segments.forEach { segment ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "#${segment.index}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = segment.status.replace('_', ' '),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    segment.nativeResultCode?.let {
                                        Text(
                                            text = " · $it",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(Spacing.md))
                    SectionCard(title = stringResource(R.string.detail_server_timeline)) {
                        if (server.events.isEmpty()) {
                            Text(
                                text = stringResource(R.string.detail_timeline_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            server.events.sortedBy { it.occurredAt }.forEach { event ->
                                ServerEventRow(event)
                            }
                        }
                    }
                    if (server.notice != null) {
                        Spacer(Modifier.height(Spacing.sm))
                        PendingNotice(
                            text = stringResource(
                                if (server.notice == "cancelled") {
                                    R.string.pending_cancelled
                                } else {
                                    R.string.pending_not_cancellable
                                },
                            ),
                        )
                    }
                    if (message.isCancellable) {
                        Spacer(Modifier.height(Spacing.lg))
                        OutlinedButton(
                            onClick = {
                                cancelServerTarget = true
                                showCancelDialog = true
                            },
                            enabled = !server.cancelling,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.detail_cancel))
                        }
                    }
                }
                Spacer(Modifier.height(Spacing.xl))
            }
        }
    }
}

@Composable
private fun MessageHeader(detail: SmsMessageDetail) {
    val message = detail.message
    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = PhoneNumberValidator.mask(message.phoneNumber),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            StatusChip(
                text = smsStatusLabel(message.status),
                tone = smsStatusTone(message.status),
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        InfoRow(
            stringResource(R.string.detail_encoding),
            smsEncodingLabel(message.encoding),
        )
        InfoRow(
            stringResource(R.string.detail_segments),
            "${message.segmentCount} · ${message.characterCount} " +
                stringResource(R.string.detail_characters),
        )
        InfoRow(
            stringResource(R.string.detail_sim),
            message.subscriptionId?.let { stringResource(R.string.history_sim_label, it) }
                ?: stringResource(R.string.history_sim_unknown),
        )
        InfoRow(
            stringResource(R.string.detail_source),
            smsSourceLabel(message.source),
        )
        if (message.errorCode != null) {
            InfoRow(
                stringResource(R.string.detail_error),
                smsErrorText(message.errorCode),
            )
        }
    }
}

@Composable
private fun ServerHeader(message: ServerMessage) {
    SectionCard(title = stringResource(R.string.detail_server_section)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message.recipient,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            StatusChip(
                text = message.status.replace('_', ' '),
                tone = serverTone(message.status),
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        InfoRow(stringResource(R.string.detail_created), TimeFormat.isoDateTime(message.createdAt))
        message.acceptedAt?.let {
            InfoRow(stringResource(R.string.detail_queued), TimeFormat.isoDateTime(it))
        }
        message.sendingAt?.let {
            InfoRow(stringResource(R.string.detail_processing), TimeFormat.isoDateTime(it))
        }
        message.sentAt?.let {
            InfoRow(stringResource(R.string.detail_sent), TimeFormat.isoDateTime(it))
        }
        message.deliveredAt?.let {
            InfoRow(stringResource(R.string.detail_delivered), TimeFormat.isoDateTime(it))
        }
        message.failedAt?.let {
            InfoRow(stringResource(R.string.detail_failed), TimeFormat.isoDateTime(it))
        }
        message.cancelledAt?.let {
            InfoRow(stringResource(R.string.detail_cancel), TimeFormat.isoDateTime(it))
        }
        InfoRow(
            stringResource(R.string.detail_segments),
            "${message.estimatedSegments} / ${message.actualSegments ?: "—"}",
        )
        InfoRow(stringResource(R.string.detail_encoding), message.encoding)
        InfoRow(stringResource(R.string.detail_server_attempts), message.attemptCount.toString())
        InfoRow(
            stringResource(R.string.detail_server_environment),
            message.environment ?: "—",
        )
        InfoRow(
            stringResource(R.string.detail_server_api_key),
            message.apiKeyId?.take(12) ?: "—",
        )
        message.errorCode?.let {
            InfoRow(stringResource(R.string.detail_server_error_code), it)
        }
        message.errorMessage?.let {
            InfoRow(stringResource(R.string.detail_error), it)
        }
    }
}

@Composable
private fun ServerEventRow(event: ServerMessageEvent) {
    Column(modifier = Modifier.padding(vertical = Spacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = event.newStatus.replace('_', ' '),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = TimeFormat.isoDateTime(event.occurredAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = listOfNotNull(event.source, event.errorCode).joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun serverTone(status: String): StatusTone = when (status) {
    "DELIVERED" -> StatusTone.SUCCESS
    "FAILED", "CANCELLED", "EXPIRED" -> StatusTone.ERROR
    "SENT", "SENDING" -> StatusTone.SUCCESS
    "UNKNOWN" -> StatusTone.WARNING
    else -> StatusTone.WARNING
}

@Composable
private fun TimestampRows(message: SmsMessage) {
    InfoRow(stringResource(R.string.detail_created), TimeFormat.dateTime(message.createdAt))
    message.queuedAt?.let { InfoRow(stringResource(R.string.detail_queued), TimeFormat.dateTime(it)) }
    message.processingAt?.let {
        InfoRow(stringResource(R.string.detail_processing), TimeFormat.dateTime(it))
    }
    message.submittedAt?.let {
        InfoRow(stringResource(R.string.detail_submitted), TimeFormat.dateTime(it))
    }
    message.sentAt?.let { InfoRow(stringResource(R.string.detail_sent), TimeFormat.dateTime(it)) }
    message.deliveredAt?.let {
        InfoRow(stringResource(R.string.detail_delivered), TimeFormat.dateTime(it))
    }
    message.failedAt?.let {
        InfoRow(stringResource(R.string.detail_failed), TimeFormat.dateTime(it))
    }
    InfoRow(stringResource(R.string.detail_updated), TimeFormat.dateTime(message.updatedAt))
}

@Composable
private fun PartRow(part: SmsMessagePart) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.detail_part, part.partIndex + 1, part.totalParts),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        StatusChip(
            text = partStatusLabel(part.status),
            tone = partStatusTone(part.status),
        )
    }
}

@Composable
private fun EventRow(event: SmsEvent) {
    Column(modifier = Modifier.padding(vertical = Spacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = smsEventLabel(event.type),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = TimeFormat.dateTime(event.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SmsErrorCode.fromStorage(event.errorCode)?.let { code ->
            Text(
                text = smsErrorText(code),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun partStatusLabel(status: SmsPartStatus): String = stringResource(
    when (status) {
        SmsPartStatus.PENDING -> R.string.part_status_pending
        SmsPartStatus.SUBMITTED -> R.string.part_status_submitted
        SmsPartStatus.SENT -> R.string.part_status_sent
        SmsPartStatus.DELIVERED -> R.string.part_status_delivered
        SmsPartStatus.FAILED -> R.string.part_status_failed
        SmsPartStatus.UNKNOWN -> R.string.part_status_unknown
    },
)

private fun partStatusTone(status: SmsPartStatus): StatusTone = when (status) {
    SmsPartStatus.DELIVERED, SmsPartStatus.SENT -> StatusTone.SUCCESS
    SmsPartStatus.FAILED -> StatusTone.ERROR
    SmsPartStatus.UNKNOWN -> StatusTone.WARNING
    SmsPartStatus.PENDING, SmsPartStatus.SUBMITTED -> StatusTone.WARNING
}