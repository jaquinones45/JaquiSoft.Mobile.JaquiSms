package com.jaquisoft.jaquisms.features.integrations

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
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
import com.jaquisoft.jaquisms.domain.model.ApiKeyEnvironment
import com.jaquisoft.jaquisms.domain.model.ApiKeyScopes
import com.jaquisoft.jaquisms.domain.model.DeviceAccessMode
import com.jaquisoft.jaquisms.features.auth.message

@Composable
fun ApiKeyWizardScreen(
    onBack: () -> Unit,
    onCreated: () -> Unit,
    viewModel: ApiKeyWizardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.goToSecret) {
        if (state.goToSecret) {
            viewModel.consumeSecretNavigation()
            onCreated()
        }
    }

    DetailScaffold(
        title = stringResource(R.string.apikey_wizard_title),
        onBack = onBack,
    ) { padding ->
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
                1 -> GeneralStep(state, viewModel)
                2 -> DevicesStep(state, viewModel)
                3 -> PermissionsStep(state, viewModel)
                4 -> LimitsStep(state, viewModel)
                else -> ConfirmStep(state)
            }

            state.issue?.let { issue ->
                Spacer(Modifier.height(Spacing.md))
                Text(
                    text = issueText(issue),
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

            Spacer(Modifier.height(Spacing.xl))
            if (state.step < 5) {
                PrimaryActionButton(
                    text = stringResource(R.string.apikey_next),
                    onClick = viewModel::next,
                )
            } else {
                PrimaryActionButton(
                    text = stringResource(R.string.apikey_generate),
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

@Composable
private fun GeneralStep(state: ApiKeyWizardUiState, viewModel: ApiKeyWizardViewModel) {
    OutlinedTextField(
        value = state.name,
        onValueChange = viewModel::setName,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.apikey_field_name)) },
    )
    Spacer(Modifier.height(Spacing.sm))
    OutlinedTextField(
        value = state.description,
        onValueChange = viewModel::setDescription,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.apikey_field_description)) },
        maxLines = 3,
    )
    Spacer(Modifier.height(Spacing.md))
    SectionCard(title = stringResource(R.string.apikey_field_environment)) {
        EnvironmentOption(
            label = stringResource(R.string.apikey_env_live),
            hint = stringResource(R.string.apikey_env_live_hint),
            selected = state.environment == ApiKeyEnvironment.LIVE,
            onSelect = { viewModel.setEnvironment(ApiKeyEnvironment.LIVE) },
        )
        EnvironmentOption(
            label = stringResource(R.string.apikey_env_test),
            hint = stringResource(R.string.apikey_env_test_hint),
            selected = state.environment == ApiKeyEnvironment.TEST,
            onSelect = { viewModel.setEnvironment(ApiKeyEnvironment.TEST) },
        )
    }
    Spacer(Modifier.height(Spacing.xs))
    Text(
        text = stringResource(R.string.apikey_suggestions),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun EnvironmentOption(
    label: String,
    hint: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().selectable(selected, onClick = onSelect)
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Column(Modifier.padding(start = Spacing.xs)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DevicesStep(state: ApiKeyWizardUiState, viewModel: ApiKeyWizardViewModel) {
    if (state.loadingDevices) {
        LoadingState(label = stringResource(R.string.devices_loading))
        return
    }
    SectionCard(title = stringResource(R.string.apikey_device_mode)) {
        EnvironmentOption(
            label = stringResource(R.string.apikey_device_mode_all),
            hint = stringResource(R.string.apikey_mode_all_hint),
            selected = state.deviceAccessMode == DeviceAccessMode.ALL,
            onSelect = { viewModel.setDeviceAccessMode(DeviceAccessMode.ALL) },
        )
        EnvironmentOption(
            label = stringResource(R.string.apikey_device_mode_selected),
            hint = stringResource(R.string.apikey_mode_selected_hint),
            selected = state.deviceAccessMode == DeviceAccessMode.SELECTED,
            onSelect = { viewModel.setDeviceAccessMode(DeviceAccessMode.SELECTED) },
        )
    }
    if (state.deviceAccessMode == DeviceAccessMode.SELECTED) {
        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.apikey_select_devices)) {
            if (state.devices.isEmpty()) {
                Text(
                    text = stringResource(R.string.integrations_no_device),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.devices.forEach { device ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = device.id in state.selectedDeviceIds,
                        onCheckedChange = { viewModel.toggleDevice(device.id) },
                    )
                    Column {
                        Text(device.name, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            device.shortId,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
    if (state.availableSims.isNotEmpty()) {
        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.apikey_select_sims)) {
            state.availableSims.forEach { sim ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = sim.id in state.selectedSimIds,
                        onCheckedChange = { viewModel.toggleSim(sim.id) },
                    )
                    Column {
                        Text(sim.displayName, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            sim.maskedPhoneNumber ?: stringResource(R.string.common_unknown),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionsStep(state: ApiKeyWizardUiState, viewModel: ApiKeyWizardViewModel) {
    SectionCard(title = stringResource(R.string.apikey_scopes)) {
        Text(
            text = stringResource(R.string.apikey_scopes_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val selectable = ApiKeyScopes.selectable.filterNot { it in ApiKeyScopes.reserved }
        selectable.forEach { scope ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = scope in state.scopes,
                    onCheckedChange = { viewModel.toggleScope(scope) },
                )
                Text(scopeLabel(scope), style = MaterialTheme.typography.bodyMedium)
            }
        }
        val reserved = ApiKeyScopes.selectable.filter { it in ApiKeyScopes.reserved }
        if (reserved.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.xs))
            reserved.forEach { scope ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = false, onCheckedChange = null, enabled = false)
                    Column {
                        Text(
                            scopeLabel(scope),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(R.string.apikey_scope_reserved),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LimitsStep(state: ApiKeyWizardUiState, viewModel: ApiKeyWizardViewModel) {
    NumberField(
        value = state.dailyLimit,
        onValueChange = viewModel::setDailyLimit,
        label = stringResource(R.string.apikey_limit_daily_hint),
    )
    Spacer(Modifier.height(Spacing.sm))
    NumberField(
        value = state.monthlyLimit,
        onValueChange = viewModel::setMonthlyLimit,
        label = stringResource(R.string.apikey_limit_monthly_hint),
    )
    Spacer(Modifier.height(Spacing.sm))
    NumberField(
        value = state.rpmLimit,
        onValueChange = viewModel::setRpmLimit,
        label = stringResource(R.string.apikey_limit_rpm_hint),
    )
    Spacer(Modifier.height(Spacing.sm))
    OutlinedTextField(
        value = state.countries,
        onValueChange = viewModel::setCountries,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.apikey_allowed_countries_hint)) },
    )
    Spacer(Modifier.height(Spacing.sm))
    OutlinedTextField(
        value = state.expiresAt,
        onValueChange = viewModel::setExpiresAt,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.apikey_expiry_hint)) },
    )
    Spacer(Modifier.height(Spacing.md))
    PendingNotice(text = stringResource(R.string.apikey_env_limits_note))
}

@Composable
private fun NumberField(value: String, onValueChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> onValueChange(input.filter(Char::isDigit)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun ConfirmStep(state: ApiKeyWizardUiState) {
    SectionCard(title = stringResource(R.string.apikey_summary)) {
        InfoRow(stringResource(R.string.apikey_field_name), state.name)
        if (state.description.isNotBlank()) {
            InfoRow(stringResource(R.string.apikey_field_description), state.description)
        }
        InfoRow(stringResource(R.string.apikey_field_environment), state.environment.label())
        InfoRow(
            stringResource(R.string.apikey_device_mode),
            if (state.deviceAccessMode == DeviceAccessMode.ALL) {
                stringResource(R.string.apikey_device_mode_all)
            } else {
                stringResource(R.string.apikey_device_mode_selected)
            },
        )
        if (state.deviceAccessMode == DeviceAccessMode.SELECTED) {
            InfoRow(
                stringResource(R.string.apikey_select_devices),
                state.selectedDevices.joinToString(", ") { it.name },
            )
        }
        InfoRow(
            stringResource(R.string.apikey_scopes),
            state.scopes.map { scopeLabel(it) }.joinToString(", "),
        )
        if (state.parsedCountries.isNotEmpty()) {
            InfoRow(
                stringResource(R.string.apikey_allowed_countries_hint),
                state.parsedCountries.joinToString(", "),
            )
        }
        InfoRow(
            stringResource(R.string.apikey_expiry),
            state.expiresAt.ifBlank { stringResource(R.string.apikey_no_expiry) },
        )
    }
    Spacer(Modifier.height(Spacing.md))
    PendingNotice(text = stringResource(R.string.apikey_confirm_note))
}

@Composable
private fun stepTitle(step: Int): String = when (step) {
    1 -> stringResource(R.string.apikey_step_general)
    2 -> stringResource(R.string.apikey_step_devices)
    3 -> stringResource(R.string.apikey_step_permissions)
    4 -> stringResource(R.string.apikey_step_limits)
    else -> stringResource(R.string.apikey_step_confirm)
}

@Composable
private fun issueText(issue: WizardIssue): String = when (issue) {
    WizardIssue.NAME_REQUIRED -> stringResource(R.string.apikey_name_required)
    WizardIssue.SCOPES_REQUIRED -> stringResource(R.string.apikey_scopes_required)
    WizardIssue.DEVICES_REQUIRED -> stringResource(R.string.apikey_devices_required)
    WizardIssue.LIMITS_INVALID -> stringResource(R.string.apikey_limits_invalid)
    WizardIssue.EXPIRY_INVALID -> stringResource(R.string.apikey_invalid_date)
}
