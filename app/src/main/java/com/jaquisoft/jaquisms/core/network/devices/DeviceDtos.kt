package com.jaquisoft.jaquisms.core.network.devices

import kotlinx.serialization.Serializable

@Serializable
data class DeviceCapabilitiesDto(
    val smsSupported: Boolean = false,
    val dualSimSupported: Boolean = false,
    val activeSimCount: Int = 0,
    val smsPermissionGranted: Boolean = false,
    val phoneStatePermissionGranted: Boolean? = null,
    val notificationPermissionGranted: Boolean? = null,
    val backgroundExecutionRestricted: Boolean? = null,
    val supportedEncodings: List<String> = emptyList(),
    val maxSegmentsPerMessage: Int? = null,
    val reportedAt: String? = null,
)

@Serializable
data class DeviceSettingsDto(
    val gatewayEnabled: Boolean = false,
    val defaultSimId: String? = null,
    val allowedSimIds: List<String> = emptyList(),
    val dailySegmentLimit: Int? = null,
    val monthlySegmentLimit: Int? = null,
    val maxSegmentsPerMessage: Int = 3,
    val allowInternationalSms: Boolean = false,
    val allowedCountries: List<String> = emptyList(),
    val timezone: String? = null,
    val sendWindowEnabled: Boolean = false,
    val sendWindowStartHour: Int = 8,
    val sendWindowEndHour: Int = 20,
)

@Serializable
data class DeviceSimDto(
    val id: String,
    val slotIndex: Int = 0,
    val displayName: String = "",
    val carrierName: String? = null,
    val countryIso: String? = null,
    val maskedPhoneNumber: String? = null,
    val isDefault: Boolean = false,
    val isAvailable: Boolean = true,
    val isEnabled: Boolean = true,
    val lastReportedAt: String? = null,
)

@Serializable
data class DeviceDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val installationId: String = "",
    val platform: String = "ANDROID",
    val manufacturer: String? = null,
    val model: String? = null,
    val androidVersion: String? = null,
    val sdkVersion: Int? = null,
    val appVersion: String? = null,
    val status: String = "PENDING",
    val connectionStatus: String = "UNKNOWN",
    val capabilities: DeviceCapabilitiesDto = DeviceCapabilitiesDto(),
    val settings: DeviceSettingsDto = DeviceSettingsDto(),
    val registeredAt: String? = null,
    val lastSeenAt: String? = null,
    val lastConnectedAt: String? = null,
    val lastDisconnectedAt: String? = null,
    val revokedAt: String? = null,
    val remoteSmsAvailable: Boolean = false,
)

@Serializable
data class DeviceSummaryDto(
    val id: String,
    val name: String,
    val status: String = "PENDING",
    val connectionStatus: String = "UNKNOWN",
    val platform: String = "ANDROID",
    val manufacturer: String? = null,
    val model: String? = null,
    val appVersion: String? = null,
    val sims: List<DeviceSimDto> = emptyList(),
    val defaultSimId: String? = null,
    val registeredAt: String? = null,
    val lastSeenAt: String? = null,
    val remoteSmsAvailable: Boolean = false,
)

@Serializable
data class RegisterDeviceRequest(
    val installationId: String,
    val name: String,
    val description: String? = null,
    val manufacturer: String? = null,
    val model: String? = null,
    val androidVersion: String? = null,
    val sdkVersion: Int? = null,
    val appVersion: String? = null,
)

@Serializable
data class RegisterDeviceResponse(
    val device: DeviceDto,
    val credentialsIssued: Boolean = false,
    val message: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresIn: Long? = null,
    val tokenType: String? = null,
    val deviceId: String? = null,
    val sessionId: String? = null,
)

@Serializable
data class DevicesResponse(
    val items: List<DeviceSummaryDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val limit: Int = 50,
)

@Serializable
data class DeviceEnvelope(val device: DeviceDto)

@Serializable
data class DeleteDeviceResponse(
    val deleted: Boolean = false,
    val deviceId: String = "",
    val simsDeleted: Int = 0,
    val sessionsDeleted: Int = 0,
)

@Serializable
data class DeviceDetailResponse(
    val device: DeviceDto,
    val sims: List<DeviceSimDto> = emptyList(),
)

