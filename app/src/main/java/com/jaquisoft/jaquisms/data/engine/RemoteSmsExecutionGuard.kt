package com.jaquisoft.jaquisms.data.engine

import com.jaquisoft.jaquisms.core.deviceauth.DeviceSessionManager
import com.jaquisoft.jaquisms.core.gateway.GatewayManager
import com.jaquisoft.jaquisms.core.gateway.GatewayState
import com.jaquisoft.jaquisms.core.permissions.SimProvider
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionChecker
import com.jaquisoft.jaquisms.core.utils.AppClock
import com.jaquisoft.jaquisms.data.repository.GatewayRepository
import com.jaquisoft.jaquisms.data.repository.RemoteSmsRepository
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

enum class RemoteBlockReason {
    NONE,
    NOT_LINKED,
    GATEWAY_STOPPED,
    GATEWAY_NOT_READY,
    PERMISSION_REQUIRED,
    LOCAL_NOT_AUTHORIZED,
    LOCAL_ENGINE_DISABLED,
    SERVER_DISABLED,
    SERVER_GATEWAY_DISABLED,
    NO_SIM,
    OUTSIDE_SEND_WINDOW,
}

data class ExecutionDecision(
    val allowed: Boolean,
    val reason: RemoteBlockReason,
) {
    companion object {
        val Allowed = ExecutionDecision(true, RemoteBlockReason.NONE)

        fun blocked(reason: RemoteBlockReason) = ExecutionDecision(false, reason)
    }
}

/**
 * Single gate before any remote send. A remote job is only executed when the
 * user explicitly authorized it locally, the gateway is running because the
 * user started it, the server still allows remote SMS and the send window is
 * open. Server configuration alone can never enable execution.
 */
@Singleton
class RemoteSmsExecutionGuard @Inject constructor(
    private val gatewayManager: GatewayManager,
    private val repository: RemoteSmsRepository,
    private val gatewayRepository: GatewayRepository,
    private val settingsRepository: SettingsRepository,
    private val permissions: SmsPermissionChecker,
    private val simProvider: SimProvider,
    private val deviceSession: DeviceSessionManager,
    private val clock: AppClock,
) {
    suspend fun evaluate(): ExecutionDecision {
        if (deviceSession.link.value == null) {
            return ExecutionDecision.blocked(RemoteBlockReason.NOT_LINKED)
        }
        val runtime = gatewayManager.state.value
        if (!runtime.manualEnabled || runtime.adminPaused) {
            return ExecutionDecision.blocked(RemoteBlockReason.GATEWAY_STOPPED)
        }
        if (runtime.state != GatewayState.READY) {
            return ExecutionDecision.blocked(RemoteBlockReason.GATEWAY_NOT_READY)
        }
        if (!permissions.canSendSms() || !permissions.isTelephonyAvailable()) {
            return ExecutionDecision.blocked(RemoteBlockReason.PERMISSION_REQUIRED)
        }
        val local = settingsRepository.current()
        if (!local.engineEnabled) {
            return ExecutionDecision.blocked(RemoteBlockReason.LOCAL_ENGINE_DISABLED)
        }
        val remote = repository.settings()
        if (!remote.executionAuthorized) {
            return ExecutionDecision.blocked(RemoteBlockReason.LOCAL_NOT_AUTHORIZED)
        }
        val server = gatewayRepository.configuration()
        if (server?.remoteSmsAvailable != true) {
            return ExecutionDecision.blocked(RemoteBlockReason.SERVER_DISABLED)
        }
        if (server.gatewayEnabled != true) {
            return ExecutionDecision.blocked(RemoteBlockReason.SERVER_GATEWAY_DISABLED)
        }
        if (!withinWindow(remote.sendWindowEnabled, remote.sendWindowStartHour, remote.sendWindowEndHour)) {
            return ExecutionDecision.blocked(RemoteBlockReason.OUTSIDE_SEND_WINDOW)
        }
        if (simProvider.subscriptions().none { it.isActive }) {
            return ExecutionDecision.blocked(RemoteBlockReason.NO_SIM)
        }
        return ExecutionDecision.Allowed
    }

    fun withinWindow(enabled: Boolean, startHour: Int, endHour: Int): Boolean {
        if (!enabled) return true
        val hour = java.time.Instant.ofEpochMilli(clock.now())
            .atZone(ZoneId.systemDefault())
            .hour
        return SendWindowPolicy.contains(hour, startHour, endHour)
    }
}
