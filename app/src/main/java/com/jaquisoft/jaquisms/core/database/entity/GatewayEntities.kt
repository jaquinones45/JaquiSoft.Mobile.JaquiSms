package com.jaquisoft.jaquisms.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Single-row table (id = 1) with the persisted runtime intent of the gateway. */
@Entity(tableName = "gateway_runtime_state")
data class GatewayRuntimeStateEntity(
    @PrimaryKey val id: Int = 1,
    val manualEnabled: Boolean = false,
    val adminPaused: Boolean = false,
    val state: String = "IDLE",
    val connectionId: String? = null,
    val lastErrorCode: String? = null,
    val lastErrorAt: String? = null,
    val lastConnectedAt: Long? = null,
    val lastDisconnectedAt: Long? = null,
    val lastHeartbeatAt: Long? = null,
    val reconnectAttempt: Int = 0,
    val updatedAt: Long = 0,
)

/** Last configuration received from the server. Never contains tokens. */
@Entity(tableName = "gateway_configuration")
data class GatewayConfigurationEntity(
    @PrimaryKey val id: Int = 1,
    val version: Int = 1,
    val gatewayEnabled: Boolean = false,
    val heartbeatIntervalSeconds: Int = 30,
    val heartbeatTimeoutSeconds: Int = 90,
    val allowedSimIds: String = "",
    val defaultSimId: String? = null,
    val remoteSmsAvailable: Boolean = false,
    val updatedAt: String? = null,
)

/** Connection lifecycle history. Heartbeats are deliberately not stored here. */
@Entity(
    tableName = "gateway_connection_events",
    indices = [Index("at")],
)
data class GatewayConnectionEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val at: Long,
    val detail: String? = null,
)

@Entity(tableName = "gateway_commands")
data class GatewayCommandEntity(
    @PrimaryKey val commandId: String,
    val type: String,
    val status: String,
    val receivedAt: Long,
    val completedAt: Long? = null,
    val errorCode: String? = null,
)

/** Latest sanitized diagnostics snapshot (id = 1). */
@Entity(tableName = "gateway_diagnostics")
data class GatewayDiagnosticEntity(
    @PrimaryKey val id: Int = 1,
    val payload: String,
    val updatedAt: Long,
)
