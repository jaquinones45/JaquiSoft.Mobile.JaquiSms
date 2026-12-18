package com.jaquisoft.jaquisms.domain.model

enum class ConnectRequestStatus {
    CREATED,
    PENDING_DEVICE,
    PENDING_APPROVAL,
    APPROVED,
    PROVISIONING,
    VERIFYING,
    CONNECTED,
    REJECTED,
    CANCELLED,
    EXPIRED,
    FAILED,
    UNKNOWN;

    val isPendingDevice: Boolean get() = this == PENDING_DEVICE
    val isConnected: Boolean get() = this == CONNECTED
    val isFailed: Boolean get() = this == REJECTED || this == CANCELLED || this == EXPIRED || this == FAILED
    val isWaiting: Boolean
        get() = this == PENDING_APPROVAL || this == APPROVED || this == PROVISIONING || this == VERIFYING

    companion object {
        fun fromApi(value: String?): ConnectRequestStatus =
            entries.firstOrNull { it.name == value } ?: UNKNOWN
    }
}

enum class ConnectConnectionStatus {
    PROVISIONING,
    VERIFYING,
    ACTIVE,
    DEGRADED,
    PAUSED,
    SUSPENDED,
    REVOKING,
    REVOKED,
    FAILED,
    UNKNOWN;

    val canPause: Boolean get() = this == ACTIVE || this == DEGRADED
    val canResume: Boolean get() = this == PAUSED
    val canRevoke: Boolean get() = this != REVOKED && this != REVOKING

    companion object {
        fun fromApi(value: String?): ConnectConnectionStatus =
            entries.firstOrNull { it.name == value } ?: UNKNOWN
    }
}

data class ConnectApplication(
    val code: String,
    val name: String,
)

data class ConnectDeviceRef(
    val id: String,
    val name: String,
)

data class ConnectSimRef(
    val id: String,
    val name: String,
    val operator: String? = null,
)

data class ConnectResolvedRequest(
    val requestId: String,
    val status: ConnectRequestStatus,
    val application: ConnectApplication,
    val accountName: String? = null,
    val device: ConnectDeviceRef? = null,
    val sim: ConnectSimRef? = null,
    val requestedScopes: List<String> = emptyList(),
    val expiresAt: String? = null,
    val expiresIn: Long? = null,
    val approvalExpiresAt: String? = null,
) {
    val isPendingDevice: Boolean get() = status.isPendingDevice
}

data class ConnectRequestInfo(
    val requestId: String,
    val status: ConnectRequestStatus,
    val application: ConnectApplication,
    val accountName: String? = null,
    val device: ConnectDeviceRef? = null,
    val sim: ConnectSimRef? = null,
    val expiresAt: String? = null,
    val approvalExpiresAt: String? = null,
    val authorizedAt: String? = null,
    val connectedAt: String? = null,
    val connectionId: String? = null,
    val failureCode: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

data class ConnectConnectionInfo(
    val id: String,
    val application: ConnectApplication,
    val status: ConnectConnectionStatus,
    val device: ConnectDeviceRef? = null,
    val sim: ConnectSimRef? = null,
    val managedAutomatically: Boolean = true,
    val credentialVersion: Int = 0,
    val connectedAt: String? = null,
    val lastVerifiedAt: String? = null,
    val pausedAt: String? = null,
    val suspendedAt: String? = null,
    val revokedAt: String? = null,
    val suspensionReason: String? = null,
    val lastError: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)
