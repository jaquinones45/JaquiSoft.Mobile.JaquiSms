package com.jaquisoft.jaquisms.data.repository

import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.apiCall
import com.jaquisoft.jaquisms.core.network.dashboard.ActivityResponseDto
import com.jaquisoft.jaquisms.core.network.dashboard.CancelServerMessageRequest
import com.jaquisoft.jaquisms.core.network.dashboard.ConsentsResponseDto
import com.jaquisoft.jaquisms.core.network.dashboard.CreateConsentRequest
import com.jaquisoft.jaquisms.core.network.dashboard.CreateSuppressionRequest
import com.jaquisoft.jaquisms.core.network.dashboard.DashboardDevicesResponseDto
import com.jaquisoft.jaquisms.core.network.dashboard.DashboardSummaryDto
import com.jaquisoft.jaquisms.core.network.dashboard.FeatureFlagsDto
import com.jaquisoft.jaquisms.core.network.dashboard.MessageEventsResponseDto
import com.jaquisoft.jaquisms.core.network.dashboard.PhoneOnlyRequest
import com.jaquisoft.jaquisms.core.network.dashboard.ServerMessageDto
import com.jaquisoft.jaquisms.core.network.dashboard.ServerMessagesResponseDto
import com.jaquisoft.jaquisms.core.network.dashboard.SuppressionsResponseDto
import com.jaquisoft.jaquisms.core.network.dashboard.UsageBreakdownDto
import com.jaquisoft.jaquisms.core.network.dashboard.UsageSummaryDto
import com.jaquisoft.jaquisms.core.network.dashboard.UsageTimeseriesDto
import com.jaquisoft.jaquisms.core.network.dashboard.UsageTotalsDto
import com.jaquisoft.jaquisms.domain.model.ActivityEntry
import com.jaquisoft.jaquisms.domain.model.DashboardDevice
import com.jaquisoft.jaquisms.domain.model.DashboardSummary
import com.jaquisoft.jaquisms.domain.model.FeatureFlags
import com.jaquisoft.jaquisms.domain.model.RecipientConsent
import com.jaquisoft.jaquisms.domain.model.RecipientSuppression
import com.jaquisoft.jaquisms.domain.model.ServerMessage
import com.jaquisoft.jaquisms.domain.model.ServerMessageEvent
import com.jaquisoft.jaquisms.domain.model.ServerMessagePage
import com.jaquisoft.jaquisms.domain.model.ServerMessageSegment
import com.jaquisoft.jaquisms.domain.model.UsageBreakdown
import com.jaquisoft.jaquisms.domain.model.UsageBreakdownEntry
import com.jaquisoft.jaquisms.domain.model.UsageBucket
import com.jaquisoft.jaquisms.domain.model.UsageLimits
import com.jaquisoft.jaquisms.domain.model.UsageSeries
import com.jaquisoft.jaquisms.domain.model.UsageSummary
import com.jaquisoft.jaquisms.domain.model.UsageTotals
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

data class MessageQuery(
    val status: String? = null,
    val deviceId: String? = null,
    val apiKeyId: String? = null,
    val simId: String? = null,
    val search: String? = null,
    val from: String? = null,
    val to: String? = null,
    val limit: Int = 20,
    val cursor: String? = null,
)

