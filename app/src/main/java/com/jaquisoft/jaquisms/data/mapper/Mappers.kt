package com.jaquisoft.jaquisms.data.mapper

import com.jaquisoft.jaquisms.core.database.entity.GatewaySettingsEntity
import com.jaquisoft.jaquisms.core.database.entity.SmsEventEntity
import com.jaquisoft.jaquisms.core.database.entity.SmsMessageEntity
import com.jaquisoft.jaquisms.core.database.entity.SmsMessagePartEntity
import com.jaquisoft.jaquisms.core.designsystem.AppLanguage
import com.jaquisoft.jaquisms.core.designsystem.ThemeMode
import com.jaquisoft.jaquisms.domain.model.SmsEncoding
import com.jaquisoft.jaquisms.domain.model.SmsErrorCode
import com.jaquisoft.jaquisms.domain.model.SmsEvent
import com.jaquisoft.jaquisms.domain.model.SmsEventType
import com.jaquisoft.jaquisms.domain.model.SmsMessage
import com.jaquisoft.jaquisms.domain.model.SmsMessagePart
import com.jaquisoft.jaquisms.domain.model.SmsPartStatus
import com.jaquisoft.jaquisms.domain.model.SmsSource
import com.jaquisoft.jaquisms.domain.model.SmsStatus

data class AppSettings(
    val themeMode: ThemeMode,
    val language: AppLanguage,
    val apiBaseUrl: String,
    val onboardingCompleted: Boolean,
    val selectedSubscriptionId: Int?,
    val lastDiagnosticAt: Long?,
    val engineEnabled: Boolean,
    val dailySegmentLimit: Int,
    val monthlySegmentLimit: Int,
    val maxSegmentsPerMessage: Int,
    val confirmManualSend: Boolean,
    val historyRetentionDays: Int,
    val selectedCountryIso: String,
    val allowSpecialDestinations: Boolean,
    val lastRecoveryAt: Long?,
)

fun GatewaySettingsEntity.toDomain(defaultApiBaseUrl: String): AppSettings = AppSettings(
    themeMode = ThemeMode.fromStorage(themeMode),
    language = AppLanguage.fromStorage(language),
    apiBaseUrl = apiBaseUrl.ifBlank { defaultApiBaseUrl },
    onboardingCompleted = onboardingCompleted,
    selectedSubscriptionId = selectedSubscriptionId,
    lastDiagnosticAt = lastDiagnosticAt,
    engineEnabled = engineEnabled,
    dailySegmentLimit = dailySegmentLimit,
    monthlySegmentLimit = monthlySegmentLimit,
    maxSegmentsPerMessage = maxSegmentsPerMessage,
    confirmManualSend = confirmManualSend,
    historyRetentionDays = historyRetentionDays,
    selectedCountryIso = selectedCountryIso,
    allowSpecialDestinations = allowSpecialDestinations,
    lastRecoveryAt = lastRecoveryAt,
)

fun AppSettings.toEntity(): GatewaySettingsEntity = GatewaySettingsEntity(
    themeMode = themeMode.name,
    language = language.name,
    apiBaseUrl = apiBaseUrl,
    onboardingCompleted = onboardingCompleted,
    selectedSubscriptionId = selectedSubscriptionId,
    lastDiagnosticAt = lastDiagnosticAt,
    engineEnabled = engineEnabled,
    dailySegmentLimit = dailySegmentLimit,
    monthlySegmentLimit = monthlySegmentLimit,
    maxSegmentsPerMessage = maxSegmentsPerMessage,
    confirmManualSend = confirmManualSend,
    historyRetentionDays = historyRetentionDays,
    selectedCountryIso = selectedCountryIso,
    allowSpecialDestinations = allowSpecialDestinations,
    lastRecoveryAt = lastRecoveryAt,
)

fun defaultSettings(defaultApiBaseUrl: String): AppSettings = AppSettings(
    themeMode = ThemeMode.SYSTEM,
    language = AppLanguage.SYSTEM,
    apiBaseUrl = defaultApiBaseUrl,
    onboardingCompleted = false,
    selectedSubscriptionId = null,
    lastDiagnosticAt = null,
    engineEnabled = true,
    dailySegmentLimit = 100,
    monthlySegmentLimit = 1000,
    maxSegmentsPerMessage = 5,
    confirmManualSend = true,
    historyRetentionDays = 14,
    selectedCountryIso = "CO",
    allowSpecialDestinations = false,
    lastRecoveryAt = null,
)

fun SmsMessageEntity.toDomain(): SmsMessage = SmsMessage(
    id = id,
    externalReference = externalReference,
    idempotencyKey = idempotencyKey,
    source = SmsSource.fromStorage(source),
    phoneNumber = phoneNumber,
    message = message,
    subscriptionId = subscriptionId,
    encoding = if (encoding == SmsEncoding.UCS2.name) SmsEncoding.UCS2 else SmsEncoding.GSM7,
    segmentCount = segmentCount,
    characterCount = characterCount,
    status = SmsStatus.fromStorage(status),
    createdAt = createdAt,
    queuedAt = queuedAt,
    processingAt = processingAt,
    submittedAt = submittedAt,
    sentAt = sentAt,
    deliveredAt = deliveredAt,
    failedAt = failedAt,
    updatedAt = updatedAt,
    errorCode = SmsErrorCode.fromStorage(errorCode),
    errorMessage = errorMessage,
)

fun SmsMessagePartEntity.toDomain(): SmsMessagePart = SmsMessagePart(
    id = id,
    messageId = messageId,
    partIndex = partIndex,
    totalParts = totalParts,
    status = SmsPartStatus.fromStorage(status),
    submittedAt = submittedAt,
    sentAt = sentAt,
    deliveredAt = deliveredAt,
    errorCode = errorCode,
    updatedAt = updatedAt,
)

fun SmsEventEntity.toDomain(): SmsEvent = SmsEvent(
    id = id,
    messageId = messageId,
    partId = partId,
    type = runCatching { SmsEventType.valueOf(type) }.getOrDefault(SmsEventType.MESSAGE_IMPORTED),
    createdAt = createdAt,
    errorCode = errorCode,
    metadata = metadata,
)