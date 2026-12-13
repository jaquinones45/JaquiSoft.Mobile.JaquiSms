package com.jaquisoft.jaquisms.data.repository

import com.jaquisoft.jaquisms.core.network.apilogs.ApiLogsApi
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.apiCall
import com.jaquisoft.jaquisms.domain.model.ApiLogPage
import com.jaquisoft.jaquisms.domain.model.ApiLogQuery
import com.jaquisoft.jaquisms.domain.model.ApiRequestLog
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApiLogsRepository @Inject constructor(
    private val provider: AuthApiProvider,
    private val json: Json,
) {
    suspend fun list(query: ApiLogQuery): ApiResult<ApiLogPage> {
        val api: ApiLogsApi = provider.apiLogsApi()
        return when (
            val result = apiCall(json) {
                api.list(
                    page = query.page,
                    limit = query.limit,
                    environment = query.environment,
                    statusCode = query.statusCode,
                    path = query.path?.takeIf { it.isNotBlank() },
                    apiKeyId = query.apiKeyId?.takeIf { it.isNotBlank() },
                )
            }
        ) {
            is ApiResult.Success -> ApiResult.Success(
                ApiLogPage(
                    items = result.value.items.map {
                        ApiRequestLog(
                            id = it.id,
                            apiKeyId = it.apiKeyId,
                            requestId = it.requestId,
                            method = it.method,
                            path = it.path,
                            statusCode = it.statusCode,
                            durationMs = it.durationMs,
                            errorCode = it.errorCode,
                            environment = it.environment,
                            createdAt = it.createdAt,
                        )
                    },
                    total = result.value.total,
                    page = result.value.page,
                    limit = result.value.limit,
                ),
            )
            is ApiResult.Failure -> result
        }
    }
}
