package com.jaquisoft.jaquisms.data.repository

import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.apiCall
import com.jaquisoft.jaquisms.core.network.devices.DeviceConnectionDto
import com.jaquisoft.jaquisms.core.network.devices.DeviceCredentialsResponse
import com.jaquisoft.jaquisms.core.network.devices.RegisterDeviceRequest
import com.jaquisoft.jaquisms.core.network.devices.RegisterDeviceResponse
import com.jaquisoft.jaquisms.core.network.devices.UpdateDeviceRequest
import com.jaquisoft.jaquisms.core.network.devices.UpdateDeviceSettingsRequest
import com.jaquisoft.jaquisms.data.mapper.toDomain
import com.jaquisoft.jaquisms.domain.model.DeviceCapabilities
import com.jaquisoft.jaquisms.domain.model.DeviceDetail
import com.jaquisoft.jaquisms.domain.model.DeviceSim
import com.jaquisoft.jaquisms.domain.model.DeviceStatusInfo
import com.jaquisoft.jaquisms.domain.model.DeviceSummary
import com.jaquisoft.jaquisms.domain.model.IssuedCredentials
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

data class DeviceDetailResult(
    val device: DeviceDetail,
    val sims: List<DeviceSim>,
)

data class RegisteredDeviceResult(
    val device: DeviceDetail,
    val credentialsIssued: Boolean,
    val credentials: IssuedCredentials?,
    val message: String?,
)

data class CredentialsResult(
    val credentialsIssued: Boolean,
    val credentials: IssuedCredentials?,
    val reason: String?,
)

/** User-authenticated device administration for the active account. */
@Singleton
class DeviceRepository @Inject constructor(
    private val provider: AuthApiProvider,
    private val json: Json,
) {
    suspend fun register(request: RegisterDeviceRequest): ApiResult<RegisteredDeviceResult> {
        val api = provider.deviceApi()
        return when (val result = apiCall(json) { api.register(request) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toRegistered())
            is ApiResult.Failure -> result
        }
    }

    suspend fun list(): ApiResult<List<DeviceSummary>> {
        val api = provider.deviceApi()
        return when (val result = apiCall(json) { api.list(limit = 100) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.items.map { it.toDomain() })
            is ApiResult.Failure -> result
        }
    }

    suspend fun detail(deviceId: String): ApiResult<DeviceDetailResult> {
        val api = provider.deviceApi()
        return when (val result = apiCall(json) { api.detail(deviceId) }) {
            is ApiResult.Success -> ApiResult.Success(
                DeviceDetailResult(
                    device = result.value.device.toDomain(),
                    sims = result.value.sims.map { it.toDomain() },
                ),
            )

            is ApiResult.Failure -> result
        }
    }

    suspend fun update(
        deviceId: String,
        name: String? = null,
        description: String? = null,
    ): ApiResult<DeviceDetail> {
        val api = provider.deviceApi()
        return when (val result = apiCall(json) {
            api.update(deviceId, UpdateDeviceRequest(name?.trim(), description?.trim()))
        }) {
            is ApiResult.Success -> ApiResult.Success(result.value.device.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun pause(deviceId: String): ApiResult<DeviceDetail> =
        deviceAction(deviceId, pause = true)

    suspend fun resume(deviceId: String): ApiResult<DeviceDetail> =
        deviceAction(deviceId, pause = false)

    private suspend fun deviceAction(deviceId: String, pause: Boolean): ApiResult<DeviceDetail> {
        val api = provider.deviceApi()
        val result = apiCall(json) {
            if (pause) api.pause(deviceId) else api.resume(deviceId)
        }
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(result.value.device.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun revoke(deviceId: String): ApiResult<DeviceDetail> {
        val api = provider.deviceApi()
        return when (val result = apiCall(json) { api.revoke(deviceId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.device.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun delete(deviceId: String): ApiResult<Unit> {
        val api = provider.deviceApi()
        return when (val result = apiCall(json) { api.delete(deviceId) }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Failure -> result
        }
    }

    suspend fun revokeSessions(deviceId: String): ApiResult<Int> {
        val api = provider.deviceApi()
        return when (val result = apiCall(json) { api.revokeSessions(deviceId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.revoked)
            is ApiResult.Failure -> result
        }
    }

    suspend fun recoverCredentials(deviceId: String): ApiResult<CredentialsResult> {
        val api = provider.deviceApi()
        return when (val result = apiCall(json) { api.recoverCredentials(deviceId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toCredentialsResult())
            is ApiResult.Failure -> result
        }
    }

    suspend fun status(deviceId: String): ApiResult<DeviceStatusInfo> {
        val api = provider.deviceApi()
        return when (val result = apiCall(json) { api.status(deviceId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun connection(deviceId: String): ApiResult<DeviceConnectionDto> {
        val api = provider.deviceApi()
        return apiCall(json) { api.connection(deviceId) }
    }

    suspend fun capabilities(deviceId: String): ApiResult<DeviceCapabilities> {        val api = provider.deviceApi()
        return when (val result = apiCall(json) { api.capabilities(deviceId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun sims(deviceId: String): ApiResult<List<DeviceSim>> {
        val api = provider.deviceApi()
        return when (val result = apiCall(json) { api.sims(deviceId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.sims.map { it.toDomain() })
            is ApiResult.Failure -> result
        }
    }

    suspend fun updateSettings(
        deviceId: String,
        gatewayEnabled: Boolean? = null,
        defaultSimId: String? = null,
        monthlySegmentLimit: Int? = null,
        dailySegmentLimit: Int? = null,
        maxSegmentsPerMessage: Int? = null,
        allowInternationalSms: Boolean? = null,
        allowedCountries: List<String>? = null,
    ): ApiResult<DeviceDetail> {
        val api = provider.deviceApi()
        val body = UpdateDeviceSettingsRequest(
            gatewayEnabled = gatewayEnabled,
            defaultSimId = defaultSimId,
            dailySegmentLimit = dailySegmentLimit,
            monthlySegmentLimit = monthlySegmentLimit,
            maxSegmentsPerMessage = maxSegmentsPerMessage,
            allowInternationalSms = allowInternationalSms,
            allowedCountries = allowedCountries,
        )
        return when (val result = apiCall(json) { api.updateSettings(deviceId, body) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.device.toDomain())
            is ApiResult.Failure -> result
        }
    }

    private fun RegisterDeviceResponse.toRegistered() = RegisteredDeviceResult(
        device = device.toDomain(),
        credentialsIssued = credentialsIssued,
        credentials = toIssued(device.id, accessToken, refreshToken, expiresIn, sessionId),
        message = message,
    )

    private fun DeviceCredentialsResponse.toCredentialsResult() = CredentialsResult(
        credentialsIssued = credentialsIssued,
        credentials = toIssued(deviceId, accessToken, refreshToken, expiresIn, sessionId),
        reason = reason,
    )

    private fun toIssued(
        deviceId: String?,
        accessToken: String?,
        refreshToken: String?,
        expiresIn: Long?,
        sessionId: String?,
    ): IssuedCredentials? {
        if (accessToken.isNullOrBlank() || refreshToken.isNullOrBlank() || deviceId.isNullOrBlank()) {
            return null
        }
        return IssuedCredentials(
            deviceId = deviceId,
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresIn = expiresIn ?: 900,
            sessionId = sessionId,
        )
    }
}
