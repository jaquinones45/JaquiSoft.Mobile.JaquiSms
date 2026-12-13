package com.jaquisoft.jaquisms.core.network.apikeys

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

/** User-authenticated API Key administration (account context via X-Account-Id). */
interface ApiKeyApi {

    @GET("api-keys")
    suspend fun list(): Response<ApiKeysResponse>

    @GET("api-keys/applications")
    suspend fun applications(): Response<IntegrationApplicationsResponse>

    @GET("api-keys/{apiKeyId}")
    suspend fun detail(@Path("apiKeyId") apiKeyId: String): Response<ApiKeyEnvelope>

    @POST("api-keys")
    suspend fun create(@Body body: CreateApiKeyRequest): Response<ApiKeyIssuedResponse>

    @PATCH("api-keys/{apiKeyId}")
    suspend fun update(
        @Path("apiKeyId") apiKeyId: String,
        @Body body: UpdateApiKeyRequest,
    ): Response<ApiKeyEnvelope>

    @POST("api-keys/{apiKeyId}/pause")
    suspend fun pause(@Path("apiKeyId") apiKeyId: String): Response<ApiKeyEnvelope>

    @POST("api-keys/{apiKeyId}/resume")
    suspend fun resume(@Path("apiKeyId") apiKeyId: String): Response<ApiKeyEnvelope>

    @POST("api-keys/{apiKeyId}/rotate")
    suspend fun rotate(@Path("apiKeyId") apiKeyId: String): Response<ApiKeyIssuedResponse>

    @DELETE("api-keys/{apiKeyId}")
    suspend fun revoke(@Path("apiKeyId") apiKeyId: String): Response<ApiKeyRevokedResponse>

    @GET("api-keys/{apiKeyId}/activity")
    suspend fun activity(@Path("apiKeyId") apiKeyId: String): Response<ApiKeyActivityResponse>
}
