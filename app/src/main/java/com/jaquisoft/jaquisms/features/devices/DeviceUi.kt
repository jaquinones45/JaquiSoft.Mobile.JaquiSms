package com.jaquisoft.jaquisms.features.devices

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.domain.model.DeviceConnectionStatus
import com.jaquisoft.jaquisms.domain.model.DeviceStatus

@Composable
fun DeviceStatus.label(): String = when (this) {
    DeviceStatus.PENDING -> stringResource(R.string.device_status_pending)
    DeviceStatus.ACTIVE -> stringResource(R.string.device_status_active)
    DeviceStatus.PAUSED -> stringResource(R.string.device_status_paused)
    DeviceStatus.DISABLED -> stringResource(R.string.device_status_disabled)
    DeviceStatus.REVOKED -> stringResource(R.string.device_status_revoked)
}

fun DeviceStatus.tone(): StatusTone = when (this) {
    DeviceStatus.ACTIVE -> StatusTone.SUCCESS
    DeviceStatus.PENDING, DeviceStatus.PAUSED -> StatusTone.WARNING
    DeviceStatus.DISABLED, DeviceStatus.REVOKED -> StatusTone.ERROR
}

@Composable
fun DeviceConnectionStatus.label(): String = when (this) {
    DeviceConnectionStatus.ONLINE -> stringResource(R.string.device_connection_online)
    DeviceConnectionStatus.OFFLINE -> stringResource(R.string.device_connection_offline)
    DeviceConnectionStatus.UNKNOWN -> stringResource(R.string.device_connection_unknown)
}

fun DeviceConnectionStatus.tone(): StatusTone = when (this) {
    DeviceConnectionStatus.ONLINE -> StatusTone.SUCCESS
    DeviceConnectionStatus.OFFLINE -> StatusTone.NEUTRAL
    DeviceConnectionStatus.UNKNOWN -> StatusTone.WARNING
}
