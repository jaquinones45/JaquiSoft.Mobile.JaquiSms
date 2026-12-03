package com.jaquisoft.jaquisms.features.devices

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.PendingNotice
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.ScreenTitle
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusRow
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.security.SecureClipboard
import com.jaquisoft.jaquisms.features.auth.message

@Composable
fun DeviceRegistrationScreen(
    onBack: () -> Unit,
    onCreateApiKey: (String) -> Unit,
    onOpenDashboard: () -> Unit,
    viewModel: DeviceRegistrationViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    DetailScaffold(title = stringResource(R.string.device_register_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            val success = state.success
            if (success != null) {
                RegistrationSuccess(
                    deviceId = success.device.id,
                    onCreateApiKey = { onCreateApiKey(success.device.id) },
                    onOpenDashboard = onOpenDashboard,
                    onOpenDevices = onBack,
                )
            } else {
                ScreenTitle(
                    title = stringResource(R.string.device_register_title),
                    subtitle = stringResource(R.string.device_register_subtitle),
                )
                Spacer(Modifier.height(Spacing.xl))

                OutlinedTextField(
                    value = state.name,
                    onValueChange = viewModel::setName,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.device_name_label)) },
                    supportingText = { Text(stringResource(R.string.device_name_hint)) },
                )
                Spacer(Modifier.height(Spacing.md))

                val preview = state.preview
                SectionCard(title = stringResource(R.string.device_general_info)) {
                    if (preview == null) {
                        Text(stringResource(R.string.devices_loading))
                    } else {
                        InfoRow(stringResource(R.string.device_owner_account), preview.accountName)
                        InfoRow(stringResource(R.string.device_manufacturer), preview.manufacturer)
                        InfoRow(stringResource(R.string.device_model), preview.model)
                        InfoRow(stringResource(R.string.device_android_version), preview.androidVersion)
                        InfoRow(
                            stringResource(R.string.device_sms_capability),
                            if (preview.smsSupported) {
                                stringResource(R.string.device_sms_available)
                            } else {
                                stringResource(R.string.device_sms_unavailable)
                            },
                        )
                    }
                }

                Spacer(Modifier.height(Spacing.md))
                SectionCard(title = stringResource(R.string.device_permissions)) {
                    val preview = state.preview
                    if (preview != null) {
                        StatusRow(
                            label = stringResource(R.string.device_permission_sms_send),
                            value = permissionLabel(preview.canSendSms),
                            tone = if (preview.canSendSms) StatusTone.SUCCESS else StatusTone.WARNING,
                        )
                        StatusRow(
                            label = stringResource(R.string.device_permission_phone_state),
                            value = permissionLabel(preview.canReadSims),
                            tone = if (preview.canReadSims) StatusTone.SUCCESS else StatusTone.WARNING,
                        )
                        if (!preview.canSendSms || !preview.canReadSims) {
                            Spacer(Modifier.height(Spacing.xs))
                            PendingNotice(text = stringResource(R.string.device_register_permissions_missing))
                        }
                    }
                }

                if (state.preview?.sims?.isNotEmpty() == true) {
                    Spacer(Modifier.height(Spacing.md))
                    SectionCard(title = stringResource(R.string.device_sims)) {
                        state.preview?.sims?.forEach { sim ->
                            InfoRow(
                                label = sim.displayName,
                                value = sim.carrierName ?: stringResource(R.string.common_unknown),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(Spacing.md))
                PendingNotice(text = stringResource(R.string.device_register_success_note))

                state.error?.let { error ->
                    Spacer(Modifier.height(Spacing.md))
                    ErrorCard(message = error.message(), onRetry = viewModel::register)
                    if (error == AppErrorCode.DEVICE_ALREADY_REGISTERED) {
                        Text(
                            text = stringResource(R.string.device_recover_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(Spacing.xl))
                PrimaryActionButton(
                    text = stringResource(R.string.device_register_cta),
                    onClick = viewModel::register,
                    loading = state.registering,
                    enabled = state.canManage && state.preview != null,
                )
                if (!state.canManage) {
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        text = stringResource(R.string.devices_manage_forbidden),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(Spacing.xl))
            }
        }
    }
}

@Composable
private fun RegistrationSuccess(
    deviceId: String,
    onCreateApiKey: () -> Unit,
    onOpenDashboard: () -> Unit,
    onOpenDevices: () -> Unit,
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    ScreenTitle(
        title = stringResource(R.string.device_registered_title),
        subtitle = stringResource(R.string.device_registered_body),
    )
    Spacer(Modifier.height(Spacing.xl))
    SectionCard(title = stringResource(R.string.device_id_label)) {
        Text(text = deviceId, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(Spacing.xs))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                SecureClipboard.copy(context, "Device ID", deviceId, sensitive = false)
                copied = true
            }) {
                Text(
                    if (copied) {
                        stringResource(R.string.device_copied)
                    } else {
                        stringResource(R.string.device_copy)
                    },
                )
            }
        }
    }
    Spacer(Modifier.height(Spacing.md))
    PendingNotice(text = stringResource(R.string.device_register_success_note))
    Spacer(Modifier.height(Spacing.xl))
    PrimaryActionButton(
        text = stringResource(R.string.device_create_first_key),
        onClick = onCreateApiKey,
    )
    Spacer(Modifier.height(Spacing.sm))
    TextButton(onClick = onOpenDashboard, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.device_go_dashboard))
    }
    TextButton(onClick = onOpenDevices, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.devices_title))
    }
}

@Composable
private fun permissionLabel(granted: Boolean): String =
    if (granted) stringResource(R.string.status_granted) else stringResource(R.string.status_denied)
