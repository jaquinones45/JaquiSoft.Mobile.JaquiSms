package com.jaquisoft.jaquisms.features.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.EmptyState
import com.jaquisoft.jaquisms.core.designsystem.InlineError
import com.jaquisoft.jaquisms.core.designsystem.LoadingState
import com.jaquisoft.jaquisms.core.designsystem.ScreenTitle
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.utils.PhoneNumberValidator
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.domain.model.ServerMessage
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import com.jaquisoft.jaquisms.domain.model.SmsMessage
import com.jaquisoft.jaquisms.domain.model.SmsStatus
import com.jaquisoft.jaquisms.features.auth.message
import com.jaquisoft.jaquisms.features.sms.smsErrorText
import com.jaquisoft.jaquisms.features.sms.smsStatusLabel
import com.jaquisoft.jaquisms.features.sms.smsStatusTone

@Composable
fun HistoryScreen(
    onOpenDetail: (String) -> Unit,
) {
    var server by rememberSaveable { mutableStateOf(true) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(
                start = Spacing.xl,
                end = Spacing.xl,
                top = Spacing.xl,
            ),
        ) {
            ScreenTitle(title = stringResource(R.string.history_title))
            Spacer(Modifier.height(Spacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                FilterChip(
                    selected = server,
                    onClick = { server = true },
                    label = { Text(stringResource(R.string.history_source_server)) },
                )
                FilterChip(
                    selected = !server,
                    onClick = { server = false },
                    label = { Text(stringResource(R.string.history_source_local)) },
                )
            }
            Spacer(Modifier.height(Spacing.xs))
        }
        if (server) {
            ServerHistory(onOpenDetail = onOpenDetail)
        } else {
            LocalHistory(onOpenDetail = onOpenDetail)
        }
    }
}

