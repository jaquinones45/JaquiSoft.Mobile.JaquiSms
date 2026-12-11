package com.jaquisoft.jaquisms.features.onboarding

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ForwardToInbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusRow
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionState
import com.jaquisoft.jaquisms.core.security.SecureClipboard
import com.jaquisoft.jaquisms.core.security.SecureWindowEffect
import com.jaquisoft.jaquisms.features.auth.message
import com.jaquisoft.jaquisms.features.integrations.apiKeyJsonConfig

@Composable
fun SetupWizardScreen(
    onDone: () -> Unit,
    viewModel: SetupWizardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    var copied by remember { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.refreshEnvironment(activity) }

    if (state.step == SetupStep.DONE) SecureWindowEffect()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xl),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.ForwardToInbox,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.size(Spacing.sm))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = {
                    viewModel.discardSecret()
                    onDone()
                },
            ) {
                Text(stringResource(R.string.setup_skip))
            }
        }
        Spacer(Modifier.height(Spacing.xl))
        Text(
            text = stringResource(R.string.setup_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = stringResource(
                R.string.setup_step,
                state.stepNumber,
                TOTAL_STEPS,
            ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.xl))

        if (state.error != null) {
            Text(
                text = state.error!!.message(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(Spacing.md))
        }

        when (state.step) {
            SetupStep.PERMISSIONS -> PermissionsStep(
                state = state,
                onGrant = {
                    if (state.permissionsPermanentlyDenied) {
                        viewModel.openAppSettings()
                    } else {
                        permissionLauncher.launch(viewModel.requiredPermissions())
                    }
                },
                onContinue = viewModel::continueFromPermissions,
            )

            SetupStep.DEVICE -> DeviceStep(
                state = state,
                onNameChange = viewModel::onDeviceNameChange,
                onSelectSim = viewModel::selectSim,
                onRegister = viewModel::registerDevice,
            )

            SetupStep.CREDENTIALS -> CredentialsStep(
                state = state,
                onNameChange = viewModel::onConnectionNameChange,
                onCreate = viewModel::createCredential,
            )

            SetupStep.DONE -> DoneStep(
                state = state,
                copied = copied,
                onCopy = { label, value, sensitive ->
                    SecureClipboard.copy(context, label, value, sensitive)
                    copied = label
                },
                onFinish = {
                    viewModel.discardSecret()
                    onDone()
                },
            )
        }
        Spacer(Modifier.height(Spacing.xl))
    }
}

