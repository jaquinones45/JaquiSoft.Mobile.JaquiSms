package com.jaquisoft.jaquisms.core.network.auth

import com.jaquisoft.jaquisms.core.deviceauth.DeviceTokenAuthenticator
import com.jaquisoft.jaquisms.core.network.apikeys.ApiKeyApi
import com.jaquisoft.jaquisms.core.network.apilogs.ApiLogsApi
import com.jaquisoft.jaquisms.core.network.connect.ConnectApi
import com.jaquisoft.jaquisms.core.network.dashboard.DashboardApi
import com.jaquisoft.jaquisms.core.network.deviceauth.DeviceAuthInterceptor
import com.jaquisoft.jaquisms.core.network.devices.DeviceApi
import com.jaquisoft.jaquisms.core.network.devices.DeviceSelfApi
import com.jaquisoft.jaquisms.core.network.devices.RemoteSmsApi
import com.jaquisoft.jaquisms.core.network.webhooks.WebhookApi
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds (and caches) the authenticated Retrofit instances. The base URL can be
 * changed from Settings, so instances are rebuilt whenever it changes.
 *
 * User endpoints use the user Bearer token; device self endpoints use the Device
 * access token through a separate client so the two auth mechanisms can never
 * leak into each other.
 */
@Singleton
class AuthApiProvider @Inject constructor(
    private val baseClient: OkHttpClient,
    private val json: Json,
    private val settingsRepository: SettingsRepository,
    private val authInterceptor: AuthInterceptor,
    private val tokenAuthenticator: TokenAuthenticator,
    private val deviceAuthInterceptor: DeviceAuthInterceptor,
    private val deviceTokenAuthenticator: DeviceTokenAuthenticator,
) {
    @Volatile
    private var userBaseUrl: String? = null

    @Volatile
    private var userRetrofit: Retrofit? = null

    @Volatile
    private var deviceBaseUrl: String? = null

    @Volatile
    private var deviceRetrofit: Retrofit? = null

    private val lock = Any()

    suspend fun api(): AuthApi = userRetrofit().create(AuthApi::class.java)

    suspend fun deviceApi(): DeviceApi = userRetrofit().create(DeviceApi::class.java)

    suspend fun apiKeyApi(): ApiKeyApi = userRetrofit().create(ApiKeyApi::class.java)

    suspend fun apiLogsApi(): ApiLogsApi = userRetrofit().create(ApiLogsApi::class.java)

    suspend fun dashboardApi(): DashboardApi = userRetrofit().create(DashboardApi::class.java)

    suspend fun webhookApi(): WebhookApi = userRetrofit().create(WebhookApi::class.java)

    suspend fun connectApi(): ConnectApi = userRetrofit().create(ConnectApi::class.java)

    suspend fun deviceSelfApi(): DeviceSelfApi = deviceRetrofit().create(DeviceSelfApi::class.java)

    suspend fun remoteSmsApi(): RemoteSmsApi = deviceRetrofit().create(RemoteSmsApi::class.java)

    private suspend fun userRetrofit(): Retrofit {
        val baseUrl = resolveBaseUrl(settingsRepository.current().apiBaseUrl)
        userRetrofit?.takeIf { userBaseUrl == baseUrl }?.let { return it }
        synchronized(lock) {
            userRetrofit?.takeIf { userBaseUrl == baseUrl }?.let { return it }
            val client = baseClient.newBuilder()
                .addInterceptor(authInterceptor)
                .authenticator(tokenAuthenticator)
                .build()
            val retrofit = build(baseUrl, client)
            userBaseUrl = baseUrl
            userRetrofit = retrofit
            return retrofit
        }
    }

    private suspend fun deviceRetrofit(): Retrofit {
        val baseUrl = resolveBaseUrl(settingsRepository.current().apiBaseUrl)
        deviceRetrofit?.takeIf { deviceBaseUrl == baseUrl }?.let { return it }
        synchronized(lock) {
            deviceRetrofit?.takeIf { deviceBaseUrl == baseUrl }?.let { return it }
            val client = baseClient.newBuilder()
                .addInterceptor(deviceAuthInterceptor)
                .authenticator(deviceTokenAuthenticator)
                .build()
            val retrofit = build(baseUrl, client)
            deviceBaseUrl = baseUrl
            deviceRetrofit = retrofit
            return retrofit
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    private fun build(baseUrl: String, client: OkHttpClient): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    companion object {
        fun resolveBaseUrl(raw: String): String {
            val normalized = if (raw.endsWith("/")) raw else "$raw/"
            return if (normalized.endsWith("/api/v1/")) normalized else "${normalized}api/v1/"
        }
    }
}
