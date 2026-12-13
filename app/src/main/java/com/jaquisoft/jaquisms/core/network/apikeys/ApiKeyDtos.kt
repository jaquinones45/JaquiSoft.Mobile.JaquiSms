package com.jaquisoft.jaquisms.core.network.apikeys

import com.jaquisoft.jaquisms.core.network.auth.AuditEntryDto
import kotlinx.serialization.Serializable

@Serializable
data class ApiKeyDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val environment: String = "LIVE",
    val status: String = "ACTIVE",
    val maskedKey: String = "",
    val scopes: List<String> = emptyList(),
    val deviceAccessMode: String = "SELECTED",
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
)

@Serializable
data class IntegrationApplicationDto(
    val id: String,
    val name: String,
    val environment: String,
    val status: String,
    val expiresAt: String? = null,
    val updatedAt: String? = null,
    val lastUsedAt: String? = null,
    val integrationConnectedAt: String? = null,
    val integrationLastUsedAt: String? = null,
    val jaquiLeadDetectedAt: String? = null,
    val logoUrl: String? = null,
)

@Serializable
data class IntegrationApplicationsResponse(val items: List<IntegrationApplicationDto>)

@Serializable
data class ApiKeysResponse(val apiKeys: List<ApiKeyDto> = emptyList())

@Serializable
data class ApiKeyEnvelope(val apiKey: ApiKeyDto)

@Serializable
data class ApiKeyIssuedResponse(
    val apiKey: ApiKeyDto,
    val apiKeyValue: String,
    val warning: String = "",
)

@Serializable
data class ApiKeyRevokedResponse(val revoked: Boolean = false)

@Serializable
data class ApiKeyActivityResponse(
    val apiKey: ApiKeyDto,
    val items: List<AuditEntryDto> = emptyList(),
)

@Serializable
data class CreateApiKeyRequest(
    val name: String,
    val description: String? = null,
    val environment: String,
    val scopes: List<String>,
    val deviceAccessMode: String = "SELECTED",
    val allowedDeviceIds: List<String> = emptyList(),
    val allowedSimIds: List<String> = emptyList(),
    val allowedCountries: List<String> = emptyList(),
    val dailySegmentLimit: Int? = null,
    val monthlySegmentLimit: Int? = null,
    val requestsPerMinute: Int? = null,
    val allowedIpAddresses: List<String> = emptyList(),
    val expiresAt: String? = null,
)

@Serializable
data class UpdateApiKeyRequest(
    val name: String? = null,
    val description: String? = null,
    val scopes: List<String>? = null,
    val deviceAccessMode: String? = null,
    val allowedDeviceIds: List<String>? = null,
    val allowedSimIds: List<String>? = null,
    val allowedCountries: List<String>? = null,
    val dailySegmentLimit: Int? = null,
    val monthlySegmentLimit: Int? = null,
    val requestsPerMinute: Int? = null,
    val allowedIpAddresses: List<String>? = null,
    val expiresAt: String? = null,
    val logoUrl: String? = null,
)
