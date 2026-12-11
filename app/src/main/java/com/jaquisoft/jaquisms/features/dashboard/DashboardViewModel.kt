package com.jaquisoft.jaquisms.features.dashboard

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AccountRole
import com.jaquisoft.jaquisms.core.auth.AccountSummary
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.deviceauth.DeviceContextManager
import com.jaquisoft.jaquisms.core.gateway.GatewayManager
import com.jaquisoft.jaquisms.core.gateway.GatewayRuntimeState
import com.jaquisoft.jaquisms.core.gateway.GatewayService
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.permissions.SimProvider
import com.jaquisoft.jaquisms.core.permissions.SimSelection
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionManager
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionStatus
import com.jaquisoft.jaquisms.core.utils.NetworkMonitor
import com.jaquisoft.jaquisms.core.websocket.ConnectionState
import com.jaquisoft.jaquisms.core.websocket.GatewayWebSocketClient
import com.jaquisoft.jaquisms.data.repository.ApiKeyRepository
import com.jaquisoft.jaquisms.data.repository.DashboardRepository
import com.jaquisoft.jaquisms.data.repository.DeviceRepository
import com.jaquisoft.jaquisms.data.repository.HealthRepository
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.data.repository.SmsRepository
import com.jaquisoft.jaquisms.data.repository.SmsStats
import com.jaquisoft.jaquisms.domain.model.ActivityEntry
import com.jaquisoft.jaquisms.domain.model.ApiKeyStatus
import com.jaquisoft.jaquisms.domain.model.DashboardDevice
import com.jaquisoft.jaquisms.domain.model.DashboardSummary
import com.jaquisoft.jaquisms.domain.model.FeatureFlags
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

