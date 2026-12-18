package com.jaquisoft.jaquisms.features.devices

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.LoadingState
import com.jaquisoft.jaquisms.core.designsystem.PendingNotice
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.designsystem.StatusRow
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.security.SecureClipboard
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.domain.model.ApiKeyInfo
import com.jaquisoft.jaquisms.domain.model.DeviceDetail
import com.jaquisoft.jaquisms.domain.model.DeviceStatus
import com.jaquisoft.jaquisms.features.auth.message
import com.jaquisoft.jaquisms.features.integrations.label
import com.jaquisoft.jaquisms.features.integrations.tone

@Composable
fun DeviceDetailScreen(
    onBack: () -> Unit,
    onOpenApiKey: (String) -> Unit,
    onDeleted: () -> Unit,
    viewModel: DeviceDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf(false) }
    var revoking by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(state.deleted) {
        if (state.deleted) onDeleted()
    }

    state.notice?.let { notice ->
        val text = stringResource(notice)
        LaunchedEffect(notice) {
            snackbar.showSnackbar(text)
            viewModel.clearNotice()
        }
    }

    Box(Modifier.fillMaxSize()) {
        DetailScaffold(
            title = state.device?.name ?: stringResource(R.string.device_detail_title),
            onBack = onBack,
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.xl),
            ) {
                when {
                    state.loading -> LoadingState(label = stringResource(R.string.devices_loading))
                    state.error != null && state.device == null -> ErrorCard(
                        message = state.error!!.message(),
                        onRetry = viewModel::load,
                    )

                    state.device != null -> {
                        val device = state.device!!
                        DeviceStatusSection(
                            device = device,
                            localEngineAvailable = state.localEngineAvailable,
                            engineEnabled = state.engineEnabled,
                            isCurrent = state.isCurrentDevice,
                            canManage = state.canManage,
                            busy = state.busy,
                            onServerGatewayChange = viewModel::setServerGatewayEnabled,
                        )
                        Spacer(Modifier.height(Spacing.md))
                        SectionCard(title = stringResource(R.string.device_general_info)) {
                            InfoRow(
                                label = stringResource(R.string.device_id_label),
                                value = device.id,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = {
                                    SecureClipboard.copy(context, "Device ID", device.id, sensitive = false)
                                    copied = true
                                }) {
                                    Text(
                                        if (copied) {
                                            stringResource(R.string.device_copied)
                                        } else {
                                            stringResource(R.string.device_copy_device_id)
                                        },
                                    )
                                }
                            }
                            InfoRow(stringResource(R.string.device_manufacturer), device.manufacturer.orEmpty())
                            InfoRow(stringResource(R.string.device_model), device.model.orEmpty())
                            InfoRow(stringResource(R.string.device_android_version), device.androidVersion.orEmpty())
                            InfoRow(stringResource(R.string.device_app_version), device.appVersion.orEmpty())
                            InfoRow(
                                stringResource(R.string.device_registered_at),
                                formatIso(device.registeredAt),
                            )
                            InfoRow(
                                stringResource(R.string.device_last_activity),
                                formatIso(device.lastSeenAt),
                            )
                        }

                        if (state.sims.isNotEmpty()) {
                            Spacer(Modifier.height(Spacing.md))
                            SectionCard(title = stringResource(R.string.device_sims)) {
                                state.sims.forEach { sim ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(sim.displayName, style = MaterialTheme.typography.bodyMedium)
                                            val detail = listOfNotNull(
                                                sim.carrierName,
                                                sim.maskedPhoneNumber,
                                            ).joinToString(" · ")
                                            if (detail.isNotBlank()) {
                                                Text(
                                                    detail,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        if (sim.isDefault) {
                                            StatusChip(
                                                text = stringResource(R.string.device_sim_default),
                                                tone = StatusTone.SUCCESS,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(Spacing.md))
                        SectionCard(title = stringResource(R.string.device_configuration)) {
                            InfoRow(
                                stringResource(R.string.device_limits_daily),
                                device.settings.dailySegmentLimit?.toString()
                                    ?: stringResource(R.string.common_unknown),
                            )
                            InfoRow(
                                stringResource(R.string.device_limits_monthly),
                                device.settings.monthlySegmentLimit?.toString()
                                    ?: stringResource(R.string.common_unknown),
                            )
                            InfoRow(
                                stringResource(R.string.device_max_segments),
                                device.settings.maxSegmentsPerMessage.toString(),
                            )
                            InfoRow(
                                stringResource(R.string.device_international),
                                if (device.settings.allowInternationalSms) {
                                    stringResource(R.string.status_granted)
                                } else {
                                    stringResource(R.string.status_denied)
                                },
                            )
                            InfoRow(
                                stringResource(R.string.device_allowed_countries),
                                device.settings.allowedCountries.joinToString(", ")
                                    .ifBlank { stringResource(R.string.common_unknown) },
                            )
                        }

                        Spacer(Modifier.height(Spacing.md))
                        SectionCard(title = stringResource(R.string.device_api_keys_authorized)) {
                            if (state.keysLoading) {
                                Text(stringResource(R.string.devices_loading))
                            } else if (state.authorizedKeys.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.device_no_api_keys),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                state.authorizedKeys.forEach { key ->
                                    ApiKeyRow(key = key, onClick = { onOpenApiKey(key.id) })
                                }
                            }
                        }

                        if (state.error != null) {
                            Spacer(Modifier.height(Spacing.md))
                            Text(
                                text = state.error!!.message(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        if (state.canManage) {
                            Spacer(Modifier.height(Spacing.xl))
                            Row {
                                if (device.status == DeviceStatus.REVOKED) {
                                    TextButton(onClick = { deleting = true }, enabled = !state.busy) {
                                        Text(
                                            text = stringResource(R.string.device_delete),
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                } else {
                                    if (device.status == DeviceStatus.PAUSED) {
                                        TextButton(onClick = viewModel::resume, enabled = !state.busy) {
                                            Text(stringResource(R.string.device_resume))
                                        }
                                    } else {
                                        TextButton(onClick = viewModel::pause, enabled = !state.busy) {
                                            Text(stringResource(R.string.device_pause))
                                        }
                                    }
                                    TextButton(onClick = { editing = true }, enabled = !state.busy) {
                                        Text(stringResource(R.string.device_edit))
                                    }
                                    if (viewModel.canRecoverCredentials()) {
                                        TextButton(onClick = viewModel::recoverCredentials, enabled = !state.busy) {
                                            Text(stringResource(R.string.device_recover_credentials))
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { revoking = true }, enabled = !state.busy) {
                                        Text(
                                            text = stringResource(R.string.device_revoke),
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(Spacing.xl))
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(Spacing.lg),
        )
    }

    if (editing) {
        val device = state.device
        if (device != null) {
            RenameDeviceDialog(
                initial = device.name,
                onDismiss = { editing = false },
                onConfirm = { name ->
                    viewModel.rename(name)
                    editing = false
                },
            )
        }
    }

    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.device_delete_confirm_title)) },
            text = { Text(stringResource(R.string.device_delete_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete()
                    deleting = false
                }) {
                    Text(
                        text = stringResource(R.string.device_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    if (revoking) {
        AlertDialog(
            onDismissRequest = { revoking = false },
            title = { Text(stringResource(R.string.device_revoke_confirm_title)) },
            text = { Text(stringResource(R.string.device_revoke_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.revoke()
                    revoking = false
                }) {
                    Text(stringResource(R.string.device_revoke))
                }
            },
            dismissButton = {
                TextButton(onClick = { revoking = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun DeviceStatusSection(
    device: DeviceDetail,
    localEngineAvailable: Boolean,
    engineEnabled: Boolean,
    isCurrent: Boolean,
    canManage: Boolean,
    busy: Boolean,
    onServerGatewayChange: (Boolean) -> Unit,
) {
    SectionCard(title = stringResource(R.string.device_status_title)) {
        if (isCurrent) {
            StatusChip(text = stringResource(R.string.device_current_badge), tone = StatusTone.SUCCESS)
            Spacer(Modifier.height(Spacing.xs))
        }
        StatusRow(
            label = stringResource(R.string.device_status_label),
            value = device.status.label(),
            tone = device.status.tone(),
        )
        StatusRow(
            label = stringResource(R.string.devices_connection),
            value = device.connectionStatus.label(),
            tone = device.connectionStatus.tone(),
        )
        StatusRow(
            label = stringResource(R.string.device_local_engine),
            value = if (engineEnabled && localEngineAvailable) {
                stringResource(R.string.device_engine_available)
            } else {
                stringResource(R.string.device_engine_unavailable)
            },
            tone = if (engineEnabled && localEngineAvailable) StatusTone.SUCCESS else StatusTone.WARNING,
        )
        StatusRow(
            label = stringResource(R.string.device_gateway_remote),
            value = if (device.settings.gatewayEnabled) {
                stringResource(R.string.device_gateway_authorized)
            } else {
                stringResource(R.string.device_gateway_pending)
            },
            tone = if (device.settings.gatewayEnabled) StatusTone.SUCCESS else StatusTone.WARNING,
        )
        StatusRow(
            label = stringResource(R.string.device_remote_sms),
            value = if (device.remoteSmsAvailable) {
                stringResource(R.string.device_remote_sms_available)
            } else {
                stringResource(R.string.device_remote_sms_server_unavailable)
            },
            tone = if (device.remoteSmsAvailable) StatusTone.SUCCESS else StatusTone.WARNING,
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = stringResource(R.string.device_remote_sms_authorization_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (canManage && device.status != DeviceStatus.REVOKED) {
            Spacer(Modifier.height(Spacing.xs))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.gateway_remote_sms_authorization),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = device.settings.gatewayEnabled,
                    onCheckedChange = onServerGatewayChange,
                    enabled = !busy &&
                        (device.settings.gatewayEnabled || device.remoteSmsAvailable),
                )
            }
        }
    }
}

@Composable
private fun ApiKeyRow(key: ApiKeyInfo, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(key.name, style = MaterialTheme.typography.bodyMedium)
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
}

@Composable
private fun RenameDeviceDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.device_edit)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.device_name_label)) },
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}

@Composable
private fun formatIso(value: String?): String =
    value?.let(TimeFormat::isoDateTime)?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.dashboard_never)
