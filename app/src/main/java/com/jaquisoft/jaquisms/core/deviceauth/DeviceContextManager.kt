package com.jaquisoft.jaquisms.core.deviceauth

import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppError
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.network.devices.DeviceCapabilitiesDto
import com.jaquisoft.jaquisms.core.network.devices.SimReportRequest
import com.jaquisoft.jaquisms.core.permissions.SimProvider
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionManager
import com.jaquisoft.jaquisms.data.mapper.toReport
import com.jaquisoft.jaquisms.data.repository.DeviceAuthRepository
import com.jaquisoft.jaquisms.data.repository.DeviceDetailResult
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.domain.model.DeviceLink
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bridges local Android state (permissions, SIMs, build info) into the device
 * self API. Only anonymous, non-sensitive data leaves the phone: phone numbers
 * are masked to the last four digits and tokens never pass through here.
 */
@Singleton
class DeviceContextManager @Inject constructor(
    private val deviceSession: DeviceSessionManager,
    private val deviceAuth: DeviceAuthRepository,
    private val permissions: SmsPermissionManager,
    private val simProvider: SimProvider,
    private val settingsRepository: SettingsRepository,
) {
    val link: StateFlow<DeviceLink?> = deviceSession.link

    fun currentDeviceId(): String? = deviceSession.link.value?.deviceId

    fun isLinked(): Boolean = deviceSession.isLinked()

    suspend fun localCapabilities(): DeviceCapabilitiesDto {
        val status = permissions.status()
        val sims = runCatching { simProvider.subscriptions() }.getOrDefault(emptyList())
        return DeviceCapabilitiesDto(
            smsSupported = status.telephonyAvailable,
            dualSimSupported = sims.size > 1,
            activeSimCount = sims.count { it.isActive },
            smsPermissionGranted = status.canSendSms,
            phoneStatePermissionGranted = status.canReadSims,
            supportedEncodings = listOf("GSM7", "UCS2"),
            maxSegmentsPerMessage = DEFAULT_MAX_SEGMENTS,
            reportedAt = Instant.now().toString(),
        )
    }

    suspend fun simReports(): List<SimReportRequest> {
        if (!permissions.canReadPhoneState()) return emptyList()
        val selected = settingsRepository.current().selectedSubscriptionId
        return simProvider.subscriptions()
            .mapIndexed { index, sim -> sim.toReport(selected, index) }
    }

    /** Reports capabilities and SIMs, then returns the server's device view. */
    suspend fun sync(): ApiResult<DeviceDetailResult> {
        if (!deviceSession.isLinked()) {
            return ApiResult.Failure(AppError(AppErrorCode.UNAUTHENTICATED))
        }
        deviceAuth.reportCapabilities(localCapabilities())
        val reports = simReports()
        if (reports.isNotEmpty()) deviceAuth.reportSims(reports)
        return deviceAuth.me()
    }

    private companion object {
        const val DEFAULT_MAX_SEGMENTS = 3
    }
}
