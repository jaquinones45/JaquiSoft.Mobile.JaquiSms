package com.jaquisoft.jaquisms.core.gateway

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import com.jaquisoft.jaquisms.BuildConfig
import com.jaquisoft.jaquisms.core.deviceauth.DeviceRefreshOutcome
import com.jaquisoft.jaquisms.core.deviceauth.DeviceRefreshService
import com.jaquisoft.jaquisms.core.deviceauth.DeviceSessionManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.permissions.SimProvider
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionManager
import com.jaquisoft.jaquisms.data.engine.RemoteSmsHintHandler
import com.jaquisoft.jaquisms.data.engine.RemoteSmsSyncScheduler
import com.jaquisoft.jaquisms.data.repository.GatewayRepository
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.core.database.entity.GatewayCommandEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayRuntimeStateEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.WebSocket
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns the authenticated gateway transport: handshake, heartbeat, recovery and
 * the allow-listed command execution. A manual stop or a server-side pause is
 * sticky: no remote configuration can restart the gateway on its own.
 */
@Singleton
class GatewayManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val socket: DeviceGatewaySocket,
    private val json: Json,
    private val session: DeviceSessionManager,
    private val refresher: DeviceRefreshService,
    private val settings: SettingsRepository,
    private val repository: GatewayRepository,
    private val permissions: SmsPermissionManager,
    private val simProvider: SimProvider,
    private val remoteSmsHints: RemoteSmsHintHandler,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshMutex = Mutex()
    private val intentActive = AtomicBoolean(false)

    private val _state = MutableStateFlow(GatewayRuntimeState())
    val state: StateFlow<GatewayRuntimeState> = _state.asStateFlow()

    @Volatile
    private var loopJob: Job? = null

    @Volatile
    private var heartbeatJob: Job? = null

    @Volatile
    private var socketRef: WebSocket? = null

    @Volatile
    private var generation = 0L

    @Volatile
    private var lastAckAt = 0L

    @Volatile
    private var lastSentAt = 0L

    @Volatile
    private var missedHeartbeats = 0

    private var closeSignal: CompletableDeferred<Int>? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    // ---------------------------------------------------------------- public

    /** Restores the persisted intent. Called once when the process starts. */
    suspend fun initialize() {
        val stored = repository.state() ?: return
        val configuration = repository.configuration()?.let {
            GatewayConfigurationDto(
                version = it.version,
                gatewayEnabled = it.gatewayEnabled,
                heartbeatIntervalSeconds = it.heartbeatIntervalSeconds,
                heartbeatTimeoutSeconds = it.heartbeatTimeoutSeconds,
                allowedSimIds = it.allowedSimIds.split(",").filter(String::isNotBlank),
                defaultSimId = it.defaultSimId,
                remoteSmsAvailable = it.remoteSmsAvailable,
                updatedAt = it.updatedAt,
            )
        } ?: GatewayConfigurationDto()
        val effectiveEnabled = stored.manualEnabled || _state.value.manualEnabled
        _state.value = _state.value.copy(
            manualEnabled = effectiveEnabled,
            adminPaused = stored.adminPaused,
            connectionId = stored.connectionId,
            lastConnectedAt = stored.lastConnectedAt,
            lastDisconnectedAt = stored.lastDisconnectedAt,
            lastHeartbeatAt = stored.lastHeartbeatAt,
            lastErrorCode = stored.lastErrorCode,
            lastErrorAt = stored.lastErrorAt,
            configuration = configuration,
        )
        if (effectiveEnabled && !stored.adminPaused) startLoop()
        registerNetworkCallback()
    }

    /** Returns true when the intent was accepted; false when a blocker was shown. */
    suspend fun setManualEnabled(enabled: Boolean): Boolean {
        if (enabled && session.link.value == null) {
            transition(GatewayState.WAITING_LINK, "link_required")
            return false
        }
        if (enabled && !permissions.status().canSendSms) {
            transition(GatewayState.PERMISSION_REQUIRED, "sms_permission_required")
            return false
        }
        val updated = _state.value.copy(
            manualEnabled = enabled,
            connectionId = if (enabled) _state.value.connectionId else null,
        )
        publish(updated)
        if (enabled) {
            intentActive.set(true)
            startLoop()
        } else {
            stopTransport("manual_stop")
        }
        return true
    }

    /** Reconnect immediately after a transient failure, respecting manual intent. */
    fun retryNow() {
        if (!_state.value.manualEnabled || _state.value.adminPaused) return
        intentActive.set(true)
        closeCurrentSocket("manual_retry")
        if (loopJob?.isActive != true) startLoop()
    }

    /** Stops everything (called when the foreground service is destroyed). */
    fun shutdown() {
        stopTransport("service_destroyed")
        unregisterNetworkCallback()
    }

    suspend fun fetchServerStatus(): ApiResult<DeviceGatewayStatusDto> = repository.fetchStatus()

    suspend fun refreshConfiguration(): Result<GatewayConfigurationDto> = runCatching {
        when (val result = repository.fetchConfiguration()) {
            is ApiResult.Success -> {
                repository.saveConfiguration(result.value)
                _state.value = _state.value.copy(configuration = result.value)
                result.value
            }

            is ApiResult.Failure -> throw GatewayFailure(result.error.code.name)
        }
    }

    suspend fun buildDiagnostics(): ReportDiagnosticsRequest {
        val status = permissions.status()
        val sims = runCatching { simProvider.subscriptions() }.getOrDefault(emptyList())
        val snapshot = _state.value
        val checks = buildList {
            add(
                DiagnosticCheckDto(
                    name = "websocket",
                    status = if (snapshot.state == GatewayState.READY) "PASSED" else "WARNING",
                    detail = snapshot.state.name,
                ),
            )
            add(
                DiagnosticCheckDto(
                    name = "device_link",
                    status = if (session.link.value != null) "PASSED" else "FAILED",
                ),
            )
            add(
                DiagnosticCheckDto(
                    name = "sms_permission",
                    status = if (status.canSendSms) "PASSED" else "WARNING",
                ),
            )
            add(
                DiagnosticCheckDto(
                    name = "sim",
                    status = if (sims.any { it.isActive }) "PASSED" else "WARNING",
                    detail = "${sims.count { it.isActive }} activas",
                ),
            )
            add(
                DiagnosticCheckDto(
                    name = "configuration",
                    status = if (snapshot.configuration.version > 0) "PASSED" else "PENDING",
                    detail = "v${snapshot.configuration.version}",
                ),
            )
        }
        return ReportDiagnosticsRequest(
            generatedAt = Instant.now().toString(),
            appVersion = BuildConfig.VERSION_NAME,
            androidVersion = Build.VERSION.RELEASE,
            network = networkType(),
            websocket = snapshot.state.name,
            smsPermission = status.canSendSms,
            selectedSimAvailable = selectedSimAvailable(),
            checks = checks,
        )
    }

    suspend fun reportDiagnostics(): Result<Unit> = runCatching {
        val payload = buildDiagnostics()
        when (val result = repository.reportDiagnostics(payload)) {
            is ApiResult.Success -> Unit
            is ApiResult.Failure -> throw GatewayFailure(result.error.code.name)
        }
    }

    suspend fun requestRemoteDisconnect() {
        repository.requestDisconnect()
        stopTransport("remote_disconnect_requested")
    }

    // ------------------------------------------------------------- internals

    private fun startLoop() {
        if (loopJob?.isActive == true) return
        intentActive.set(true)
        registerNetworkCallback()
        loopJob = scope.launch { runLoop() }
    }

    private fun stopTransport(reason: String) {
        intentActive.set(false)
        heartbeatJob?.cancel()
        heartbeatJob = null
        closeCurrentSocket(reason)
        loopJob = null
        val now = System.currentTimeMillis()
        scope.launch {
            transition(GatewayState.STOPPED, reason, lastDisconnectedAt = now)
        }
    }

    private fun closeCurrentSocket(reason: String) {
        val current = socketRef
        socketRef = null
        if (current != null) {
            socket.send(
                current,
                newEnvelope(ClientEvent.DISCONNECTING, buildJsonObject { put("reason", reason) }),
            )
            socket.close(current, GatewayCloseCodes.NORMAL, reason.take(40))
        }
        closeSignal?.complete(-1)
        closeSignal = null
    }

    private suspend fun runLoop() {
        var attempt = 0
        while (intentActive.get() && scope.isActive) {
            if (session.link.value == null) {
                transition(GatewayState.WAITING_LINK, "link_required")
                break
            }
            if (_state.value.adminPaused) {
                transition(GatewayState.STOPPED, "admin_paused")
                break
            }
            if (!permissions.status().canSendSms) {
                transition(GatewayState.PERMISSION_REQUIRED, "sms_permission_required")
                break
            }
            if (!networkAvailable()) {
                transition(GatewayState.NETWORK_UNAVAILABLE, "network_offline")
                delay(NETWORK_POLL_MS)
                continue
            }

            transition(
                if (attempt == 0) GatewayState.CONNECTING else GatewayState.RECONNECTING,
                "connect_attempt",
            )
            val token = ensureAccessToken()
            if (token == null) {
                transition(GatewayState.ERROR, "token_unavailable")
                attempt += 1
                delay(GatewayBackoff.delayMillis(attempt))
                continue
            }

            val baseUrl = settings.current().apiBaseUrl
            val path = BuildConfig.GATEWAY_WS_PATH
            val signal = CompletableDeferred<Int>()
            closeSignal = signal
            val currentGeneration = ++generation
            transition(GatewayState.AUTHENTICATING, "handshake")
            val ws = socket.open(
                apiBaseUrl = baseUrl,
                path = path,
                token = token,
                listener = listenerFor(currentGeneration, signal),
            )
            if (ws == null) {
                closeSignal = null
                transition(GatewayState.ERROR, "socket_open_failed")
                attempt += 1
                delay(GatewayBackoff.delayMillis(attempt))
                continue
            }
            socketRef = ws
            val code = signal.await()
            heartbeatJob?.cancel()
            heartbeatJob = null
            if (attempt > 0 && _state.value.state == GatewayState.READY) attempt = 0
            val now = System.currentTimeMillis()
            when {
                code == GatewayCloseCodes.NORMAL -> {
                    intentActive.set(false)
                    transition(GatewayState.STOPPED, "server_disconnect", lastDisconnectedAt = now)
                    break
                }

                code == GatewayCloseCodes.DEVICE_REVOKED -> {
                    intentActive.set(false)
                    transition(GatewayState.REVOKED, "device_revoked", lastDisconnectedAt = now)
                    break
                }

                code == GatewayCloseCodes.AUTHENTICATION_FAILED -> {
                    val outcome = singleFlightRefresh()
                    transition(
                        if (outcome) GatewayState.RECONNECTING else GatewayState.ERROR,
                        if (outcome) "token_renewed" else "authentication_failed",
                    )
                    if (!outcome) attempt += 1
                    if (!intentActive.get()) break
                    delay(if (outcome) TOKEN_RETRY_DELAY_MS else GatewayBackoff.delayMillis(attempt))
                    continue
                }

                code == GatewayCloseCodes.CONNECTION_REPLACED -> {
                    transition(GatewayState.RECONNECTING, "connection_replaced")
                    delay(REPLACED_DELAY_MS)
                    continue
                }

                code == -1 -> {
                    // Closed by us or failed before the handshake.
                }

                else -> Unit
            }
            if (!intentActive.get()) break
            attempt += 1
            transition(GatewayState.RECONNECTING, "closed_$code", lastDisconnectedAt = now)
            delay(GatewayBackoff.delayMillis(attempt))
        }
    }

    private fun listenerFor(currentGeneration: Long, signal: CompletableDeferred<Int>): DeviceGatewaySocket.Listener =
        object : DeviceGatewaySocket.Listener {
            override fun onOpen() {
                if (currentGeneration != generation) return
                scope.launch {
                    val sims = runCatching { simProvider.subscriptions() }
                        .getOrDefault(emptyList())
                    val hello = buildJsonObject {
                        put("protocolVersion", GATEWAY_PROTOCOL_VERSION)
                        put("appVersion", BuildConfig.VERSION_NAME)
                        put("gatewayEnabled", true)
                        put("smsPermissionGranted", permissions.status().canSendSms)
                        put("activeSimCount", sims.count { it.isActive })
                    }
                    socket.send(socketRef, newEnvelope(ClientEvent.HELLO, hello))
                    transition(GatewayState.HANDSHAKING, "hello_sent")
                }
            }

            override fun onEnvelope(envelope: GatewayEnvelope) {
                if (currentGeneration != generation) return
                handleEnvelope(envelope, currentGeneration)
            }

            override fun onClosed(code: Int, reason: String) {
                if (currentGeneration != generation) return
                socketRef = null
                if (!signal.isCompleted) signal.complete(code)
            }

            override fun onFailure(error: Throwable) {
                if (currentGeneration != generation) return
                socketRef = null
                if (!signal.isCompleted) signal.complete(-1)
            }
        }

    private fun handleEnvelope(envelope: GatewayEnvelope, currentGeneration: Long) {
        when (envelope.type) {
            ServerEvent.WELCOME -> onWelcome(envelope, currentGeneration)
            ServerEvent.HEARTBEAT_ACK -> {
                lastAckAt = System.currentTimeMillis()
                missedHeartbeats = 0
                _state.value = _state.value.copy(lastHeartbeatAt = lastAckAt)
                val version = envelope.intPayload("configurationVersion")
                if (version != null && version > _state.value.configuration.version) {
                    scope.launch { refreshConfiguration() }
                }
            }

            ServerEvent.CONFIG_UPDATED -> onConfigUpdated(envelope)
            ServerEvent.COMMAND -> onCommand(envelope)
            ServerEvent.DEVICE_PAUSED -> onAdminPaused()
            ServerEvent.DEVICE_RESUMED -> onAdminResumed()
            ServerEvent.DEVICE_REVOKED -> onRevoked()
            ServerEvent.SESSION_EXPIRING -> scope.launch { singleFlightRefresh() }
            ServerEvent.ERROR -> {
                val code = envelope.stringPayload("code") ?: "GATEWAY_ERROR"
                _state.value = _state.value.copy(
                    lastErrorCode = code,
                    lastErrorAt = Instant.now().toString(),
                )
            }

            ServerEvent.SMS_JOBS_AVAILABLE -> {
                val pending = envelope.intPayload("pendingCount")
                scope.launch { remoteSmsHints.onJobsAvailable(pending) }
            }

            ServerEvent.SMS_JOB_CANCELLED -> {
                val messageId = envelope.stringPayload("messageId")
                scope.launch { remoteSmsHints.onJobCancelled(messageId) }
            }

            ServerEvent.DISCONNECT -> {
                closeCurrentSocket("server_disconnect")
            }

            else -> Unit
        }
    }

    private fun onWelcome(envelope: GatewayEnvelope, currentGeneration: Long) {
        val configElement = envelope.payload["configuration"] as? JsonObject
        val configuration = configElement?.let {
            runCatching {
                json.decodeFromJsonElement(GatewayConfigurationDto.serializer(), it)
            }.getOrNull()
        } ?: GatewayConfigurationDto(
            version = envelope.intPayload("configurationVersion") ?: 1,
            heartbeatIntervalSeconds = envelope.intPayload("heartbeatIntervalSeconds") ?: 30,
            heartbeatTimeoutSeconds = envelope.intPayload("heartbeatTimeoutSeconds") ?: 90,
        )
        scope.launch {
            repository.saveConfiguration(configuration)
            val connectionId = envelope.stringPayload("connectionId")
            val now = System.currentTimeMillis()
            publish(
                _state.value.copy(
                    state = GatewayState.READY,
                    connectionId = connectionId,
                    lastErrorCode = null,
                    lastErrorAt = null,
                    reconnectAttempt = 0,
                    lastConnectedAt = now,
                    lastHeartbeatAt = now,
                    configuration = configuration,
                ),
            )
            repository.recordEvent("CONNECTED", now, "protocol_v${envelope.version}")
            // Waking the sync worker here is safe: it re-evaluates the guard and
            // claims over HTTPS, so it can never send without local authorization.
            RemoteSmsSyncScheduler.enqueueNow(context)
        }
        socket.send(
            socketRef,
            newEnvelope(
                ClientEvent.CONFIG_APPLIED,
                buildJsonObject { put("version", configuration.version) },
            ),
        )
        socket.send(socketRef, newEnvelope(ClientEvent.READY))
        scope.launch {
            val simAvailable = selectedSimAvailable()
            socket.send(
                socketRef,
                newEnvelope(
                    ClientEvent.STATUS,
                    buildJsonObject {
                        put("gatewayState", "RUNNING")
                        put("gatewayEnabled", true)
                        put("smsPermissionGranted", permissions.status().canSendSms)
                        put("selectedSimAvailable", simAvailable)
                    },
                ),
            )
        }
        startHeartbeats(currentGeneration, configuration.heartbeatIntervalSeconds)
    }

    private fun onConfigUpdated(envelope: GatewayEnvelope) {
        val configElement = envelope.payload["configuration"] as? JsonObject ?: return
        val configuration = runCatching {
            json.decodeFromJsonElement(GatewayConfigurationDto.serializer(), configElement)
        }.getOrNull() ?: return
        scope.launch {
            repository.saveConfiguration(configuration)
            publish(_state.value.copy(configuration = configuration))
            socket.send(
                socketRef,
                newEnvelope(
                    ClientEvent.CONFIG_APPLIED,
                    buildJsonObject { put("version", configuration.version) },
                ),
            )
            repository.recordEvent("CONFIG_UPDATED", System.currentTimeMillis(), "v${configuration.version}")
        }
    }

    private fun onAdminPaused() {
        scope.launch {
            publish(_state.value.copy(adminPaused = true, manualEnabled = true))
            repository.recordEvent("ADMIN_PAUSED", System.currentTimeMillis())
        }
        intentActive.set(false)
        heartbeatJob?.cancel()
        closeCurrentSocket("admin_paused")
    }

    private fun onAdminResumed() {
        scope.launch {
            publish(_state.value.copy(adminPaused = false))
            repository.recordEvent("ADMIN_RESUMED", System.currentTimeMillis())
            if (_state.value.manualEnabled) {
                intentActive.set(true)
                startLoop()
            }
        }
    }

    private fun onRevoked() {
        intentActive.set(false)
        scope.launch {
            publish(_state.value.copy(state = GatewayState.REVOKED, manualEnabled = false))
            repository.recordEvent("REVOKED", System.currentTimeMillis())
        }
    }

    private fun startHeartbeats(currentGeneration: Long, intervalSeconds: Int) {
        heartbeatJob?.cancel()
        val interval = intervalSeconds.coerceIn(5, 300) * 1000L
        lastAckAt = System.currentTimeMillis()
        lastSentAt = 0
        missedHeartbeats = 0
        heartbeatJob = scope.launch {
            while (isActive && currentGeneration == generation && intentActive.get()) {
                delay(interval)
                val connectionId = _state.value.connectionId ?: break
                lastSentAt = System.currentTimeMillis()
                val sent = socket.send(
                    socketRef,
                    newEnvelope(
                        ClientEvent.HEARTBEAT,
                        buildJsonObject {
                            put("connectionId", connectionId)
                            put("gatewayEnabled", true)
                            put("smsPermissionGranted", permissions.status().canSendSms)
                            put("selectedSimAvailable", selectedSimAvailable())
                            put("networkType", networkType())
                            put("batteryLevel", batteryLevel())
                            put("isCharging", isCharging())
                        },
                    ),
                )
                if (!sent) break
                if (lastAckAt < lastSentAt) {
                    missedHeartbeats += 1
                    if (missedHeartbeats >= MISSED_HEARTBEATS_LIMIT) {
                        closeCurrentSocket("heartbeat_timeout")
                        break
                    }
                }
            }
        }
    }

    private fun onCommand(envelope: GatewayEnvelope) {
        val commandId = envelope.stringPayload("commandId") ?: return
        val type = envelope.stringPayload("type") ?: return
        scope.launch {
            repository.saveCommand(
                GatewayCommandEntity(
                    commandId = commandId,
                    type = type,
                    status = "RECEIVED",
                    receivedAt = System.currentTimeMillis(),
                ),
            )
            socket.send(
                socketRef,
                newEnvelope(
                    ClientEvent.COMMAND_ACK,
                    buildJsonObject { put("commandId", commandId) },
                    envelope.id,
                ),
            )
            val outcome = executeCommand(type)
            repository.saveCommand(
                GatewayCommandEntity(
                    commandId = commandId,
                    type = type,
                    status = if (outcome.error == null) "COMPLETED" else "FAILED",
                    receivedAt = System.currentTimeMillis(),
                    completedAt = System.currentTimeMillis(),
                    errorCode = outcome.error,
                ),
            )
            val result = buildJsonObject {
                put("commandId", commandId)
                put("status", if (outcome.error == null) "COMPLETED" else "FAILED")
                outcome.error?.let { put("errorCode", it) }
                put("result", outcome.result)
            }
            socket.send(
                socketRef,
                newEnvelope(ClientEvent.COMMAND_RESULT, result, envelope.id),
            )
            if (type == GatewayCommandType.PAUSE_GATEWAY) {
                closeCurrentSocket("admin_command_pause")
            }
        }
    }

    private data class CommandOutcome(val result: JsonObject, val error: String? = null)

    private suspend fun executeCommand(type: String): CommandOutcome {
        if (type !in GatewayCommandType.allowed) {
            return CommandOutcome(buildJsonObject { }, "GATEWAY_COMMAND_UNSUPPORTED")
        }
        return try {
            when (type) {
                GatewayCommandType.PING -> CommandOutcome(
                    buildJsonObject {
                        put("pong", true)
                        put("serverTimeRequest", Instant.now().toString())
                    },
                )

                GatewayCommandType.SYNC_CONFIGURATION -> {
                    val configuration = refreshConfiguration().getOrThrow()
                    CommandOutcome(buildJsonObject { put("version", configuration.version) })
                }

                GatewayCommandType.REPORT_CAPABILITIES -> {
                    val status = permissions.status()
                    val sims = runCatching { simProvider.subscriptions() }.getOrDefault(emptyList())
                    CommandOutcome(
                        buildJsonObject {
                            put("smsPermissionGranted", status.canSendSms)
                            put("activeSimCount", sims.count { it.isActive })
                        },
                    )
                }

                GatewayCommandType.REPORT_SIMS -> {
                    val sims = runCatching { simProvider.subscriptions() }.getOrDefault(emptyList())
                    CommandOutcome(buildJsonObject { put("sims", sims.size) })
                }

                GatewayCommandType.PAUSE_GATEWAY -> {
                    publish(_state.value.copy(adminPaused = true))
                    CommandOutcome(buildJsonObject { put("paused", true) })
                }

                GatewayCommandType.REQUEST_DIAGNOSTICS -> {
                    reportDiagnostics().getOrThrow()
                    CommandOutcome(buildJsonObject { put("uploaded", true) })
                }

                else -> CommandOutcome(buildJsonObject { }, "GATEWAY_COMMAND_UNSUPPORTED")
            }
        } catch (error: Exception) {
            CommandOutcome(
                buildJsonObject { },
                (error as? GatewayFailure)?.code ?: "GATEWAY_COMMAND_FAILED",
            )
        }
    }

    private suspend fun ensureAccessToken(): String? {
        val credentials = session.credentials()
            ?: return null
        val now = System.currentTimeMillis()
        if (credentials.expiresAtMillis - now > TOKEN_REFRESH_MARGIN_MS) {
            return credentials.accessToken
        }
        return if (singleFlightRefresh()) session.accessToken() else null
    }

    private suspend fun singleFlightRefresh(): Boolean = refreshMutex.withLock {
        when (refresher.refresh()) {
            DeviceRefreshOutcome.Success -> true
            DeviceRefreshOutcome.Retry -> {
                delay(REFRESH_RETRY_DELAY_MS)
                refresher.refresh() == DeviceRefreshOutcome.Success
            }

            else -> false
        }
    }

    private suspend fun transition(
        state: GatewayState,
        reason: String,
        lastDisconnectedAt: Long? = null,
    ) {
        val updated = _state.value.copy(
            state = state,
            lastDisconnectedAt = lastDisconnectedAt ?: _state.value.lastDisconnectedAt,
            connectionId = if (state == GatewayState.READY) _state.value.connectionId else null,
        )
        publish(updated)
        repository.recordEvent(state.name, System.currentTimeMillis(), reason.take(60))
    }

    private fun publish(updated: GatewayRuntimeState) {
        _state.value = updated
        scope.launch {
            runCatching {
                repository.saveState(
                    GatewayRuntimeStateEntity(
                        manualEnabled = updated.manualEnabled,
                        adminPaused = updated.adminPaused,
                        state = updated.state.name,
                        connectionId = updated.connectionId,
                        lastErrorCode = updated.lastErrorCode,
                        lastErrorAt = updated.lastErrorAt,
                        lastConnectedAt = updated.lastConnectedAt,
                        lastDisconnectedAt = updated.lastDisconnectedAt,
                        lastHeartbeatAt = updated.lastHeartbeatAt,
                        reconnectAttempt = updated.reconnectAttempt,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    private fun networkAvailable(): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun networkType(): String? {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return null
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
            else -> "unknown"
        }
    }

    private fun batteryLevel(): Int? {
        val manager = context.getSystemService(BatteryManager::class.java) ?: return null
        val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return level.takeIf { it in 0..100 }
    }

    private fun isCharging(): Boolean? {
        val intent: Intent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
        ) ?: return null
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        return status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
    }

    private suspend fun selectedSimAvailable(): Boolean {
        val selected = runCatching { settings.current().selectedSubscriptionId }.getOrNull()
            ?: return false
        val sims = runCatching { simProvider.subscriptions() }.getOrDefault(emptyList())
        return sims.any { it.subscriptionId == selected && it.isActive }
    }

    private fun registerNetworkCallback() {
        if (networkCallback != null) return
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (intentActive.get() && loopJob?.isActive != true) startLoop()
            }
        }
        runCatching { manager.registerDefaultNetworkCallback(callback) }
            .onSuccess { networkCallback = callback }
    }

    private fun unregisterNetworkCallback() {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        networkCallback?.let { runCatching { manager?.unregisterNetworkCallback(it) } }
        networkCallback = null
    }

    class GatewayFailure(val code: String) : Exception(code)

    private companion object {
        const val NETWORK_POLL_MS = 5_000L
        const val TOKEN_RETRY_DELAY_MS = 2_000L
        const val TOKEN_REFRESH_MARGIN_MS = 60_000L
        const val REFRESH_RETRY_DELAY_MS = 500L
        const val REPLACED_DELAY_MS = 5_000L
        const val MISSED_HEARTBEATS_LIMIT = 3
    }
}