@Composable
private fun ServerHistory(
    onOpenDetail: (String) -> Unit,
    viewModel: ServerHistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.applyFilters()
        onPauseOrDispose { }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.lg)) {
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            label = { Text(stringResource(R.string.history_search_server)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.applyFilters() }),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Spacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            ServerHistoryStatus.entries.forEach { status ->
                FilterChip(
                    selected = state.status == status,
                    onClick = {
                        viewModel.setStatus(status)
                        viewModel.applyFilters()
                    },
                    label = {
                        Text(
                            when (status) {
                                ServerHistoryStatus.ALL -> stringResource(R.string.history_filter_all)
                                ServerHistoryStatus.PENDING -> stringResource(R.string.dashboard_metric_pending)
                                ServerHistoryStatus.DELIVERED -> stringResource(R.string.usage_delivered)
                                ServerHistoryStatus.FAILED -> stringResource(R.string.usage_failed)
                                ServerHistoryStatus.CANCELLED -> stringResource(R.string.remote_status_cancelled)
                                ServerHistoryStatus.UNKNOWN -> stringResource(R.string.usage_unknown)
                            },
                        )
                    },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            listOf<Int?>(null, 7, 30).forEach { days ->
                FilterChip(
                    selected = state.rangeDays == days,
                    onClick = {
                        viewModel.setRangeDays(days)
                        viewModel.applyFilters()
                    },
                    label = {
                        Text(
                            when (days) {
                                null -> stringResource(R.string.history_range_all)
                                7 -> stringResource(R.string.history_range_7d)
                                else -> stringResource(R.string.history_range_30d)
                            },
                        )
                    },
                )
            }
            FilterChip(
                selected = false,
                onClick = viewModel::clearFilters,
                label = { Text(stringResource(R.string.history_clear_filters)) },
            )
        }
        state.error?.let {
            Spacer(Modifier.height(Spacing.xs))
            InlineError(
                text = it.message(),
                retryLabel = stringResource(R.string.common_retry),
                onRetry = viewModel::applyFilters,
            )
        }
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = "${state.items.size} · ${stringResource(R.string.history_source_server)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.xs))

        if (state.loading) {
            LoadingState(label = stringResource(R.string.detail_loading))
        } else if (state.items.isEmpty() && state.error == null) {
            EmptyState(
                icon = Icons.Outlined.Inbox,
                title = stringResource(R.string.history_filters_empty_title),
                body = stringResource(R.string.history_empty_server),
            )
        } else if (state.items.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = Spacing.xs, bottom = Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                items(state.items, key = { it.messageId }) { message ->
                    ServerHistoryItem(message) { onOpenDetail(message.messageId) }
                }
                if (state.nextCursor != null) {
                    item {
                        OutlinedButton(
                            onClick = viewModel::loadMore,
                            enabled = !state.loadingMore,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                if (state.loadingMore) {
                                    stringResource(R.string.status_checking)
                                } else {
                                    stringResource(R.string.history_load_more)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerHistoryItem(message: ServerMessage, onClick: () -> Unit) {
    SectionCard(modifier = Modifier.clickable(onClick = onClick)) {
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
                tone = serverStatusTone(message.status),
            )
        }
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = TimeFormat.isoDateTime(message.createdAt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = listOfNotNull(
                message.messageId.take(10),
                "${message.estimatedSegments} seg",
                message.environment,
                message.apiKeyId?.let { stringResource(R.string.detail_server_api_key) },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        message.errorCode?.let {
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

private fun serverStatusTone(status: String): StatusTone = when (status) {
    "DELIVERED", "SENT" -> StatusTone.SUCCESS
    "FAILED", "CANCELLED", "EXPIRED" -> StatusTone.ERROR
    "UNKNOWN" -> StatusTone.WARNING
    "SENDING" -> StatusTone.SUCCESS
    else -> StatusTone.WARNING
}

@Composable
private fun LocalHistory(
    onOpenDetail: (String) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.lg)) {
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            label = { Text(stringResource(R.string.history_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Spacing.sm))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            StatusFilterChip(
                label = stringResource(R.string.history_filter_all),
                selected = state.status == null,
                onClick = { viewModel.setStatus(null) },
            )
            listOf(
                SmsStatus.SENT,
                SmsStatus.DELIVERED,
                SmsStatus.FAILED,
                SmsStatus.UNKNOWN,
                SmsStatus.CANCELLED,
            ).forEach { status ->
                StatusFilterChip(
                    label = smsStatusLabel(status),
                    selected = state.status == status,
                    onClick = { viewModel.setStatus(status) },
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            StatusFilterChip(
                label = stringResource(R.string.history_range_all),
                selected = state.rangeDays == null,
                onClick = { viewModel.setRangeDays(null) },
            )
            StatusFilterChip(
                label = stringResource(R.string.history_range_7d),
                selected = state.rangeDays == 7,
                onClick = { viewModel.setRangeDays(7) },
            )
            StatusFilterChip(
                label = stringResource(R.string.history_range_30d),
                selected = state.rangeDays == 30,
                onClick = { viewModel.setRangeDays(30) },
            )
            if (state.sims.isNotEmpty()) {
                StatusFilterChip(
                    label = stringResource(R.string.history_filter_sim_all),
                    selected = state.simId == null,
                    onClick = { viewModel.setSim(null) },
                )
                state.sims.forEach { sim ->
                    StatusFilterChip(
                        label = sim.displayName,
                        selected = state.simId == sim.subscriptionId,
                        onClick = { viewModel.setSim(sim.subscriptionId) },
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = stringResource(R.string.history_total, state.totalCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.sm))

        if (state.items.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Inbox,
                title = stringResource(
                    if (state.filtered) {
                        R.string.history_filters_empty_title
                    } else {
                        R.string.history_empty_title
                    },
                ),
                body = stringResource(
                    if (state.filtered) {
                        R.string.history_filters_empty_body
                    } else {
                        R.string.history_empty_body
                    },
                ),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    top = Spacing.xs,
                    bottom = Spacing.lg,
                ),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                items(state.items, key = { it.id }) { record ->
                    HistoryItem(record, state.sims) { onOpenDetail(record.id) }
                }
                if (state.hasMore) {
                    item {
                        OutlinedButton(
                            onClick = viewModel::loadMore,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.history_load_more))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
    )
}

@Composable
private fun HistoryItem(
    record: SmsMessage,
    sims: List<SimSubscription>,
    onClick: () -> Unit,
) {
    SectionCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = PhoneNumberValidator.mask(record.phoneNumber),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            StatusChip(
                text = smsStatusLabel(record.status),
                tone = smsStatusTone(record.status),
            )
        }
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = TimeFormat.dateTime(record.createdAt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = record.message.take(120),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
        )
        Spacer(Modifier.height(Spacing.sm))
        Text(
            text = stringResource(
                R.string.history_item_meta,
                record.segmentCount,
                simName(record.subscriptionId, sims),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (record.errorCode != null) {
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = stringResource(
                    R.string.history_error_detail,
                    smsErrorText(record.errorCode),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun simName(subscriptionId: Int?, sims: List<SimSubscription>): String =
    subscriptionId?.let { id ->
        sims.firstOrNull { it.subscriptionId == id }?.displayName
            ?: stringResource(R.string.history_sim_label, id)
    } ?: stringResource(R.string.history_sim_unknown)
