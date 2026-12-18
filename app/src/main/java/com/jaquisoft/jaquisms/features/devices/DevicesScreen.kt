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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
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
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.domain.model.DeviceConnectionStatus
import com.jaquisoft.jaquisms.domain.model.DeviceStatus
import com.jaquisoft.jaquisms.domain.model.DeviceSummary
import com.jaquisoft.jaquisms.features.auth.message

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(
    onBack: () -> Unit,
    onRegister: () -> Unit,
    onOpenDetail: (String) -> Unit,
    viewModel: DevicesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var showFilters by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<DeviceSummary?>(null) }
    var revoking by remember { mutableStateOf<DeviceSummary?>(null) }

    LifecycleResumeEffect(viewModel) {
        viewModel.load()
        onPauseOrDispose { }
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
            title = stringResource(R.string.devices_title),
            onBack = onBack,
            actions = {
                TextButton(onClick = onRegister) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(Spacing.xs))
                    Text(stringResource(R.string.device_register_action))
                }
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.xl, vertical = Spacing.md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = viewModel::setQuery,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text(stringResource(R.string.devices_search_hint)) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    )
                    Spacer(Modifier.width(Spacing.sm))
                    IconButton(onClick = { showFilters = true }) {
                        Icon(Icons.Default.FilterList, contentDescription = stringResource(R.string.devices_filter))
                    }
                }

                if (state.filtersActive) {
                    Spacer(Modifier.height(Spacing.xs))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        state.statusFilter?.let {
                            FilterChip(
                                selected = true,
                                onClick = { viewModel.applyFilters(null, state.connectionFilter) },
                                label = { Text(it.label()) },
                            )
                            Spacer(Modifier.width(Spacing.xs))
                        }
                        state.connectionFilter?.let {
                            FilterChip(
                                selected = true,
                                onClick = { viewModel.applyFilters(state.statusFilter, null) },
                                label = { Text(it.label()) },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = viewModel::clearFilters) {
                            Text(stringResource(R.string.devices_filter_clear))
                        }
                    }
                }

                Spacer(Modifier.height(Spacing.md))

                if (state.error != null && state.devices.isEmpty()) {
                    ErrorCard(message = state.error!!.message(), onRetry = viewModel::load)
                } else {
                    when {
                        state.loading && state.devices.isEmpty() ->
                            LoadingState(label = stringResource(R.string.devices_loading))

                        state.devices.isEmpty() -> {
                            EmptyState(
                                icon = Icons.Default.PhoneAndroid,
                                title = stringResource(R.string.devices_empty_title),
                                body = stringResource(R.string.devices_empty_body),
                            )
                            PrimaryActionButton(
                                text = stringResource(R.string.device_register_cta),
                                onClick = onRegister,
                            )
                        }

                        state.filtered.isEmpty() -> EmptyState(
                            icon = Icons.Default.PhoneAndroid,
                            title = stringResource(R.string.devices_no_results),
                            body = stringResource(R.string.devices_no_results_body),
                        )

                        else -> state.filtered.forEach { device ->
                            DeviceCard(
                                device = device,
                                isCurrent = device.id == state.currentDeviceId,
                                busy = state.busyDeviceId == device.id,
                                canManage = state.canManage,
                                onOpen = { onOpenDetail(device.id) },
                                onPause = { viewModel.pause(device.id) },
                                onResume = { viewModel.resume(device.id) },
                                onEdit = { editing = device },
                                onRevoke = { revoking = device },
                            )
                            Spacer(Modifier.height(Spacing.md))
                        }
                    }
                }

                if (!state.canManage && state.devices.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.devices_manage_forbidden),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Spacing.md))
                }
                Spacer(Modifier.height(Spacing.xl))
            }
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(Spacing.lg),
        )
    }

    if (showFilters) {
        ModalBottomSheet(onDismissRequest = { showFilters = false }) {
            FilterSheet(
                status = state.statusFilter,
                connection = state.connectionFilter,
                onApply = { status, connection ->
                    viewModel.applyFilters(status, connection)
                    showFilters = false
                },
            )
        }
    }

    editing?.let { device ->
        RenameDialog(
            initial = device.name,
            onDismiss = { editing = null },
            onConfirm = { name ->
                viewModel.rename(device.id, name)
                editing = null
            },
        )
    }

    revoking?.let { device ->
        AlertDialog(
            onDismissRequest = { revoking = null },
            title = { Text(stringResource(R.string.device_revoke_confirm_title)) },
            text = { Text(stringResource(R.string.device_revoke_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.revoke(device.id)
                    revoking = null
                }) {
                    Text(stringResource(R.string.device_revoke))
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
private fun DeviceCard(
    device: DeviceSummary,
    isCurrent: Boolean,
    busy: Boolean,
    canManage: Boolean,
    onOpen: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onEdit: () -> Unit,
    onRevoke: () -> Unit,
) {
    SectionCard(modifier = Modifier.clickable(onClick = onOpen)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(text = device.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = device.shortId,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusChip(text = device.status.label(), tone = device.status.tone())
            if (isCurrent) {
                Spacer(Modifier.width(Spacing.xs))
                StatusChip(text = stringResource(R.string.device_current_badge), tone = StatusTone.SUCCESS)
            }
        }
        Spacer(Modifier.height(Spacing.sm))
        InfoRow(
            label = stringResource(R.string.devices_connection),
            value = device.connectionStatus.label(),
        )
        InfoRow(
            label = stringResource(R.string.devices_sim),
            value = device.defaultSim?.displayName ?: stringResource(R.string.device_no_sim),
        )
        InfoRow(
            label = stringResource(R.string.device_last_activity),
            value = device.lastSeenAt?.let(TimeFormat::isoDateTime)
                ?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.dashboard_never),
        )
        Spacer(Modifier.height(Spacing.xs))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onOpen) { Text(stringResource(R.string.device_action_detail)) }
            if (canManage && device.status == DeviceStatus.PAUSED) {
                TextButton(onClick = onResume, enabled = !busy) {
                    Text(stringResource(R.string.device_resume))
                }
            } else if (canManage && device.status != DeviceStatus.REVOKED) {
                TextButton(onClick = onPause, enabled = !busy) {
                    Text(stringResource(R.string.device_pause))
                }
            }
            if (canManage && device.status != DeviceStatus.REVOKED) {
                TextButton(onClick = onEdit, enabled = !busy) {
                    Text(stringResource(R.string.device_edit))
                }
                TextButton(onClick = onRevoke, enabled = !busy) {
                    Text(
                        text = stringResource(R.string.device_revoke),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(
    status: DeviceStatus?,
    connection: DeviceConnectionStatus?,
    onApply: (DeviceStatus?, DeviceConnectionStatus?) -> Unit,
) {
    var selectedStatus by remember { mutableStateOf(status) }
    var selectedConnection by remember { mutableStateOf(connection) }

    Column(Modifier.padding(Spacing.xl)) {
        Text(stringResource(R.string.devices_filter), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(Spacing.md))
        Text(stringResource(R.string.devices_filter_status), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(Spacing.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            DeviceStatus.entries.forEach { candidate ->
                FilterChip(
                    selected = selectedStatus == candidate,
                    onClick = {
                        selectedStatus = if (selectedStatus == candidate) null else candidate
                    },
                    label = { Text(candidate.label()) },
                )
            }
            FilterChip(
                selected = selectedStatus == null,
                onClick = { selectedStatus = null },
                label = { Text(stringResource(R.string.devices_filter_all)) },
            )
        }
        Spacer(Modifier.height(Spacing.md))
        Text(stringResource(R.string.devices_filter_connection), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(Spacing.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            DeviceConnectionStatus.entries.forEach { candidate ->
                FilterChip(
                    selected = selectedConnection == candidate,
                    onClick = {
                        selectedConnection = if (selectedConnection == candidate) null else candidate
                    },
                    label = { Text(candidate.label()) },
                )
            }
        }
        Spacer(Modifier.height(Spacing.xl))
        PrimaryActionButton(
            text = stringResource(R.string.devices_filter_apply),
            onClick = { onApply(selectedStatus, selectedConnection) },
        )
        Spacer(Modifier.height(Spacing.md))
    }
}

@Composable
private fun RenameDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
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
internal fun ErrorCard(message: String, onRetry: () -> Unit) {
    SectionCard {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.height(Spacing.sm))
        TextButton(onClick = onRetry) { Text(stringResource(R.string.common_retry)) }
    }
}
