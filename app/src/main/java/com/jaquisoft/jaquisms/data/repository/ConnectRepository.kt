package com.jaquisoft.jaquisms.data.repository

import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.apiCall
import com.jaquisoft.jaquisms.core.network.connect.AuthorizeConnectRequest
import com.jaquisoft.jaquisms.core.network.connect.ConnectApi
import com.jaquisoft.jaquisms.core.network.connect.ConnectConnectionDto
import com.jaquisoft.jaquisms.core.network.connect.ResolveConnectRequest
import com.jaquisoft.jaquisms.data.mapper.toDomain
import com.jaquisoft.jaquisms.domain.model.ConnectConnectionInfo
import com.jaquisoft.jaquisms.domain.model.ConnectRequestInfo
import com.jaquisoft.jaquisms.domain.model.ConnectResolvedRequest
import kotlinx.serialization.json.Json
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * JaquiSMS Connect: links JaquiLead with this account's device without the
 * user copying API keys or webhook secrets. The manual code / QR token is
 * supplied in memory by the caller and never persisted.
 */
@Singleton
class ConnectRepository @Inject constructor(
    private val provider: AuthApiProvider,
    private val json: Json,
) {
    suspend fun resolve(code: String? = null, token: String? = null): ApiResult<ConnectResolvedRequest> {
        val api = provider.connectApi()
        return when (val result = apiCall(json) {
            api.resolve(ResolveConnectRequest(code = code, token = token))
        }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun authorize(
        code: String? = null,
        token: String? = null,
        deviceId: String,
        simId: String? = null,
    ): ApiResult<ConnectRequestInfo> {
        val api = provider.connectApi()
        return when (val result = apiCall(json) {
            api.authorize(
                AuthorizeConnectRequest(
                    code = code,
                    token = token,
                    deviceId = deviceId,
                    simId = simId,
                ),
            )
        }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun getRequest(requestId: String): ApiResult<ConnectRequestInfo> {
        val api = provider.connectApi()
        return when (val result = apiCall(json) { api.getRequest(requestId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun cancelRequest(requestId: String): ApiResult<ConnectRequestInfo> {
        val api = provider.connectApi()
        return when (val result = apiCall(json) { api.cancelRequest(requestId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun listConnections(): ApiResult<List<ConnectConnectionInfo>> {
        val api = provider.connectApi()
        return when (val result = apiCall(json) { api.listConnections() }) {
            is ApiResult.Success -> ApiResult.Success(result.value.connections.map { it.toDomain() })
            is ApiResult.Failure -> result
        }
    }

    suspend fun getConnection(id: String): ApiResult<ConnectConnectionInfo> {
        val api = provider.connectApi()
        return when (val result = apiCall(json) { api.getConnection(id) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun pause(id: String): ApiResult<ConnectConnectionInfo> = connectionAction {
        it.pauseConnection(id)
    }

    suspend fun resume(id: String): ApiResult<ConnectConnectionInfo> = connectionAction {
        it.resumeConnection(id)
    }

    suspend fun revoke(id: String): ApiResult<ConnectConnectionInfo> = connectionAction {
        it.revokeConnection(id)
    }

    private suspend fun connectionAction(
        call: suspend (ConnectApi) -> Response<ConnectConnectionDto>,
    ): ApiResult<ConnectConnectionInfo> {
        val api = provider.connectApi()
        return when (val result = apiCall(json) { call(api) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }
}
