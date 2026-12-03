package com.jaquisoft.jaquisms.features.diagnostics

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.BuildConfig
import com.jaquisoft.jaquisms.core.network.ApiConnectivity
import com.jaquisoft.jaquisms.core.permissions.SimProvider
import com.jaquisoft.jaquisms.core.permissions.SimSelection
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionManager
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionStatus
import com.jaquisoft.jaquisms.core.utils.NetworkMonitor
import com.jaquisoft.jaquisms.core.websocket.ConnectionState
import com.jaquisoft.jaquisms.core.websocket.GatewayWebSocketClient
import com.jaquisoft.jaquisms.data.repository.HealthRepository
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DiagnosticsUiState(
    val manufacturer: String = Build.MANUFACTURER,
    val model: String = Build.MODEL,
    val androidVersion: String = Build.VERSION.RELEASE,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val telephonyAvailable: Boolean = false,
    val simCount: Int = 0,
    val permission: SmsPermissionStatus? = null,
    val engineEnabled: Boolean = true,
    val selectedSim: SimSubscription? = null,
    val simMissing: Boolean = false,
    val lastRecoveryAt: Long? = null,
    val online: Boolean = false,
    val apiStatus: String? = null,
    val apiVersion: String? = null,
    val wsState: ConnectionState = ConnectionState.DISCONNECTED,
    val batteryOptimized: Boolean? = null,
    val checking: Boolean = false,
) {
    val smsCompatible: Boolean
        get() = telephonyAvailable && simCount > 0 && permission?.canSendSms == true
}

@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val healthRepository: HealthRepository,
    private val settingsRepository: SettingsRepository,
    private val permissions: SmsPermissionManager,
    private val simProvider: SimProvider,
    private val networkMonitor: NetworkMonitor,
    webSocketClient: GatewayWebSocketClient,
) : ViewModel() {

    private val _state = MutableStateFlow(DiagnosticsUiState())
    val state: StateFlow<DiagnosticsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            webSocketClient.state.collect { ws -> _state.update { it.copy(wsState = ws) } }
        }
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _state.update {
                    it.copy(
                        engineEnabled = settings.engineEnabled,
                        lastRecoveryAt = settings.lastRecoveryAt,
                    )
                }
            }
        }
        refresh(null)
    }

    fun refresh(activity: Activity?) {
        if (_state.value.checking) return
        viewModelScope.launch {
            _state.update { it.copy(checking = true) }

            val settings = settingsRepository.current()
            val online = networkMonitor.isOnline()
            val permission = permissions.status(activity)
            val sims = if (permission.telephonyAvailable && permission.canReadSims) {
                simProvider.subscriptions()
            } else {
                emptyList()
            }
            var selected: SimSubscription? = null
            var missing = false
            if (permission.telephonyAvailable && permission.canReadSims) {
                when (val selection = simProvider.select(settings.selectedSubscriptionId)) {
                    is SimSelection.Selected -> selected = selection.subscription
                    is SimSelection.Missing -> missing = true
                    SimSelection.NotSelected, SimSelection.NoSims -> Unit
                }
            }

            val connectivity = if (online) {
                healthRepository.check(settings.apiBaseUrl)
            } else {
                ApiConnectivity(reachable = false, status = null, version = null, error = "offline")
            }

            _state.update {
                it.copy(
                    checking = false,
                    telephonyAvailable = permission.telephonyAvailable,
                    simCount = sims.size,
                    permission = permission,
                    selectedSim = selected,
                    simMissing = missing,
                    online = online,
                    apiStatus = connectivity.status
                        ?: if (!connectivity.reachable) "unavailable" else null,
                    apiVersion = connectivity.version,
                    batteryOptimized = batteryOptimized(),
                )
            }
        }
    }

    private fun batteryOptimized(): Boolean? = runCatching {
        val powerManager = context.getSystemService(PowerManager::class.java) ?: return null
        !powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }.getOrNull()
}