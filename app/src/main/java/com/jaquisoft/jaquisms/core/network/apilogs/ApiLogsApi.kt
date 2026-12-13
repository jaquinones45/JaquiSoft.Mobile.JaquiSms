package com.jaquisoft.jaquisms.core.network.apilogs

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

@Serializable
data class ApiLogDto(
    val id: String,
    @SerialName("apiKeyId") val apiKeyId: String? = null,
    val requestId: String = "",
    val method: String = "",
    val path: String = "",
    val statusCode: Int = 0,
    val durationMs: Long = 0,
    val errorCode: String? = null,
    val environment: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class ApiLogsResponseDto(
    val items: List<ApiLogDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val limit: Int = 20,
)

/** User-authenticated reads of sanitized external request logs. */
interface ApiLogsApi {
    @GET("api-logs")
    suspend fun list(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
        @Query("environment") environment: String? = null,
        @Query("statusCode") statusCode: Int? = null,
        @Query("path") path: String? = null,
        @Query("apiKeyId") apiKeyId: String? = null,
    ): Response<ApiLogsResponseDto>
}