/** Server-side administration data for the mobile panel. Read-only except cancel/consent. */
@Singleton
class DashboardRepository @Inject constructor(
    private val provider: AuthApiProvider,
    private val json: Json,
) {
    suspend fun summary(todayFrom: String? = null): ApiResult<DashboardSummary> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) { api.summary(todayFrom = todayFrom) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun activity(limit: Int = 10): ApiResult<List<ActivityEntry>> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) { api.activity(limit) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun devices(): ApiResult<List<DashboardDevice>> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) { api.devices() }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun features(): ApiResult<FeatureFlags> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) { api.features() }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun messages(query: MessageQuery): ApiResult<ServerMessagePage> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) {
            api.messages(
                status = query.status,
                deviceId = query.deviceId,
                apiKeyId = query.apiKeyId,
                simId = query.simId,
                search = query.search,
                from = query.from,
                to = query.to,
                limit = query.limit,
                cursor = query.cursor,
            )
        }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun pendingMessages(): ApiResult<ServerMessagePage> = messages(
        MessageQuery(
            status = PENDING_STATUSES,
            limit = 100,
        ),
    )

    suspend fun message(messageId: String): ApiResult<ServerMessage> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) { api.message(messageId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun messageEvents(messageId: String): ApiResult<List<ServerMessageEvent>> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) { api.messageEvents(messageId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun cancel(messageId: String, reason: String?): ApiResult<ServerMessage> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) {
            api.cancelMessage(messageId, CancelServerMessageRequest(reason?.trim()?.takeIf { it.isNotEmpty() }))
        }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun usageSummary(period: String = "day"): ApiResult<UsageSummary> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) { api.usageSummary(period) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun usageSeries(granularity: String = "day"): ApiResult<UsageSeries> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) { api.usageTimeseries(granularity) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun usageByDevice(): ApiResult<UsageBreakdown> = breakdown("device") { api ->
        api.usageByDevice()
    }

    suspend fun usageBySim(): ApiResult<UsageBreakdown> = breakdown("sim") { api ->
        api.usageBySim()
    }

    suspend fun usageByApiKey(): ApiResult<UsageBreakdown> = breakdown("apiKey") { api ->
        api.usageByApiKey()
    }

    suspend fun consents(): ApiResult<List<RecipientConsent>> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) { api.consents() }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun registerConsent(
        phoneNumber: String,
        source: String,
        purpose: String,
    ): ApiResult<Unit> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) {
            api.registerConsent(CreateConsentRequest(phoneNumber, source, purpose))
        }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Failure -> result
        }
    }

    suspend fun revokeConsent(phoneNumber: String): ApiResult<Unit> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) { api.revokeConsent(PhoneOnlyRequest(phoneNumber)) }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Failure -> result
        }
    }

    suspend fun suppressions(): ApiResult<List<RecipientSuppression>> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) { api.suppressions() }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun suppress(phoneNumber: String, reason: String): ApiResult<Unit> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) {
            api.suppress(CreateSuppressionRequest(phoneNumber, reason))
        }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Failure -> result
        }
    }

    suspend fun unsuppress(phoneNumber: String): ApiResult<Unit> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) { api.unsuppress(PhoneOnlyRequest(phoneNumber)) }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Failure -> result
        }
    }

    private suspend fun breakdown(
        dimension: String,
        call: suspend (com.jaquisoft.jaquisms.core.network.dashboard.DashboardApi) -> retrofit2.Response<UsageBreakdownDto>,
    ): ApiResult<UsageBreakdown> {
        val api = provider.dashboardApi()
        return when (val result = apiCall(json) { call(api) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain(dimension))
            is ApiResult.Failure -> result
        }
    }

    companion object {
        const val PENDING_STATUSES = "QUEUED,WAITING_FOR_DEVICE,RESERVED,ACCEPTED,SENDING"
    }
}

private fun UsageTotalsDto.toDomain(): UsageTotals = UsageTotals(
    messagesAccepted = messagesAccepted,
    segmentsAccepted = segmentsAccepted,
    physicalAttempts = physicalAttempts,
    messagesSent = messagesSent,
    messagesDelivered = messagesDelivered,
    messagesFailed = messagesFailed,
    messagesUnknown = messagesUnknown,
    segmentsSent = segmentsSent,
    segmentsDelivered = segmentsDelivered,
    segmentsFailed = segmentsFailed,
)

private fun DashboardSummaryDto.toDomain(): DashboardSummary = DashboardSummary(
    from = period.from,
    to = period.to,
    accountName = account.name,
    currency = account.currency,
    total = requests.total,
    pending = requests.pending,
    delivered = requests.delivered,
    sent = requests.sent,
    failed = requests.failed,
    cancelled = requests.cancelled,
    expired = requests.expired,
    unknown = requests.unknown,
    estimatedSegments = segments.estimated,
    actualSegments = segments.actual,
    deliveryRate = rates.delivery,
    failureRate = rates.failure,
    rateDenominator = rates.denominator,
    rateDefinition = rates.definition,
    today = usage.today.toDomain(),
    month = usage.month.toDomain(),
    devicesTotal = devices.total,
    devicesOnline = devices.online,
    devicesPaused = devices.paused,
    activeApiKeys = apiKeys.active,
    lastActivityAt = lastActivityAt,
    pendingNow = homeSms?.pending ?: requests.pending,
    sentToday = homeSms?.sentToday ?: usage.today.messagesSent,
)

private fun ActivityResponseDto.toDomain(): List<ActivityEntry> = items.map {
    ActivityEntry(
        messageId = it.messageId,
        status = it.status,
        recipient = it.recipient,
        deviceName = it.deviceName,
        apiKeyName = it.apiKeyName,
        segments = it.segments,
        environment = it.environment,
        createdAt = it.createdAt,
    )
}

private fun DashboardDevicesResponseDto.toDomain(): List<DashboardDevice> = items.map {
    DashboardDevice(
        id = it.id,
        name = it.name,
        manufacturer = it.manufacturer,
        model = it.model,
        androidVersion = it.androidVersion,
        appVersion = it.appVersion,
        status = it.status,
        connectionStatus = it.connectionStatus,
        gatewayAuthorized = it.gatewayAuthorized,
        lastSeenAt = it.lastSeenAt,
        todayAccepted = it.usageToday.messagesAccepted,
        todaySegments = it.usageToday.segmentsAccepted,
    )
}

