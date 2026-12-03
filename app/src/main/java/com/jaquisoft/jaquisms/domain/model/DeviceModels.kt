package com.jaquisoft.jaquisms.domain.model

import kotlinx.serialization.Serializable

enum class DeviceStatus {
    PENDING,
    ACTIVE,
    PAUSED,
    DISABLED,
    REVOKED;

    val isActive: Boolean get() = this == ACTIVE

    companion object {
        fun fromStorage(value: String?): DeviceStatus =
            entries.firstOrNull { it.name == value } ?: PENDING
    }
}

enum class DeviceConnectionStatus {
    ONLINE,
    OFFLINE,
    UNKNOWN;

    companion object {
        fun fromStorage(value: String?): DeviceConnectionStatus =
            entries.firstOrNull { it.name == value } ?: UNKNOWN
    }
}

data class DeviceCapabilities(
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

data class DeviceSettings(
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

data class DeviceSim(
    val id: String,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String? = null,
    val countryIso: String? = null,
    val maskedPhoneNumber: String? = null,
    val isDefault: Boolean = false,
    val isAvailable: Boolean = true,
    val isEnabled: Boolean = true,
    val lastReportedAt: String? = null,
)

data class DeviceSummary(
    val id: String,
    val name: String,
    val status: DeviceStatus,
    val connectionStatus: DeviceConnectionStatus,
    val platform: String = "ANDROID",
    val manufacturer: String? = null,
    val model: String? = null,
    val appVersion: String? = null,
    val sims: List<DeviceSim> = emptyList(),
    val defaultSimId: String? = null,
    val registeredAt: String? = null,
    val lastSeenAt: String? = null,
    val remoteSmsAvailable: Boolean = false,
) {
    val shortId: String get() = abbreviateDeviceId(id)

    val defaultSim: DeviceSim? get() = sims.firstOrNull { it.id == defaultSimId }
}

data class DeviceTimestamps(
    val registeredAt: String? = null,
    val lastSeenAt: String? = null,
    val lastConnectedAt: String? = null,
    val lastDisconnectedAt: String? = null,
    val revokedAt: String? = null,
)

data class DeviceDetail(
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
    val status: DeviceStatus,
    val connectionStatus: DeviceConnectionStatus,
    val capabilities: DeviceCapabilities = DeviceCapabilities(),
    val settings: DeviceSettings = DeviceSettings(),
    val registeredAt: String? = null,
    val lastSeenAt: String? = null,
    val lastConnectedAt: String? = null,
    val lastDisconnectedAt: String? = null,
    val revokedAt: String? = null,
    val remoteSmsAvailable: Boolean = false,
) {
    val shortId: String get() = abbreviateDeviceId(id)
}

data class DeviceStatusInfo(
    val id: String,
    val name: String,
    val status: DeviceStatus,
    val connectionStatus: DeviceConnectionStatus,
    val capabilities: DeviceCapabilities = DeviceCapabilities(),
    val sims: List<DeviceSim> = emptyList(),
    val settings: DeviceSettings = DeviceSettings(),
    val gatewayEnabled: Boolean = false,
    val remoteSmsAvailable: Boolean = false,
    val timestamps: DeviceTimestamps = DeviceTimestamps(),
)

@Serializable
data class DeviceCredentials(
    val accountId: String,
    val deviceId: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMillis: Long,
)

data class DeviceLink(
    val accountId: String,
    val deviceId: String,
    val expiresAtMillis: Long? = null,
) {
    val shortId: String get() = abbreviateDeviceId(deviceId)
}

data class IssuedCredentials(
    val deviceId: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long,
    val sessionId: String? = null,
)

fun abbreviateDeviceId(deviceId: String): String =
    if (deviceId.length <= 16) deviceId else "${deviceId.take(14)}…${deviceId.takeLast(4)}"
