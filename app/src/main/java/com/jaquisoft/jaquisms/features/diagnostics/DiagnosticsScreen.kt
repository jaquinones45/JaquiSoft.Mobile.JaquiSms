package com.jaquisoft.jaquisms.features.diagnostics

import android.app.Activity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.PendingNotice
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusRow
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionState
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionStatus
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.core.websocket.ConnectionState
import com.jaquisoft.jaquisms.domain.model.SimSubscription

@Composable
fun DiagnosticsScreen(
    onBack: () -> Unit,
    viewModel: DiagnosticsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.refresh(activity) }

    val report = buildString {
        appendLine("JaquiSMS ${state.appVersion} (Android ${state.androidVersion})")
        appendLine("${state.manufacturer} ${state.model}")
        appendLine("telephony=${state.telephonyAvailable} sims=${state.simCount} sms=${state.smsCompatible}")
        appendLine("online=${state.online} backend=${state.apiStatus ?: "unknown"} api=${state.apiVersion ?: "unknown"}")
        appendLine("websocket=${state.wsState} engine=${state.engineEnabled} batteryOptimized=${state.batteryOptimized}")
    }

    DetailScaffold(
        title = stringResource(R.string.diagnostics_title),
        onBack = onBack,
        actions = {
            IconButton(onClick = { viewModel.refresh(activity) }, enabled = !state.checking) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.diagnostics_refresh))
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
        ) {
            SectionCard(title = stringResource(R.string.diagnostics_device)) {
                InfoRow(stringResource(R.string.diagnostics_manufacturer), state.manufacturer)
                InfoRow(stringResource(R.string.diagnostics_model), state.model)
                InfoRow(stringResource(R.string.diagnostics_android), state.androidVersion)
                InfoRow(
                    stringResource(R.string.diagnostics_app_version),
                    stringResource(R.string.settings_version, state.appVersion),
                )
                InfoRow(
                    stringResource(R.string.diagnostics_last_recovery),
                    state.lastRecoveryAt?.let(TimeFormat::dateTime)
                        ?: stringResource(R.string.dashboard_never),
                )
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    text = stringResource(R.string.diagnostics_sanitized_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.xs))
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(report))
                    copied = true
                }) {
                    Text(
                        if (copied) {
                            stringResource(R.string.diagnostics_copied)
                        } else {
                            stringResource(R.string.diagnostics_copy)
                        },
                    )
                }
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard {
                StatusRow(
                    label = stringResource(R.string.diagnostics_telephony),
                    value = yesNo(state.telephonyAvailable),
                    tone = if (state.telephonyAvailable) StatusTone.SUCCESS else StatusTone.ERROR,
                )
                StatusRow(
                    label = stringResource(R.string.diagnostics_engine),
                    value = if (state.engineEnabled) {
                        stringResource(R.string.status_running)
                    } else {
                        stringResource(R.string.status_paused)
                    },
                    tone = if (state.engineEnabled) StatusTone.SUCCESS else StatusTone.WARNING,
                )
                StatusRow(
                    label = stringResource(R.string.diagnostics_sim),
                    value = if (state.simCount > 0) {
                        stringResource(R.string.status_available) + " (${state.simCount})"
                    } else {
                        stringResource(R.string.status_unavailable)
                    },
                    tone = if (state.simCount > 0) StatusTone.SUCCESS else StatusTone.WARNING,
                )
                StatusRow(
                    label = stringResource(R.string.diagnostics_selected_sim),
                    value = selectedSimValue(state.selectedSim, state.simMissing, state.permission),
                    tone = if (state.selectedSim != null) StatusTone.SUCCESS else StatusTone.WARNING,
                )
                StatusRow(
                    label = stringResource(R.string.diagnostics_send_sms_permission),
                    value = permissionLabel(state.permission?.sendSms),
                    tone = permissionTone(state.permission?.sendSms),
                )
                StatusRow(
                    label = stringResource(R.string.diagnostics_phone_state_permission),
                    value = permissionLabel(state.permission?.phoneState),
                    tone = permissionTone(state.permission?.phoneState),
                )
                StatusRow(
                    label = stringResource(R.string.diagnostics_internet),
                    value = if (state.online) {
                        stringResource(R.string.status_online)
                    } else {
                        stringResource(R.string.status_offline)
                    },
                    tone = if (state.online) StatusTone.SUCCESS else StatusTone.ERROR,
                )
                StatusRow(
                    label = stringResource(R.string.diagnostics_backend),
                    value = backendValue(state.apiStatus, state.checking),
                    tone = backendTone(state.apiStatus, state.checking),
                )
                StatusRow(
                    label = stringResource(R.string.diagnostics_websocket),
                    value = wsValue(state.wsState),
                    tone = wsTone(state.wsState),
                )
                StatusRow(
                    label = stringResource(R.string.diagnostics_battery),
                    value = when (state.batteryOptimized) {
                        true -> stringResource(R.string.diagnostics_battery_optimized)
                        false -> stringResource(R.string.diagnostics_battery_unrestricted)
                        null -> stringResource(R.string.diagnostics_battery_unknown)
                    },
                    tone = if (state.batteryOptimized == false) StatusTone.SUCCESS else StatusTone.WARNING,
                )
                StatusRow(
                    label = stringResource(R.string.diagnostics_sms_compat),
                    value = if (state.smsCompatible) {
                        stringResource(R.string.diagnostics_compatible)
                    } else {
                        stringResource(R.string.diagnostics_not_compatible)
                    },
                    tone = if (state.smsCompatible) StatusTone.SUCCESS else StatusTone.ERROR,
                )
            }

            Spacer(Modifier.height(Spacing.md))
            PendingNotice(text = stringResource(R.string.diagnostics_privacy_note))
            Spacer(Modifier.height(Spacing.xl))
            Text(
                text = stringResource(R.string.dashboard_ws_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

@Composable
private fun selectedSimValue(
    selected: SimSubscription?,
    missing: Boolean,
    permission: SmsPermissionStatus?,
): String = when {
    missing -> stringResource(R.string.dashboard_sim_missing)
    selected != null -> {
        val carrier = selected.carrierName?.takeIf { it != selected.displayName }
        if (carrier != null) "${selected.displayName} · $carrier" else selected.displayName
    }
    permission?.canReadSims != true -> stringResource(R.string.status_denied)
    else -> stringResource(R.string.dashboard_sim_none)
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
private fun yesNo(value: Boolean): String = if (value) {
    stringResource(R.string.status_available)
} else {
    stringResource(R.string.status_unavailable)
}

@Composable
private fun backendValue(status: String?, checking: Boolean): String = when {
    checking -> stringResource(R.string.status_checking)
    status == "ok" -> stringResource(R.string.backend_status_ok)
    status == "degraded" -> stringResource(R.string.backend_status_degraded)
    status == "not_configured" -> stringResource(R.string.backend_status_not_configured)
    status == null -> stringResource(R.string.dashboard_not_checked)
    else -> stringResource(R.string.backend_status_unavailable)
}

private fun backendTone(status: String?, checking: Boolean): StatusTone = when {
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