private fun FeatureFlagsDto.toDomain(): FeatureFlags = FeatureFlags(
    remoteSmsEnabled = remoteSmsEnabled,
    advancedUsageEnabled = advancedUsageEnabled,
    multiDeviceEnabled = multiDeviceEnabled,
    accountMembersEnabled = accountMembersEnabled,
    biometricSecurityEnabled = biometricSecurityEnabled,
    webhooksUiEnabled = webhooksUiEnabled,
    publicApiDocsEnabled = publicApiDocsEnabled,
    developerToolsEnabled = developerToolsEnabled,
    apiLogsEnabled = apiLogsEnabled,
    apiPlaygroundEnabled = apiPlaygroundEnabled,
    apiPlaygroundLiveEnabled = apiPlaygroundLiveEnabled,
    sandboxEnabled = sandboxEnabled,
    deviceDiagnosticsEnabled = deviceDiagnosticsEnabled,
    note = note,
)

private fun ServerMessageDto.toDomain(): ServerMessage = ServerMessage(
    messageId = messageId,
    externalId = externalId,
    deviceId = deviceId,
    simId = simId,
    apiKeyId = apiKeyId,
    environment = environment,
    status = status,
    encoding = encoding,
    estimatedSegments = estimatedSegments,
    actualSegments = actualSegments,
    recipient = recipient,
    createdAt = createdAt,
    expiresAt = expiresAt,
    acceptedAt = acceptedAt,
    sendingAt = sendingAt,
    sentAt = sentAt,
    deliveredAt = deliveredAt,
    failedAt = failedAt,
    cancelledAt = cancelledAt,
    expiredAt = expiredAt,
    errorCode = errorCode,
    errorMessage = errorMessage,
    attemptCount = attemptCount,
    segments = segments.map { ServerMessageSegment(it.index, it.status, it.nativeResultCode) },
)

private fun ServerMessagesResponseDto.toDomain(): ServerMessagePage = ServerMessagePage(
    items = items.map { it.toDomain() },
    nextCursor = nextCursor,
)

private fun MessageEventsResponseDto.toDomain(): List<ServerMessageEvent> = items.map {
    ServerMessageEvent(
        eventId = it.eventId,
        previousStatus = it.previousStatus,
        newStatus = it.newStatus,
        source = it.source,
        errorCode = it.errorCode,
        occurredAt = it.occurredAt,
        deviceOccurredAt = it.deviceOccurredAt,
    )
}

private fun UsageSummaryDto.toDomain(): UsageSummary = UsageSummary(
    periodKind = period.kind ?: "day",
    periodKey = period.key ?: period.from,
    totals = totals.toDomain(),
    month = month?.toDomain(),
    limits = UsageLimits(
        dailySegmentLimit = limits.device?.dailySegmentLimit,
        monthlySegmentLimit = limits.device?.monthlySegmentLimit,
        maxSegmentsPerMessage = limits.device?.maxSegmentsPerMessage,
        sendWindowEnabled = limits.device?.sendWindowEnabled ?: false,
        sendWindowStartHour = limits.device?.sendWindowStartHour ?: 8,
        sendWindowEndHour = limits.device?.sendWindowEndHour ?: 20,
        allowInternationalSms = limits.device?.allowInternationalSms ?: false,
        apiKeyDailyLimit = limits.apiKey?.dailySegmentLimit,
        apiKeyMonthlyLimit = limits.apiKey?.monthlySegmentLimit,
        note = limits.note,
    ),
)

private fun UsageTimeseriesDto.toDomain(): UsageSeries = UsageSeries(
    granularity = granularity,
    items = items.map { day ->
        UsageBucket(
            bucket = day.bucket,
            totals = UsageTotals(
                messagesAccepted = day.messagesAccepted,
                segmentsAccepted = day.segmentsAccepted,
                physicalAttempts = day.physicalAttempts,
                messagesSent = day.messagesSent,
                messagesDelivered = day.messagesDelivered,
                messagesFailed = day.messagesFailed,
                messagesUnknown = day.messagesUnknown,
                segmentsSent = day.segmentsSent,
                segmentsDelivered = day.segmentsDelivered,
                segmentsFailed = day.segmentsFailed,
            ),
        )
    },
)

private fun UsageBreakdownDto.toDomain(dimension: String): UsageBreakdown = UsageBreakdown(
    dimension = dimension,
    items = items.map {
        UsageBreakdownEntry(
            id = it.id,
            name = it.name,
            requests = it.requests,
            segments = it.segments,
            delivered = it.delivered,
            failed = it.failed,
            pending = it.pending,
            unknown = it.unknown,
        )
    },
)

private fun ConsentsResponseDto.toDomain(): List<RecipientConsent> = items.map {
    RecipientConsent(
        phoneMasked = it.phoneMasked,
        source = it.source,
        purpose = it.purpose,
        status = it.status,
        grantedAt = it.grantedAt,
        revokedAt = it.revokedAt,
    )
}

private fun SuppressionsResponseDto.toDomain(): List<RecipientSuppression> = items.map {
    RecipientSuppression(
        phoneMasked = it.phoneMasked,
        reason = it.reason,
        createdAt = it.createdAt,
    )
}
