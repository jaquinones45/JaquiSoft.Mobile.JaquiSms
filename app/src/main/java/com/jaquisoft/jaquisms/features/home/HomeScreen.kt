package com.jaquisoft.jaquisms.features.home

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ForwardToInbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.InlineError
import com.jaquisoft.jaquisms.core.designsystem.MetricTile
import com.jaquisoft.jaquisms.core.designsystem.OfflineBanner
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusRow
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.designsystem.toneColor
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionStatus
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.domain.model.ActivityEntry
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import com.jaquisoft.jaquisms.features.auth.message
import com.jaquisoft.jaquisms.features.dashboard.DashboardUiState
import com.jaquisoft.jaquisms.features.dashboard.DashboardViewModel

@Composable
fun HomeScreen(
    onOpenConnection: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenGateway: () -> Unit,
    onOpenMessage: (String) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.refresh(activity)
    }

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh(activity)
        onPauseOrDispose { }
    }

    val presentation = gatewayPresentation(
        HomeGatewayInput(
            deviceLinked = state.linkedDeviceId != null,
            telephonyAvailable = state.permission?.telephonyAvailable ?: true,
            canSendSms = state.permission?.canSendSms == true,
            canReadSims = state.permission?.canReadSims == true,
            simSelected = state.selectedSim != null,
            manualEnabled = state.gateway.manualEnabled,
            adminPaused = state.gateway.adminPaused,
            gatewayState = state.gateway.state,
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xl),
    ) {
        BrandHeader(deviceName = deviceName(state))
        Spacer(Modifier.height(Spacing.lg))

        if (!state.online) {
            OfflineBanner(text = stringResource(R.string.dashboard_offline))
            Spacer(Modifier.height(Spacing.md))
        }
        state.serverError?.let { error ->
            InlineError(
                text = error,
                retryLabel = stringResource(R.string.common_retry),
                onRetry = { viewModel.refresh(activity) },
            )
            Spacer(Modifier.height(Spacing.md))
        }

        GatewayCard(
            presentation = presentation,
            backendStatus = state.apiStatus,
            onAction = {
                when (presentation.action) {
                    HomeGatewayAction.ACTIVATE -> viewModel.setGatewayEnabled(true)
                    HomeGatewayAction.PAUSE -> viewModel.setGatewayEnabled(false)
                    HomeGatewayAction.RETRY -> viewModel.retryGateway()
                    HomeGatewayAction.FIX_PERMISSIONS -> {
                        val status = state.permission
                        if (status?.isPermanentlyDenied == true) {
                            viewModel.openAppSettings()
                        } else {
                            permissionLauncher.launch(viewModel.requiredPermissions())
                        }
                    }

                    HomeGatewayAction.SELECT_SIM -> onOpenSettings()
                    HomeGatewayAction.FINISH_SETUP -> onOpenDevices()
                    HomeGatewayAction.NONE -> Unit
                }
            },
            onOpenGateway = onOpenGateway,
        )

        if (state.linkedDeviceId == null) {
            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.home_setup_title)) {
                Text(
                    text = stringResource(R.string.home_setup_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.sm))
                OutlinedButton(onClick = onOpenDevices, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.home_action_setup))
                }
            }
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.home_device_title)) {
            StatusRow(
                label = stringResource(R.string.home_device_label),
                value = deviceName(state),
                tone = if (state.linkedDeviceId != null) StatusTone.SUCCESS else StatusTone.WARNING,
            )
            StatusRow(
                label = stringResource(R.string.home_sim_label),
                value = simValue(state),
                tone = if (state.selectedSim != null) StatusTone.SUCCESS else StatusTone.WARNING,
            )
            StatusRow(
                label = stringResource(R.string.home_permission_label),
                value = permissionValue(state.permission),
                tone = permissionTone(state.permission),
            )
            Spacer(Modifier.height(Spacing.xs))
            OutlinedButton(onClick = onOpenConnection, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.home_credentials_cta))
            }
        }

        Spacer(Modifier.height(Spacing.md))
        val summary = state.serverSummary
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            MetricTile(
                label = stringResource(R.string.home_stats_sent_today),
                value = summary?.sentToday?.toString() ?: stringResource(R.string.common_unknown),
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = stringResource(R.string.home_stats_pending),
                value = summary?.pendingNow?.toString() ?: stringResource(R.string.common_unknown),
                modifier = Modifier.weight(1f),
                tone = if ((summary?.pendingNow ?: 0) > 0) StatusTone.WARNING else null,
            )
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.home_activity_title)) {
            state.activityError?.let { error ->
                InlineError(
                    text = error.message(),
                    retryLabel = stringResource(R.string.common_retry),
                    onRetry = { viewModel.refresh(activity) },
                )
            }
            val entries = state.activity
            val activityMessage = when {
                entries == null && (state.checking || state.online && state.activityError == null) ->
                    R.string.detail_loading
                entries != null && entries.isEmpty() -> R.string.home_activity_empty
                else -> null
            }
            if (activityMessage != null) {
                Text(
                    text = stringResource(activityMessage),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            entries.orEmpty().take(3).forEach { entry ->
                ActivityRow(entry = entry, onClick = { onOpenMessage(entry.messageId) })
            }
            Spacer(Modifier.height(Spacing.xs))
            TextButton(onClick = onOpenHistory, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.home_activity_open))
            }
        }
        Spacer(Modifier.height(Spacing.lg))
    }
}

