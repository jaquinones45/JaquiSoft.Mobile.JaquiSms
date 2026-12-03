package com.jaquisoft.jaquisms.core.gateway

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import java.time.Instant
import java.util.UUID

/** Version of the device gateway envelope. Bumping it requires a server deploy. */
const val GATEWAY_PROTOCOL_VERSION = 1

@Serializable
data class GatewayEnvelope(
    val version: Int = GATEWAY_PROTOCOL_VERSION,
    val type: String,
    val id: String,
    val timestamp: String,
    val correlationId: String? = null,
    val payload: JsonObject = buildJsonObject { },
)

fun newEnvelope(
    type: String,
    payload: JsonObject = buildJsonObject { },
    correlationId: String? = null,
): GatewayEnvelope = GatewayEnvelope(
    type = type,
    id = UUID.randomUUID().toString(),
    timestamp = Instant.now().toString(),
    correlationId = correlationId,
    payload = payload,
)

/**
 * Device-side finite state machine. Only [READY] means the server has accepted
 * the handshake and the device is fully operational.
 */
enum class GatewayState {
    IDLE,
    WAITING_LINK,
    PERMISSION_REQUIRED,
    NETWORK_UNAVAILABLE,
    CONNECTING,
    AUTHENTICATING,
    HANDSHAKING,
    CONNECTED,
    READY,
    DEGRADED,
    RECONNECTING,
    STOPPING,
    STOPPED,
    REVOKED,
    ERROR,
}

object ClientEvent {
    const val HELLO = "device.hello"
    const val READY = "device.ready"
    const val HEARTBEAT = "device.heartbeat"
    const val STATUS = "device.status"
    const val CAPABILITIES_UPDATED = "device.capabilities.updated"
    const val SIMS_UPDATED = "device.sims.updated"
    const val CONFIG_APPLIED = "device.config.applied"
    const val COMMAND_ACK = "device.command.ack"
    const val COMMAND_RESULT = "device.command.result"
    const val DISCONNECTING = "device.disconnecting"
}

object ServerEvent {
    const val WELCOME = "server.welcome"
    const val HEARTBEAT_ACK = "server.heartbeat.ack"
    const val CONFIG_UPDATED = "server.config.updated"
    const val COMMAND = "server.command"
    const val DEVICE_PAUSED = "server.device.paused"
    const val DEVICE_RESUMED = "server.device.resumed"
    const val DEVICE_REVOKED = "server.device.revoked"
    const val SESSION_EXPIRING = "server.session.expiring"
    const val ERROR = "server.error"
    const val DISCONNECT = "server.disconnect"

    /** Hints only: they announce work or cancellation, never authorize a send. */
    const val SMS_JOBS_AVAILABLE = "sms.jobs.available"
    const val SMS_JOB_CANCELLED = "sms.job.cancelled"
}

object GatewayCloseCodes {
    const val NORMAL = 1000
    const val GOING_AWAY = 1001
    const val INTERNAL_ERROR = 1011
    const val TRY_AGAIN_LATER = 1013
    const val PROTOCOL_UNSUPPORTED = 4400
    const val AUTHENTICATION_FAILED = 4401
    const val DEVICE_REVOKED = 4403
    const val HEARTBEAT_TIMEOUT = 4408
    const val CONNECTION_REPLACED = 4409
    const val PAYLOAD_TOO_LARGE = 4413
    const val RATE_LIMIT_EXCEEDED = 4429
}

object GatewayCommandType {
    const val PING = "PING"
    const val SYNC_CONFIGURATION = "SYNC_CONFIGURATION"
    const val REPORT_CAPABILITIES = "REPORT_CAPABILITIES"
    const val REPORT_SIMS = "REPORT_SIMS"
    const val PAUSE_GATEWAY = "PAUSE_GATEWAY"
    const val REQUEST_DIAGNOSTICS = "REQUEST_DIAGNOSTICS"

    val allowed: Set<String> = setOf(
        PING,
        SYNC_CONFIGURATION,
        REPORT_CAPABILITIES,
        REPORT_SIMS,
        PAUSE_GATEWAY,
        REQUEST_DIAGNOSTICS,
    )
}

@Serializable
data class GatewayConfigurationDto(
    val version: Int = 1,
    val deviceId: String = "",
    val gatewayEnabled: Boolean = false,
    val heartbeatIntervalSeconds: Int = 30,
    val heartbeatTimeoutSeconds: Int = 90,
    val allowedSimIds: List<String> = emptyList(),
    val defaultSimId: String? = null,
    val remoteSmsAvailable: Boolean = false,
    val updatedAt: String? = null,
)

@Serializable
data class GatewayConfigurationEnvelope(val configuration: GatewayConfigurationDto)

@Serializable
data class DeviceGatewayStatusDto(
    val deviceId: String,
    val administrativeStatus: String = "UNKNOWN",
    val connectionStatus: String = "UNKNOWN",
    val connectionSource: String? = null,
    val gatewayState: String = "STOPPED",
    val smsPermissionGranted: Boolean = false,
    val activeSimCount: Int = 0,
    val remoteSmsAvailable: Boolean = false,
    val configurationVersion: Int = 1,
    val appliedVersion: Int? = null,
    val lastSeenAt: String? = null,
    val lastHeartbeatAt: String? = null,
)

@Serializable
data class RestHeartbeatRequest(
    val gatewayEnabled: Boolean = false,
    val smsPermissionGranted: Boolean = false,
    val selectedSimAvailable: Boolean = false,
)

@Serializable
data class RestHeartbeatResponse(
    val serverTime: String? = null,
    val configurationVersion: Int = 1,
    val remoteSmsAvailable: Boolean = false,
)

@Serializable
data class DiagnosticCheckDto(
    val name: String,
    val status: String,
    val detail: String? = null,
)

@Serializable
data class ReportDiagnosticsRequest(
    val generatedAt: String? = null,
    val appVersion: String? = null,
    val androidVersion: String? = null,
    val network: String? = null,
    val websocket: String? = null,
    val smsPermission: Boolean? = null,
    val selectedSimAvailable: Boolean? = null,
    val checks: List<DiagnosticCheckDto> = emptyList(),
)

@Serializable
data class DisconnectResponse(val disconnected: Boolean = true)

/** Runtime snapshot exposed to the UI and persisted on every transition. */
data class GatewayRuntimeState(
    val state: GatewayState = GatewayState.IDLE,
    val manualEnabled: Boolean = false,
    val adminPaused: Boolean = false,
    val connectionId: String? = null,
    val lastErrorCode: String? = null,
    val lastErrorAt: String? = null,
    val lastConnectedAt: Long? = null,
    val lastDisconnectedAt: Long? = null,
    val lastHeartbeatAt: Long? = null,
    val reconnectAttempt: Int = 0,
    val configuration: GatewayConfigurationDto = GatewayConfigurationDto(),
)

fun GatewayEnvelope.stringPayload(key: String): String? {
    val element = payload[key] ?: return null
    return (element as? kotlinx.serialization.json.JsonPrimitive)
        ?.takeIf { it.isString }
        ?.content
}

fun GatewayEnvelope.intPayload(key: String): Int? {
    val element = payload[key] ?: return null
    return (element as? kotlinx.serialization.json.JsonPrimitive)
        ?.content
        ?.toIntOrNull()
}
