package com.jaquisoft.jaquisms.features.home

import com.jaquisoft.jaquisms.core.gateway.GatewayState

/** User-facing gateway states. Technical states stay in the domain layer. */
enum class HomeGatewayState {
    ACTIVE,
    CONNECTING,
    OFFLINE,
    PAUSED,
    PERMISSION_REQUIRED,
    SIM_REQUIRED,
    SETUP_REQUIRED,
    SERVICE_ERROR,
    ADMIN_PAUSED,
    REVOKED,
}

/** The single action the home screen offers for the current state. */
enum class HomeGatewayAction {
    ACTIVATE,
    PAUSE,
    RETRY,
    FIX_PERMISSIONS,
    SELECT_SIM,
    FINISH_SETUP,
    NONE,
}

data class HomeGatewayPresentation(
    val state: HomeGatewayState,
    val action: HomeGatewayAction,
)

data class HomeGatewayInput(
    val deviceLinked: Boolean,
    val telephonyAvailable: Boolean,
    val canSendSms: Boolean,
    val canReadSims: Boolean,
    val simSelected: Boolean,
    val manualEnabled: Boolean,
    val adminPaused: Boolean,
    val gatewayState: GatewayState,
)

/**
 * Translates the gateway runtime into one visible state and one action, so the
 * home screen never claims "active" for a phone that cannot actually send SMS.
 */
fun gatewayPresentation(input: HomeGatewayInput): HomeGatewayPresentation {
    if (!input.deviceLinked) {
        return HomeGatewayPresentation(HomeGatewayState.SETUP_REQUIRED, HomeGatewayAction.FINISH_SETUP)
    }
    if (!input.telephonyAvailable) {
        return HomeGatewayPresentation(HomeGatewayState.SERVICE_ERROR, HomeGatewayAction.NONE)
    }
    if (!input.canSendSms || !input.canReadSims) {
        return HomeGatewayPresentation(
            HomeGatewayState.PERMISSION_REQUIRED,
            HomeGatewayAction.FIX_PERMISSIONS,
        )
    }
    if (!input.simSelected) {
        return HomeGatewayPresentation(HomeGatewayState.SIM_REQUIRED, HomeGatewayAction.SELECT_SIM)
    }
    if (input.gatewayState == GatewayState.REVOKED) {
        return HomeGatewayPresentation(HomeGatewayState.REVOKED, HomeGatewayAction.NONE)
    }
    if (input.adminPaused) {
        return HomeGatewayPresentation(HomeGatewayState.ADMIN_PAUSED, HomeGatewayAction.NONE)
    }
    if (!input.manualEnabled) {
        return HomeGatewayPresentation(HomeGatewayState.PAUSED, HomeGatewayAction.ACTIVATE)
    }
    return when (input.gatewayState) {
        GatewayState.READY,
        GatewayState.CONNECTED,
        -> HomeGatewayPresentation(HomeGatewayState.ACTIVE, HomeGatewayAction.PAUSE)

        GatewayState.CONNECTING,
        GatewayState.AUTHENTICATING,
        GatewayState.HANDSHAKING,
        GatewayState.RECONNECTING,
        GatewayState.DEGRADED,
        -> HomeGatewayPresentation(HomeGatewayState.CONNECTING, HomeGatewayAction.RETRY)

        GatewayState.NETWORK_UNAVAILABLE ->
            HomeGatewayPresentation(HomeGatewayState.OFFLINE, HomeGatewayAction.RETRY)

        GatewayState.PERMISSION_REQUIRED ->
            HomeGatewayPresentation(HomeGatewayState.PERMISSION_REQUIRED, HomeGatewayAction.FIX_PERMISSIONS)

        GatewayState.WAITING_LINK ->
            HomeGatewayPresentation(HomeGatewayState.SETUP_REQUIRED, HomeGatewayAction.FINISH_SETUP)

        GatewayState.ERROR ->
            HomeGatewayPresentation(HomeGatewayState.SERVICE_ERROR, HomeGatewayAction.RETRY)

        GatewayState.STOPPED,
        GatewayState.STOPPING,
        GatewayState.IDLE,
        -> HomeGatewayPresentation(HomeGatewayState.PAUSED, HomeGatewayAction.ACTIVATE)

        GatewayState.REVOKED ->
            HomeGatewayPresentation(HomeGatewayState.REVOKED, HomeGatewayAction.NONE)
    }
}
