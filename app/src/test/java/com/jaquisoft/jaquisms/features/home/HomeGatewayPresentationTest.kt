package com.jaquisoft.jaquisms.features.home

import com.jaquisoft.jaquisms.core.gateway.GatewayState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class HomeGatewayPresentationTest {

    private fun input(
        deviceLinked: Boolean = true,
        telephonyAvailable: Boolean = true,
        canSendSms: Boolean = true,
        canReadSims: Boolean = true,
        simSelected: Boolean = true,
        manualEnabled: Boolean = true,
        adminPaused: Boolean = false,
        gatewayState: GatewayState = GatewayState.READY,
    ) = HomeGatewayInput(
        deviceLinked = deviceLinked,
        telephonyAvailable = telephonyAvailable,
        canSendSms = canSendSms,
        canReadSims = canReadSims,
        simSelected = simSelected,
        manualEnabled = manualEnabled,
        adminPaused = adminPaused,
        gatewayState = gatewayState,
    )

    @Test
    fun `no linked device requires setup`() {
        val result = gatewayPresentation(input(deviceLinked = false))
        assertEquals(HomeGatewayState.SETUP_REQUIRED, result.state)
        assertEquals(HomeGatewayAction.FINISH_SETUP, result.action)
    }

    @Test
    fun `device without telephony reports service error`() {
        val result = gatewayPresentation(input(telephonyAvailable = false))
        assertEquals(HomeGatewayState.SERVICE_ERROR, result.state)
        assertEquals(HomeGatewayAction.NONE, result.action)
    }

    @Test
    fun `missing send sms permission requires permissions`() {
        val result = gatewayPresentation(input(canSendSms = false))
        assertEquals(HomeGatewayState.PERMISSION_REQUIRED, result.state)
        assertEquals(HomeGatewayAction.FIX_PERMISSIONS, result.action)
    }

    @Test
    fun `missing phone state permission requires permissions`() {
        val result = gatewayPresentation(input(canReadSims = false))
        assertEquals(HomeGatewayState.PERMISSION_REQUIRED, result.state)
        assertEquals(HomeGatewayAction.FIX_PERMISSIONS, result.action)
    }

    @Test
    fun `unselected sim requires sim selection`() {
        val result = gatewayPresentation(input(simSelected = false))
        assertEquals(HomeGatewayState.SIM_REQUIRED, result.state)
        assertEquals(HomeGatewayAction.SELECT_SIM, result.action)
    }

    @Test
    fun `revoked device is never active`() {
        val result = gatewayPresentation(input(gatewayState = GatewayState.REVOKED))
        assertEquals(HomeGatewayState.REVOKED, result.state)
        assertEquals(HomeGatewayAction.NONE, result.action)
    }

    @Test
    fun `admin pause wins over manual enable`() {
        val result = gatewayPresentation(input(adminPaused = true))
        assertEquals(HomeGatewayState.ADMIN_PAUSED, result.state)
        assertEquals(HomeGatewayAction.NONE, result.action)
    }

    @Test
    fun `user paused gateway offers activation`() {
        val result = gatewayPresentation(input(manualEnabled = false))
        assertEquals(HomeGatewayState.PAUSED, result.state)
        assertEquals(HomeGatewayAction.ACTIVATE, result.action)
    }

    @Test
    fun `ready gateway is active and offers pause`() {
        val result = gatewayPresentation(input(gatewayState = GatewayState.READY))
        assertEquals(HomeGatewayState.ACTIVE, result.state)
        assertEquals(HomeGatewayAction.PAUSE, result.action)
    }

    @Test
    fun `connected gateway is active and offers pause`() {
        val result = gatewayPresentation(input(gatewayState = GatewayState.CONNECTED))
        assertEquals(HomeGatewayState.ACTIVE, result.state)
        assertEquals(HomeGatewayAction.PAUSE, result.action)
    }

    @Test
    fun `reconnecting gateway is shown as connecting`() {
        val result = gatewayPresentation(input(gatewayState = GatewayState.RECONNECTING))
        assertEquals(HomeGatewayState.CONNECTING, result.state)
        assertEquals(HomeGatewayAction.RETRY, result.action)
    }

    @Test
    fun `network unavailable is shown as offline`() {
        val result = gatewayPresentation(input(gatewayState = GatewayState.NETWORK_UNAVAILABLE))
        assertEquals(HomeGatewayState.OFFLINE, result.state)
        assertEquals(HomeGatewayAction.RETRY, result.action)
    }

    @Test
    fun `waiting link requires setup`() {
        val result = gatewayPresentation(input(gatewayState = GatewayState.WAITING_LINK))
        assertEquals(HomeGatewayState.SETUP_REQUIRED, result.state)
        assertEquals(HomeGatewayAction.FINISH_SETUP, result.action)
    }

    @Test
    fun `gateway error offers retry`() {
        val result = gatewayPresentation(input(gatewayState = GatewayState.ERROR))
        assertEquals(HomeGatewayState.SERVICE_ERROR, result.state)
        assertEquals(HomeGatewayAction.RETRY, result.action)
    }

    @Test
    fun `stopped gateway is shown as paused`() {
        val result = gatewayPresentation(input(gatewayState = GatewayState.STOPPED))
        assertEquals(HomeGatewayState.PAUSED, result.state)
        assertEquals(HomeGatewayAction.ACTIVATE, result.action)
    }

    @Test
    fun `never reports active when the device cannot send sms`() {
        val blocked = listOf(
            input(canSendSms = false),
            input(canReadSims = false),
            input(simSelected = false),
            input(telephonyAvailable = false),
            input(deviceLinked = false),
            input(adminPaused = true),
            input(manualEnabled = false),
            input(gatewayState = GatewayState.REVOKED),
        )
        blocked.forEach { candidate ->
            assertNotEquals(
                HomeGatewayState.ACTIVE,
                gatewayPresentation(candidate).state,
            )
        }
    }
}
