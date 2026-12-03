package com.jaquisoft.jaquisms.core.deviceauth

import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.network.auth.parseError
import com.jaquisoft.jaquisms.core.network.devices.DeviceAuthTokensDto
import com.jaquisoft.jaquisms.core.network.devices.DeviceRefreshRequest
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface DeviceRefreshOutcome {
    data object Success : DeviceRefreshOutcome

    /** Rotation grace window: a concurrent refresh won, retry once. */
    data object Retry : DeviceRefreshOutcome

    /** Credentials definitively invalid or device revoked: local link is cleared. */
    data object Revoked : DeviceRefreshOutcome

    /** Network/server failure or device paused: keep credentials untouched. */
    data object Transient : DeviceRefreshOutcome
}

/**
 * Device refresh with a bare OkHttp client so it cannot re-enter the device
 * authenticator (no loops). A paused device keeps its credentials: refresh is
 * retried after the administrator resumes it.
 */
@Singleton
class DeviceRefreshService @Inject constructor(
    private val client: OkHttpClient,
    private val json: Json,
    private val settingsRepository: SettingsRepository,
    private val session: DeviceSessionManager,
) {
    suspend fun refresh(): DeviceRefreshOutcome {
        val accountId = session.activeAccountId() ?: return DeviceRefreshOutcome.Revoked
        val refreshToken = session.refreshToken() ?: return DeviceRefreshOutcome.Revoked
        val baseUrl = apiBaseUrl(settingsRepository.current().apiBaseUrl)
        val body = json.encodeToString(
            DeviceRefreshRequest.serializer(),
            DeviceRefreshRequest(refreshToken),
        ).toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url("$baseUrl/device-auth/refresh")
            .post(body)
            .header("Accept", "application/json")
            .build()

        val response = try {
            client.newCall(request).execute()
        } catch (_: IOException) {
            return DeviceRefreshOutcome.Transient
        }
        response.use {
            if (it.isSuccessful) {
                val payload = it.body?.string()
                val tokens = payload?.let { raw ->
                    runCatching { json.decodeFromString(DeviceAuthTokensDto.serializer(), raw) }
                        .getOrNull()
                } ?: return DeviceRefreshOutcome.Transient
                session.updateTokens(
                    accessToken = tokens.accessToken,
                    refreshToken = tokens.refreshToken,
                    expiresIn = tokens.expiresIn,
                )
                return DeviceRefreshOutcome.Success
            }

            val error = parseError(json, it)
            return when {
                error.code == AppErrorCode.REFRESH_RETRY -> DeviceRefreshOutcome.Retry
                error.code in KEEP_CREDENTIALS -> DeviceRefreshOutcome.Transient
                it.code == 401 || error.code in INVALIDATE -> {
                    session.clear(accountId)
                    DeviceRefreshOutcome.Revoked
                }

                else -> DeviceRefreshOutcome.Transient
            }
        }
    }

    private fun apiBaseUrl(raw: String): String {
        val normalized = if (raw.endsWith("/")) raw else "$raw/"
        return "${normalized}api/v1"
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        val INVALIDATE = setOf(
            AppErrorCode.DEVICE_REVOKED,
            AppErrorCode.DEVICE_CREDENTIALS_INVALID,
            AppErrorCode.DEVICE_SESSION_EXPIRED,
            AppErrorCode.UNAUTHENTICATED,
            AppErrorCode.ACCOUNT_SUSPENDED,
        )

        val KEEP_CREDENTIALS = setOf(
            AppErrorCode.DEVICE_PAUSED,
            AppErrorCode.SERVICE_UNAVAILABLE,
            AppErrorCode.INTERNAL_ERROR,
        )
    }
}
