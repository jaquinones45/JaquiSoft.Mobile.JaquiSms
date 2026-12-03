package com.jaquisoft.jaquisms.features.pending

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ScheduleSend
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.ConfirmDialog
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.EmptyState
import com.jaquisoft.jaquisms.core.designsystem.InlineError
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.domain.model.ServerMessage

@Composable
fun PendingScreen(
    onBack: () -> Unit,
    onOpenMessage: (String) -> Unit,
    viewModel: PendingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var cancelTarget by remember { mutableStateOf<ServerMessage?>(null) }

    DetailScaffold(title = stringResource(R.string.pending_title), onBack = onBack) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(modifier = Modifier.padding(horizontal = Spacing.lg)) {
                Text(
                    text = stringResource(R.string.pending_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.error?.let {
                    Spacer(Modifier.height(Spacing.sm))
                    InlineError(
                        text = it,
                        retryLabel = stringResource(R.string.common_retry),
                        onRetry = viewModel::load,
                    )
                }
                state.notice?.let { notice ->
                    Spacer(Modifier.height(Spacing.sm))
                    InlineError(
                        text = stringResource(
                            if (notice == "cancelled") {
                                R.string.pending_cancelled
                            } else {
                                R.string.pending_not_cancellable
                            },
                        ),
                    )
                    TextButton(onClick = viewModel::clearNotice) {
                        Text(stringResource(R.string.common_close))
                    }
                }
                Spacer(Modifier.height(Spacing.sm))
            }

            if (state.items.isEmpty() && !state.loading) {
                EmptyState(
                    icon = Icons.Outlined.ScheduleSend,
                    title = stringResource(R.string.pending_title),
                    body = stringResource(R.string.pending_empty),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = Spacing.lg,
                        end = Spacing.lg,
                        top = Spacing.xs,
                        bottom = Spacing.lg,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    items(state.items, key = { it.messageId }) { message ->
                        SectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = message.recipient,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = TimeFormat.isoDateTime(message.createdAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusChip(
                                    text = message.status.replace('_', ' '),
                                    tone = pendingTone(message.status),
                                )
                            }
                            Spacer(Modifier.height(Spacing.xs))
                            Text(
                                text = listOfNotNull(
                                    message.deviceId.take(8),
                                    "${message.estimatedSegments} seg",
                                    message.environment,
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(Spacing.sm))
                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                OutlinedButton(
                                    onClick = { onOpenMessage(message.messageId) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(stringResource(R.string.detail_title))
                                }
                                if (message.isCancellable) {
                                    OutlinedButton(
                                        onClick = {
                                            cancelTarget = message
                                        },
                                        enabled = state.cancellingId == null,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(stringResource(R.string.pending_cancel))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    cancelTarget?.let { target ->
        ConfirmDialog(
            title = stringResource(R.string.pending_cancel_title),
            body = stringResource(R.string.pending_cancel_body),
            confirmLabel = stringResource(R.string.pending_cancel),
            destructive = true,
            onConfirm = {
                viewModel.cancel(target.messageId, null) { }
                cancelTarget = null
            },
            onDismiss = { cancelTarget = null },
        )
    }
}

private fun pendingTone(status: String): StatusTone = when (status) {
    "QUEUED", "WAITING_FOR_DEVICE", "RESERVED" -> StatusTone.WARNING
    "ACCEPTED" -> StatusTone.NEUTRAL
    "SENDING" -> StatusTone.SUCCESS
    else -> StatusTone.NEUTRAL
}