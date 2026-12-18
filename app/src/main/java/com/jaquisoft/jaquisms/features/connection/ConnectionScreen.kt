package com.jaquisoft.jaquisms.features.connection

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.EmptyState
import com.jaquisoft.jaquisms.core.designsystem.LoadingState
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.ScreenTitle
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.designsystem.StatusRow
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.security.SecureClipboard
import com.jaquisoft.jaquisms.domain.model.ApiKeyInfo
import com.jaquisoft.jaquisms.domain.model.DeviceConnectionStatus
import com.jaquisoft.jaquisms.domain.model.DeviceSummary
import com.jaquisoft.jaquisms.features.auth.message
import com.jaquisoft.jaquisms.features.connect.JaquiLeadConnectSection
import com.jaquisoft.jaquisms.features.integrations.ConnectedApplicationsCard
import com.jaquisoft.jaquisms.features.integrations.label
import com.jaquisoft.jaquisms.features.integrations.tone

@Composable
fun ConnectionScreen(
    onOpenDevices: () -> Unit,
    onRegisterDevice: () -> Unit,
    onCreateApiKey: (String?) -> Unit,
    onOpenApiKey: (String) -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onOpenDeveloperTools: () -> Unit,
    onOpenConnectEntry: () -> Unit,
    onOpenConnectConnections: () -> Unit,
    onOpenConnectConnection: (String) -> Unit,
    onSecretReady: () -> Unit,
    viewModel: ConnectionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var copiedLabel by remember { mutableStateOf<String?>(null) }
    var showDevicePicker by remember { mutableStateOf(false) }
    var showReplaceDialog by remember { mutableStateOf(false) }

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    LaunchedEffect(state.goToSecret) {
        if (state.goToSecret) {
            viewModel.consumeSecretNavigation()
            onSecretReady()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xl),
    ) {
        ScreenTitle(
            title = stringResource(R.string.connection_title),
            subtitle = stringResource(R.string.connection_subtitle),
        )
        Spacer(Modifier.height(Spacing.xl))

        ConnectedApplicationsCard(
            applications = state.integrations,
            loading = state.integrationsLoading,
            error = state.integrationsError,
            onOpenKey = onOpenApiKey.takeIf { state.canManage },
            onRetry = viewModel::refresh,
        )
        Spacer(Modifier.height(Spacing.md))

        JaquiLeadConnectSection(
            connections = state.connectConnections,
            loading = state.connectLoading,
            error = state.connectError,
            canConnect = state.canConnect,
            onLink = onOpenConnectEntry,
            onViewAll = onOpenConnectConnections,
            onOpenConnection = onOpenConnectConnection,
            onRetry = viewModel::refresh,
        )
        Spacer(Modifier.height(Spacing.md))

        OutlinedButton(
            onClick = onOpenDeveloperTools,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.connection_developer_tools))
        }
        Spacer(Modifier.height(Spacing.md))

        state.error?.let { error ->
            Text(
                text = error.message(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            TextButton(onClick = viewModel::refresh) {
                Text(stringResource(R.string.common_retry))
            }
            Spacer(Modifier.height(Spacing.md))
        }

        when {
            state.loading && state.devices.isEmpty() ->
                LoadingState(label = stringResource(R.string.devices_loading))

            state.devices.isEmpty() -> {
                EmptyState(
                    icon = Icons.Default.PhoneAndroid,
                    title = stringResource(R.string.integrations_no_device_title),
                    body = stringResource(R.string.integrations_no_device),
                )
                PrimaryActionButton(
                    text = stringResource(R.string.device_register_cta),
                    onClick = onRegisterDevice,
                )
            }

            else -> {
                val device = state.selectedDevice
                DeviceCard(
                    device = device,
                    onChangeDevice = { showDevicePicker = true },
                    onOpenDevices = onOpenDevices,
                )

                Spacer(Modifier.height(Spacing.md))
                CredentialsCard(
                    apiUrl = state.apiBaseUrl,
                    device = device,
                    primaryKey = state.primaryKey,
                    canManage = state.canManage,
                    copiedLabel = copiedLabel,
                    onCopy = { label, value ->
                        SecureClipboard.copy(context, label, value, sensitive = false)
                        copiedLabel = label
                    },
                    onOpenKey = onOpenApiKey,
                    onCreateKey = { onCreateApiKey(device?.id) },
                    onReplace = { showReplaceDialog = true },
                    onManage = onOpenIntegrations,
                )

                Spacer(Modifier.height(Spacing.md))
                SectionCard(title = stringResource(R.string.connection_guide_title)) {
                    Text(
                        text = stringResource(R.string.connection_guide_body),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    OutlinedButton(onClick = onOpenGuide, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.connection_guide_cta))
                    }
                }

                Spacer(Modifier.height(Spacing.md))
                OutlinedButton(onClick = onOpenAdvanced, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.connection_advanced_cta))
                }
            }
        }
        Spacer(Modifier.height(Spacing.xl))
    }

    if (showDevicePicker) {
        AlertDialog(
            onDismissRequest = { showDevicePicker = false },
            title = { Text(stringResource(R.string.connection_device_pick_title)) },
            text = {
                Column {
                    state.devices.forEach { candidate ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectDevice(candidate.id)
                                    showDevicePicker = false
                                }
                                .padding(vertical = Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.PhoneAndroid, contentDescription = null)
                            Spacer(Modifier.width(Spacing.sm))
                            Text(candidate.name, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDevicePicker = false }) {
                    Text(stringResource(R.string.common_close))
                }
            },
        )
    }

    if (showReplaceDialog) {
        AlertDialog(
            onDismissRequest = { showReplaceDialog = false },
            title = { Text(stringResource(R.string.connection_replace_title)) },
            text = { Text(stringResource(R.string.connection_replace_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showReplaceDialog = false
                        viewModel.replacePrimaryKey()
                    },
                ) {
                    Text(stringResource(R.string.connection_replace_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showReplaceDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun DeviceCard(
    device: DeviceSummary?,
    onChangeDevice: () -> Unit,
    onOpenDevices: () -> Unit,
) {
    SectionCard(title = stringResource(R.string.connection_device_title)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = device?.name ?: stringResource(R.string.common_unknown),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = device?.shortId.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onChangeDevice) {
                Text(stringResource(R.string.connection_change_device))
            }
        }
        StatusRow(
            label = stringResource(R.string.connection_status_label),
            value = connectionLabel(device?.connectionStatus),
            tone = connectionTone(device?.connectionStatus),
        )
        StatusRow(
            label = stringResource(R.string.integrations_sim_id),
            value = device?.defaultSim?.let { it.maskedPhoneNumber ?: it.displayName }
                ?: stringResource(R.string.integrations_sim_id_none),
            tone = if (device?.defaultSim != null) StatusTone.SUCCESS else StatusTone.WARNING,
        )
        TextButton(onClick = onOpenDevices) {
            Text(stringResource(R.string.connection_devices_cta))
        }
    }
}

@Composable
private fun CredentialsCard(
    apiUrl: String,
    device: DeviceSummary?,
    primaryKey: ApiKeyInfo?,
    canManage: Boolean,
    copiedLabel: String?,
    onCopy: (String, String) -> Unit,
    onOpenKey: (String) -> Unit,
    onCreateKey: () -> Unit,
    onReplace: () -> Unit,
    onManage: () -> Unit,
) {
    SectionCard(title = stringResource(R.string.connection_credentials_title)) {
        CredentialRow(
            label = stringResource(R.string.integrations_api_url),
            value = apiUrl,
            copied = copiedLabel == "url",
            onCopy = { onCopy("url", apiUrl) },
        )
        CredentialRow(
            label = stringResource(R.string.integrations_device_id),
            value = device?.id.orEmpty(),
            copied = copiedLabel == "device",
            onCopy = { onCopy("device", device?.id.orEmpty()) },
        )
        device?.defaultSim?.id?.let { simId ->
            CredentialRow(
                label = stringResource(R.string.integrations_sim_id),
                value = simId,
                copied = copiedLabel == "sim",
                onCopy = { onCopy("sim", simId) },
            )
        }

        Spacer(Modifier.height(Spacing.sm))
        if (primaryKey == null) {
            Text(
                text = stringResource(R.string.connection_no_key),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenKey(primaryKey.id) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(Spacing.sm))
                Column(Modifier.weight(1f)) {
                    Text(primaryKey.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = primaryKey.maskedKey,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusChip(text = primaryKey.status.label(), tone = primaryKey.status.tone())
            }
        }

        Spacer(Modifier.height(Spacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (primaryKey == null) {
                TextButton(onClick = onCreateKey, enabled = canManage && device != null) {
                    Text(stringResource(R.string.connection_create_key))
                }
            } else {
                TextButton(onClick = onReplace, enabled = canManage && primaryKey.isMutable) {
                    Text(stringResource(R.string.connection_replace_action))
                }
                TextButton(onClick = onCreateKey, enabled = canManage && device != null) {
                    Text(stringResource(R.string.connection_create_another))
                }
            }
        }
        OutlinedButton(
            onClick = onManage,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.connection_manage_cta))
        }
        if (!canManage) {
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = stringResource(R.string.apikey_manage_forbidden),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = stringResource(R.string.integrations_credentials_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CredentialRow(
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
            Text(
                text = value.ifBlank { stringResource(R.string.common_unknown) },
                style = MaterialTheme.typography.bodySmall,
            )
        }
        TextButton(onClick = onCopy, enabled = value.isNotBlank()) {
            Text(
                if (copied) {
                    stringResource(R.string.integrations_copied)
                } else {
                    stringResource(R.string.integrations_copy)
                },
            )
        }
    }
}

@Composable
private fun connectionLabel(status: DeviceConnectionStatus?): String = when (status) {
    DeviceConnectionStatus.ONLINE -> stringResource(R.string.integrations_connection_online)
    DeviceConnectionStatus.OFFLINE -> stringResource(R.string.integrations_connection_offline)
    else -> stringResource(R.string.integrations_connection_unknown)
}

private fun connectionTone(status: DeviceConnectionStatus?): StatusTone = when (status) {
    DeviceConnectionStatus.ONLINE -> StatusTone.SUCCESS
    DeviceConnectionStatus.OFFLINE -> StatusTone.ERROR
    else -> StatusTone.NEUTRAL
}
