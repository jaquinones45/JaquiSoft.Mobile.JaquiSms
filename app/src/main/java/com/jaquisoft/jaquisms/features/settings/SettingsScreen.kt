package com.jaquisoft.jaquisms.features.settings

import android.app.Activity
import android.os.Build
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import com.jaquisoft.jaquisms.features.auth.label

@Composable
fun SettingsScreen(
    onOpenProfile: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenGateway: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onOpenGuide: () -> Unit,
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
        SectionCard(title = stringResource(R.string.settings_device_section)) {
            InfoRow(
                label = stringResource(R.string.settings_device_model),
                value = Build.MODEL?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.common_unknown),
            )
            InfoRow(
                label = stringResource(R.string.settings_android),
                value = Build.VERSION.RELEASE,
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = stringResource(R.string.settings_default_sim),
                style = MaterialTheme.typography.bodyMedium,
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
            Spacer(Modifier.height(Spacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedButton(
                    onClick = onOpenDevices,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.settings_devices))
                }
                OutlinedButton(
                    onClick = onOpenGateway,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.gateway_open_status))
                }
            }
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.settings_app_section)) {
            Text(
                text = stringResource(R.string.settings_theme),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(Spacing.xs))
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
            Spacer(Modifier.height(Spacing.md))
            Text(
                text = stringResource(R.string.settings_language),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(Spacing.xs))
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
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.settings_about)) {
            InfoRow(
                label = stringResource(R.string.app_name),
                value = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
            )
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
            Spacer(Modifier.height(Spacing.sm))
            OutlinedButton(onClick = onOpenGuide, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_help))
            }
            Spacer(Modifier.height(Spacing.xs))
            OutlinedButton(onClick = onOpenAdvanced, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_advanced))
            }
        }
        Spacer(Modifier.height(Spacing.xl))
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
