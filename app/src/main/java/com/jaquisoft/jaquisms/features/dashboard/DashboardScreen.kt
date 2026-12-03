package com.jaquisoft.jaquisms.features.dashboard

import android.app.Activity
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import com.jaquisoft.jaquisms.BuildConfig
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.InlineError
import com.jaquisoft.jaquisms.core.designsystem.MetricTile
import com.jaquisoft.jaquisms.core.designsystem.OfflineBanner
import com.jaquisoft.jaquisms.core.designsystem.PendingNotice
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.ScreenTitle
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusRow
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionStatus
import com.jaquisoft.jaquisms.core.security.SecureClipboard
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.core.websocket.ConnectionState
import com.jaquisoft.jaquisms.domain.model.ActivityEntry
import com.jaquisoft.jaquisms.domain.model.DashboardSummary
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import com.jaquisoft.jaquisms.domain.model.UsageTotals
import com.jaquisoft.jaquisms.features.auth.label
import com.jaquisoft.jaquisms.features.gateway.gatewayStateLabel
import com.jaquisoft.jaquisms.features.gateway.gatewayStateTone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onOpenDiagnostics: () -> Unit,
    onOpenSendSms: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenDevices: () -> Unit,
    onRegisterDevice: () -> Unit,
    onCreateApiKey: () -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenGateway: () -> Unit,
    onOpenUsage: () -> Unit,
    onOpenPending: () -> Unit,
    onOpenMessage: (String) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    var showAccountSheet by remember { mutableStateOf(false) }
    var copiedDevice by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.refresh(activity) }

    if (showAccountSheet) {
        ModalBottomSheet(onDismissRequest = { showAccountSheet = false }) {
            Column(modifier = Modifier.padding(Spacing.lg)) {
                Text(
                    text = stringResource(R.string.account_switch),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(Spacing.sm))
                state.accounts.forEach { account ->
                    ListItem(
                        headlineContent = { Text(account.name) },
                        supportingContent = { Text(account.role.label()) },
                        modifier = Modifier.clickable {
                            viewModel.selectAccount(account.id)
                            showAccountSheet = false
                        },
                    )
                }
                Spacer(Modifier.height(Spacing.lg))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xl),
    ) {
        ScreenTitle(
            title = stringResource(R.string.dashboard_title),
            subtitle = stringResource(R.string.dashboard_subtitle),
        )
        Spacer(Modifier.height(Spacing.xl))

        if (!state.online) {
            OfflineBanner(text = stringResource(R.string.dashboard_offline))
            Spacer(Modifier.height(Spacing.md))
        }
        if (state.serverError != null) {
            InlineError(
                text = state.serverError ?: "",
                retryLabel = stringResource(R.string.common_retry),
                onRetry = { viewModel.refresh(activity) },
            )
            Spacer(Modifier.height(Spacing.md))
        }

        state.serverSummary?.let { summary ->
            SectionCard(title = stringResource(R.string.dashboard_server_summary)) {
                if (summary.from != null && summary.to != null) {
                    Text(
                        text = stringResource(
                            R.string.dashboard_period,
                            TimeFormat.isoDateTime(summary.from),
                            TimeFormat.isoDateTime(summary.to),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Spacing.sm))
                }
                MetricGrid(summary)
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.dashboard_rate_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.sm))
                InfoRow(
                    label = stringResource(R.string.dashboard_device_count),
                    value = summary.devicesTotal.toString(),
                )
                InfoRow(
                    label = stringResource(R.string.dashboard_server_keys),
                    value = summary.activeApiKeys.toString(),
                )
                InfoRow(
                    label = stringResource(R.string.dashboard_last_activity),
                    value = summary.lastActivityAt?.let(TimeFormat::isoDateTime)
                        ?: stringResource(R.string.dashboard_never),
                )
                Spacer(Modifier.height(Spacing.xs))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedButton(onClick = onOpenUsage, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.dashboard_open_usage))
                    }
                    OutlinedButton(onClick = onOpenPending, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.dashboard_open_pending))
                    }
                }
            }
            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.dashboard_usage_today)) {
                UsageRows(summary.today)
            }
            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.dashboard_usage_month)) {
                UsageRows(summary.month)
            }
            Spacer(Modifier.height(Spacing.md))
        }

        if (state.serverDevices.isNotEmpty()) {
            SectionCard(title = stringResource(R.string.dashboard_server_devices)) {
                state.serverDevices.forEach { device ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenDevices)
                            .padding(vertical = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(device.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = listOfNotNull(device.manufacturer, device.model)
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = when (device.status) {
                                "PAUSED" -> stringResource(R.string.dashboard_device_paused)
                                "ACTIVE" -> stringResource(R.string.dashboard_device_online)
                                else -> device.status
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            Spacer(Modifier.height(Spacing.md))
        }

        SectionCard(title = stringResource(R.string.dashboard_activity_title)) {
            if (state.activity.isEmpty()) {
                Text(
                    text = stringResource(R.string.dashboard_activity_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.activity.forEach { entry ->
                    ActivityRow(entry = entry, onClick = { onOpenMessage(entry.messageId) })
                }
            }
        }
        Spacer(Modifier.height(Spacing.lg))

        SectionCard(title = stringResource(R.string.dashboard_account_title)) {
            InfoRow(
                label = stringResource(R.string.dashboard_signed_in_as),
                value = state.userName.ifBlank { state.userEmail },
            )
            InfoRow(
                label = stringResource(R.string.dashboard_org),
                value = state.accountName.ifBlank { stringResource(R.string.common_unknown) },
            )
            InfoRow(
                label = stringResource(R.string.dashboard_role),
                value = state.role?.label() ?: stringResource(R.string.common_unknown),
            )
            Spacer(Modifier.height(Spacing.xs))
            TextButton(onClick = onOpenProfile) {
                Text(stringResource(R.string.dashboard_open_profile))
            }
            if (state.accounts.size > 1) {
                TextButton(onClick = { showAccountSheet = true }) {
                    Text(stringResource(R.string.dashboard_switch_account))
                }
            }
        }
        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.dashboard_device_section)) {
            StatusRow(
                label = stringResource(R.string.dashboard_device_registered),
                value = if (state.linkedDeviceId != null) {
                    stringResource(R.string.common_yes)
                } else {
                    stringResource(R.string.common_no)
                },
                tone = if (state.linkedDeviceId != null) StatusTone.SUCCESS else StatusTone.WARNING,
            )
            StatusRow(
                label = stringResource(R.string.dashboard_local_engine),
                value = if (state.engineAvailable) {
                    stringResource(R.string.device_engine_available)
                } else {
                    stringResource(R.string.device_engine_unavailable)
                },
                tone = if (state.engineAvailable) StatusTone.SUCCESS else StatusTone.WARNING,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.gateway_toggle_label),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = state.gateway.manualEnabled,
                    onCheckedChange = viewModel::setGatewayEnabled,
                )
            }
            StatusRow(
                label = stringResource(R.string.gateway_dashboard_state),
                value = gatewayStateLabel(state.gateway.state),
                tone = gatewayStateTone(state.gateway.state),
            )
            TextButton(onClick = onOpenGateway) {
                Text(stringResource(R.string.gateway_open_status))
            }
            InfoRow(
                label = stringResource(R.string.dashboard_device_count),
                value = state.deviceCount?.toString() ?: "—",
            )
            InfoRow(
                label = stringResource(R.string.dashboard_active_keys),
                value = state.activeKeyCount?.toString() ?: "—",
            )
            state.linkedDeviceId?.let { linkedDeviceId ->
                Spacer(Modifier.height(Spacing.xs))
                TextButton(
                    onClick = {
                        SecureClipboard.copy(
                            context = context,
                            label = context.getString(R.string.device_id_label),
                            value = linkedDeviceId,
                            sensitive = false,
                        )
                        copiedDevice = true
                    },
                ) {
                    Text(
                        if (copiedDevice) {
                            stringResource(R.string.device_copied)
                        } else {
                            stringResource(R.string.dashboard_copy_device_id)
                        },
                    )
                }
            }
            TextButton(onClick = onOpenDevices) {
                Text(stringResource(R.string.dashboard_open_devices))
            }
            if (state.linkedDeviceId == null) {
                OutlinedButton(onClick = onRegisterDevice, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.dashboard_register_device))
                }
            }
            if (state.canManageKeys) {
                Spacer(Modifier.height(Spacing.xs))
                OutlinedButton(onClick = onCreateApiKey, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.dashboard_create_key))
                }
            }
            Spacer(Modifier.height(Spacing.xs))
            OutlinedButton(onClick = onOpenIntegrations, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.dashboard_open_integrations))
            }
        }
        Spacer(Modifier.height(Spacing.md))
        SectionCard {
            StatusRow(
                label = stringResource(R.string.dashboard_engine),
                value = if (state.engineEnabled) {
                    stringResource(R.string.status_running)
                } else {
                    stringResource(R.string.status_paused)
                },
                tone = if (state.engineEnabled) StatusTone.SUCCESS else StatusTone.WARNING,
            )
            StatusRow(
                label = stringResource(R.string.dashboard_sms_permission),
                value = permissionValue(state.permission),
                tone = permissionTone(state.permission),
            )
            StatusRow(
                label = stringResource(R.string.dashboard_sim_status),
                value = simValue(state),
                tone = simTone(state),
            )
            StatusRow(
                label = stringResource(R.string.dashboard_api_status),
                value = apiValue(state.apiStatus, state.checking),
                tone = apiTone(state.apiStatus, state.checking),
            )
            StatusRow(
                label = stringResource(R.string.dashboard_ws_status),
                value = wsValue(state.wsState),
                tone = wsTone(state.wsState),
            )
        }

        if (state.apiVersion != null) {
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = stringResource(R.string.dashboard_api_version, state.apiVersion ?: ""),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(Spacing.lg))
        SectionCard(title = stringResource(R.string.dashboard_stats)) {
            InfoRow(
                label = stringResource(R.string.dashboard_sent_today),
                value = state.stats.sentToday.toString(),
            )
            InfoRow(
                label = stringResource(R.string.dashboard_delivered_today),
                value = state.stats.deliveredToday.toString(),
            )
            InfoRow(
                label = stringResource(R.string.dashboard_pending),
                value = state.stats.pending.toString(),
            )
            InfoRow(
                label = stringResource(R.string.dashboard_failed_today),
                value = state.stats.failedToday.toString(),
            )
            InfoRow(
                label = stringResource(R.string.dashboard_unknown_today),
                value = state.stats.unknownToday.toString(),
            )
            InfoRow(
                label = stringResource(R.string.dashboard_segments_today),
                value = state.stats.segmentsToday.toString(),
            )
        }

        if (state.sims.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.dashboard_sims)) {
                state.sims.forEach { sim ->
                    InfoRow(
                        label = simLabel(sim),
                        value = if (sim.subscriptionId == state.selectedSimId) {
                            stringResource(R.string.dashboard_sim_selected)
                        } else if (sim.isDefaultForSms) {
                            stringResource(R.string.settings_sim_default)
                        } else {
                            stringResource(R.string.dashboard_sim_available)
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard {
            InfoRow(
                label = stringResource(R.string.dashboard_last_check),
                value = state.lastCheckedAt?.let(TimeFormat::dateTime)
                    ?: stringResource(R.string.dashboard_not_checked),
            )
            InfoRow(
                label = stringResource(R.string.dashboard_last_recovery),
                value = state.lastRecoveryAt?.let(TimeFormat::dateTime)
                    ?: stringResource(R.string.dashboard_never),
            )
        }

        Spacer(Modifier.height(Spacing.md))
        PendingNotice(
            text = if (BuildConfig.WS_DIAGNOSTIC_TOKEN.isBlank()) {
                stringResource(R.string.dashboard_ws_pending)
            } else {
                stringResource(R.string.dashboard_ws_note)
            },
        )

        Spacer(Modifier.height(Spacing.xl))
        if (state.canSendSms) {
            PrimaryActionButton(
                text = stringResource(R.string.dashboard_send_test),
                onClick = onOpenSendSms,
            )
        } else {
            PendingNotice(text = stringResource(R.string.dashboard_no_sms_permission))
        }
        Spacer(Modifier.height(Spacing.sm))
        Button(
            onClick = onOpenHistory,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
        ) {
            Text(stringResource(R.string.dashboard_open_history))
        }
        Spacer(Modifier.height(Spacing.sm))
        OutlinedButton(
            onClick = onOpenSettings,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.dashboard_open_settings))
        }
        Spacer(Modifier.height(Spacing.sm))
        Button(
            onClick = onOpenDiagnostics,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
        ) {
            Text(stringResource(R.string.dashboard_diagnostics))
        }
        Spacer(Modifier.height(Spacing.sm))
        OutlinedButton(
            onClick = { viewModel.refresh(activity) },
            enabled = !state.checking,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (state.checking) {
                    stringResource(R.string.status_checking)
                } else {
                    stringResource(R.string.dashboard_refresh)
                },
            )
        }
        Spacer(Modifier.height(Spacing.xl))
    }
}

