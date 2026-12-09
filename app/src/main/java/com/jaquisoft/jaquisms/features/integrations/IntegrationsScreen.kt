package com.jaquisoft.jaquisms.features.integrations

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.EmptyState
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.LoadingState
import com.jaquisoft.jaquisms.core.designsystem.PendingNotice
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.ScreenTitle
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.designsystem.StatusRow
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.network.devices.DeviceConnectionDto
import com.jaquisoft.jaquisms.core.security.SecureClipboard
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.domain.model.ApiKeyInfo
import com.jaquisoft.jaquisms.domain.model.ApiKeyStatus
import com.jaquisoft.jaquisms.domain.model.DeviceAccessMode
import com.jaquisoft.jaquisms.domain.model.DeviceSummary
import com.jaquisoft.jaquisms.features.auth.message

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntegrationsScreen(
    onOpenDevices: () -> Unit,
    onRegisterDevice: () -> Unit,
    onCreateApiKey: (String?) -> Unit,
    onOpenApiKey: (String) -> Unit,
    onOpenSecret: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenWebhooks: () -> Unit,
    onOpenDocs: () -> Unit,
    onOpenExamples: () -> Unit,
    viewModel: IntegrationsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var showDeviceSheet by remember { mutableStateOf(false) }
    var rotating by remember { mutableStateOf<ApiKeyInfo?>(null) }
    var revoking by remember { mutableStateOf<ApiKeyInfo?>(null) }
    var copiedLabel by remember { mutableStateOf<String?>(null) }

    state.notice?.let { notice ->
        val text = stringResource(notice)
        LaunchedEffect(notice) {
            snackbar.showSnackbar(text)
            viewModel.clearNotice()
        }
    }
    LaunchedEffect(state.goToSecret) {
        if (state.goToSecret) {
            viewModel.consumeSecretNavigation()
            onOpenSecret()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            ScreenTitle(
                title = stringResource(R.string.integrations_title),
                subtitle = stringResource(R.string.integrations_subtitle),
            )
            Spacer(Modifier.height(Spacing.xl))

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
                    Spacer(Modifier.height(Spacing.sm))
                    OutlinedButton(onClick = onOpenDevices, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.devices_title))
                    }
                }

                else -> {
                    val device = state.selectedDevice
                    SectionCard(title = stringResource(R.string.integrations_selected_device)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = device?.name ?: stringResource(R.string.common_unknown),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = device?.shortId.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { showDeviceSheet = true }) {
                                Text(stringResource(R.string.integrations_change_device))
                            }
                        }
                        TextButton(onClick = onOpenDevices) {
                            Text(stringResource(R.string.dashboard_open_devices))
                        }
                    }

                    Spacer(Modifier.height(Spacing.md))
                    CredentialsCard(
                        apiUrl = state.apiBaseUrl,
                        device = device,
                        copiedLabel = copiedLabel,
                        onCopy = { label, value, sensitive ->
                            SecureClipboard.copy(context, label, value, sensitive)
                            copiedLabel = label
                        },
                    )

                    Spacer(Modifier.height(Spacing.sm))
                    OutlinedButton(
                        onClick = { device?.let { viewModel.testConnection(it.id) } },
                        enabled = device != null && state.testingDeviceId == null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            if (state.testingDeviceId != null) {
                                stringResource(R.string.status_checking)
                            } else {
                                stringResource(R.string.integrations_test_connection)
                            },
                        )
                    }
                    state.testResult?.let { result ->
                        Spacer(Modifier.height(Spacing.xs))
                        ConnectionStatusBlock(result)
                    }

                    Spacer(Modifier.height(Spacing.md))
                    SectionCard(title = stringResource(R.string.integrations_api_keys)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.integrations_keys_for_device),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { onCreateApiKey(device?.id) },
                                enabled = state.canManage && device != null,
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(Spacing.xs))
                                Text(stringResource(R.string.apikey_create))
                            }
                        }
                        when {
                            state.keysLoading -> Text(stringResource(R.string.devices_loading))
                            state.keysForDevice.isEmpty() -> Text(
                                text = stringResource(R.string.integrations_keys_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            else -> state.keysForDevice.forEach { key ->
                                HorizontalDivider(Modifier.padding(vertical = Spacing.sm))
                                ApiKeyCard(
                                    key = key,
                                    busy = state.busyKeyId == key.id,
                                    canManage = state.canManage,
                                    onOpen = { onOpenApiKey(key.id) },
                                    onPause = { viewModel.pauseKey(key.id) },
                                    onResume = { viewModel.resumeKey(key.id) },
                                    onRotate = { rotating = key },
                                    onRevoke = { revoking = key },
                                )
                            }
                        }
                        if (!state.canManage) {
                            Spacer(Modifier.height(Spacing.sm))
                            Text(
                                text = stringResource(R.string.apikey_manage_forbidden),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(Spacing.md))
                    SectionCard(title = stringResource(R.string.integrations_webhooks_title)) {
                        Text(
                            text = stringResource(R.string.integrations_webhooks_body),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (state.features?.webhooksUiEnabled == true) {
                            Spacer(Modifier.height(Spacing.sm))
                            TextButton(onClick = onOpenWebhooks) {
                                Text(stringResource(R.string.integrations_webhooks_open))
                            }
                        } else {
                            Spacer(Modifier.height(Spacing.sm))
                            PendingNotice(text = stringResource(R.string.integrations_webhooks_disabled))
                        }
                    }

                    Spacer(Modifier.height(Spacing.md))
                    SectionCard(title = stringResource(R.string.integrations_docs_title)) {
                        Text(
                            text = stringResource(R.string.integrations_docs_body),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(Spacing.sm))
                        OutlinedButton(
                            onClick = onOpenDocs,
                            enabled = state.features?.publicApiDocsEnabled == true,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.integrations_docs_open))
                        }
                        if (state.features?.publicApiDocsEnabled == false) {
                            Spacer(Modifier.height(Spacing.xs))
                            Text(
                                text = stringResource(R.string.integrations_docs_disabled),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(Spacing.sm))
                        OutlinedButton(onClick = onOpenExamples, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.integrations_examples_open))
                        }
                    }

                    Spacer(Modifier.height(Spacing.md))
                    PendingNotice(text = stringResource(R.string.integrations_remote_sms_note))
                    Spacer(Modifier.height(Spacing.md))
                    OutlinedButton(onClick = onOpenGuide, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.integrations_guide))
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
                }
            }
            Spacer(Modifier.height(Spacing.xl))
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(Spacing.lg),
        )
    }

    if (showDeviceSheet) {
        ModalBottomSheet(onDismissRequest = { showDeviceSheet = false }) {
            Column(Modifier.padding(Spacing.lg)) {
                Text(
                    text = stringResource(R.string.integrations_selected_device),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(Spacing.sm))
                state.devices.forEach { candidate ->
                    ListItem(
                        headlineContent = { Text(candidate.name) },
                        supportingContent = { Text(candidate.shortId) },
                        modifier = Modifier.clickable {
                            viewModel.selectDevice(candidate.id)
                            showDeviceSheet = false
                        },
                    )
                }
                Spacer(Modifier.height(Spacing.lg))
            }
        }
    }

    rotating?.let { key ->
        AlertDialog(
            onDismissRequest = { rotating = null },
            title = { Text(stringResource(R.string.apikey_rotate_confirm_title)) },
            text = { Text(stringResource(R.string.apikey_rotate_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.rotateKey(key.id)
                    rotating = null
                }) {
                    Text(stringResource(R.string.apikey_rotate))
                }
            },
            dismissButton = {
                TextButton(onClick = { rotating = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    revoking?.let { key ->
        AlertDialog(
            onDismissRequest = { revoking = null },
            title = { Text(stringResource(R.string.apikey_revoke_confirm_title)) },
            text = { Text(stringResource(R.string.apikey_revoke_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.revokeKey(key.id)
                    revoking = null
                }) {
                    Text(stringResource(R.string.apikey_revoke))
                }
            },
            dismissButton = {
                TextButton(onClick = { revoking = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun CredentialsCard(
    apiUrl: String,
    device: DeviceSummary?,
    copiedLabel: String?,
    onCopy: (String, String, Boolean) -> Unit,
) {
    val simId = device?.defaultSim?.id
    SectionCard(title = stringResource(R.string.integrations_credentials)) {
        CredentialRow(
            label = stringResource(R.string.integrations_api_url),
            value = apiUrl,
            copied = copiedLabel == "url",
            onCopy = { onCopy("url", apiUrl, false) },
        )
        CredentialRow(
            label = stringResource(R.string.integrations_device_id),
            value = device?.id.orEmpty(),
            copied = copiedLabel == "device",
            onCopy = { onCopy("device", device?.id.orEmpty(), false) },
        )
        CredentialRow(
            label = stringResource(R.string.integrations_sim_id),
            value = simId ?: stringResource(R.string.integrations_sim_id_none),
            copied = copiedLabel == "sim",
            enabled = simId != null,
            onCopy = { simId?.let { onCopy("sim", it, false) } },
        )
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
    enabled: Boolean = true,
    onCopy: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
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
        TextButton(onClick = onCopy, enabled = enabled && value.isNotBlank()) {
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
private fun ConnectionStatusBlock(result: DeviceConnectionDto) {
    val status = result.connectionStatus.uppercase()
    StatusRow(
        label = stringResource(R.string.integrations_connection_label),
        value = when (status) {
            "ONLINE" -> stringResource(R.string.integrations_connection_online)
            "CONNECTING", "AUTHENTICATING", "RECONNECTING" ->
                stringResource(R.string.integrations_connection_connecting)
            "OFFLINE" -> stringResource(R.string.integrations_connection_offline)
            else -> stringResource(R.string.integrations_connection_unknown)
        },
        tone = when (status) {
            "ONLINE" -> StatusTone.SUCCESS
            "CONNECTING", "AUTHENTICATING", "RECONNECTING" -> StatusTone.WARNING
            "OFFLINE" -> StatusTone.ERROR
            else -> StatusTone.NEUTRAL
        },
    )
    val lastSeen = result.localConnection?.lastHeartbeatAt
        ?: result.presence?.updatedAt
        ?: result.localConnection?.connectedAt
        ?: result.presence?.connectedAt
    if (!lastSeen.isNullOrBlank()) {
        Text(
            text = stringResource(
                R.string.integrations_last_heartbeat,
                TimeFormat.isoDateTime(lastSeen),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val hint = when (status) {
        "ONLINE" -> null
        "CONNECTING", "AUTHENTICATING", "RECONNECTING" ->
            stringResource(R.string.integrations_connection_connecting_hint)
        "OFFLINE" -> stringResource(R.string.integrations_connection_offline_hint)
        else -> stringResource(R.string.integrations_connection_unknown_hint)
    }
    if (hint != null) {
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ApiKeyCard(
    key: ApiKeyInfo,
    busy: Boolean,
    canManage: Boolean,
    onOpen: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRotate: () -> Unit,
    onRevoke: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(key.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    key.maskedKey,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusChip(text = key.environment.label(), tone = StatusTone.NEUTRAL)
            Spacer(Modifier.width(Spacing.xs))
            StatusChip(text = key.status.label(), tone = key.status.tone())
        }
        Spacer(Modifier.height(Spacing.xs))
        InfoRow(
            label = stringResource(R.string.apikey_authorized_devices),
            value = if (key.deviceAccessMode == DeviceAccessMode.ALL) {
                stringResource(R.string.apikey_all_devices)
            } else {
                (key.allowedDeviceIds.size).toString()
            },
        )
        InfoRow(
            label = stringResource(R.string.apikey_created),
            value = key.createdAt?.let(TimeFormat::isoDateTime)?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.common_unknown),
        )
        InfoRow(
            label = stringResource(R.string.apikey_last_used),
            value = key.lastUsedAt?.let(TimeFormat::isoDateTime)?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.apikey_never_used),
        )
        if (canManage && key.isMutable) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                TextButton(onClick = onOpen, enabled = !busy) {
                    Text(stringResource(R.string.device_action_detail))
                }
                if (key.status == ApiKeyStatus.PAUSED) {
                    TextButton(onClick = onResume, enabled = !busy) {
                        Text(stringResource(R.string.device_resume))
                    }
                } else {
                    TextButton(onClick = onPause, enabled = !busy) {
                        Text(stringResource(R.string.device_pause))
                    }
                }
                TextButton(onClick = onRotate, enabled = !busy) {
                    Text(stringResource(R.string.apikey_rotate))
                }
                TextButton(onClick = onRevoke, enabled = !busy) {
                    Text(
                        text = stringResource(R.string.apikey_revoke),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
