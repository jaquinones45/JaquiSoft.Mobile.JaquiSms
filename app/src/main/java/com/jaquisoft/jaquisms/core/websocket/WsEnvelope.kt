package com.jaquisoft.jaquisms.core.websocket

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class WsEnvelope(
    val type: String,
    val requestId: String,
    val timestamp: String,
    val payload: JsonObject? = null,
)