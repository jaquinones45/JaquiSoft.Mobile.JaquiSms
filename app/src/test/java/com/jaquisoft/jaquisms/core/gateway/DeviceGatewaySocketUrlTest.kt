package com.jaquisoft.jaquisms.core.gateway

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class DeviceGatewaySocketUrlTest {

    @Test
    fun `https base becomes wss`() {
        assertEquals(
            "wss://api.example.com/ws/devices",
            DeviceGatewaySocket.buildUrl("https://api.example.com/", "/ws/devices"),
        )
    }

    @Test
    fun `http base becomes ws`() {
        assertEquals(
            "ws://10.0.2.2:3000/ws/devices",
            DeviceGatewaySocket.buildUrl("http://10.0.2.2:3000", "/ws/devices"),
        )
    }

    @Test
    fun `path without leading slash is normalized`() {
        assertEquals(
            "wss://api.example.com/ws/devices",
            DeviceGatewaySocket.buildUrl("https://api.example.com", "ws/devices"),
        )
    }

    @Test
    fun `existing ws base is kept as is`() {
        assertEquals(
            "wss://api.example.com/ws/devices",
            DeviceGatewaySocket.buildUrl("wss://api.example.com/", "/ws/devices"),
        )
    }

    @Test
    fun `base with a pasted api v1 suffix keeps the gateway at host root`() {
        assertEquals(
            "wss://api.example.com/ws/devices",
            DeviceGatewaySocket.buildUrl("https://api.example.com/api/v1/", "/ws/devices"),
        )
    }

    @Test
    fun `url never contains credentials`() {
        val url = DeviceGatewaySocket.buildUrl("https://api.example.com/", "/ws/devices")
        assertFalse(url.contains("token", ignoreCase = true))
        assertFalse(url.contains("access", ignoreCase = true))
        assertFalse(url.contains("refresh", ignoreCase = true))
    }

    @Test
    fun `invalid base is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            DeviceGatewaySocket.buildUrl("ftp://api.example.com", "/ws/devices")
        }
    }
}
