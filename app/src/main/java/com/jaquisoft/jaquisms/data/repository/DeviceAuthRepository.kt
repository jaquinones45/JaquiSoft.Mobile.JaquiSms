package com.jaquisoft.jaquisms.data.repository

import com.jaquisoft.jaquisms.core.deviceauth.DeviceSessionManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.apiCall
import com.jaquisoft.jaquisms.core.network.devices.DeviceCapabilitiesDto
import com.jaquisoft.jaquisms.core.network.devices.ReportSimsRequest
import com.jaquisoft.jaquisms.core.network.devices.SimReportRequest
import com.jaquisoft.jaquisms.data.mapper.toDomain
import com.jaquisoft.jaquisms.domain.model.DeviceCapabilities
import com.jaquisoft.jaquisms.domain.model.DeviceSim
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Device-authenticated self endpoints (Device access token). */
@Singleton
class DeviceAuthRepository @Inject constructor(
    private val provider: AuthApiProvider,
    private val deviceSession: DeviceSessionManager,
    private val json: Json,
) {
    suspend fun me(): ApiResult<DeviceDetailResult> {
        val api = provider.deviceSelfApi()
        return when (val result = apiCall(json) { api.me() }) {
            is ApiResult.Success -> ApiResult.Success(
                DeviceDetailResult(
                    device = result.value.device.toDomain(),
                    sims = result.value.sims.map { it.toDomain() },
                ),
            )

            is ApiResult.Failure -> result
        }
    }

    suspend fun reportCapabilities(
        capabilities: DeviceCapabilitiesDto,
    ): ApiResult<DeviceCapabilities> {
        val api = provider.deviceSelfApi()
        return when (val result = apiCall(json) { api.reportCapabilities(capabilities) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.capabilities.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun reportSims(sims: List<SimReportRequest>): ApiResult<List<DeviceSim>> {
        val api = provider.deviceSelfApi()
        return when (val result = apiCall(json) { api.reportSims(ReportSimsRequest(sims)) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.sims.map { it.toDomain() })
            is ApiResult.Failure -> result
        }
    }

    /** Best-effort remote session revocation followed by local credential wipe. */
    suspend fun logout() {
        val accountId = deviceSession.activeAccountId()
        runCatching { provider.deviceSelfApi().logout() }
        if (accountId != null) deviceSession.clear(accountId) else deviceSession.clearAll()
    }
}
