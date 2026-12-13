package com.jaquisoft.jaquisms.data.mapper

import com.jaquisoft.jaquisms.core.network.apikeys.ApiKeyDto
import com.jaquisoft.jaquisms.core.network.devices.DeviceCapabilitiesDto
import com.jaquisoft.jaquisms.core.network.devices.DeviceDto
import com.jaquisoft.jaquisms.core.network.devices.DeviceSettingsDto
import com.jaquisoft.jaquisms.core.network.devices.DeviceSimDto
import com.jaquisoft.jaquisms.core.network.devices.DeviceStatusResponse
import com.jaquisoft.jaquisms.core.network.devices.DeviceSummaryDto
import com.jaquisoft.jaquisms.core.network.devices.DeviceTimestampsDto
import com.jaquisoft.jaquisms.core.network.devices.SimReportRequest
import com.jaquisoft.jaquisms.domain.model.ApiKeyEnvironment
import com.jaquisoft.jaquisms.domain.model.ApiKeyInfo
import com.jaquisoft.jaquisms.domain.model.ApiKeyStatus
import com.jaquisoft.jaquisms.domain.model.DeviceAccessMode
import com.jaquisoft.jaquisms.domain.model.DeviceCapabilities
import com.jaquisoft.jaquisms.domain.model.DeviceConnectionStatus
import com.jaquisoft.jaquisms.domain.model.DeviceDetail
import com.jaquisoft.jaquisms.domain.model.DeviceSettings
import com.jaquisoft.jaquisms.domain.model.DeviceSim
import com.jaquisoft.jaquisms.domain.model.DeviceStatus
import com.jaquisoft.jaquisms.domain.model.DeviceStatusInfo
import com.jaquisoft.jaquisms.domain.model.DeviceSummary
import com.jaquisoft.jaquisms.domain.model.DeviceTimestamps
import com.jaquisoft.jaquisms.domain.model.SimSubscription

fun DeviceCapabilitiesDto.toDomain(): DeviceCapabilities = DeviceCapabilities(
    smsSupported = smsSupported,
    dualSimSupported = dualSimSupported,
    activeSimCount = activeSimCount,
    smsPermissionGranted = smsPermissionGranted,
    phoneStatePermissionGranted = phoneStatePermissionGranted,
    notificationPermissionGranted = notificationPermissionGranted,
    backgroundExecutionRestricted = backgroundExecutionRestricted,
    supportedEncodings = supportedEncodings,
    maxSegmentsPerMessage = maxSegmentsPerMessage,
    reportedAt = reportedAt,
)

fun DeviceSettingsDto.toDomain(): DeviceSettings = DeviceSettings(
    gatewayEnabled = gatewayEnabled,
    defaultSimId = defaultSimId,
    allowedSimIds = allowedSimIds,
    dailySegmentLimit = dailySegmentLimit,
    monthlySegmentLimit = monthlySegmentLimit,
    maxSegmentsPerMessage = maxSegmentsPerMessage,
    allowInternationalSms = allowInternationalSms,
    allowedCountries = allowedCountries,
    timezone = timezone,
    sendWindowEnabled = sendWindowEnabled,
    sendWindowStartHour = sendWindowStartHour,
    sendWindowEndHour = sendWindowEndHour,
)

fun DeviceSimDto.toDomain(): DeviceSim = DeviceSim(
    id = id,
    slotIndex = slotIndex,
    displayName = displayName.ifBlank { "SIM ${slotIndex + 1}" },
    carrierName = carrierName,
    countryIso = countryIso,
    maskedPhoneNumber = maskedPhoneNumber,
    isDefault = isDefault,
    isAvailable = isAvailable,
    isEnabled = isEnabled,
    lastReportedAt = lastReportedAt,
)

