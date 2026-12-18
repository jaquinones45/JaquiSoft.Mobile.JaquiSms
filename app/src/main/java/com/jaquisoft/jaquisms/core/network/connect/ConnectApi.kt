package com.jaquisoft.jaquisms.core.network.connect

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** User-authenticated JaquiSMS Connect endpoints (account context via X-Account-Id). */
interface ConnectApi {

    @POST("connect/resolve")
    suspend fun resolve(@Body body: ResolveConnectRequest): Response<ConnectResolveResponse>

    @POST("connect/authorize")
    suspend fun authorize(@Body body: AuthorizeConnectRequest): Response<ConnectRequestDto>

    @GET("connect/requests/{requestId}")
    suspend fun getRequest(@Path("requestId") requestId: String): Response<ConnectRequestDto>

    @POST("connect/requests/{requestId}/cancel")
    suspend fun cancelRequest(@Path("requestId") requestId: String): Response<ConnectRequestDto>

    @GET("connect/connections")
    suspend fun listConnections(): Response<ConnectConnectionsResponse>

    @GET("connect/connections/{connectionId}")
    suspend fun getConnection(@Path("connectionId") connectionId: String): Response<ConnectConnectionDto>

    @POST("connect/connections/{connectionId}/pause")
    suspend fun pauseConnection(@Path("connectionId") connectionId: String): Response<ConnectConnectionDto>

    @POST("connect/connections/{connectionId}/resume")
    suspend fun resumeConnection(@Path("connectionId") connectionId: String): Response<ConnectConnectionDto>

    @DELETE("connect/connections/{connectionId}")
    suspend fun revokeConnection(@Path("connectionId") connectionId: String): Response<ConnectConnectionDto>
}
