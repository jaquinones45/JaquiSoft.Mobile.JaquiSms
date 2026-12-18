package com.jaquisoft.jaquisms.features.webhooks

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.LoadingState
import com.jaquisoft.jaquisms.core.designsystem.PendingNotice
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.domain.model.ApiKeyScopes
import com.jaquisoft.jaquisms.domain.model.WebhookEvents
import com.jaquisoft.jaquisms.features.auth.message

@Composable
fun WebhookWizardScreen(
    onBack: () -> Unit,
    onCreated: () -> Unit,
    onSaved: () -> Unit,
    viewModel: WebhookWizardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.goToSecret) {
        if (state.goToSecret) {
            viewModel.consumeSecretNavigation()
            onCreated()
        }
    }

    LaunchedEffect(state.saved) {
        if (state.saved) {
            onSaved()
        }
    }

    DetailScaffold(
        title = stringResource(
            if (state.editing) R.string.webhook_wizard_edit_title else R.string.webhook_wizard_title,
        ),
        onBack = onBack,
    ) { padding ->
        if (state.loadingExisting) {
            LoadingState(label = stringResource(R.string.webhook_loading))
        } else if (state.editing && state.existing == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(Spacing.xl),
            ) {
                state.error?.let { error ->
                    Text(
                        text = error.message(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                TextButton(onClick = viewModel::load) {
                    Text(stringResource(R.string.common_retry))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.xl),
            ) {
                Text(
                    text = stringResource(R.string.apikey_step_counter, state.step),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stepTitle(state.step),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(Modifier.height(Spacing.lg))

                when (state.step) {
                    1 -> BasicsStep(state, viewModel)
                    2 -> EventsStep(state, viewModel)
                    3 -> FiltersStep(state, viewModel)
                    4 -> ReviewStep(state)
                    else -> ConfirmStep(state)
                }

                state.stepError?.let { message ->
                    Spacer(Modifier.height(Spacing.md))
                    Text(
                        text = stringResource(message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                state.error?.let { error ->
                    Spacer(Modifier.height(Spacing.md))
                    Text(
                        text = error.message(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (state.scopeError != null) {
                    Spacer(Modifier.height(Spacing.md))
                    Text(
                        text = stringResource(R.string.webhook_sms_scope_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Spacer(Modifier.height(Spacing.xl))
                if (state.step < 5) {
                    PrimaryActionButton(
                        text = stringResource(R.string.apikey_next),
                        onClick = viewModel::next,
                    )
                } else {
                    PrimaryActionButton(
                        text = stringResource(
                            if (state.editing) R.string.webhook_wizard_save else R.string.webhook_wizard_create,
                        ),
                        onClick = viewModel::submit,
                        loading = state.submitting,
                        enabled = state.canManage,
                    )
                }
                if (state.step > 1) {
                    TextButton(onClick = viewModel::back, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.common_back))
                    }
                }
                Spacer(Modifier.height(Spacing.xl))
            }
        }
    }
}

@Composable
private fun stepTitle(step: Int): String = stringResource(
    when (step) {
        1 -> R.string.webhook_step_basics
        2 -> R.string.webhook_step_events
        3 -> R.string.webhook_step_filters
        4 -> R.string.webhook_step_review
        else -> R.string.webhook_step_confirm
    },
)

@Composable
private fun BasicsStep(state: WebhookWizardUiState, viewModel: WebhookWizardViewModel) {
    OutlinedTextField(
        value = state.name,
        onValueChange = viewModel::setName,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.webhook_field_name)) },
    )
    Spacer(Modifier.height(Spacing.sm))
    OutlinedTextField(
        value = state.description,
        onValueChange = viewModel::setDescription,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.webhook_field_description)) },
    )
    Spacer(Modifier.height(Spacing.sm))
    OutlinedTextField(
        value = state.url,
        onValueChange = viewModel::setUrl,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.webhook_field_url)) },
        supportingText = { Text(stringResource(R.string.webhook_url_hint)) },
    )
    Spacer(Modifier.height(Spacing.sm))
    PendingNotice(text = stringResource(R.string.webhook_ssrf_note))
}