data class DashboardUiState(
    val checking: Boolean = false,
    val apiStatus: String? = null,
    val apiVersion: String? = null,
    val apiError: String? = null,
    val permission: SmsPermissionStatus? = null,
    val engineEnabled: Boolean = true,
    val sims: List<SimSubscription> = emptyList(),
    val selectedSimId: Int? = null,
    val selectedSim: SimSubscription? = null,
    val simMissing: Boolean = false,
    val stats: SmsStats = SmsStats(),
    val lastCheckedAt: Long? = null,
    val lastRecoveryAt: Long? = null,
    val wsState: ConnectionState = ConnectionState.DISCONNECTED,
    val online: Boolean = true,
    val userName: String = "",
    val userEmail: String = "",
    val accountName: String = "",
    val role: AccountRole? = null,
    val permissions: Set<String> = emptySet(),
    val accounts: List<AccountSummary> = emptyList(),
    val linkedDeviceId: String? = null,
    val deviceCount: Int? = null,
    val activeKeyCount: Int? = null,
    val gateway: GatewayRuntimeState = GatewayRuntimeState(),
    val serverSummary: DashboardSummary? = null,
    val serverDevices: List<DashboardDevice> = emptyList(),
    val activity: List<ActivityEntry> = emptyList(),
    val features: FeatureFlags? = null,
    val serverError: String? = null,
) {
    val canSendSms: Boolean get() = "sms:send" in permissions

    val canManageKeys: Boolean get() = "api_keys:manage" in permissions

    val engineAvailable: Boolean
        get() = permission?.telephonyAvailable == true && permission?.canSendSms == true
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val healthRepository: HealthRepository,
    private val settingsRepository: SettingsRepository,
    private val smsRepository: SmsRepository,
    private val permissions: SmsPermissionManager,
    private val simProvider: SimProvider,
    private val networkMonitor: NetworkMonitor,
    private val session: SessionManager,
    private val deviceContext: DeviceContextManager,
    private val devices: DeviceRepository,
    private val apiKeys: ApiKeyRepository,
    private val dashboard: DashboardRepository,
    private val gateway: GatewayManager,
    webSocketClient: GatewayWebSocketClient,
) : ViewModel() {

    private val _state = MutableStateFlow(DashboardUiState())
    val state: StateFlow<DashboardUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            session.state.collect { auth ->
                if (auth is AuthState.Authenticated) {
                    _state.update {
                        it.copy(
                            userName = auth.user.displayName.ifBlank { auth.user.email },
                            userEmail = auth.user.email,
                            accountName = auth.activeAccount.name,
                            role = auth.activeAccount.role,
                            permissions = auth.activeAccount.role.permissions(),
                            accounts = auth.accounts,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            smsRepository.observeStats(startOfToday()).collect { stats ->
                _state.update { it.copy(stats = stats) }
            }
        }
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _state.update {
                    it.copy(
                        engineEnabled = settings.engineEnabled,
                        lastCheckedAt = settings.lastDiagnosticAt,
                        lastRecoveryAt = settings.lastRecoveryAt,
                    )
                }
            }
        }
        viewModelScope.launch {
            webSocketClient.state.collect { ws -> _state.update { it.copy(wsState = ws) } }
        }
        viewModelScope.launch {
            deviceContext.link.collect { link ->
                _state.update { it.copy(linkedDeviceId = link?.deviceId) }
            }
        }
        viewModelScope.launch {
            gateway.state.collect { runtime -> _state.update { it.copy(gateway = runtime) } }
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

            var selected = settings.selectedSubscriptionId
            var missing = false
            if (permission.telephonyAvailable && permission.canReadSims) {
                when (val selection = simProvider.select(selected)) {
                    is SimSelection.Selected -> selected = selection.subscription.subscriptionId
                    is SimSelection.Missing -> missing = true
                    SimSelection.NotSelected -> selected = sims.firstOrNull()?.subscriptionId
                    SimSelection.NoSims -> selected = null
                }
            }

            val connectivity = if (online) {
                healthRepository.check(settings.apiBaseUrl)
            } else {
                com.jaquisoft.jaquisms.core.network.ApiConnectivity(
                    reachable = false,
                    status = null,
                    version = null,
                    error = "offline",
                )
            }
            var deviceCount = _state.value.deviceCount
            var activeKeyCount = _state.value.activeKeyCount
            var serverSummary = _state.value.serverSummary
            var serverDevices = _state.value.serverDevices
            var activity = _state.value.activity
            var features = _state.value.features
            var serverError: String? = null
            if (online) {
                when (val result = devices.list()) {
                    is ApiResult.Success -> deviceCount = result.value.size
                    is ApiResult.Failure -> Unit
                }
                when (val result = apiKeys.list()) {
                    is ApiResult.Success ->
                        activeKeyCount = result.value.count { it.status == ApiKeyStatus.ACTIVE }

                    is ApiResult.Failure -> Unit
                }
                when (val result = dashboard.summary()) {
                    is ApiResult.Success -> serverSummary = result.value
                    is ApiResult.Failure ->
                        serverError = result.error.message
                            ?: context.getString(R.string.dashboard_server_error)
                }
                when (val result = dashboard.devices()) {
                    is ApiResult.Success -> serverDevices = result.value
                    is ApiResult.Failure -> Unit
                }
                when (val result = dashboard.activity(8)) {
                    is ApiResult.Success -> activity = result.value
                    is ApiResult.Failure -> Unit
                }
                when (val result = dashboard.features()) {
                    is ApiResult.Success -> features = result.value
                    is ApiResult.Failure -> Unit
                }
            }
            val checkedAt = System.currentTimeMillis()
            settingsRepository.recordDiagnosticCheck(checkedAt)

            _state.update {
                it.copy(
                    checking = false,
                    online = online,
                    permission = permission,
                    sims = sims,
                    selectedSimId = selected,
                    selectedSim = sims.firstOrNull { sim -> sim.subscriptionId == selected },
                    simMissing = missing,
                    apiStatus = connectivity.status
                        ?: if (!connectivity.reachable) "unavailable" else null,
                    apiVersion = connectivity.version,
                    apiError = connectivity.error,
                    lastCheckedAt = checkedAt,
                    deviceCount = deviceCount,
                    activeKeyCount = activeKeyCount,
                    serverSummary = serverSummary,
                    serverDevices = serverDevices,
                    activity = activity,
                    features = features,
                    serverError = serverError,
                )
            }
        }
    }

    fun selectAccount(accountId: String) {
        session.selectAccount(accountId)
    }

    fun setGatewayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val accepted = gateway.setManualEnabled(enabled)
            when {
                !accepted -> Unit
                enabled -> GatewayService.start(context)
                else -> GatewayService.stop(context)
            }
        }
    }

    fun retryGateway() = gateway.retryNow()

    fun selectSim(subscriptionId: Int) {
        viewModelScope.launch {
            settingsRepository.setSelectedSubscriptionId(subscriptionId)
            _state.update { it.copy(selectedSimId = subscriptionId) }
        }
    }

    fun requiredPermissions(): Array<String> = permissions.requiredPermissions()

    fun openAppSettings() = permissions.openAppSettings()

    companion object {
        fun startOfToday(): Long = Instant.now()
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }
}