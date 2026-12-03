package com.jaquisoft.jaquisms.data.repository

import android.os.Build
import com.jaquisoft.jaquisms.BuildConfig
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.deviceauth.DeviceSessionManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppError
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.network.devices.RegisterDeviceRequest
import com.jaquisoft.jaquisms.domain.model.DeviceCredentials
import com.jaquisoft.jaquisms.domain.model.IssuedCredentials
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Registers THIS phone for the active account and keeps the device credentials
 * encrypted. A previous link is never restored from the Installation ID alone:
 * the user has to recover credentials explicitly or register again.
 */
@Singleton
class DeviceRegistrationRepository @Inject constructor(
    private val devices: DeviceRepository,
    private val session: SessionManager,
    private val deviceSession: DeviceSessionManager,
) {
    suspend fun register(name: String): ApiResult<RegisteredDeviceResult> {
        val accountId = session.activeAccountId()
            ?: return ApiResult.Failure(AppError(AppErrorCode.UNAUTHENTICATED))
        val result = devices.register(
            RegisterDeviceRequest(
                installationId = session.installationId(),
                name = name.trim().ifBlank { defaultName() },
                manufacturer = Build.MANUFACTURER,
                model = Build.MODEL,
                androidVersion = Build.VERSION.RELEASE,
                sdkVersion = Build.VERSION.SDK_INT,
                appVersion = BuildConfig.VERSION_NAME,
            ),
        )
        if (result is ApiResult.Success) {
            result.value.credentials?.let { store(accountId, it) }
        }
        return result
    }

    /**
     * Issues a fresh pair for a device already owned by the active account.
     * Only reachable through the device list, never automatically.
     */
    suspend fun recover(deviceId: String): ApiResult<CredentialsResult> {
        val accountId = session.activeAccountId()
            ?: return ApiResult.Failure(AppError(AppErrorCode.UNAUTHENTICATED))
        val result = devices.recoverCredentials(deviceId)
        if (result is ApiResult.Success) {
            result.value.credentials?.let { store(accountId, it) }
        }
        return result
    }

    fun unlinkLocally() {
        val accountId = deviceSession.activeAccountId()
        if (accountId != null) deviceSession.clear(accountId) else deviceSession.clearAll()
    }

    private fun store(accountId: String, issued: IssuedCredentials) {
        deviceSession.apply(
            DeviceCredentials(
                accountId = accountId,
                deviceId = issued.deviceId,
                accessToken = issued.accessToken,
                refreshToken = issued.refreshToken,
                expiresAtMillis = System.currentTimeMillis() + issued.expiresIn * 1000L,
            ),
        )
    }

    private fun defaultName(): String =
        Build.MODEL?.trim()?.takeIf { it.isNotEmpty() } ?: "Android"
}
