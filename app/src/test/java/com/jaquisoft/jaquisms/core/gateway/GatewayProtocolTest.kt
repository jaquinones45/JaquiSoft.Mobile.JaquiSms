package com.jaquisoft.jaquisms.core.gateway

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GatewayProtocolTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `envelope round trips with version one and generated id`() {
        val envelope = newEnvelope(
            ClientEvent.HELLO,
            buildJsonObject { put("protocolVersion", GATEWAY_PROTOCOL_VERSION) },
        )
        val decoded = json.decodeFromString(GatewayEnvelope.serializer(), json.encodeToString(
            GatewayEnvelope.serializer(),
            envelope,
        ))
        assertEquals(GATEWAY_PROTOCOL_VERSION, decoded.version)
        assertEquals(ClientEvent.HELLO, decoded.type)
        assertEquals(envelope.id, decoded.id)
        assertEquals(envelope.timestamp, decoded.timestamp)
        assertNull(decoded.correlationId)
        assertEquals(1, decoded.intPayload("protocolVersion"))
    }

    @Test
    fun `correlation id is preserved for command acknowledgements`() {
        val commandId = "cmd-123"
        val envelope = newEnvelope(
            ClientEvent.COMMAND_ACK,
            buildJsonObject { put("commandId", commandId) },
            correlationId = commandId,
        )
        assertEquals(commandId, envelope.correlationId)
        assertEquals(commandId, envelope.stringPayload("commandId"))
    }

    @Test
    fun `server welcome with unknown fields decodes and exposes typed payload keys`() {
        val raw = """
            {
              "version": 1,
              "type": "server.welcome",
              "id": "srv-1",
              "timestamp": "2026-01-01T00:00:00Z",
              "futureField": true,
              "payload": {
                "connectionId": "conn-9",
                "heartbeatIntervalSeconds": 30,
                "heartbeatTimeoutSeconds": 90,
                "configurationVersion": 4,
                "remoteSmsAvailable": false,
                "nested": { "ignored": 1 }
              }
            }
        """.trimIndent()
        val envelope = json.decodeFromString(GatewayEnvelope.serializer(), raw)
        assertEquals("conn-9", envelope.stringPayload("connectionId"))
        assertEquals(30, envelope.intPayload("heartbeatIntervalSeconds"))
        assertEquals(90, envelope.intPayload("heartbeatTimeoutSeconds"))
        assertEquals(4, envelope.intPayload("configurationVersion"))
        assertNull(envelope.intPayload("missing"))
        assertNull(envelope.stringPayload("heartbeatIntervalSeconds"))
    }

    @Test
    fun `configuration payload decodes heartbeat values`() {
        val configuration = json.decodeFromString(
            GatewayConfigurationDto.serializer(),
            """{"version":7,"deviceId":"dev-1","gatewayEnabled":true,"heartbeatIntervalSeconds":45,"allowedSimIds":["1"]}""",
        )
        assertEquals(7, configuration.version)
        assertEquals(45, configuration.heartbeatIntervalSeconds)
        assertEquals(listOf("1"), configuration.allowedSimIds)
        assertFalse(configuration.remoteSmsAvailable)
    }

    @Test
    fun `command allow list contains exactly the documented commands`() {
        assertEquals(
            setOf(
                "PING",
                "SYNC_CONFIGURATION",
                "REPORT_CAPABILITIES",
                "REPORT_SIMS",
                "PAUSE_GATEWAY",
                "REQUEST_DIAGNOSTICS",
            ),
            GatewayCommandType.allowed,
        )
        assertFalse("SHELL_EXEC" in GatewayCommandType.allowed)
    }

    @Test
    fun `close codes match the published contract`() {
        assertEquals(1000, GatewayCloseCodes.NORMAL)
        assertEquals(4400, GatewayCloseCodes.PROTOCOL_UNSUPPORTED)
        assertEquals(4401, GatewayCloseCodes.AUTHENTICATION_FAILED)
        assertEquals(4403, GatewayCloseCodes.DEVICE_REVOKED)
        assertEquals(4408, GatewayCloseCodes.HEARTBEAT_TIMEOUT)
        assertEquals(4409, GatewayCloseCodes.CONNECTION_REPLACED)
        assertEquals(4429, GatewayCloseCodes.RATE_LIMIT_EXCEEDED)
    }

    @Test
    fun `heartbeat envelope never carries credentials`() {
        val heartbeat = newEnvelope(
            ClientEvent.HEARTBEAT,
            buildJsonObject {
                put("connectionId", "conn-1")
                put("gatewayEnabled", true)
            },
        )
        val text = json.encodeToString(GatewayEnvelope.serializer(), heartbeat)
        assertFalse(text.contains("token", ignoreCase = true))
        assertFalse(text.contains("refresh", ignoreCase = true))
        assertTrue(text.contains("\"connectionId\""))
    }
}
