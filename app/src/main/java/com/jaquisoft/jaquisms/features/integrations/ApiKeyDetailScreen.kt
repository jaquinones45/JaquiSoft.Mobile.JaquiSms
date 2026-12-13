package com.jaquisoft.jaquisms.features.integrations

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.security.SecureWindowEffect
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.domain.model.ApiKeyScopes
import com.jaquisoft.jaquisms.domain.model.ApiKeyStatus
import com.jaquisoft.jaquisms.domain.model.DeviceAccessMode
import com.jaquisoft.jaquisms.features.auth.message

@Composable
fun ApiKeyDetailScreen(
    onBack: () -> Unit,
    onOpenSecret: () -> Unit,
    viewModel: ApiKeyDetailViewModel = hiltViewModel(),
) {
    SecureWindowEffect()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showEdit by rememberSaveable { mutableStateOf(false) }
    var showRotate by rememberSaveable { mutableStateOf(false) }
    var showRevoke by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.goToSecret) {
        if (state.goToSecret) {
            viewModel.consumeSecretNavigation()
            onOpenSecret()
        }
    }

    val key = state.apiKey

    DetailScaffold(
        title = stringResource(R.string.apikey_detail_title),
        onBack = onBack,
    ) { padding ->
        if (key == null) {
            if (state.loading) {
                LoadingState(
                    label = stringResource(R.string.apikey_loading),
                    modifier = Modifier.padding(padding),
                )
            } else {
                Column(modifier = Modifier.fillMaxSize().padding(padding).padding(Spacing.xl)) {
                    Text(
                        text = state.error?.message() ?: stringResource(R.string.error_unknown),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    PrimaryActionButton(
                        text = stringResource(R.string.common_retry),
                        onClick = viewModel::load,
                    )
                }
            }
            return@DetailScaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusChip(text = key.status.label(), tone = key.status.tone())
                Spacer(Modifier.height(Spacing.xs))
            }
            Spacer(Modifier.height(Spacing.md))

            SectionCard(title = key.name) {
                InfoRow(
                    label = stringResource(R.string.apikey_detail_prefix),
                    value = key.maskedKey,
                )
                InfoRow(
                    label = stringResource(R.string.apikey_created_environment),
                    value = key.environment.labelValue(),
                )
                if (!key.description.isNullOrBlank()) {
                    InfoRow(
                        label = stringResource(R.string.apikey_field_description),
                        value = key.description,
                    )
                }
                InfoRow(
                    label = stringResource(R.string.apikey_created_at),
                    value = TimeFormat.isoDateTime(key.createdAt).ifBlank {
                        stringResource(R.string.common_unknown)
                    },
                )
                InfoRow(
                    label = stringResource(R.string.apikey_last_used),
                    value = TimeFormat.isoDateTime(key.lastUsedAt).ifBlank {
                        stringResource(R.string.apikey_never_used)
                    },
                )
                InfoRow(
                    label = stringResource(R.string.apikey_expiry),
                    value = TimeFormat.isoDateTime(key.expiresAt).ifBlank {
                        stringResource(R.string.apikey_no_expiry)
                    },
                )
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.apikey_detail_scopes)) {
                if (key.scopes.isEmpty()) {
                    Text(
                        text = stringResource(R.string.apikey_detail_scopes_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    key.scopes.forEach { scope ->
                        InfoRow(
                            label = stringResource(R.string.apikey_detail_scope_item),
                            value = scopeLabel(scope),
                        )
                    }
                }
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.apikey_detail_devices)) {
                InfoRow(
                    label = stringResource(R.string.apikey_detail_access_mode),
                    value = if (key.deviceAccessMode == DeviceAccessMode.ALL) {
                        stringResource(R.string.apikey_all_devices)
                    } else {
                        key.allowedDeviceIds.size.toString()
                    },
                )
                if (key.allowedDeviceIds.isNotEmpty()) {
                    key.allowedDeviceIds.forEach { deviceId ->
                        InfoRow(
                            label = stringResource(R.string.integrations_device_id),
                            value = deviceId,
                        )
                    }
                }
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.apikey_detail_limits)) {
                InfoRow(
                    label = stringResource(R.string.apikey_limit_daily),
                    value = key.dailySegmentLimit?.toString()
                        ?: stringResource(R.string.apikey_limit_none),
                )
                InfoRow(
                    label = stringResource(R.string.apikey_limit_monthly),
                    value = key.monthlySegmentLimit?.toString()
                        ?: stringResource(R.string.apikey_limit_none),
                )
                InfoRow(
                    label = stringResource(R.string.apikey_limit_rpm),
                    value = key.requestsPerMinute?.toString()
                        ?: stringResource(R.string.apikey_limit_none),
                )
                if (key.allowedCountries.isNotEmpty()) {
                    InfoRow(
                        label = stringResource(R.string.apikey_detail_countries),
                        value = key.allowedCountries.joinToString(", "),
                    )
                }
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.apikey_detail_activity)) {
                if (state.activity.isEmpty()) {
                    Text(
                        text = stringResource(R.string.apikey_detail_activity_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.activity.take(10).forEach { entry ->
                        InfoRow(
                            label = TimeFormat.isoDateTime(entry.createdAt),
                            value = entry.action,
                        )
                    }
                }
            }

            Spacer(Modifier.height(Spacing.md))
            PendingNotice(text = stringResource(R.string.apikey_detail_no_recover))

            state.notice?.let { notice ->
                Spacer(Modifier.height(Spacing.md))
                Text(
                    text = stringResource(notice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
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

            Spacer(Modifier.height(Spacing.lg))
            if (state.canManage && key.status != ApiKeyStatus.REVOKED) {
                OutlinedButton(
                    onClick = { showEdit = true },
                    enabled = state.isMutable && !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.apikey_detail_edit))
                }
                Spacer(Modifier.height(Spacing.sm))
                if (key.status == ApiKeyStatus.ACTIVE) {
                    OutlinedButton(
                        onClick = viewModel::pause,
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.device_pause))
                    }
                } else if (key.status == ApiKeyStatus.PAUSED) {
                    OutlinedButton(
                        onClick = viewModel::resume,
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.device_resume))
                    }
                }
                Spacer(Modifier.height(Spacing.sm))
                OutlinedButton(
                    onClick = { showRotate = true },
                    enabled = state.isMutable && !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.apikey_rotate))
                }
                Spacer(Modifier.height(Spacing.sm))
                Button(
                    onClick = { showRevoke = true },
                    enabled = state.isMutable && !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.apikey_revoke))
                }
            } else if (!state.canManage) {
                PendingNotice(text = stringResource(R.string.apikey_manage_forbidden))
            }
            Spacer(Modifier.height(Spacing.xl))
        }
    }

    if (showEdit && key != null) {
        EditKeyDialog(
            name = key.name,
            description = key.description.orEmpty(),
            logoUrl = key.logoUrl.orEmpty(),
            scopes = key.scopes.ifEmpty { listOf(ApiKeyScopes.INTEGRATION_VALIDATE) },
            saving = state.busy,
            onDismiss = { showEdit = false },
            onSave = { name, description, scopes, logoUrl ->
                showEdit = false
                viewModel.saveEdits(
                    name = name,
                    description = description,
                    scopes = scopes,
                    deviceAccessMode = key.deviceAccessMode.name,
                    allowedDeviceIds = key.allowedDeviceIds,
                    logoUrl = logoUrl,
                )
            },
        )
    }

    if (showRotate) {
        AlertDialog(
            onDismissRequest = { showRotate = false },
            title = { Text(stringResource(R.string.apikey_rotate_title)) },
            text = { Text(stringResource(R.string.apikey_rotate_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showRotate = false
                    viewModel.rotate()
                }) {
                    Text(stringResource(R.string.apikey_rotate))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRotate = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    if (showRevoke) {
        AlertDialog(
            onDismissRequest = { showRevoke = false },
            title = { Text(stringResource(R.string.apikey_revoke_confirm_title)) },
            text = { Text(stringResource(R.string.apikey_revoke_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showRevoke = false
                    viewModel.revoke()
                }) {
                    Text(stringResource(R.string.apikey_revoke))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRevoke = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun EditKeyDialog(
    name: String,
    description: String,
    logoUrl: String,
    scopes: List<String>,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String?, List<String>, String?) -> Unit,
) {
    var editName by remember { mutableStateOf(name) }
    var editDescription by remember { mutableStateOf(description) }
    var editLogoUrl by remember { mutableStateOf(logoUrl) }
    var logoError by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(scopes.toSet()) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.apikey_edit_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it },
                    label = { Text(stringResource(R.string.apikey_field_name)) },
                    singleLine = true,
                )
                Spacer(Modifier.height(Spacing.sm))
                OutlinedTextField(
                    value = editDescription,
                    onValueChange = { editDescription = it },
                    label = { Text(stringResource(R.string.apikey_field_description)) },
                    singleLine = true,
                )
                Spacer(Modifier.height(Spacing.sm))
                OutlinedTextField(
                    value = editLogoUrl,
                    onValueChange = {
                        editLogoUrl = it
                        logoError = false
                    },
                    label = { Text(stringResource(R.string.connection_app_logo_url)) },
                    singleLine = true,
                    isError = logoError,
                    supportingText = if (logoError) {
                        { Text(stringResource(R.string.connection_app_logo_invalid)) }
                    } else null,
                )
                Spacer(Modifier.height(Spacing.md))
                Text(
                    text = stringResource(R.string.apikey_detail_scopes),
                    style = MaterialTheme.typography.titleSmall,
                )
                ApiKeyScopes.selectable.forEach { scope ->
                    val reserved = scope in ApiKeyScopes.reserved
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = scope in selected,
                                enabled = !reserved,
                                onValueChange = { checked ->
                                    selected = if (checked) selected + scope else selected - scope
                                },
                            )
                            .padding(vertical = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = scope in selected,
                            enabled = !reserved,
                            onCheckedChange = null,
                        )
                        Column(modifier = Modifier.padding(start = Spacing.sm)) {
                            Text(text = scopeLabel(scope), style = MaterialTheme.typography.bodyMedium)
                            if (reserved) {
                                Text(
                                    text = stringResource(R.string.apikey_scope_reserved),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (showError) {
                    Text(
                        text = stringResource(R.string.apikey_name_required),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val updatedLogoUrl = editLogoUrl.trim()
                    if (editName.isBlank() || selected.isEmpty()) {
                        showError = true
                    } else if (updatedLogoUrl.isNotEmpty() && !isApplicationLogoUrl(updatedLogoUrl)) {
                        logoError = true
                    } else {
                        onSave(
                            editName.trim(),
                            editDescription.trim().ifBlank { null },
                            selected.toList(),
                            updatedLogoUrl.takeIf { it != logoUrl },
                        )
                    }
                },
                enabled = !saving,
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}
