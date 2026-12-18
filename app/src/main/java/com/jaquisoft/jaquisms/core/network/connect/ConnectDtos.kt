package com.jaquisoft.jaquisms.core.network.connect

import kotlinx.serialization.Serializable

/**
 * JaquiSMS Connect (device link with JaquiLead). The backend never returns API
 * keys or webhook secrets to the mobile user view, so those fields are not
 * modeled here at all and can never reach the UI.
 */

@Serializable
data class ResolveConnectRequest(
    val code: String? = null,
    val token: String? = null,
)

@Serializable
data class AuthorizeConnectRequest(
    val code: String? = null,
    val token: String? = null,
    val deviceId: String,
    val simId: String? = null,
)

@Serializable
data class ConnectApplicationDto(
    val code: String = "JAQUILEAD",
    val name: String = "JaquiLead",
)

@Serializable
data class ConnectDeviceRefDto(
    val id: String = "",
    val name: String = "",
)

@Serializable
data class ConnectSimRefDto(
    val id: String = "",
    val name: String = "",
    val operator: String? = null,
)

/** Response of POST connect/resolve (PENDING_DEVICE view or already-authorized view). */
@Serializable
data class ConnectResolveResponse(
    val requestId: String,
    val status: String,
    val application: ConnectApplicationDto = ConnectApplicationDto(),
    val accountName: String? = null,
    val device: ConnectDeviceRefDto? = null,
    val sim: ConnectSimRefDto? = null,
    val approvalExpiresAt: String? = null,
    val requestedScopes: List<String> = emptyList(),
    val expiresAt: String? = null,
    val expiresIn: Long? = null,
)

/** Response of POST connect/authorize, GET connect/requests/{id} and cancel. */
@Serializable
data class ConnectRequestDto(
    val requestId: String,
    val status: String,
    val application: ConnectApplicationDto = ConnectApplicationDto(),
    val accountName: String? = null,
    val device: ConnectDeviceRefDto? = null,
    val sim: ConnectSimRefDto? = null,
    val expiresAt: String? = null,
    val approvalExpiresAt: String? = null,
    val authorizedAt: String? = null,
    val connectedAt: String? = null,
    val connectionId: String? = null,
    val failureCode: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class ConnectApiKeyRefDto(
    val id: String = "",
    val name: String? = null,
    val prefix: String? = null,
    val last4: String? = null,
)

/**
 * Managed webhook reference. The backend also returns the URL, but it is
 * intentionally not parsed: the app never displays webhook URLs or secrets.
 */
@Serializable
data class ConnectWebhookRefDto(
    val id: String = "",
    val name: String? = null,
)

@Serializable
data class ConnectConnectionDto(
    val id: String,
    val application: ConnectApplicationDto = ConnectApplicationDto(),
    val status: String = "UNKNOWN",
    val device: ConnectDeviceRefDto? = null,
    val sim: ConnectSimRefDto? = null,
    val apiKey: ConnectApiKeyRefDto? = null,
    val webhook: ConnectWebhookRefDto? = null,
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

@Serializable
data class ConnectConnectionsResponse(
    val connections: List<ConnectConnectionDto> = emptyList(),
)
