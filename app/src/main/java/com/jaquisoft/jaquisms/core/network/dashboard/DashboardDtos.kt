package com.jaquisoft.jaquisms.core.network.dashboard

import kotlinx.serialization.Serializable

@Serializable
data class UsageTotalsDto(
    val messagesAccepted: Int = 0,
    val segmentsAccepted: Int = 0,
    val physicalAttempts: Int = 0,
    val messagesSent: Int = 0,
    val messagesDelivered: Int = 0,
    val messagesFailed: Int = 0,
    val messagesUnknown: Int = 0,
    val segmentsSent: Int = 0,
    val segmentsDelivered: Int = 0,
    val segmentsFailed: Int = 0,
)

@Serializable
data class PeriodDto(val from: String? = null, val to: String? = null, val kind: String? = null, val key: String? = null)

@Serializable
data class SummaryAccountDto(
    val id: String = "",
    val name: String? = null,
    val currency: String = "COP",
    val timezone: String? = null,
)

@Serializable
data class SummaryRequestsDto(
    val total: Int = 0,
    val pending: Int = 0,
    val delivered: Int = 0,
    val sent: Int = 0,
    val failed: Int = 0,
    val cancelled: Int = 0,
    val expired: Int = 0,
    val unknown: Int = 0,
)

@Serializable
data class SummaryRatesDto(
    val delivery: Double? = null,
    val failure: Double? = null,
    val denominator: Int = 0,
    val definition: String? = null,
)

@Serializable
data class SummaryUsageDto(val today: UsageTotalsDto = UsageTotalsDto(), val month: UsageTotalsDto = UsageTotalsDto())

@Serializable
data class SummaryDevicesDto(
    val total: Int = 0,
    val online: Int = 0,
    val paused: Int = 0,
    val offline: Int = 0,
)

@Serializable
data class SummaryKeysDto(val active: Int = 0)

@Serializable
data class HomeSmsDto(val pending: Int, val sentToday: Int)

@Serializable
data class DashboardSummaryDto(
    val period: PeriodDto = PeriodDto(),
    val account: SummaryAccountDto = SummaryAccountDto(),
    val requests: SummaryRequestsDto = SummaryRequestsDto(),
    val segments: UsageSegmentsDto = UsageSegmentsDto(),
    val rates: SummaryRatesDto = SummaryRatesDto(),
    val usage: SummaryUsageDto = SummaryUsageDto(),
    val devices: SummaryDevicesDto = SummaryDevicesDto(),
    val apiKeys: SummaryKeysDto = SummaryKeysDto(),
    val lastActivityAt: String? = null,
    val homeSms: HomeSmsDto? = null,
)

@Serializable
data class UsageSegmentsDto(val estimated: Int = 0, val actual: Int = 0)

@Serializable
data class ActivityItemDto(
    val messageId: String,
    val status: String,
    val recipient: String? = null,
    val deviceId: String? = null,
    val deviceName: String? = null,
    val apiKeyId: String? = null,
    val apiKeyName: String? = null,
    val segments: Int = 0,
    val environment: String? = null,
    val createdAt: String,
)

@Serializable
data class ActivityResponseDto(val items: List<ActivityItemDto> = emptyList())

@Serializable
data class DeviceUsageTodayDto(
    val messagesAccepted: Int = 0,
    val segmentsAccepted: Int = 0,
    val messagesDelivered: Int = 0,
    val messagesFailed: Int = 0,
)

@Serializable
data class DashboardDeviceDto(
    val id: String,
    val name: String,
    val manufacturer: String? = null,
    val model: String? = null,
    val androidVersion: String? = null,
    val appVersion: String? = null,
    val status: String = "PENDING",
    val connectionStatus: String = "UNKNOWN",
    val gatewayAuthorized: Boolean = false,
    val defaultSimId: String? = null,
    val lastSeenAt: String? = null,
    val registeredAt: String? = null,
    val usageToday: DeviceUsageTodayDto = DeviceUsageTodayDto(),
)

@Serializable
data class DashboardDevicesResponseDto(val items: List<DashboardDeviceDto> = emptyList())

@Serializable
data class FeatureFlagsDto(
    @kotlinx.serialization.SerialName("REMOTE_SMS_ENABLED")
    val remoteSmsEnabled: Boolean = false,
    @kotlinx.serialization.SerialName("ADVANCED_USAGE_ENABLED")
    val advancedUsageEnabled: Boolean = true,
    @kotlinx.serialization.SerialName("MULTI_DEVICE_ENABLED")
    val multiDeviceEnabled: Boolean = true,
    @kotlinx.serialization.SerialName("ACCOUNT_MEMBERS_ENABLED")
    val accountMembersEnabled: Boolean = true,
    @kotlinx.serialization.SerialName("BIOMETRIC_SECURITY_ENABLED")
    val biometricSecurityEnabled: Boolean = false,
    @kotlinx.serialization.SerialName("WEBHOOKS_UI_ENABLED")
    val webhooksUiEnabled: Boolean = false,
    @kotlinx.serialization.SerialName("PUBLIC_API_DOCS_ENABLED")
    val publicApiDocsEnabled: Boolean = true,
    @kotlinx.serialization.SerialName("DEVELOPER_TOOLS_ENABLED")
    val developerToolsEnabled: Boolean = true,
    @kotlinx.serialization.SerialName("API_LOGS_ENABLED")
    val apiLogsEnabled: Boolean = false,
    @kotlinx.serialization.SerialName("API_PLAYGROUND_ENABLED")
    val apiPlaygroundEnabled: Boolean = false,
    @kotlinx.serialization.SerialName("API_PLAYGROUND_LIVE_ENABLED")
    val apiPlaygroundLiveEnabled: Boolean = false,
    @kotlinx.serialization.SerialName("SANDBOX_ENABLED")
    val sandboxEnabled: Boolean = false,
    @kotlinx.serialization.SerialName("DEVICE_DIAGNOSTICS_ENABLED")
    val deviceDiagnosticsEnabled: Boolean = true,
    val note: String? = null,
)