@Composable
private fun BrandHeader(deviceName: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.ForwardToInbox,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.size(Spacing.md))
        Column {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = deviceName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GatewayCard(
    presentation: HomeGatewayPresentation,
    backendStatus: String?,
    onAction: () -> Unit,
    onOpenGateway: () -> Unit,
) {
    SectionCard(title = stringResource(R.string.home_gateway_title)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(toneColor(gatewayTone(presentation.state)), CircleShape),
            )
            Spacer(Modifier.size(Spacing.sm))
            Text(
                text = gatewayStateLabel(presentation.state),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = gatewayStateBody(presentation.state),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.md))
        StatusRow(
            label = stringResource(R.string.home_server_label),
            value = backendValue(backendStatus),
            tone = backendTone(backendStatus),
        )
        if (presentation.action != HomeGatewayAction.NONE) {
            Spacer(Modifier.height(Spacing.sm))
            PrimaryActionButton(
                text = actionLabel(presentation.action),
                onClick = onAction,
            )
        }
        Spacer(Modifier.height(Spacing.xs))
        TextButton(onClick = onOpenGateway, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.home_gateway_details))
        }
    }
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
                    entry.apiKeyName?.takeIf { it.isNotBlank() },
                    entry.createdAt.takeIf { it.isNotBlank() }?.let(TimeFormat::isoDateTime),
                    entry.segments.takeIf { it > 0 }?.let { "$it seg" },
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

@Composable
private fun deviceName(state: DashboardUiState): String {
    val linked = state.serverDevices.firstOrNull { it.id == state.linkedDeviceId }
    return linked?.name?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.home_device_default)
}

@Composable
private fun simValue(state: DashboardUiState): String = when {
    state.permission?.telephonyAvailable == false -> stringResource(R.string.status_unavailable)
    state.permission?.canReadSims != true -> stringResource(R.string.status_denied)
    state.selectedSim != null -> simLabel(state.selectedSim)
    state.sims.isEmpty() -> stringResource(R.string.dashboard_sim_none)
    else -> stringResource(R.string.dashboard_sim_not_selected)
}

@Composable
private fun simLabel(sim: SimSubscription?): String {
    if (sim == null) return stringResource(R.string.dashboard_sim_not_selected)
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
private fun backendValue(status: String?): String = when (status) {
    "ok" -> stringResource(R.string.backend_status_ok)
    "degraded" -> stringResource(R.string.backend_status_degraded)
    "not_configured" -> stringResource(R.string.backend_status_not_configured)
    null -> stringResource(R.string.dashboard_not_checked)
    else -> stringResource(R.string.backend_status_unavailable)
}

private fun backendTone(status: String?): StatusTone = when (status) {
    "ok" -> StatusTone.SUCCESS
    "degraded", "not_configured" -> StatusTone.WARNING
    null -> StatusTone.NEUTRAL
    else -> StatusTone.ERROR
}

private fun gatewayTone(state: HomeGatewayState): StatusTone = when (state) {
    HomeGatewayState.ACTIVE -> StatusTone.SUCCESS
    HomeGatewayState.CONNECTING, HomeGatewayState.PAUSED, HomeGatewayState.PERMISSION_REQUIRED,
    HomeGatewayState.SIM_REQUIRED, HomeGatewayState.SETUP_REQUIRED, HomeGatewayState.OFFLINE,
    -> StatusTone.WARNING

    HomeGatewayState.SERVICE_ERROR, HomeGatewayState.REVOKED -> StatusTone.ERROR
    HomeGatewayState.ADMIN_PAUSED -> StatusTone.NEUTRAL
}

@Composable
private fun gatewayStateLabel(state: HomeGatewayState): String = stringResource(
    when (state) {
        HomeGatewayState.ACTIVE -> R.string.home_state_active
        HomeGatewayState.CONNECTING -> R.string.home_state_connecting
        HomeGatewayState.OFFLINE -> R.string.home_state_offline
        HomeGatewayState.PAUSED -> R.string.home_state_paused
        HomeGatewayState.PERMISSION_REQUIRED -> R.string.home_state_permissions
        HomeGatewayState.SIM_REQUIRED -> R.string.home_state_sim
        HomeGatewayState.SETUP_REQUIRED -> R.string.home_state_setup
        HomeGatewayState.SERVICE_ERROR -> R.string.home_state_service
        HomeGatewayState.ADMIN_PAUSED -> R.string.home_state_admin_paused
        HomeGatewayState.REVOKED -> R.string.home_state_revoked
    },
)

@Composable
private fun gatewayStateBody(state: HomeGatewayState): String = stringResource(
    when (state) {
        HomeGatewayState.ACTIVE -> R.string.home_body_active
        HomeGatewayState.CONNECTING -> R.string.home_body_connecting
        HomeGatewayState.OFFLINE -> R.string.home_body_offline
        HomeGatewayState.PAUSED -> R.string.home_body_paused
        HomeGatewayState.PERMISSION_REQUIRED -> R.string.home_body_permissions
        HomeGatewayState.SIM_REQUIRED -> R.string.home_body_sim
        HomeGatewayState.SETUP_REQUIRED -> R.string.home_body_setup
        HomeGatewayState.SERVICE_ERROR -> R.string.home_body_service
        HomeGatewayState.ADMIN_PAUSED -> R.string.home_body_admin_paused
        HomeGatewayState.REVOKED -> R.string.home_body_revoked
    },
)

@Composable
private fun actionLabel(action: HomeGatewayAction): String = stringResource(
    when (action) {
        HomeGatewayAction.ACTIVATE -> R.string.home_action_activate
        HomeGatewayAction.PAUSE -> R.string.home_action_pause
        HomeGatewayAction.RETRY -> R.string.home_action_retry
        HomeGatewayAction.FIX_PERMISSIONS -> R.string.home_action_permissions
        HomeGatewayAction.SELECT_SIM -> R.string.home_action_sim
        HomeGatewayAction.FINISH_SETUP -> R.string.home_action_setup
        HomeGatewayAction.NONE -> R.string.home_action_none
    },
)