@Composable
private fun MetricGrid(summary: DashboardSummary) {
    val rateText = summary.deliveryRate?.let { formatPercent(it) } ?: "—"
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            MetricTile(
                label = stringResource(R.string.dashboard_metric_requests),
                value = summary.total.toString(),
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = stringResource(R.string.dashboard_metric_delivered),
                value = summary.delivered.toString(),
                modifier = Modifier.weight(1f),
                tone = StatusTone.SUCCESS,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            MetricTile(
                label = stringResource(R.string.dashboard_metric_pending),
                value = summary.pending.toString(),
                modifier = Modifier.weight(1f),
                tone = StatusTone.WARNING,
            )
            MetricTile(
                label = stringResource(R.string.dashboard_metric_failed),
                value = summary.failed.toString(),
                modifier = Modifier.weight(1f),
                tone = if (summary.failed > 0) StatusTone.ERROR else null,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            MetricTile(
                label = stringResource(R.string.dashboard_metric_segments),
                value = summary.actualSegments.toString(),
                modifier = Modifier.weight(1f),
                supporting = summary.actualSegments.takeIf { it > 0 }?.let {
                    stringResource(R.string.dashboard_metric_delivered) + " " + summary.delivered
                },
            )
            MetricTile(
                label = stringResource(R.string.dashboard_metric_delivery_rate),
                value = rateText,
                modifier = Modifier.weight(1f),
                supporting = "n = " + summary.rateDenominator,
            )
        }
    }
}

