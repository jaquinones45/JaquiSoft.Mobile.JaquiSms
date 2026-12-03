package com.jaquisoft.jaquisms.core.network

import retrofit2.http.GET

interface JaquiSmsApi {
    @GET("api/v1/health")
    suspend fun health(): HealthResponse

    @GET("api/v1/info")
    suspend fun info(): InfoResponse
}