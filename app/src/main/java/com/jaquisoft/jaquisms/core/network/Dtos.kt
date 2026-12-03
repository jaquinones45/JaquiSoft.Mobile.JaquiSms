package com.jaquisoft.jaquisms.core.network

import kotlinx.serialization.Serializable

@Serializable
data class HealthCheckDto(
    val status: String,
    val detail: String? = null,
)

@Serializable
data class HealthResponse(
    val status: String,
    val timestamp: String? = null,
    val uptimeSeconds: Long? = null,
    val checks: Map<String, HealthCheckDto> = emptyMap(),
)

@Serializable
data class InfoResponse(
    val name: String,
    val version: String,
    val status: String,
)

data class ApiConnectivity(
    val reachable: Boolean,
    val status: String?,
    val version: String?,
    val error: String?,
)