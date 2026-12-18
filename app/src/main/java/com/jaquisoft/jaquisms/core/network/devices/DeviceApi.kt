package com.jaquisoft.jaquisms.core.network.devices

import com.jaquisoft.jaquisms.core.gateway.DeviceGatewayStatusDto
import com.jaquisoft.jaquisms.core.gateway.DisconnectResponse
import com.jaquisoft.jaquisms.core.gateway.GatewayConfigurationEnvelope
import com.jaquisoft.jaquisms.core.gateway.ReportDiagnosticsRequest
import com.jaquisoft.jaquisms.core.gateway.RestHeartbeatRequest
import com.jaquisoft.jaquisms.core.gateway.RestHeartbeatResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** User-authenticated device administration (account context via X-Account-Id). */
interface DeviceApi {

    @POST("devices/register")
    suspend fun register(@Body body: RegisterDeviceRequest): Response<RegisterDeviceResponse>

    @GET("devices")
    suspend fun list(
        @Query("status") status: String? = null,
        @Query("search") search: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50,
    ): Response<DevicesResponse>

    @GET("devices/{deviceId}")
    suspend fun detail(@Path("deviceId") deviceId: String): Response<DeviceDetailResponse>

    @PATCH("devices/{deviceId}")
    suspend fun update(
        @Path("deviceId") deviceId: String,
        @Body body: UpdateDeviceRequest,
    ): Response<DeviceEnvelope>

    @DELETE("devices/{deviceId}")
    suspend fun delete(@Path("deviceId") deviceId: String): Response<DeleteDeviceResponse>

    @POST("devices/{deviceId}/pause")
    suspend fun pause(@Path("deviceId") deviceId: String): Response<DeviceEnvelope>

    @POST("devices/{deviceId}/resume")
    suspend fun resume(@Path("deviceId") deviceId: String): Response<DeviceEnvelope>

    @POST("devices/{deviceId}/revoke")
    suspend fun revoke(@Path("deviceId") deviceId: String): Response<DeviceEnvelope>

    @POST("devices/{deviceId}/revoke-sessions")
    suspend fun revokeSessions(@Path("deviceId") deviceId: String): Response<RevokedSessionsResponse>

    @POST("devices/{deviceId}/credentials")
    suspend fun recoverCredentials(@Path("deviceId") deviceId: String): Response<DeviceCredentialsResponse>

    @GET("devices/{deviceId}/status")
    suspend fun status(@Path("deviceId") deviceId: String): Response<DeviceStatusResponse>

    @GET("devices/{deviceId}/connection")
    suspend fun connection(@Path("deviceId") deviceId: String): Response<DeviceConnectionDto>

    @GET("devices/{deviceId}/capabilities")
    suspend fun capabilities(@Path("deviceId") deviceId: String): Response<DeviceCapabilitiesDto>

    @GET("devices/{deviceId}/sims")
    suspend fun sims(@Path("deviceId") deviceId: String): Response<SimsResponse>

    @PATCH("devices/{deviceId}/settings")
    suspend fun updateSettings(
        @Path("deviceId") deviceId: String,
        @Body body: UpdateDeviceSettingsRequest,
    ): Response<DeviceEnvelope>

    @POST("devices/{deviceId}/sms/test")
    suspend fun testSms(
        @Path("deviceId") deviceId: String,
        @Body body: TestSmsRequest,
    ): Response<TestSmsResponse>
}

/** Device-authenticated endpoints. The Device access token replaces the user token. */
interface DeviceSelfApi {

    @POST("device-auth/refresh")
    suspend fun refresh(@Body body: DeviceRefreshRequest): Response<DeviceAuthTokensDto>

    @POST("device-auth/logout")
    suspend fun logout(): Response<LoggedOutDto>

    @GET("device/me")
    suspend fun me(): Response<DeviceMeResponse>

    @PATCH("device/me/capabilities")
    suspend fun reportCapabilities(@Body body: DeviceCapabilitiesDto): Response<DeviceCapabilitiesEnvelope>

    @PUT("device/me/sims")
    suspend fun reportSims(@Body body: ReportSimsRequest): Response<SimsResponse>

    @GET("device/me/config")
    suspend fun gatewayConfig(): Response<GatewayConfigurationEnvelope>

    @GET("device/me/status")
    suspend fun gatewayStatus(): Response<DeviceGatewayStatusDto>

    @POST("device/me/heartbeat")
    suspend fun gatewayHeartbeat(@Body body: RestHeartbeatRequest): Response<RestHeartbeatResponse>

    @POST("device/me/diagnostics")
    suspend fun reportDiagnostics(@Body body: ReportDiagnosticsRequest): Response<Unit>

    @POST("device/me/disconnect")
    suspend fun disconnectGateway(): Response<DisconnectResponse>
}

@kotlinx.serialization.Serializable
data class LoggedOutDto(val loggedOut: Boolean = true)