@Composable
private fun PermissionsStep(
    state: SetupWizardUiState,
    onGrant: () -> Unit,
    onContinue: () -> Unit,
) {
    SectionCard(title = stringResource(R.string.setup_permissions_title)) {
        Text(
            text = stringResource(R.string.setup_permissions_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.sm))
        val status = state.permission
        StatusRow(
            label = stringResource(R.string.settings_send_sms_permission),
            value = permissionLabel(status?.sendSms),
            tone = permissionTone(status?.sendSms),
        )
        StatusRow(
            label = stringResource(R.string.settings_phone_state_permission),
            value = permissionLabel(status?.phoneState),
            tone = permissionTone(status?.phoneState),
        )
        if (status != null && !status.telephonyAvailable) {
            Text(
                text = stringResource(R.string.setup_permissions_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(Spacing.md))
        if (state.permissionsReady) {
            PrimaryActionButton(
                text = stringResource(R.string.setup_continue),
                onClick = onContinue,
            )
        } else {
            PrimaryActionButton(
                text = stringResource(
                    if (state.permissionsPermanentlyDenied) {
                        R.string.setup_open_settings
                    } else {
                        R.string.setup_grant
                    },
                ),
                onClick = onGrant,
            )
        }
    }
}

@Composable
private fun DeviceStep(
    state: SetupWizardUiState,
    onNameChange: (String) -> Unit,
    onSelectSim: (Int) -> Unit,
    onRegister: () -> Unit,
) {
    SectionCard(title = stringResource(R.string.setup_device_title)) {
        Text(
            text = stringResource(R.string.setup_device_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.md))
        OutlinedTextField(
            value = state.deviceName,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.setup_device_name)) },
            singleLine = true,
            enabled = !state.deviceRegistered,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Spacing.md))
        Text(
            text = stringResource(R.string.setup_sim_title),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(Spacing.xs))
        when {
            state.permission?.canReadSims != true -> Text(
                text = stringResource(R.string.settings_sim_read_permission),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            state.sims.isEmpty() -> Text(
                text = stringResource(R.string.setup_sim_none),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            else -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                state.sims.forEach { sim ->
                    FilterChip(
                        selected = state.selectedSimId == sim.subscriptionId,
                        onClick = { onSelectSim(sim.subscriptionId) },
                        enabled = !state.deviceRegistered,
                        label = {
                            Text(
                                if (sim.isDefaultForSms) {
                                    "${sim.displayName} · " +
                                        stringResource(R.string.settings_sim_default)
                                } else {
                                    sim.displayName
                                },
                            )
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.md))
        if (state.deviceRegistered) {
            StatusRow(
                label = stringResource(R.string.setup_device_registered),
                value = state.linkedDeviceId?.take(8).orEmpty(),
                tone = StatusTone.SUCCESS,
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        PrimaryActionButton(
            text = stringResource(
                if (state.deviceRegistered) {
                    R.string.setup_continue
                } else {
                    R.string.setup_register
                },
            ),
            onClick = onRegister,
            loading = state.busy,
        )
    }
}

@Composable
private fun CredentialsStep(
    state: SetupWizardUiState,
    onNameChange: (String) -> Unit,
    onCreate: () -> Unit,
) {
    SectionCard(title = stringResource(R.string.setup_credentials_title)) {
        Text(
            text = stringResource(R.string.setup_credentials_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.md))
        OutlinedTextField(
            value = state.connectionName,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.setup_connection_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = stringResource(R.string.setup_connection_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.md))
        PrimaryActionButton(
            text = stringResource(R.string.setup_create_credential),
            onClick = onCreate,
            enabled = state.connectionName.isNotBlank() && state.linkedDeviceId != null,
            loading = state.busy,
        )
    }
}

@Composable
private fun DoneStep(
    state: SetupWizardUiState,
    copied: String?,
    onCopy: (String, String, Boolean) -> Unit,
    onFinish: () -> Unit,
) {
    val issued = state.issued ?: return
    val baseUrl = AuthApiProvider.resolveBaseUrl(state.apiBaseUrl).trimEnd('/')
    val json = apiKeyJsonConfig(issued, baseUrl)
    SectionCard(title = stringResource(R.string.setup_done_title)) {
        Text(
            text = stringResource(R.string.setup_done_body),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(R.string.setup_secret_warning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.height(Spacing.md))
        SecretRow(
            label = stringResource(R.string.setup_api_key),
            value = issued.value,
            copied = copied == "key",
            onCopy = { onCopy("key", issued.value, true) },
        )
        SecretRow(
            label = stringResource(R.string.integrations_device_id),
            value = issued.apiKey.allowedDeviceIds.firstOrNull().orEmpty(),
            copied = copied == "device",
            onCopy = { onCopy("device", issued.apiKey.allowedDeviceIds.firstOrNull().orEmpty(), false) },
        )
        Spacer(Modifier.height(Spacing.sm))
        OutlinedButton(
            onClick = { onCopy("json", json, true) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                stringResource(
                    if (copied == "json") {
                        R.string.integrations_copied
                    } else {
                        R.string.setup_copy_json
                    },
                ),
            )
        }
        Spacer(Modifier.height(Spacing.md))
        PrimaryActionButton(
            text = stringResource(R.string.setup_finish),
            onClick = onFinish,
        )
    }
}

@Composable
private fun SecretRow(
    label: String,
    value: String,
    copied: Boolean,
    onCopy: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text = value, style = MaterialTheme.typography.bodySmall)
        }
        TextButton(onClick = onCopy, enabled = value.isNotBlank()) {
            Text(
                stringResource(
                    if (copied) R.string.integrations_copied else R.string.integrations_copy,
                ),
            )
        }
    }
}

@Composable
private fun permissionLabel(state: SmsPermissionState?): String = when (state) {
    null -> stringResource(R.string.status_checking)
    SmsPermissionState.GRANTED -> stringResource(R.string.status_granted)
    SmsPermissionState.DENIED -> stringResource(R.string.status_denied)
    SmsPermissionState.PERMANENTLY_DENIED -> stringResource(R.string.status_permanently_denied)
    SmsPermissionState.NOT_REQUIRED -> stringResource(R.string.status_not_required)
    SmsPermissionState.UNAVAILABLE -> stringResource(R.string.status_unavailable)
}

private fun permissionTone(state: SmsPermissionState?): StatusTone = when (state) {
    SmsPermissionState.GRANTED, SmsPermissionState.NOT_REQUIRED -> StatusTone.SUCCESS
    SmsPermissionState.PERMANENTLY_DENIED, SmsPermissionState.UNAVAILABLE -> StatusTone.ERROR
    SmsPermissionState.DENIED -> StatusTone.WARNING
    null -> StatusTone.NEUTRAL
}

private const val TOTAL_STEPS = 3
