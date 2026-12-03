package com.jaquisoft.jaquisms.features.gateway

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.gateway.GatewayState

@Composable
fun gatewayStateLabel(state: GatewayState): String = stringResource(
    when (state) {
        GatewayState.READY -> R.string.gateway_status_ready
        GatewayState.CONNECTING,
        GatewayState.AUTHENTICATING,
        GatewayState.HANDSHAKING -> R.string.gateway_status_connecting
        GatewayState.RECONNECTING,
        GatewayState.DEGRADED -> R.string.gateway_status_reconnecting
        GatewayState.NETWORK_UNAVAILABLE -> R.string.gateway_status_offline
        GatewayState.PERMISSION_REQUIRED -> R.string.gateway_status_permission
        GatewayState.WAITING_LINK -> R.string.gateway_status_unlinked
        GatewayState.REVOKED -> R.string.gateway_status_revoked
        GatewayState.ERROR -> R.string.gateway_status_error
        GatewayState.CONNECTED -> R.string.status_connected
        GatewayState.STOPPED,
        GatewayState.STOPPING,
        GatewayState.IDLE -> R.string.gateway_status_stopped
    },
)

fun gatewayStateTone(state: GatewayState): StatusTone = when (state) {
    GatewayState.READY, GatewayState.CONNECTED -> StatusTone.SUCCESS
    GatewayState.CONNECTING,
    GatewayState.AUTHENTICATING,
    GatewayState.HANDSHAKING,
    GatewayState.RECONNECTING,
    GatewayState.DEGRADED,
    GatewayState.NETWORK_UNAVAILABLE,
    GatewayState.PERMISSION_REQUIRED,
    GatewayState.WAITING_LINK -> StatusTone.WARNING
    GatewayState.REVOKED, GatewayState.ERROR -> StatusTone.ERROR
    GatewayState.STOPPED, GatewayState.STOPPING, GatewayState.IDLE -> StatusTone.NEUTRAL
}
