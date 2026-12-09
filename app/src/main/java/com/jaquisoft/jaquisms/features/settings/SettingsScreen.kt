package com.jaquisoft.jaquisms.features.settings

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.BuildConfig
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.AppLanguage
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.ScreenTitle
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusRow
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.designsystem.ThemeMode
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionState
import com.jaquisoft.jaquisms.core.update.UpdateError
import com.jaquisoft.jaquisms.core.update.UpdateState
import com.jaquisoft.jaquisms.domain.model.FeatureFlags
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import com.jaquisoft.jaquisms.features.auth.label

@Composable
fun SettingsScreen(
    onOpenDiagnostics: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAccountSettings: () -> Unit,
    onOpenMembers: () -> Unit,
    onOpenInvitations: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenGateway: () -> Unit,
    onOpenRemoteSms: () -> Unit,
    onOpenUsage: () -> Unit,
    onOpenPending: () -> Unit,
    onOpenConsent: () -> Unit,
    onLogout: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val settings = state.settings
    val activity = LocalContext.current as? Activity
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.refreshEnvironment(activity) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.refreshEnvironment(activity) }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(stringResource(R.string.settings_logout_title)) },
            text = { Text(stringResource(R.string.settings_logout_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                ) {
                    Text(stringResource(R.string.auth_logout))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.settings_clear_history_title)) },
            text = { Text(stringResource(R.string.settings_clear_history_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearHistory()
                        showClearDialog = false
                    },
                ) {
                    Text(stringResource(R.string.common_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xl),
    ) {
        ScreenTitle(title = stringResource(R.string.settings_title))
        Spacer(Modifier.height(Spacing.xl))

        SectionCard(title = stringResource(R.string.settings_account_section)) {
            InfoRow(
                label = stringResource(R.string.dashboard_signed_in_as),
                value = state.userName.ifBlank { stringResource(R.string.common_unknown) },
            )
            InfoRow(
                label = stringResource(R.string.dashboard_org),
                value = state.accountName.ifBlank { stringResource(R.string.common_unknown) },
            )
            InfoRow(
                label = stringResource(R.string.dashboard_role),
                value = state.role?.label() ?: stringResource(R.string.common_unknown),
            )
            Spacer(Modifier.height(Spacing.sm))
            OutlinedButton(onClick = onOpenProfile, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_profile))
            }
            Spacer(Modifier.height(Spacing.xs))
            OutlinedButton(onClick = onOpenDevices, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_devices))
            }
            Spacer(Modifier.height(Spacing.xs))
            OutlinedButton(onClick = onOpenGateway, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.gateway_open_status))
            }
            Spacer(Modifier.height(Spacing.xs))
            OutlinedButton(onClick = onOpenRemoteSms, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.remote_sms_title))
            }
            Spacer(Modifier.height(Spacing.xs))
            if (state.role?.has("account:update") == true) {
                OutlinedButton(
                    onClick = onOpenAccountSettings,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.settings_account))
                }
                Spacer(Modifier.height(Spacing.xs))
            }
            if (state.role?.has("members:manage") == true) {
                OutlinedButton(onClick = onOpenMembers, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.settings_members))
                }
                Spacer(Modifier.height(Spacing.xs))
                OutlinedButton(onClick = onOpenInvitations, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.settings_invitations))
                }
                Spacer(Modifier.height(Spacing.xs))
            }
            OutlinedButton(onClick = onOpenSecurity, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_security))
            }
            Spacer(Modifier.height(Spacing.xs))
            TextButton(onClick = { showLogoutDialog = true }, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.settings_logout),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.usage_title)) {
            OutlinedButton(onClick = onOpenUsage, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.dashboard_open_usage))
            }
            Spacer(Modifier.height(Spacing.xs))
            OutlinedButton(onClick = onOpenPending, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.dashboard_open_pending))
            }
            Spacer(Modifier.height(Spacing.xs))
            OutlinedButton(onClick = onOpenConsent, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.consent_title))
            }
        }

        if (state.featureFlags != null) {
            Spacer(Modifier.height(Spacing.md))
            FeatureFlagsCard(state.featureFlags!!)
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.settings_sms_engine)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_engine_enabled),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = settings?.engineEnabled == true,
                    onCheckedChange = viewModel::setEngineEnabled,
                )
            }
            if (settings?.engineEnabled == false) {
                Text(
                    text = stringResource(R.string.settings_engine_paused_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(Spacing.md))
            Text(
                text = stringResource(R.string.settings_default_sim),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(Spacing.xs))
            when {
                state.permission?.canReadSims == false -> Text(
                    text = stringResource(R.string.settings_sim_read_permission),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                state.sims.isEmpty() -> Text(
                    text = stringResource(R.string.settings_sim_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                else -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    state.sims.forEach { sim ->
                        FilterChip(
                            selected = settings?.selectedSubscriptionId == sim.subscriptionId,
                            onClick = { viewModel.selectSim(sim.subscriptionId) },
                            label = {
                                Text(
                                    if (sim.isDefaultForSms) {
                                        "${simLabel(sim)} · " +
                                            stringResource(R.string.settings_sim_default)
                                    } else {
                                        simLabel(sim)
                                    },
                                )
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(Spacing.md))
            val permission = state.permission
            StatusRow(
                label = stringResource(R.string.settings_send_sms_permission),
                value = permissionLabel(permission?.sendSms),
                tone = permissionTone(permission?.sendSms),
            )
            StatusRow(
                label = stringResource(R.string.settings_phone_state_permission),
                value = permissionLabel(permission?.phoneState),
                tone = permissionTone(permission?.phoneState),
            )
            if (permission != null && permission.telephonyAvailable &&
                (!permission.canSendSms || !permission.canReadSims)
            ) {
                Spacer(Modifier.height(Spacing.sm))
                OutlinedButton(
                    onClick = {
                        if (permission.isPermanentlyDenied) {
                            viewModel.openAppSettings()
                        } else {
                            permissionLauncher.launch(viewModel.requiredPermissions())
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            if (permission.isPermanentlyDenied) {
                                R.string.settings_open_app_settings
                            } else {
                                R.string.settings_grant_permissions
                            },
                        ),
                    )
                }
            }
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.settings_limits)) {
            LimitStepper(
                label = stringResource(R.string.settings_daily_limit),
                value = settings?.dailySegmentLimit ?: 0,
                display = if ((settings?.dailySegmentLimit ?: 0) == 0) {
                    stringResource(R.string.settings_unlimited)
                } else {
                    (settings?.dailySegmentLimit ?: 0).toString()
                },
                onDecrease = {
                    viewModel.setDailySegmentLimit(((settings?.dailySegmentLimit ?: 0) - 10).coerceAtLeast(0))
                },
                onIncrease = {
                    viewModel.setDailySegmentLimit((settings?.dailySegmentLimit ?: 0) + 10)
                },
            )
            LimitStepper(
                label = stringResource(R.string.settings_monthly_limit),
                value = settings?.monthlySegmentLimit ?: 0,
                display = if ((settings?.monthlySegmentLimit ?: 0) == 0) {
                    stringResource(R.string.settings_unlimited)
                } else {
                    (settings?.monthlySegmentLimit ?: 0).toString()
                },
                onDecrease = {
                    viewModel.setMonthlySegmentLimit(
                        ((settings?.monthlySegmentLimit ?: 0) - 100).coerceAtLeast(0),
                    )
                },
                onIncrease = {
                    viewModel.setMonthlySegmentLimit((settings?.monthlySegmentLimit ?: 0) + 100)
                },
            )
            LimitStepper(
                label = stringResource(R.string.settings_max_segments),
                value = settings?.maxSegmentsPerMessage ?: 1,
                display = (settings?.maxSegmentsPerMessage ?: 1).toString(),
                onDecrease = {
                    viewModel.setMaxSegmentsPerMessage(
                        ((settings?.maxSegmentsPerMessage ?: 1) - 1).coerceAtLeast(1),
                    )
                },
                onIncrease = {
                    viewModel.setMaxSegmentsPerMessage((settings?.maxSegmentsPerMessage ?: 1) + 1)
                },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_confirm_send),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = settings?.confirmManualSend == true,
                    onCheckedChange = viewModel::setConfirmManualSend,
                )
            }
            if (settings?.confirmManualSend == false) {
                Text(
                    text = stringResource(R.string.settings_confirm_send_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = stringResource(R.string.settings_limits_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.settings_history_retention)) {
            LimitStepper(
                label = stringResource(R.string.settings_retention_days),
                value = settings?.historyRetentionDays ?: 1,
                display = stringResource(
                    R.string.settings_days,
                    settings?.historyRetentionDays ?: 1,
                ),
                onDecrease = {
                    viewModel.setHistoryRetentionDays(
                        ((settings?.historyRetentionDays ?: 1) - 1).coerceAtLeast(1),
                    )
                },
                onIncrease = {
                    viewModel.setHistoryRetentionDays((settings?.historyRetentionDays ?: 1) + 1)
                },
            )
            Text(
                text = stringResource(
                    R.string.settings_history_retention_value,
                    settings?.historyRetentionDays ?: 1,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.settings_theme)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = (settings?.themeMode ?: ThemeMode.SYSTEM) == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = {
                            Text(
                                stringResource(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> R.string.settings_theme_system
                                        ThemeMode.LIGHT -> R.string.settings_theme_light
                                        ThemeMode.DARK -> R.string.settings_theme_dark
                                    },
                                ),
                            )
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.settings_language)) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                AppLanguage.entries.forEach { language ->
                    FilterChip(
                        selected = (settings?.language ?: AppLanguage.SYSTEM) == language,
                        onClick = { viewModel.setLanguage(language) },
                        label = {
                            Text(
                                stringResource(
                                    when (language) {
                                        AppLanguage.SYSTEM -> R.string.settings_language_system
                                        AppLanguage.SPANISH -> R.string.settings_language_spanish
                                        AppLanguage.ENGLISH -> R.string.settings_language_english
                                    },
                                ),
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = stringResource(R.string.settings_language_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.settings_api_url)) {
            OutlinedTextField(
                value = state.apiUrlDraft,
                onValueChange = viewModel::onApiUrlChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                placeholder = { Text(stringResource(R.string.settings_api_url_hint)) },
                isError = state.apiUrlError,
                supportingText = {
                    when {
                        state.apiUrlError -> Text(stringResource(R.string.settings_api_url_invalid))
                        state.apiUrlSaved -> Text(stringResource(R.string.settings_api_url_saved))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Spacing.sm))
            Button(onClick = viewModel::saveApiUrl, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_save))
            }
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.settings_about)) {
            InfoRow(
                label = stringResource(R.string.app_name),
                value = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
            )
            InfoRow(label = stringResource(R.string.diagnostics_android), android.os.Build.VERSION.RELEASE)
            if (viewModel.updateSupported) {
                Spacer(Modifier.height(Spacing.sm))
                OutlinedButton(
                    onClick = viewModel::checkForUpdates,
                    enabled = updateState !is UpdateState.Checking,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            if (updateState is UpdateState.Checking) {
                                R.string.update_checking
                            } else {
                                R.string.update_check
                            },
                        ),
                    )
                }
                when (val update = updateState) {
                    is UpdateState.UpToDate -> UpdateStatusText(stringResource(R.string.update_up_to_date))
                    is UpdateState.Available ->
                        UpdateStatusText(stringResource(R.string.update_new_version, update.version))
                    is UpdateState.Downloading -> UpdateStatusText(stringResource(R.string.update_downloading_short))
                    is UpdateState.Ready -> UpdateStatusText(stringResource(R.string.update_ready_short))
                    is UpdateState.Failed -> UpdateStatusText(stringResource(updateErrorMessage(update.reason)))
                    else -> Unit
                }
            }
            Spacer(Modifier.height(Spacing.md))
            OutlinedButton(
                onClick = { showClearDialog = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_clear_history))
            }
        }

        Spacer(Modifier.height(Spacing.md))
        OutlinedButton(
            onClick = onOpenDiagnostics,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.settings_diagnostics))
        }
        Spacer(Modifier.height(Spacing.xl))
    }
}

@Composable
private fun LimitStepper(
    label: String,
    value: Int,
    display: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(onClick = onDecrease, enabled = value > 0) {
            Text("−")
        }
        Text(
            text = display,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = Spacing.md),
        )
        OutlinedButton(onClick = onIncrease) {
            Text("+")
        }
    }
}

