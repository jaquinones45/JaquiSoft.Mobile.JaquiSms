package com.jaquisoft.jaquisms.features.remote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsEventEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsJobEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSegmentEntity
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.PendingNotice
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusRow
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.data.engine.RemoteBlockReason
import com.jaquisoft.jaquisms.features.auth.message
import kotlinx.coroutines.delay

@Composable
fun RemoteSmsScreen(
    onBack: () -> Unit,
    onOpenJob: (String) -> Unit,
    viewModel: RemoteSmsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showTestDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.notice, state.errorCode) {
        if (state.notice != null || state.errorCode != null) {
            delay(5_000)
            viewModel.clearNotice()
        }
    }

    DetailScaffold(title = stringResource(R.string.remote_sms_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
        ) {
            SectionCard(title = stringResource(R.string.remote_sms_state_title)) {
                val decision = state.decision
                val reason = decision?.reason ?: RemoteBlockReason.NOT_LINKED
                StatusRow(
                    label = stringResource(R.string.remote_sms_execution_state),
                    value = if (decision?.allowed == true) {
                        stringResource(R.string.remote_sms_execution_ready)
                    } else {
                        stringResource(reason.labelRes())
                    },
                    tone = when {
                        decision == null -> StatusTone.NEUTRAL
                        decision.allowed -> StatusTone.SUCCESS
                        decision.reason == RemoteBlockReason.OUTSIDE_SEND_WINDOW -> StatusTone.WARNING
                        else -> StatusTone.ERROR
                    },
                )
                InfoRow(
                    stringResource(R.string.remote_sms_pending_events),
                    state.pendingEvents.toString(),
                )
                InfoRow(
                    stringResource(R.string.remote_sms_last_sync),
                    state.syncState.lastResultSyncAt?.let(TimeFormat::dateTime)
                        ?: stringResource(R.string.remote_sms_never),
                )
                Spacer(Modifier.height(Spacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedButton(onClick = viewModel::runNow, enabled = !state.busy) {
                        Text(stringResource(R.string.remote_sms_run_now))
                    }
                    OutlinedButton(onClick = viewModel::syncNow, enabled = !state.busy) {
                        Text(stringResource(R.string.remote_sms_sync_now))
                    }
                }
            }

            Spacer(Modifier.height(Spacing.md))

            SectionCard(title = stringResource(R.string.remote_sms_authorization_title)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.remote_sms_authorization_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = state.settings.executionAuthorized,
                        onCheckedChange = viewModel::setExecutionAuthorized,
                    )
                }
                Spacer(Modifier.height(Spacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.remote_sms_window_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = state.settings.sendWindowEnabled, onCheckedChange = { enabled ->
                        viewModel.setSendWindow(
                            enabled,
                            state.settings.sendWindowStartHour,
                            state.settings.sendWindowEndHour,
                        )
                    })
                }
                Spacer(Modifier.height(Spacing.sm))
                HourRangeEditor(
                    enabled = state.settings.sendWindowEnabled,
                    initialStart = state.settings.sendWindowStartHour,
                    initialEnd = state.settings.sendWindowEndHour,
                    onApply = { start, end ->
                        viewModel.setSendWindow(state.settings.sendWindowEnabled, start, end)
                    },
                )
                Spacer(Modifier.height(Spacing.md))
                InfoRow(
                    stringResource(R.string.remote_sms_max_segments),
                    state.settings.maxSegmentsPerMessage.toString(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedButton(
                        onClick = {
                            viewModel.setMaxSegments(state.settings.maxSegmentsPerMessage - 1)
                        },
                    ) { Text("−") }
                    OutlinedButton(
                        onClick = {
                            viewModel.setMaxSegments(state.settings.maxSegmentsPerMessage + 1)
                        },
                    ) { Text("+") }
                }
            }

            Spacer(Modifier.height(Spacing.md))

            SectionCard(title = stringResource(R.string.remote_sms_test_title)) {
                Text(
                    text = stringResource(R.string.remote_sms_test_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.sm))
                OutlinedButton(onClick = { showTestDialog = true }, enabled = !state.busy) {
                    Text(stringResource(R.string.remote_sms_test_action))
                }
            }

            Spacer(Modifier.height(Spacing.md))

            SectionCard(title = stringResource(R.string.remote_sms_history_title)) {
                if (state.jobs.isEmpty()) {
                    Text(
                        text = stringResource(R.string.remote_sms_history_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.jobs.forEachIndexed { index, job ->
                        if (index > 0) HorizontalDivider()
                        JobRow(job = job, onClick = { onOpenJob(job.jobId) })
                    }
                }
            }

            state.notice?.let {
                Spacer(Modifier.height(Spacing.md))
                PendingNotice(stringResource(it))
            }
            state.errorCode?.let {
                Spacer(Modifier.height(Spacing.md))
                PendingNotice(it.message())
            }
        }
    }

    if (showTestDialog) {
        TestSmsDialog(
            onDismiss = { showTestDialog = false },
            onSend = { phone, message ->
                showTestDialog = false
                viewModel.sendTest(phone, message)
            },
        )
    }
}

@Composable
private fun JobRow(job: RemoteSmsJobEntity, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = job.phoneMasked, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = TimeFormat.dateTime(job.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(job.status.labelRes()),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun HourRangeEditor(
    enabled: Boolean,
    initialStart: Int,
    initialEnd: Int,
    onApply: (Int, Int) -> Unit,
) {
    var start by rememberSaveable(initialStart) { mutableStateOf(initialStart.toString()) }
    var end by rememberSaveable(initialEnd) { mutableStateOf(initialEnd.toString()) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        OutlinedTextField(
            value = start,
            onValueChange = { start = it.filter(Char::isDigit).take(2) },
            label = { Text(stringResource(R.string.remote_sms_window_start)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = end,
            onValueChange = { end = it.filter(Char::isDigit).take(2) },
            label = { Text(stringResource(R.string.remote_sms_window_end)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(
            onClick = {
                val startHour = start.toIntOrNull() ?: return@OutlinedButton
                val endHour = end.toIntOrNull() ?: return@OutlinedButton
                onApply(startHour, endHour)
            },
            enabled = enabled,
        ) {
            Text(stringResource(R.string.remote_sms_window_apply))
        }
    }
}

@Composable
private fun TestSmsDialog(onDismiss: () -> Unit, onSend: (String, String) -> Unit) {
    var phone by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.remote_sms_test_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.remote_sms_test_warning),
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(Spacing.sm))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(stringResource(R.string.remote_sms_test_phone)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                )
                Spacer(Modifier.height(Spacing.sm))
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text(stringResource(R.string.remote_sms_test_message)) },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSend(phone, message) },
                enabled = phone.isNotBlank() && message.isNotBlank(),
            ) {
                Text(stringResource(R.string.remote_sms_test_send))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
fun RemoteSmsDetailScreen(
    onBack: () -> Unit,
    viewModel: RemoteSmsDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DetailScaffold(title = stringResource(R.string.remote_sms_detail_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
        ) {
            val job = state.job
            if (job == null) {
                PendingNotice(stringResource(R.string.remote_sms_history_empty))
                return@Column
            }
            SectionCard(title = stringResource(R.string.remote_sms_detail_job)) {
                StatusRow(
                    label = stringResource(R.string.remote_sms_detail_status),
                    value = stringResource(job.status.labelRes()),
                    tone = job.status.tone(),
                )
                InfoRow(stringResource(R.string.remote_sms_detail_recipient), job.phoneMasked)
                InfoRow(
                    stringResource(R.string.remote_sms_detail_segments),
                    buildString {
                        append(job.estimatedSegments)
                        job.actualSegments?.let { append(" / ").append(it) }
                    },
                )
                InfoRow(
                    stringResource(R.string.remote_sms_detail_created),
                    TimeFormat.dateTime(job.createdAt),
                )
                job.errorCode?.let {
                    InfoRow(stringResource(R.string.remote_sms_detail_error), it)
                }
            }

            Spacer(Modifier.height(Spacing.md))

            SectionCard(title = stringResource(R.string.remote_sms_detail_parts)) {
                if (state.segments.isEmpty()) {
                    Text(
                        text = stringResource(R.string.remote_sms_detail_no_parts),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.segments.forEach { SegmentRow(it) }
                }
            }

            Spacer(Modifier.height(Spacing.md))

            SectionCard(title = stringResource(R.string.remote_sms_detail_events)) {
                if (state.events.isEmpty()) {
                    Text(
                        text = stringResource(R.string.remote_sms_detail_no_events),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.events.forEach { EventRow(it) }
                }
            }
        }
    }
}

@Composable
private fun SegmentRow(segment: RemoteSmsSegmentEntity) {
    InfoRow(
        label = stringResource(R.string.remote_sms_detail_part, segment.index + 1, segment.total),
        value = segment.status,
    )
}

@Composable
private fun EventRow(event: RemoteSmsEventEntity) {
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
        Text(text = event.status, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = "${TimeFormat.dateTime(event.occurredAt)} · ${event.state}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun RemoteBlockReason.labelRes(): Int = when (this) {
    RemoteBlockReason.NONE -> R.string.remote_sms_execution_ready
    RemoteBlockReason.NOT_LINKED -> R.string.remote_block_not_linked
    RemoteBlockReason.GATEWAY_STOPPED -> R.string.remote_block_gateway_stopped
    RemoteBlockReason.GATEWAY_NOT_READY -> R.string.remote_block_gateway_not_ready
    RemoteBlockReason.PERMISSION_REQUIRED -> R.string.remote_block_permission
    RemoteBlockReason.LOCAL_NOT_AUTHORIZED -> R.string.remote_block_local_authorization
    RemoteBlockReason.LOCAL_ENGINE_DISABLED -> R.string.remote_block_local_engine
    RemoteBlockReason.SERVER_DISABLED -> R.string.remote_block_server_disabled
    RemoteBlockReason.SERVER_GATEWAY_DISABLED -> R.string.remote_block_server_gateway
    RemoteBlockReason.NO_SIM -> R.string.remote_block_no_sim
    RemoteBlockReason.OUTSIDE_SEND_WINDOW -> R.string.remote_block_window
}

private fun String.labelRes(): Int = when (this) {
    "CLAIMED" -> R.string.remote_status_claimed
    "ACCEPTED" -> R.string.remote_status_accepted
    "STARTED" -> R.string.remote_status_started
    "SENT" -> R.string.remote_status_sent
    "DELIVERED" -> R.string.remote_status_delivered
    "FAILED" -> R.string.remote_status_failed
    "UNKNOWN" -> R.string.remote_status_unknown
    "REJECTED" -> R.string.remote_status_rejected
    "EXPIRED" -> R.string.remote_status_expired
    "CANCELLED" -> R.string.remote_status_cancelled
    else -> R.string.remote_status_unknown
}

private fun String.tone(): StatusTone = when (this) {
    "DELIVERED" -> StatusTone.SUCCESS
    "SENT" -> StatusTone.SUCCESS
    "FAILED" -> StatusTone.ERROR
    "REJECTED", "EXPIRED", "CANCELLED" -> StatusTone.WARNING
    else -> StatusTone.NEUTRAL
}
