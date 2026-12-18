package com.jaquisoft.jaquisms.features.connect

import com.jaquisoft.jaquisms.domain.model.DeviceConnectionStatus
import com.jaquisoft.jaquisms.domain.model.DeviceStatus
import com.jaquisoft.jaquisms.domain.model.DeviceSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectDeviceSelectionTest {

    private fun device(id: String, status: DeviceStatus) = DeviceSummary(
        id = id,
        name = id,
        status = status,
        connectionStatus = DeviceConnectionStatus.OFFLINE,
    )

    @Test
    fun `activeDevices only keeps ACTIVE phones`() {
        val devices = listOf(
            device("paused", DeviceStatus.PAUSED),
            device("active", DeviceStatus.ACTIVE),
            device("revoked", DeviceStatus.REVOKED),
            device("pending", DeviceStatus.PENDING),
        )

        assertEquals(listOf("active"), ConnectDeviceSelection.activeDevices(devices).map { it.id })
    }

    @Test
    fun `preferredDeviceId keeps current selection when it is still active`() {
        val devices = listOf(
            device("linked", DeviceStatus.ACTIVE),
            device("current", DeviceStatus.ACTIVE),
        )

        assertEquals(
            "current",
            ConnectDeviceSelection.preferredDeviceId(devices, currentSelectedId = "current", linkedDeviceId = "linked"),
        )
    }

    @Test
    fun `preferredDeviceId ignores a linked phone that is no longer active`() {
        val devices = listOf(
            device("paused-linked", DeviceStatus.PAUSED),
            device("revoked-linked", DeviceStatus.REVOKED),
            device("active", DeviceStatus.ACTIVE),
        )

        assertEquals(
            "active",
            ConnectDeviceSelection.preferredDeviceId(devices, currentSelectedId = null, linkedDeviceId = "paused-linked"),
        )
    }

    @Test
    fun `preferredDeviceId never falls back to a non-active phone`() {
        val devices = listOf(
            device("paused", DeviceStatus.PAUSED),
            device("revoked", DeviceStatus.REVOKED),
            device("pending", DeviceStatus.PENDING),
        )

        assertNull(ConnectDeviceSelection.preferredDeviceId(devices, "revoked", "paused"))
        assertTrue(ConnectDeviceSelection.activeDevices(devices).isEmpty())
    }
}
