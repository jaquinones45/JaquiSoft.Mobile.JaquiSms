package com.jaquisoft.jaquisms.data.repository

import com.jaquisoft.jaquisms.core.auth.AuditEntry
import com.jaquisoft.jaquisms.core.network.apikeys.ApiKeyIssuedResponse
import com.jaquisoft.jaquisms.core.network.apikeys.CreateApiKeyRequest
import com.jaquisoft.jaquisms.core.network.apikeys.UpdateApiKeyRequest
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.apiCall
import com.jaquisoft.jaquisms.data.mapper.auditEntry
import com.jaquisoft.jaquisms.data.mapper.toDomain
import com.jaquisoft.jaquisms.domain.model.ApiKeyInfo
import com.jaquisoft.jaquisms.domain.model.ApiKeyEnvironment
import com.jaquisoft.jaquisms.domain.model.ApiKeyStatus
import com.jaquisoft.jaquisms.domain.model.IntegrationApplication
import com.jaquisoft.jaquisms.domain.model.IssuedApiKey
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApiKeyRepository @Inject constructor(
    private val provider: AuthApiProvider,
    private val json: Json,
) {
    suspend fun list(): ApiResult<List<ApiKeyInfo>> {
        val api = provider.apiKeyApi()
        return when (val result = apiCall(json) { api.list() }) {
            is ApiResult.Success -> ApiResult.Success(result.value.apiKeys.map { it.toDomain() })
            is ApiResult.Failure -> result
        }
    }

    suspend fun detail(apiKeyId: String): ApiResult<ApiKeyInfo> {
        val api = provider.apiKeyApi()
        return when (val result = apiCall(json) { api.detail(apiKeyId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.apiKey.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun applications(): ApiResult<List<IntegrationApplication>> {
        val api = provider.apiKeyApi()
        return when (val result = apiCall(json) { api.applications() }) {
            is ApiResult.Success -> ApiResult.Success(result.value.items.map {
                IntegrationApplication(
                    id = it.id,
                    name = it.name,
                    environment = ApiKeyEnvironment.fromStorage(it.environment),
                    status = ApiKeyStatus.fromStorage(it.status),
                    expiresAt = it.expiresAt,
                    updatedAt = it.updatedAt,
                    lastUsedAt = it.lastUsedAt,
                    integrationConnectedAt = it.integrationConnectedAt,
                    integrationLastUsedAt = it.integrationLastUsedAt,
                    jaquiLeadDetectedAt = it.jaquiLeadDetectedAt,
                    logoUrl = it.logoUrl,
                )
            })
            is ApiResult.Failure -> result
        }
    }

    suspend fun create(request: CreateApiKeyRequest): ApiResult<IssuedApiKey> {
        val api = provider.apiKeyApi()
        return when (val result = apiCall(json) { api.create(request) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toIssued())
            is ApiResult.Failure -> result
        }
    }

    suspend fun update(apiKeyId: String, request: UpdateApiKeyRequest): ApiResult<ApiKeyInfo> {
        val api = provider.apiKeyApi()
        return when (val result = apiCall(json) { api.update(apiKeyId, request) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.apiKey.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun pause(apiKeyId: String): ApiResult<ApiKeyInfo> {
        val api = provider.apiKeyApi()
        return when (val result = apiCall(json) { api.pause(apiKeyId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.apiKey.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun resume(apiKeyId: String): ApiResult<ApiKeyInfo> {
        val api = provider.apiKeyApi()
        return when (val result = apiCall(json) { api.resume(apiKeyId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.apiKey.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun rotate(apiKeyId: String): ApiResult<IssuedApiKey> {
        val api = provider.apiKeyApi()
        return when (val result = apiCall(json) { api.rotate(apiKeyId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toIssued())
            is ApiResult.Failure -> result
        }
    }

    suspend fun revoke(apiKeyId: String): ApiResult<Unit> {
        val api = provider.apiKeyApi()
        return when (val result = apiCall(json) { api.revoke(apiKeyId) }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Failure -> result
        }
    }

    suspend fun activity(apiKeyId: String): ApiResult<List<AuditEntry>> {
        val api = provider.apiKeyApi()
        return when (val result = apiCall(json) { api.activity(apiKeyId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.items.map(::auditEntry))
            is ApiResult.Failure -> result
        }
    }

    private fun ApiKeyIssuedResponse.toIssued() = IssuedApiKey(
        apiKey = apiKey.toDomain(),
        value = apiKeyValue,
        warning = warning,
    )
}
