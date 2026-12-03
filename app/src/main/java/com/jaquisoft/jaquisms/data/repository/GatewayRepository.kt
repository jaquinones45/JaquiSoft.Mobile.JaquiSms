package com.jaquisoft.jaquisms.data.repository

import com.jaquisoft.jaquisms.core.database.dao.GatewayCommandDao
import com.jaquisoft.jaquisms.core.database.dao.GatewayConfigurationDao
import com.jaquisoft.jaquisms.core.database.dao.GatewayConnectionEventDao
import com.jaquisoft.jaquisms.core.database.dao.GatewayDiagnosticDao
import com.jaquisoft.jaquisms.core.database.dao.GatewayRuntimeStateDao
import com.jaquisoft.jaquisms.core.database.entity.GatewayCommandEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayConfigurationEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayConnectionEventEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayDiagnosticEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayRuntimeStateEntity
import com.jaquisoft.jaquisms.core.gateway.DeviceGatewayStatusDto
import com.jaquisoft.jaquisms.core.gateway.DisconnectResponse
import com.jaquisoft.jaquisms.core.gateway.GatewayConfigurationDto
import com.jaquisoft.jaquisms.core.gateway.ReportDiagnosticsRequest
import com.jaquisoft.jaquisms.core.gateway.RestHeartbeatRequest
import com.jaquisoft.jaquisms.core.gateway.RestHeartbeatResponse
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.apiCall
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persistence and HTTPS access for the gateway. Tokens never pass through this
 * repository: only configuration, states, command metadata and history.
 */
@Singleton
class GatewayRepository @Inject constructor(
    private val runtimeStateDao: GatewayRuntimeStateDao,
    private val configurationDao: GatewayConfigurationDao,
    private val eventDao: GatewayConnectionEventDao,
    private val commandDao: GatewayCommandDao,
    private val diagnosticDao: GatewayDiagnosticDao,
    private val provider: AuthApiProvider,
    private val json: Json,
) {
    fun observeState(): Flow<GatewayRuntimeStateEntity?> = runtimeStateDao.observe()

    suspend fun state(): GatewayRuntimeStateEntity? = runtimeStateDao.get()

    suspend fun saveState(entity: GatewayRuntimeStateEntity) = runtimeStateDao.upsert(entity)

    fun observeConfiguration(): Flow<GatewayConfigurationEntity?> = configurationDao.observe()

    suspend fun configuration(): GatewayConfigurationEntity? = configurationDao.get()

    suspend fun saveConfiguration(dto: GatewayConfigurationDto) {
        configurationDao.upsert(
            GatewayConfigurationEntity(
                version = dto.version,
                gatewayEnabled = dto.gatewayEnabled,
                heartbeatIntervalSeconds = dto.heartbeatIntervalSeconds.coerceIn(5, 300),
                heartbeatTimeoutSeconds = dto.heartbeatTimeoutSeconds.coerceIn(15, 900),
                allowedSimIds = dto.allowedSimIds.joinToString(","),
                defaultSimId = dto.defaultSimId,
                remoteSmsAvailable = dto.remoteSmsAvailable,
                updatedAt = dto.updatedAt,
            ),
        )
    }

    fun observeEvents(limit: Int = 50): Flow<List<GatewayConnectionEventEntity>> =
        eventDao.observeRecent(limit)

    suspend fun recordEvent(type: String, at: Long, detail: String? = null) {
        eventDao.insert(GatewayConnectionEventEntity(type = type, at = at, detail = detail))
    }

    fun observeCommands(limit: Int = 30): Flow<List<GatewayCommandEntity>> =
        commandDao.observeRecent(limit)

    suspend fun saveCommand(entity: GatewayCommandEntity) = commandDao.upsert(entity)

    fun observeDiagnostics(): Flow<GatewayDiagnosticEntity?> = diagnosticDao.observe()

    suspend fun saveDiagnostics(request: ReportDiagnosticsRequest) {
        diagnosticDao.upsert(
            GatewayDiagnosticEntity(
                payload = json.encodeToString(ReportDiagnosticsRequest.serializer(), request),
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun fetchConfiguration(): ApiResult<GatewayConfigurationDto> {
        val api = provider.deviceSelfApi()
        return when (val result = apiCall(json) { api.gatewayConfig() }) {
            is ApiResult.Success -> ApiResult.Success(result.value.configuration)
            is ApiResult.Failure -> result
        }
    }

    suspend fun fetchStatus(): ApiResult<DeviceGatewayStatusDto> {
        val api = provider.deviceSelfApi()
        return apiCall(json) { api.gatewayStatus() }
    }

    suspend fun heartbeat(body: RestHeartbeatRequest): ApiResult<RestHeartbeatResponse> {
        val api = provider.deviceSelfApi()
        return apiCall(json) { api.gatewayHeartbeat(body) }
    }

    suspend fun reportDiagnostics(request: ReportDiagnosticsRequest): ApiResult<Unit> {
        val api = provider.deviceSelfApi()
        saveDiagnostics(request)
        return apiCall(json) { api.reportDiagnostics(request) }
    }

    suspend fun requestDisconnect(): ApiResult<DisconnectResponse> {
        val api = provider.deviceSelfApi()
        return apiCall(json) { api.disconnectGateway() }
    }

    suspend fun purgeHistory(cutoffMillis: Long) {
        eventDao.deleteOlderThan(cutoffMillis)
        commandDao.deleteOlderThan(cutoffMillis)
    }
}
