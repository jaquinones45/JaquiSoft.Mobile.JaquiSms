package com.jaquisoft.jaquisms.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class ApiRequestLog(
    val id: String,
    val apiKeyId: String? = null,
    val requestId: String,
    val method: String,
    val path: String,
    val statusCode: Int,
    val durationMs: Long = 0,
    val errorCode: String? = null,
    val environment: String? = null,
    val createdAt: String? = null,
)

data class ApiLogPage(
    val items: List<ApiRequestLog>,
    val total: Int,
    val page: Int,
    val limit: Int,
)

data class ApiLogQuery(
    val environment: String? = null,
    val statusCode: Int? = null,
    val path: String? = null,
    val apiKeyId: String? = null,
    val page: Int = 1,
    val limit: Int = 20,
)