@Composable
private fun EventsStep(state: WebhookWizardUiState, viewModel: WebhookWizardViewModel) {
    Text(
        text = stringResource(R.string.webhook_events_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(Spacing.sm))
    WebhookEvents.ALL.forEach { event ->
        ToggleRow(
            label = event,
            checked = event in state.selectedEvents,
            onToggle = { viewModel.toggleEvent(event) },
        )
    }
}

@Composable
private fun FiltersStep(state: WebhookWizardUiState, viewModel: WebhookWizardViewModel) {
    Text(
        text = stringResource(R.string.webhook_filters_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(Spacing.md))
    SectionCard(title = stringResource(R.string.webhook_filter_devices)) {
        if (state.devices.isEmpty()) {
            Text(
                text = stringResource(R.string.webhook_filters_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            state.devices.forEach { device ->
                ToggleRow(
                    label = device.name,
                    checked = device.id in state.selectedDeviceIds,
                    onToggle = { viewModel.toggleDevice(device.id) },
                )
            }
        }
    }
    Spacer(Modifier.height(Spacing.md))
    SectionCard(title = stringResource(R.string.webhook_filter_api_keys)) {
        if (state.apiKeys.isEmpty()) {
            Text(
                text = stringResource(R.string.webhook_filters_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            state.apiKeys.forEach { key ->
                ToggleRow(
                    label = key.name,
                    checked = key.id in state.selectedApiKeyIds,
                    onToggle = { viewModel.toggleApiKey(key.id) },
                )
                if (key.id in state.selectedApiKeyIds) {
                    when {
                        ApiKeyScopes.SMS_READ in key.scopes ->
                            ScopeNote(stringResource(R.string.webhook_sms_scope_present))

                        !key.isMutable ->
                            ScopeNote(stringResource(R.string.webhook_sms_scope_immutable))

                        !state.canManageKeys ->
                            ScopeNote(stringResource(R.string.webhook_sms_scope_no_permission))

                        else -> {
                            ToggleRow(
                                label = stringResource(R.string.webhook_sms_scope_toggle),
                                checked = key.id in state.smsReadGrants,
                                onToggle = { viewModel.toggleSmsReadGrant(key.id) },
                                modifier = Modifier.padding(start = Spacing.lg),
                            )
                            ScopeNote(text = stringResource(R.string.webhook_sms_scope_toggle_hint))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewStep(state: WebhookWizardUiState) {
    SectionCard(title = stringResource(R.string.webhook_step_review)) {
        InfoRow(label = stringResource(R.string.webhook_field_name), value = state.name.ifBlank { "—" })
        InfoRow(label = stringResource(R.string.webhook_field_url), value = state.url.ifBlank { "—" })
        InfoRow(
            label = stringResource(R.string.webhook_events_count),
            value = state.selectedEvents.size.toString(),
        )
        InfoRow(
            label = stringResource(R.string.webhook_filter_devices),
            value = if (state.selectedDeviceIds.isEmpty()) {
                stringResource(R.string.webhook_filter_all)
            } else {
                state.selectedDeviceIds.size.toString()
            },
        )
        InfoRow(
            label = stringResource(R.string.webhook_filter_api_keys),
            value = if (state.selectedApiKeyIds.isEmpty()) {
                stringResource(R.string.webhook_filter_all)
            } else {
                state.selectedApiKeyIds.size.toString()
            },
        )
        if (state.smsReadGrants.isNotEmpty()) {
            InfoRow(
                label = stringResource(R.string.webhook_sms_scope_review),
                value = stringResource(R.string.webhook_sms_scope_review_value, state.smsReadGrants.size),
            )
        }
    }
    Spacer(Modifier.height(Spacing.md))
    SectionCard(title = stringResource(R.string.webhook_events_title)) {
        Text(
            text = state.selectedEvents.joinToString("\n"),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun ConfirmStep(state: WebhookWizardUiState) {
    SectionCard(title = stringResource(R.string.webhook_step_confirm)) {
        Text(
            text = stringResource(
                if (state.editing) R.string.webhook_confirm_edit_body else R.string.webhook_confirm_body,
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (!state.editing) {
        Spacer(Modifier.height(Spacing.md))
        PendingNotice(text = stringResource(R.string.webhook_secret_once_note))
    }
    if (!state.canManage) {
        Spacer(Modifier.height(Spacing.sm))
        Text(
            text = stringResource(R.string.webhooks_manage_forbidden),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = checked, onValueChange = { onToggle() })
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ScopeNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(start = Spacing.xl, bottom = Spacing.xs),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}