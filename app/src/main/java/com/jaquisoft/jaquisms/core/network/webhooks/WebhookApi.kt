package com.jaquisoft.jaquisms.core.network.webhooks

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** User-authenticated webhook administration (account context via X-Account-Id). */
interface WebhookApi {

    @GET("webhooks")
    suspend fun list(): Response<WebhooksResponse>

    @POST("webhooks")
    suspend fun create(@Body body: CreateWebhookRequest): Response<WebhookIssuedResponse>

    @GET("webhooks/{webhookId}")
    suspend fun detail(@Path("webhookId") webhookId: String): Response<WebhookEnvelope>

    @PATCH("webhooks/{webhookId}")
    suspend fun update(
        @Path("webhookId") webhookId: String,
        @Body body: UpdateWebhookRequest,
    ): Response<WebhookEnvelope>

    @DELETE("webhooks/{webhookId}")
    suspend fun delete(@Path("webhookId") webhookId: String): Response<WebhookDeletedResponse>

    @POST("webhooks/{webhookId}/pause")
    suspend fun pause(@Path("webhookId") webhookId: String): Response<WebhookEnvelope>

    @POST("webhooks/{webhookId}/resume")
    suspend fun resume(@Path("webhookId") webhookId: String): Response<WebhookEnvelope>

    @POST("webhooks/{webhookId}/rotate-secret")
    suspend fun rotateSecret(@Path("webhookId") webhookId: String): Response<WebhookIssuedResponse>

    @POST("webhooks/{webhookId}/test")
    suspend fun test(
        @Path("webhookId") webhookId: String,
        @Body body: TestWebhookRequest,
    ): Response<TestWebhookResponse>

    @GET("webhooks/{webhookId}/deliveries")
    suspend fun deliveries(
        @Path("webhookId") webhookId: String,
        @Query("status") status: String? = null,
        @Query("eventType") eventType: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 25,
    ): Response<WebhookDeliveriesResponse>

    @GET("webhooks/deliveries/{deliveryId}")
    suspend fun delivery(@Path("deliveryId") deliveryId: String): Response<WebhookDeliveryDetailResponse>

    @GET("webhooks/deliveries/{deliveryId}/attempts")
    suspend fun attempts(@Path("deliveryId") deliveryId: String): Response<WebhookAttemptsResponse>

    @POST("webhooks/deliveries/{deliveryId}/retry")
    suspend fun retry(@Path("deliveryId") deliveryId: String): Response<WebhookRetriedResponse>
}