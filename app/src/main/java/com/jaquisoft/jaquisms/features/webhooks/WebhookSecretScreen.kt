package com.jaquisoft.jaquisms.features.webhooks

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.PendingNotice
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.ScreenTitle
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.security.SecureClipboard
import com.jaquisoft.jaquisms.core.security.SecureWindowEffect

@Composable
fun WebhookSecretScreen(
    onDone: () -> Unit,
    viewModel: WebhookSecretViewModel = hiltViewModel(),
) {
    SecureWindowEffect()
    val issued by viewModel.issued.collectAsStateWithLifecycle()
    val scopeFailed by viewModel.scopeFailed.collectAsStateWithLifecycle()
    val current = issued
    var copied by remember { mutableStateOf(false) }
    var lastCopied by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    DisposableEffect(Unit) {
        onDispose { lastCopied?.let { SecureClipboard.clearIfMatches(context, it) } }
    }

    BackHandler {
        viewModel.discard()
        onDone()
    }

    if (current == null) {
        Column(modifier = Modifier.fillMaxSize().padding(Spacing.xl)) {
            ScreenTitle(title = stringResource(R.string.webhook_secret_title))
            Spacer(Modifier.height(Spacing.lg))
            PendingNotice(text = stringResource(R.string.webhook_secret_unavailable))
            Spacer(Modifier.height(Spacing.lg))
            PrimaryActionButton(
                text = stringResource(R.string.common_close),
                onClick = onDone,
            )
        }
        return
    }

    val secret = current
    var confirmed by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xl),
    ) {
        ScreenTitle(
            title = stringResource(R.string.webhook_secret_title),
            subtitle = stringResource(R.string.webhook_secret_subtitle),
        )
        Spacer(Modifier.height(Spacing.lg))

        Text(
            text = stringResource(R.string.webhook_secret_warning),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.height(Spacing.lg))

        SectionCard(title = stringResource(R.string.webhook_secret_details)) {
            InfoRow(label = stringResource(R.string.webhook_field_name), value = secret.webhook.name)
            InfoRow(label = stringResource(R.string.webhook_url_label), value = secret.webhook.url)
            InfoRow(
                label = stringResource(R.string.webhook_events_title),
                value = secret.webhook.events.joinToString(", "),
            )
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = stringResource(R.string.webhook_secret_signature),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.xs))
            SelectionContainer {
                Text(
                    text = secret.secret,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Spacer(Modifier.height(Spacing.sm))
            TextButton(
                onClick = {
                    SecureClipboard.copy(
                        context = context,
                        label = context.getString(R.string.webhook_secret_clip_label),
                        value = secret.secret,
                        sensitive = true,
                    )
                    copied = true
                    lastCopied = secret.secret
                },
            ) {
                Text(
                    if (copied) {
                        stringResource(R.string.apikey_created_copied)
                    } else {
                        stringResource(R.string.webhook_secret_copy)
                    },
                )
            }
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.webhook_secret_headers)) {
            Text(
                text = stringResource(R.string.webhook_secret_headers_body),
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Spacer(Modifier.height(Spacing.md))
        PendingNotice(text = stringResource(R.string.webhook_secret_store_note))
        if (scopeFailed) {
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = stringResource(R.string.webhook_sms_scope_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Spacer(Modifier.height(Spacing.lg))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(selected = confirmed, onClick = { confirmed = !confirmed }),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = confirmed,
                onCheckedChange = { confirmed = it },
            )
            Text(
                text = stringResource(R.string.webhook_secret_confirm),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(Spacing.md))
        PrimaryActionButton(
            text = stringResource(R.string.webhook_secret_continue),
            onClick = {
                viewModel.discard()
                onDone()
            },
            enabled = confirmed,
        )
        Spacer(Modifier.height(Spacing.xl))
    }
}