fun DeviceDto.toDomain(): DeviceDetail = DeviceDetail(
    id = id,
    name = name,
    description = description,
    installationId = installationId,
    platform = platform,
    manufacturer = manufacturer,
    model = model,
    androidVersion = androidVersion,
    sdkVersion = sdkVersion,
    appVersion = appVersion,
    status = DeviceStatus.fromStorage(status),
    connectionStatus = DeviceConnectionStatus.fromStorage(connectionStatus),
    capabilities = capabilities.toDomain(),
    settings = settings.toDomain(),
    registeredAt = registeredAt,
    lastSeenAt = lastSeenAt,
    lastConnectedAt = lastConnectedAt,
    lastDisconnectedAt = lastDisconnectedAt,
    revokedAt = revokedAt,
    remoteSmsAvailable = remoteSmsAvailable,
)

fun DeviceSummaryDto.toDomain(): DeviceSummary = DeviceSummary(
    id = id,
    name = name,
    status = DeviceStatus.fromStorage(status),
    connectionStatus = DeviceConnectionStatus.fromStorage(connectionStatus),
    platform = platform,
    manufacturer = manufacturer,
    model = model,
    appVersion = appVersion,
    sims = sims.map { it.toDomain() },
    defaultSimId = defaultSimId,
    registeredAt = registeredAt,
    lastSeenAt = lastSeenAt,
    remoteSmsAvailable = remoteSmsAvailable,
)

fun DeviceTimestampsDto.toDomain(): DeviceTimestamps = DeviceTimestamps(
    registeredAt = registeredAt,
    lastSeenAt = lastSeenAt,
    lastConnectedAt = lastConnectedAt,
    lastDisconnectedAt = lastDisconnectedAt,
    revokedAt = revokedAt,
)

fun DeviceStatusResponse.toDomain(): DeviceStatusInfo = DeviceStatusInfo(
    id = device.id,
    name = device.name,
    status = DeviceStatus.fromStorage(device.status),
    connectionStatus = DeviceConnectionStatus.fromStorage(device.connectionStatus),
    capabilities = capabilities.toDomain(),
    sims = sims.map { it.toDomain() },
    settings = settings.toDomain(),
    gatewayEnabled = gateway.enabled,
    remoteSmsAvailable = gateway.remoteSmsAvailable,
    timestamps = timestamps.toDomain(),
)

fun ApiKeyDto.toDomain(): ApiKeyInfo = ApiKeyInfo(
    id = id,
    name = name,
    description = description,
    environment = ApiKeyEnvironment.fromStorage(environment),
    status = ApiKeyStatus.fromStorage(status),
    maskedKey = maskedKey,
    scopes = scopes,
    deviceAccessMode = DeviceAccessMode.fromStorage(deviceAccessMode),
    allowedDeviceIds = allowedDeviceIds,
    allowedSimIds = allowedSimIds,
    allowedCountries = allowedCountries,
    dailySegmentLimit = dailySegmentLimit,
    monthlySegmentLimit = monthlySegmentLimit,
    requestsPerMinute = requestsPerMinute,
    allowedIpAddresses = allowedIpAddresses,
    createdAt = createdAt,
    lastUsedAt = lastUsedAt,
    expiresAt = expiresAt,
    revokedAt = revokedAt,
    rotatedAt = rotatedAt,
    logoUrl = logoUrl,
)

/** Only the last four digits leave the device; the backend masks defensively again. */
fun SimSubscription.toReport(selectedSubscriptionId: Int?, fallbackSlot: Int): SimReportRequest =
    SimReportRequest(
        slotIndex = (slotIndex ?: fallbackSlot).coerceIn(0, 9),
        displayName = displayName.ifBlank { "SIM ${(slotIndex ?: fallbackSlot) + 1}" },
        carrierName = carrierName,
        countryIso = countryIso?.uppercase()?.takeIf { it.length == 2 },
        maskedPhoneNumber = phoneNumber
            ?.filter(Char::isDigit)
            ?.takeLast(4)
            ?.takeIf { it.length == 4 }
            ?.let { "••••$it" },
        isDefault = selectedSubscriptionId != null && subscriptionId == selectedSubscriptionId,
        isAvailable = isActive,
        isEnabled = true,
    )
