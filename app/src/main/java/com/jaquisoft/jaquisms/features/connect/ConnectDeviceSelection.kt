package com.jaquisoft.jaquisms.features.connect

import com.jaquisoft.jaquisms.domain.model.DeviceStatus
import com.jaquisoft.jaquisms.domain.model.DeviceSummary

internal object ConnectDeviceSelection {
    fun activeDevices(devices: List<DeviceSummary>): List<DeviceSummary> =
        devices.filter { it.status == DeviceStatus.ACTIVE }

    fun preferredDeviceId(
        devices: List<DeviceSummary>,
        currentSelectedId: String?,
        linkedDeviceId: String?,
    ): String? {
        val active = activeDevices(devices)
        return active.firstOrNull { it.id == currentSelectedId }?.id
            ?: active.firstOrNull { it.id == linkedDeviceId }?.id
            ?: active.firstOrNull()?.id
    }
}
