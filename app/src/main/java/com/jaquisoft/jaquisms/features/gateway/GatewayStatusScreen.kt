package com.jaquisoft.jaquisms.features.gateway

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.database.entity.GatewayCommandEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayConnectionEventEntity
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.PendingNotice
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusRow
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.gateway.GatewayState
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.features.auth.message
import kotlinx.coroutines.delay

@Composable
fun GatewayStatusScreen(
    onBack: () -> Unit,
    viewModel: GatewayStatusViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.notice) {
        if (state.notice != null) {
            delay(4_000)
            viewModel.clearNotice()
        }
    }

    DetailScaffold(title = stringResource(R.string.gateway_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
        ) {
            SectionCard(title = stringResource(R.string.gateway_toggle_label)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.gateway_toggle_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = state.runtime.manualEnabled,
                        onCheckedChange = viewModel::setEnabled,
                    )
                }
                Spacer(Modifier.height(Spacing.sm))
                StatusRow(
                    label = stringResource(R.string.gateway_state),
                    value = gatewayStateLabel(state.runtime.state),
                    tone = gatewayStateTone(state.runtime.state),
                )
                state.runtime.configuration.let { configuration ->
                    InfoRow(
                        stringResource(R.string.gateway_config_version),
                        configuration.version.toString(),
                    )
                    InfoRow(
                        stringResource(R.string.gateway_heartbeat_interval),
                        stringResource(
                            R.string.gateway_heartbeat_interval_value,
                            configuration.heartbeatIntervalSeconds,
                        ),
                    )
                }
                state.runtime.connectionId?.let { connectionId ->
                    InfoRow(stringResource(R.string.gateway_connection_id), connectionId)
                }
                InfoRow(
                    stringResource(R.string.gateway_last_connected),
                    state.runtime.lastConnectedAt?.let(TimeFormat::dateTime) ?: "—",
                )
                InfoRow(
                    stringResource(R.string.gateway_last_heartbeat),
                    state.runtime.lastHeartbeatAt?.let(TimeFormat::dateTime) ?: "—",
                )
                InfoRow(
                    stringResource(R.string.gateway_last_disconnected),
                    state.runtime.lastDisconnectedAt?.let(TimeFormat::dateTime) ?: "—",
                )
                state.runtime.lastErrorCode?.let { errorCode ->
                    InfoRow(stringResource(R.string.gateway_status_error), errorCode)
                }
            }

            gatewayNotice(state)?.let { notice ->
                Spacer(Modifier.height(Spacing.sm))
                PendingNotice(text = notice)
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.gateway_presence)) {
                val server = state.serverStatus
                if (server == null) {
                    Text(
                        text = stringResource(R.string.dashboard_not_checked),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    StatusRow(
                        label = stringResource(R.string.gateway_presence),
                        value = stringResource(
                            R.string.gateway_presence_value,
                            server.connectionStatus,
                            server.connectionSource ?: "—",
                        ),
                        tone = presenceTone(server.connectionStatus),
                    )
                    InfoRow(stringResource(R.string.dashboard_engine), server.gatewayState)
                    InfoRow(
                        stringResource(R.string.dashboard_sim_status),
                        server.activeSimCount.toString(),
                    )
                }
                Spacer(Modifier.height(Spacing.sm))
                StatusRow(
                    label = stringResource(R.string.gateway_remote_sms),
                    value = when (state.serverRemoteSmsAvailable) {
                        true -> stringResource(R.string.device_remote_sms_available)
                        false -> stringResource(R.string.device_remote_sms_server_unavailable)
                        null -> "—"
                    },
                    tone = when (state.serverRemoteSmsAvailable) {
                        true -> StatusTone.SUCCESS
                        false -> StatusTone.WARNING
                        null -> StatusTone.NEUTRAL
                    },
                )
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    text = if (state.linkedDeviceId == null) {
                        stringResource(R.string.gateway_remote_sms_no_device)
                    } else {
                        stringResource(R.string.gateway_remote_sms_authorization_description)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.linkedDeviceId != null) {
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
                            checked = state.serverGatewayEnabled == true,
                            onCheckedChange = viewModel::setServerGatewayEnabled,
                            enabled = state.canManageRemote &&
                                !state.serverAuthorizationBusy &&
                                !state.serverAuthorizationLoading &&
                                (state.serverGatewayEnabled == true ||
                                    state.serverRemoteSmsAvailable == true),
                        )
                    }
                    if (state.serverRemoteSmsAvailable == false) {
                        Spacer(Modifier.height(Spacing.xs))
                        Text(
                            text = stringResource(R.string.gateway_remote_sms_server_disabled),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (!state.canManageRemote) {
                        Spacer(Modifier.height(Spacing.xs))
                        Text(
                            text = stringResource(R.string.error_permission_denied),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    state.serverAuthorizationError?.let { error ->
                        Spacer(Modifier.height(Spacing.xs))
                        Text(
                            text = when (error) {
                                AppErrorCode.SMS_REMOTE_DISABLED,
                                AppErrorCode.REMOTE_SMS_NOT_AVAILABLE,
                                -> stringResource(R.string.gateway_remote_sms_server_disabled)

                                else -> error.message()
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Spacer(Modifier.height(Spacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    TextButton(onClick = viewModel::refresh, enabled = !state.busy) {
                        Text(stringResource(R.string.gateway_refresh))
                    }
                    TextButton(onClick = viewModel::retry) {
                        Text(stringResource(R.string.gateway_retry))
                    }
                }
                OutlinedButton(
                    onClick = viewModel::uploadDiagnostics,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.gateway_upload_diagnostics))
                }
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.gateway_events)) {
                if (state.events.isEmpty()) {
                    Text(
                        text = stringResource(R.string.gateway_events_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.events.take(20).forEach { event -> EventRow(event) }
                }
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.gateway_commands)) {
                if (state.commands.isEmpty()) {
                    Text(
                        text = stringResource(R.string.gateway_commands_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.commands.take(10).forEach { command -> CommandRow(command) }
                }
            }
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}

@Composable
private fun EventRow(event: GatewayConnectionEventEntity) {
    InfoRow(
        label = event.type,
        value = buildString {
            append(TimeFormat.dateTime(event.at))
            event.detail?.let { append(" · ").append(it) }
        },
    )
}

@Composable
private fun CommandRow(command: GatewayCommandEntity) {
    StatusRow(
        label = command.type,
        value = buildString {
            append(command.status)
            command.errorCode?.let { append(" · ").append(it) }
        },
        tone = when (command.status) {
            "COMPLETED" -> StatusTone.SUCCESS
            "FAILED" -> StatusTone.ERROR
            else -> StatusTone.WARNING
        },
    )
}

@Composable
private fun gatewayNotice(state: GatewayStatusUiState): String? = when {
    state.runtime.adminPaused -> stringResource(R.string.gateway_admin_paused)
    state.runtime.state == GatewayState.REVOKED -> stringResource(R.string.gateway_revoked_notice)
    state.runtime.state == GatewayState.PERMISSION_REQUIRED ->
        stringResource(R.string.gateway_permission_notice)
    state.runtime.state == GatewayState.WAITING_LINK -> stringResource(R.string.gateway_link_notice)
    state.notice != null -> stringResource(state.notice)
    !state.runtime.manualEnabled && state.runtime.state == GatewayState.STOPPED ->
        stringResource(R.string.gateway_manual_stop)
    else -> null
}

private fun presenceTone(connectionStatus: String): StatusTone = when (connectionStatus) {
    "ONLINE" -> StatusTone.SUCCESS
    "OFFLINE", "UNKNOWN" -> StatusTone.WARNING
    else -> StatusTone.NEUTRAL
}
