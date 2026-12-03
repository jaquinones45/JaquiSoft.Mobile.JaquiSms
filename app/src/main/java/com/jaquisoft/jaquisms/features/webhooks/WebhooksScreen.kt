package com.jaquisoft.jaquisms.features.webhooks

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.EmptyState
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.LoadingState
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.domain.model.WebhookInfo
import com.jaquisoft.jaquisms.features.auth.message

@Composable
fun WebhooksScreen(
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onOpenWebhook: (String) -> Unit,
    viewModel: WebhooksViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    DetailScaffold(title = stringResource(R.string.webhooks_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            Text(
                text = stringResource(R.string.webhooks_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.lg))

            when {
                state.loading && state.webhooks.isEmpty() ->
                    LoadingState(label = stringResource(R.string.devices_loading))

                state.webhooks.isEmpty() -> EmptyState(
                    icon = Icons.Default.Notifications,
                    title = stringResource(R.string.webhooks_empty_title),
                    body = stringResource(R.string.webhooks_empty_body),
                )

                else -> state.webhooks.forEach { webhook ->
                    WebhookRow(webhook = webhook, onOpen = { onOpenWebhook(webhook.id) })
                    Spacer(Modifier.height(Spacing.sm))
                }
            }

            state.error?.let { error ->
                Spacer(Modifier.height(Spacing.md))
                Text(
                    text = error.message(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = viewModel::load) {
                    Text(stringResource(R.string.common_retry))
                }
            }

            Spacer(Modifier.height(Spacing.lg))
            PrimaryActionButton(
                text = stringResource(R.string.webhooks_create),
                onClick = onCreate,
                enabled = state.canManage,
            )
            if (!state.canManage) {
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.webhooks_manage_forbidden),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

@Composable
private fun WebhookRow(webhook: WebhookInfo, onOpen: () -> Unit) {
    SectionCard {
        Column(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(webhook.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = webhook.url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(Spacing.xs))
                StatusChip(
                    text = webhookStatusLabel(webhook.status),
                    tone = webhookStatusTone(webhook.status),
                )
            }
            HorizontalDivider(Modifier.padding(vertical = Spacing.sm))
            InfoRow(
                label = stringResource(R.string.webhooks_events_count),
                value = webhook.events.size.toString(),
            )
            InfoRow(
                label = stringResource(R.string.webhooks_last_delivery),
                value = webhook.lastDeliveryAt?.let(TimeFormat::isoDateTime)?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.webhooks_never_delivered),
            )
        }
    }
}