package com.jaquisoft.jaquisms.core.network.devices

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceConnectionDtoTest {

    private val json = Json { ignoreUnknownKeys = true }

    private val onlinePayload = """
        {
          "deviceId": "jqs_dev_wVc9AitLUwLoQdRMl8RJ_8Vo",
          "administrativeStatus": "ACTIVE",
          "connectionStatus": "ONLINE",
          "presence": {
            "source": "websocket",
            "instanceId": "api-1",
            "generation": 3,
            "connectedAt": "2026-12-09T12:00:00.000Z",
            "updatedAt": "2026-12-09T12:10:00.000Z"
          },
          "localConnection": {
            "connectionId": "conn_123",
            "status": "CONNECTED",
            "protocolVersion": "1.0.0",
            "appVersion": "1.0.2",
            "connectedAt": "2026-12-09T12:00:00.000Z",
            "lastHeartbeatAt": "2026-12-09T12:10:00.000Z",
            "tokenExpiresAt": "2026-12-09T13:00:00.000Z"
          },
          "gatewayState": "RUNNING",
          "remoteSmsAvailable": true
        }
    """.trimIndent()

    @Test
    fun `parses online connection with presence and local connection`() {
        val dto = json.decodeFromString<DeviceConnectionDto>(onlinePayload)

        assertEquals("ONLINE", dto.connectionStatus)
        assertEquals("RUNNING", dto.gatewayState)
        assertTrue(dto.remoteSmsAvailable)
        assertEquals("websocket", dto.presence?.source)
        assertEquals(3, dto.presence?.generation)
        assertEquals("2026-12-09T12:10:00.000Z", dto.localConnection?.lastHeartbeatAt)
        assertEquals("1.0.2", dto.localConnection?.appVersion)
    }

    @Test
    fun `unknown status without presence keeps defaults`() {
        val payload = """
            {
              "deviceId": "jqs_dev_test",
              "administrativeStatus": "ACTIVE",
              "connectionStatus": "UNKNOWN",
              "gatewayState": "STOPPED",
              "remoteSmsAvailable": false,
              "presence": null,
              "localConnection": null
            }
        """.trimIndent()

        val dto = json.decodeFromString<DeviceConnectionDto>(payload)

        assertEquals("UNKNOWN", dto.connectionStatus)
        assertNull(dto.presence)
        assertNull(dto.localConnection)
    }
}