@Composable
private fun UsageRows(totals: UsageTotals) {
    InfoRow(
        label = stringResource(R.string.usage_requests),
        value = totals.messagesAccepted.toString(),
    )
    InfoRow(
        label = stringResource(R.string.usage_segments),
        value = totals.segmentsAccepted.toString(),
    )
    InfoRow(
        label = stringResource(R.string.usage_delivered),
        value = totals.messagesDelivered.toString(),
    )
    InfoRow(
        label = stringResource(R.string.usage_failed),
        value = totals.messagesFailed.toString(),
    )
    InfoRow(
        label = stringResource(R.string.usage_unknown),
        value = totals.messagesUnknown.toString(),
    )
}

@Composable
private fun ActivityRow(entry: ActivityEntry, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.recipient ?: entry.messageId.take(8),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = listOfNotNull(
                    entry.deviceName,
                    entry.segments.takeIf { it > 0 }?.let { "$it seg" },
                    entry.createdAt.takeIf { it.isNotBlank() }?.let(TimeFormat::isoDateTime),
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = entry.status,
            style = MaterialTheme.typography.labelMedium,
            color = when (entry.status) {
                "DELIVERED" -> MaterialTheme.colorScheme.primary
                "FAILED", "EXPIRED", "CANCELLED" -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

private fun formatPercent(value: Double): String {
    val pct = value * 100.0
    return String.format(java.util.Locale.getDefault(), "%.1f%%", pct)
}

@Composable
private fun simValue(state: DashboardUiState): String = when {
    state.permission?.telephonyAvailable == false -> stringResource(R.string.status_unavailable)
    state.permission?.canReadSims != true -> stringResource(R.string.status_denied)
    state.simMissing -> stringResource(R.string.dashboard_sim_missing)
    state.selectedSim != null -> simLabel(state.selectedSim)
    state.sims.isEmpty() -> stringResource(R.string.dashboard_sim_none)
    else -> stringResource(R.string.dashboard_sim_not_selected)
}

@Composable
private fun simTone(state: DashboardUiState): StatusTone = when {
    state.selectedSim != null -> StatusTone.SUCCESS
    state.permission?.canReadSims != true -> StatusTone.WARNING
    else -> StatusTone.WARNING
}

private fun simLabel(sim: SimSubscription): String {
    val carrier = sim.carrierName?.takeIf { it != sim.displayName }
    return if (carrier != null) "${sim.displayName} · $carrier" else sim.displayName
}

@Composable
private fun permissionValue(status: SmsPermissionStatus?): String = when {
    status == null -> stringResource(R.string.status_checking)
    !status.telephonyAvailable -> stringResource(R.string.status_unavailable)
    status.canSendSms && status.canReadSims -> stringResource(R.string.status_granted)
    status.isPermanentlyDenied -> stringResource(R.string.status_permanently_denied)
    else -> stringResource(R.string.status_denied)
}

private fun permissionTone(status: SmsPermissionStatus?): StatusTone = when {
    status == null -> StatusTone.NEUTRAL
    !status.telephonyAvailable -> StatusTone.ERROR
    status.canSendSms && status.canReadSims -> StatusTone.SUCCESS
    else -> StatusTone.WARNING
}

@Composable
private fun apiValue(status: String?, checking: Boolean): String = when {
    checking -> stringResource(R.string.status_checking)
    status == null -> stringResource(R.string.dashboard_not_checked)
    status == "ok" -> stringResource(R.string.backend_status_ok)
    status == "degraded" -> stringResource(R.string.backend_status_degraded)
    status == "not_configured" -> stringResource(R.string.backend_status_not_configured)
    else -> stringResource(R.string.backend_status_unavailable)
}

@Composable
private fun apiTone(status: String?, checking: Boolean): StatusTone = when {
    checking -> StatusTone.NEUTRAL
    status == "ok" -> StatusTone.SUCCESS
    status == "degraded" || status == "not_configured" -> StatusTone.WARNING
    status == null -> StatusTone.NEUTRAL
    else -> StatusTone.ERROR
}

@Composable
private fun wsValue(state: ConnectionState): String = when (state) {
    ConnectionState.CONNECTED -> stringResource(R.string.status_connected)
    ConnectionState.CONNECTING -> stringResource(R.string.status_connecting)
    ConnectionState.RECONNECTING -> stringResource(R.string.status_reconnecting)
    ConnectionState.ERROR -> stringResource(R.string.status_error)
    ConnectionState.DISCONNECTED -> stringResource(R.string.status_disconnected)
}

private fun wsTone(state: ConnectionState): StatusTone = when (state) {
    ConnectionState.CONNECTED -> StatusTone.SUCCESS
    ConnectionState.CONNECTING, ConnectionState.RECONNECTING -> StatusTone.WARNING
    ConnectionState.ERROR -> StatusTone.ERROR
    ConnectionState.DISCONNECTED -> StatusTone.NEUTRAL
}