private fun simLabel(sim: SimSubscription): String {
    val carrier = sim.carrierName?.takeIf { it != sim.displayName }
    return if (carrier != null) "${sim.displayName} · $carrier" else sim.displayName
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
@Composable
private fun FeatureFlagsCard(flags: FeatureFlags) {
    SectionCard(title = stringResource(R.string.settings_feature_flags)) {
        FlagRow(R.string.settings_remote_sms_flag, flags.remoteSmsEnabled)
        FlagRow(R.string.settings_advanced_usage_flag, flags.advancedUsageEnabled)
        FlagRow(R.string.settings_multi_device_flag, flags.multiDeviceEnabled)
        FlagRow(R.string.settings_account_members_flag, flags.accountMembersEnabled)
        FlagRow(R.string.settings_biometric_flag, flags.biometricSecurityEnabled)
        FlagRow(R.string.settings_webhooks_flag, flags.webhooksUiEnabled)
        FlagRow(R.string.settings_api_docs_flag, flags.publicApiDocsEnabled)
        flags.note?.let {
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = stringResource(R.string.settings_feature_flags_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FlagRow(labelRes: Int, enabled: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = stringResource(labelRes), style = MaterialTheme.typography.bodyMedium)
        Text(
            text = stringResource(
                if (enabled) R.string.settings_flag_enabled else R.string.settings_flag_disabled,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.outline
            },
        )
    }
}

@Composable
private fun UpdateStatusText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Spacing.xs),
    )
}

private fun updateErrorMessage(reason: UpdateError): Int = when (reason) {
    UpdateError.NETWORK -> R.string.update_error_network
    UpdateError.DOWNLOAD -> R.string.update_error_download
    UpdateError.CHECKSUM -> R.string.update_error_checksum
    UpdateError.INSTALLER -> R.string.update_error_installer
}