@Serializable
data class DeviceStatusDeviceDto(
    val id: String,
    val name: String,
    val status: String = "PENDING",
    val connectionStatus: String = "UNKNOWN",
)

@Serializable
data class GatewayStatusDto(
    val enabled: Boolean = false,
    val remoteSmsAvailable: Boolean = false,
)

@Serializable
data class DeviceTimestampsDto(
    val registeredAt: String? = null,
    val lastSeenAt: String? = null,
    val lastConnectedAt: String? = null,
    val lastDisconnectedAt: String? = null,
    val revokedAt: String? = null,
)

@Serializable
data class DeviceStatusResponse(
    val device: DeviceStatusDeviceDto,
    val capabilities: DeviceCapabilitiesDto = DeviceCapabilitiesDto(),
    val sims: List<DeviceSimDto> = emptyList(),
    val settings: DeviceSettingsDto = DeviceSettingsDto(),
    val gateway: GatewayStatusDto = GatewayStatusDto(),
    val timestamps: DeviceTimestampsDto = DeviceTimestampsDto(),
)

@Serializable
data class DeviceConnectionDto(
    val deviceId: String = "",
    val administrativeStatus: String = "",
    val connectionStatus: String = "UNKNOWN",
    val gatewayState: String = "STOPPED",
    val remoteSmsAvailable: Boolean = false,
    val presence: DevicePresenceDto? = null,
    val localConnection: DeviceLocalConnectionDto? = null,
)

@Serializable
data class DevicePresenceDto(
    val source: String? = null,
    val instanceId: String? = null,
    val generation: Int? = null,
    val connectedAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class DeviceLocalConnectionDto(
    val connectionId: String? = null,
    val status: String? = null,
    val protocolVersion: String? = null,
    val appVersion: String? = null,
    val connectedAt: String? = null,
    val lastHeartbeatAt: String? = null,
    val tokenExpiresAt: String? = null,
)

@Serializable
data class DeviceCapabilitiesEnvelope(val capabilities: DeviceCapabilitiesDto)

@Serializable
data class SimsResponse(val sims: List<DeviceSimDto> = emptyList())

@Serializable
data class UpdateDeviceRequest(val name: String? = null, val description: String? = null)

@Serializable
data class UpdateDeviceSettingsRequest(
    val gatewayEnabled: Boolean? = null,
    val defaultSimId: String? = null,
    val allowedSimIds: List<String>? = null,
    val dailySegmentLimit: Int? = null,
    val monthlySegmentLimit: Int? = null,
    val maxSegmentsPerMessage: Int? = null,
    val allowInternationalSms: Boolean? = null,
    val allowedCountries: List<String>? = null,
    val timezone: String? = null,
)

@Serializable
data class RevokedSessionsResponse(val revoked: Int = 0)

@Serializable
data class DeviceCredentialsResponse(
    val credentialsIssued: Boolean = false,
    val reason: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresIn: Long? = null,
    val tokenType: String? = null,
    val deviceId: String? = null,
    val sessionId: String? = null,
)

@Serializable
data class DeviceRefreshRequest(val refreshToken: String)

@Serializable
data class DeviceAuthTokensDto(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long = 900,
    val tokenType: String = "Device",
    val deviceId: String = "",
    val sessionId: String = "",
)

@Serializable
data class DeviceMeResponse(
    val device: DeviceDto,
    val sims: List<DeviceSimDto> = emptyList(),
)

@Serializable
data class SimReportRequest(
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String? = null,
    val countryIso: String? = null,
    val maskedPhoneNumber: String? = null,
    val isDefault: Boolean = false,
    val isAvailable: Boolean = true,
    val isEnabled: Boolean = true,
)

@Serializable
data class ReportSimsRequest(val sims: List<SimReportRequest>)

/**
 * Session-authenticated test send. The server only reads the configuration of
 * an existing API Key; its secret is never requested or stored here.
 */
@Serializable
data class TestSmsRequest(
    val phoneNumber: String,
    val message: String,
    val simId: String? = null,
    val apiKeyId: String? = null,
    val expiresInSeconds: Int? = null,
)

@Serializable
data class TestSmsResponse(
    val messageId: String = "",
    val externalId: String? = null,
    val deviceId: String = "",
    val status: String = "QUEUED",
    val estimatedSegments: Int = 1,
    val createdAt: String? = null,
    val duplicated: Boolean = false,
)
