package com.jaquisoft.jaquisms.core.network.dashboard

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** User-authenticated administration and usage endpoints (account via X-Account-Id). */
interface DashboardApi {

    @GET("dashboard/summary")
    suspend fun summary(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("deviceId") deviceId: String? = null,
        @Query("apiKeyId") apiKeyId: String? = null,
        @Query("todayFrom") todayFrom: String? = null,
    ): Response<DashboardSummaryDto>

    @GET("dashboard/activity")
    suspend fun activity(@Query("limit") limit: Int = 10): Response<ActivityResponseDto>

    @GET("dashboard/devices")
    suspend fun devices(): Response<DashboardDevicesResponseDto>

    @GET("dashboard/features")
    suspend fun features(): Response<FeatureFlagsDto>

    @GET("dashboard/messages")
    suspend fun messages(
        @Query("status") status: String? = null,
        @Query("deviceId") deviceId: String? = null,
        @Query("apiKeyId") apiKeyId: String? = null,
        @Query("simId") simId: String? = null,
        @Query("search") search: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("limit") limit: Int = 20,
        @Query("cursor") cursor: String? = null,
    ): Response<ServerMessagesResponseDto>

    @GET("dashboard/messages/{messageId}")
    suspend fun message(@Path("messageId") messageId: String): Response<ServerMessageDto>

    @GET("dashboard/messages/{messageId}/events")
    suspend fun messageEvents(@Path("messageId") messageId: String): Response<MessageEventsResponseDto>

    @POST("dashboard/messages/{messageId}/cancel")
    suspend fun cancelMessage(
        @Path("messageId") messageId: String,
        @Body body: CancelServerMessageRequest,
    ): Response<ServerMessageDto>

    @GET("usage/summary")
    suspend fun usageSummary(
        @Query("period") period: String = "day",
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("deviceId") deviceId: String? = null,
        @Query("apiKeyId") apiKeyId: String? = null,
    ): Response<UsageSummaryDto>

    @GET("usage/timeseries")
    suspend fun usageTimeseries(
        @Query("granularity") granularity: String = "day",
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("refresh") refresh: String? = null,
    ): Response<UsageTimeseriesDto>

    @GET("usage/by-device")
    suspend fun usageByDevice(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
    ): Response<UsageBreakdownDto>

    @GET("usage/by-sim")
    suspend fun usageBySim(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
    ): Response<UsageBreakdownDto>

    @GET("usage/by-api-key")
    suspend fun usageByApiKey(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
    ): Response<UsageBreakdownDto>

    @GET("sms/recipients/consents")
    suspend fun consents(): Response<ConsentsResponseDto>

    @POST("sms/recipients/consents")
    suspend fun registerConsent(@Body body: CreateConsentRequest): Response<ConsentItemDto>

    @POST("sms/recipients/consents/revoke")
    suspend fun revokeConsent(@Body body: PhoneOnlyRequest): Response<Map<String, Boolean>>

    @GET("sms/recipients/suppressions")
    suspend fun suppressions(): Response<SuppressionsResponseDto>

    @POST("sms/recipients/suppressions")
    suspend fun suppress(@Body body: CreateSuppressionRequest): Response<Map<String, String>>

    @POST("sms/recipients/suppressions/remove")
    suspend fun unsuppress(@Body body: PhoneOnlyRequest): Response<Map<String, Boolean>>
}
