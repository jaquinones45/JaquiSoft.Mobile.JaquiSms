package com.jaquisoft.jaquisms.domain.model

enum class ApiKeyEnvironment {
    LIVE,
    TEST;

    companion object {
        fun fromStorage(value: String?): ApiKeyEnvironment =
            if (value == TEST.name) TEST else LIVE
    }
}

enum class ApiKeyStatus {
    ACTIVE,
    PAUSED,
    REVOKED,
    EXPIRED;

    companion object {
        fun fromStorage(value: String?): ApiKeyStatus =
            entries.firstOrNull { it.name == value } ?: ACTIVE
    }
}

enum class DeviceAccessMode {
    ALL,
    SELECTED;

    companion object {
        fun fromStorage(value: String?): DeviceAccessMode =
            if (value == ALL.name) ALL else SELECTED
    }
}

object ApiKeyScopes {
    const val INTEGRATION_VALIDATE = "integration:validate"
    const val DEVICES_READ = "devices:read"
    const val DEVICES_STATUS = "devices:status"
    const val SMS_SEND = "sms:send"
    const val SMS_READ = "sms:read"
    const val SMS_CANCEL = "sms:cancel"
    const val USAGE_READ = "usage:read"

    val selectable = listOf(
        INTEGRATION_VALIDATE,
        DEVICES_READ,
        DEVICES_STATUS,
        SMS_SEND,
        SMS_READ,
        SMS_CANCEL,
        USAGE_READ,
    )

    val reserved = emptySet<String>()

    fun label(scope: String): String = when (scope) {
        INTEGRATION_VALIDATE -> "integration:validate"
        DEVICES_READ -> "devices:read"
        DEVICES_STATUS -> "devices:status"
        SMS_SEND -> "sms:send"
        SMS_READ -> "sms:read"
        SMS_CANCEL -> "sms:cancel"
        USAGE_READ -> "usage:read"
        else -> scope
    }
}

data class ApiKeyInfo(
    val id: String,
    val name: String,
    val description: String? = null,
    val environment: ApiKeyEnvironment,
    val status: ApiKeyStatus,
    val maskedKey: String,
    val scopes: List<String> = emptyList(),
    val deviceAccessMode: DeviceAccessMode = DeviceAccessMode.SELECTED,
    val allowedDeviceIds: List<String> = emptyList(),
    val allowedSimIds: List<String> = emptyList(),
    val allowedCountries: List<String> = emptyList(),
    val dailySegmentLimit: Int? = null,
    val monthlySegmentLimit: Int? = null,
    val requestsPerMinute: Int? = null,
    val allowedIpAddresses: List<String> = emptyList(),
    val createdAt: String? = null,
    val lastUsedAt: String? = null,
    val expiresAt: String? = null,
    val revokedAt: String? = null,
    val rotatedAt: String? = null,
    val logoUrl: String? = null,
) {
    val isMutable: Boolean get() = status == ApiKeyStatus.ACTIVE || status == ApiKeyStatus.PAUSED
}

data class IntegrationApplication(
    val id: String,
    val name: String,
    val environment: ApiKeyEnvironment,
    val status: ApiKeyStatus,
    val expiresAt: String? = null,
    val updatedAt: String? = null,
    val lastUsedAt: String? = null,
    val integrationConnectedAt: String? = null,
    val integrationLastUsedAt: String? = null,
    val jaquiLeadDetectedAt: String? = null,
    val logoUrl: String? = null,
)

/** Full secret returned only by create and rotate. Never persisted. */
data class IssuedApiKey(
    val apiKey: ApiKeyInfo,
    val value: String,
    val warning: String,
)
