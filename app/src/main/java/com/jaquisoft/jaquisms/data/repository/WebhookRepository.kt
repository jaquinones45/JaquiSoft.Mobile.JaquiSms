package com.jaquisoft.jaquisms.data.repository

import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.apiCall
import com.jaquisoft.jaquisms.core.network.webhooks.CreateWebhookRequest
import com.jaquisoft.jaquisms.core.network.webhooks.TestWebhookRequest
import com.jaquisoft.jaquisms.core.network.webhooks.UpdateWebhookRequest
import com.jaquisoft.jaquisms.data.mapper.toDomain
import com.jaquisoft.jaquisms.domain.model.IssuedWebhookSecret
import com.jaquisoft.jaquisms.domain.model.WebhookDeliveryDetail
import com.jaquisoft.jaquisms.domain.model.WebhookDeliveryInfo
import com.jaquisoft.jaquisms.domain.model.WebhookInfo
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WebhookRepository @Inject constructor(
    private val provider: AuthApiProvider,
    private val json: Json,
) {
    suspend fun list(): ApiResult<List<WebhookInfo>> {
        val api = provider.webhookApi()
        return when (val result = apiCall(json) { api.list() }) {
            is ApiResult.Success -> ApiResult.Success(result.value.webhooks.map { it.toDomain() })
            is ApiResult.Failure -> result
        }
    }

    suspend fun detail(webhookId: String): ApiResult<WebhookInfo> {
        val api = provider.webhookApi()
        return when (val result = apiCall(json) { api.detail(webhookId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.webhook.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun create(request: CreateWebhookRequest): ApiResult<IssuedWebhookSecret> {
        val api = provider.webhookApi()
        return when (val result = apiCall(json) { api.create(request) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun update(webhookId: String, request: UpdateWebhookRequest): ApiResult<WebhookInfo> {
        val api = provider.webhookApi()
        return when (val result = apiCall(json) { api.update(webhookId, request) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.webhook.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun delete(webhookId: String): ApiResult<Unit> {
        val api = provider.webhookApi()
        return when (val result = apiCall(json) { api.delete(webhookId) }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Failure -> result
        }
    }

    suspend fun pause(webhookId: String): ApiResult<WebhookInfo> {
        val api = provider.webhookApi()
        return when (val result = apiCall(json) { api.pause(webhookId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.webhook.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun resume(webhookId: String): ApiResult<WebhookInfo> {
        val api = provider.webhookApi()
        return when (val result = apiCall(json) { api.resume(webhookId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.webhook.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun rotateSecret(webhookId: String): ApiResult<IssuedWebhookSecret> {
        val api = provider.webhookApi()
        return when (val result = apiCall(json) { api.rotateSecret(webhookId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun test(webhookId: String, message: String?): ApiResult<String> {
        val api = provider.webhookApi()
        return when (val result = apiCall(json) { api.test(webhookId, TestWebhookRequest(message)) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.eventId)
            is ApiResult.Failure -> result
        }
    }

    suspend fun deliveries(webhookId: String, page: Int = 1, limit: Int = 25): ApiResult<List<WebhookDeliveryInfo>> {
        val api = provider.webhookApi()
        return when (val result = apiCall(json) { api.deliveries(webhookId, page = page, limit = limit) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.items.map { it.toDomain() })
            is ApiResult.Failure -> result
        }
    }

    suspend fun deliveryDetail(deliveryId: String): ApiResult<WebhookDeliveryDetail> {
        val api = provider.webhookApi()
        return when (val result = apiCall(json) { api.delivery(deliveryId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun retryDelivery(deliveryId: String): ApiResult<Unit> {
        val api = provider.webhookApi()
        return when (val result = apiCall(json) { api.retry(deliveryId) }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Failure -> result
        }
    }
}