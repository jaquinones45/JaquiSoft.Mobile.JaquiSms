package com.jaquisoft.jaquisms.domain.model

data class UsageTotals(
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

data class DashboardSummary(
    val from: String? = null,
    val to: String? = null,
    val accountName: String? = null,
    val currency: String = "COP",
    val total: Int = 0,
    val pending: Int = 0,
    val delivered: Int = 0,
    val sent: Int = 0,
    val failed: Int = 0,
    val cancelled: Int = 0,
    val expired: Int = 0,
    val unknown: Int = 0,
    val estimatedSegments: Int = 0,
    val actualSegments: Int = 0,
    val deliveryRate: Double? = null,
    val failureRate: Double? = null,
    val rateDenominator: Int = 0,
    val rateDefinition: String? = null,
    val today: UsageTotals = UsageTotals(),
    val month: UsageTotals = UsageTotals(),
    val devicesTotal: Int = 0,
    val devicesOnline: Int = 0,
    val devicesPaused: Int = 0,
    val activeApiKeys: Int = 0,
    val lastActivityAt: String? = null,
    val pendingNow: Int = pending,
    val sentToday: Int = today.messagesSent,
)

data class ActivityEntry(
    val messageId: String,
    val status: String,
    val recipient: String?,
    val deviceName: String?,
    val apiKeyName: String?,
    val segments: Int,
    val environment: String?,
    val createdAt: String,
)

data class DashboardDevice(
    val id: String,
    val name: String,
    val manufacturer: String?,
    val model: String?,
    val androidVersion: String?,
    val appVersion: String?,
    val status: String,
    val connectionStatus: String,
    val gatewayAuthorized: Boolean,
    val lastSeenAt: String?,
    val todayAccepted: Int,
    val todaySegments: Int,
)

data class FeatureFlags(
    val remoteSmsEnabled: Boolean = false,
    val advancedUsageEnabled: Boolean = true,
    val multiDeviceEnabled: Boolean = true,
    val accountMembersEnabled: Boolean = true,
    val biometricSecurityEnabled: Boolean = false,
    val webhooksUiEnabled: Boolean = false,
    val publicApiDocsEnabled: Boolean = true,
    val developerToolsEnabled: Boolean = true,
    val apiLogsEnabled: Boolean = false,
    val apiPlaygroundEnabled: Boolean = false,
    val apiPlaygroundLiveEnabled: Boolean = false,
    val sandboxEnabled: Boolean = false,
    val deviceDiagnosticsEnabled: Boolean = true,
    val note: String? = null,
)

data class ServerMessageSegment(
    val index: Int,
    val status: String,
    val nativeResultCode: Int?,
)

data class ServerMessage(
    val messageId: String,
    val externalId: String?,
    val deviceId: String,
    val simId: String?,
    val apiKeyId: String?,
    val environment: String?,
    val status: String,
    val encoding: String,
    val estimatedSegments: Int,
    val actualSegments: Int?,
    val recipient: String,
    val createdAt: String,
    val expiresAt: String?,
    val acceptedAt: String?,
    val sendingAt: String?,
    val sentAt: String?,
    val deliveredAt: String?,
    val failedAt: String?,
    val cancelledAt: String?,
    val expiredAt: String?,
    val errorCode: String?,
    val errorMessage: String?,
    val attemptCount: Int,
    val segments: List<ServerMessageSegment>,
) {
    val isCancellable: Boolean
        get() = status in setOf("QUEUED", "WAITING_FOR_DEVICE", "RESERVED", "ACCEPTED")

    val isPending: Boolean
        get() = status in setOf("QUEUED", "WAITING_FOR_DEVICE", "RESERVED", "ACCEPTED", "SENDING")
}

data class ServerMessagePage(
    val items: List<ServerMessage>,
    val nextCursor: String?,
)

data class ServerMessageEvent(
    val eventId: String,
    val previousStatus: String?,
    val newStatus: String,
    val source: String?,
    val errorCode: String?,
    val occurredAt: String,
    val deviceOccurredAt: String?,
)

data class UsageLimits(
    val dailySegmentLimit: Int? = null,
    val monthlySegmentLimit: Int? = null,
    val maxSegmentsPerMessage: Int? = null,
    val sendWindowEnabled: Boolean = false,
    val sendWindowStartHour: Int = 8,
    val sendWindowEndHour: Int = 20,
    val allowInternationalSms: Boolean = false,
    val apiKeyDailyLimit: Int? = null,
    val apiKeyMonthlyLimit: Int? = null,
    val note: String? = null,
)

data class UsageSummary(
    val periodKind: String,
    val periodKey: String?,
    val totals: UsageTotals,
    val month: UsageTotals?,
    val limits: UsageLimits,
)

data class UsageBucket(
    val bucket: String,
    val totals: UsageTotals,
)

data class UsageSeries(
    val granularity: String,
    val items: List<UsageBucket>,
)

data class UsageBreakdownEntry(
    val id: String,
    val name: String?,
    val requests: Int,
    val segments: Int,
    val delivered: Int,
    val failed: Int,
    val pending: Int,
    val unknown: Int,
)

data class UsageBreakdown(
    val dimension: String,
    val items: List<UsageBreakdownEntry>,
)

data class RecipientConsent(
    val phoneMasked: String,
    val source: String,
    val purpose: String,
    val status: String,
    val grantedAt: String?,
    val revokedAt: String?,
)

data class RecipientSuppression(
    val phoneMasked: String,
    val reason: String,
    val createdAt: String?,
)