@Serializable
data class ServerMessageSegmentDto(
    val index: Int = 0,
    val status: String = "",
    val nativeResultCode: Int? = null,
)

@Serializable
data class ServerMessageDto(
    val messageId: String,
    val externalId: String? = null,
    val deviceId: String,
    val simId: String? = null,
    val apiKeyId: String? = null,
    val environment: String? = null,
    val status: String,
    val encoding: String = "",
    val estimatedSegments: Int = 0,
    val actualSegments: Int? = null,
    val recipient: String = "",
    val createdAt: String,
    val expiresAt: String? = null,
    val acceptedAt: String? = null,
    val sendingAt: String? = null,
    val sentAt: String? = null,
    val deliveredAt: String? = null,
    val failedAt: String? = null,
    val cancelledAt: String? = null,
    val expiredAt: String? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val attemptCount: Int = 0,
    val segments: List<ServerMessageSegmentDto> = emptyList(),
)

@Serializable
data class ServerMessagesResponseDto(
    val items: List<ServerMessageDto> = emptyList(),
    val nextCursor: String? = null,
    val limit: Int = 20,
)

@Serializable
data class MessageEventDto(
    val eventId: String,
    val previousStatus: String? = null,
    val newStatus: String,
    val source: String? = null,
    val errorCode: String? = null,
    val occurredAt: String,
    val deviceOccurredAt: String? = null,
)

@Serializable
data class MessageEventsResponseDto(val items: List<MessageEventDto> = emptyList())

@Serializable
data class CancelServerMessageRequest(val reason: String? = null)

@Serializable
data class LimitsDeviceDto(
    val dailySegmentLimit: Int? = null,
    val monthlySegmentLimit: Int? = null,
    val maxSegmentsPerMessage: Int? = null,
    val sendWindowEnabled: Boolean = false,
    val sendWindowStartHour: Int = 8,
    val sendWindowEndHour: Int = 20,
    val allowInternationalSms: Boolean = false,
)

@Serializable
data class LimitsKeyDto(val dailySegmentLimit: Int? = null, val monthlySegmentLimit: Int? = null)

@Serializable
data class UsageLimitsDto(
    val device: LimitsDeviceDto? = null,
    val apiKey: LimitsKeyDto? = null,
    val source: String? = null,
    val note: String? = null,
)

@Serializable
data class UsageSummaryDto(
    val period: PeriodDto = PeriodDto(),
    val totals: UsageTotalsDto = UsageTotalsDto(),
    val month: UsageTotalsDto? = null,
    val limits: UsageLimitsDto = UsageLimitsDto(),
)

@Serializable
data class UsageDayDto(
    val bucket: String,
    val messagesAccepted: Int = 0,
    val segmentsAccepted: Int = 0,
    val physicalAttempts: Int = 0,
    val messagesSent: Int = 0,
    val messagesDelivered: Int = 0,
    val messagesFailed: Int = 0,
    val messagesUnknown: Int = 0,
    val segmentsSent: Int = 0,
    val segmentsDelivered: Int = 0,
    val segmentsFailed: Int = 0,
)

@Serializable
data class UsageTimeseriesDto(
    val period: PeriodDto = PeriodDto(),
    val granularity: String = "day",
    val items: List<UsageDayDto> = emptyList(),
)

@Serializable
data class UsageBreakdownItemDto(
    val id: String,
    val name: String? = null,
    val requests: Int = 0,
    val segments: Int = 0,
    val delivered: Int = 0,
    val failed: Int = 0,
    val pending: Int = 0,
    val unknown: Int = 0,
)

@Serializable
data class UsageBreakdownDto(
    val period: PeriodDto = PeriodDto(),
    val dimension: String = "",
    val items: List<UsageBreakdownItemDto> = emptyList(),
)

@Serializable
data class ConsentItemDto(
    val phoneMasked: String,
    val source: String = "",
    val purpose: String = "",
    val status: String = "",
    val externalReference: String? = null,
    val grantedAt: String? = null,
    val revokedAt: String? = null,
    val expiresAt: String? = null,
)

@Serializable
data class ConsentsResponseDto(val items: List<ConsentItemDto> = emptyList())

@Serializable
data class CreateConsentRequest(
    val phoneNumber: String,
    val source: String,
    val purpose: String,
    val externalReference: String? = null,
)

@Serializable
data class SuppressionItemDto(
    val phoneMasked: String,
    val reason: String = "",
    val externalReference: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class SuppressionsResponseDto(val items: List<SuppressionItemDto> = emptyList())

@Serializable
data class CreateSuppressionRequest(
    val phoneNumber: String,
    val reason: String,
    val externalReference: String? = null,
)

@Serializable
data class PhoneOnlyRequest(val phoneNumber: String)
