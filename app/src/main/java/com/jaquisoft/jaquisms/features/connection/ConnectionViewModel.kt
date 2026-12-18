package com.jaquisoft.jaquisms.features.connection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.deviceauth.DeviceContextManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.ApiKeyRepository
import com.jaquisoft.jaquisms.data.repository.ConnectRepository
import com.jaquisoft.jaquisms.data.repository.DeviceRepository
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.domain.model.ApiKeyInfo
import com.jaquisoft.jaquisms.domain.model.ApiKeyStatus
import com.jaquisoft.jaquisms.domain.model.ConnectConnectionInfo
import com.jaquisoft.jaquisms.domain.model.DeviceAccessMode
import com.jaquisoft.jaquisms.domain.model.DeviceSummary
import com.jaquisoft.jaquisms.domain.model.IntegrationApplication
import com.jaquisoft.jaquisms.features.connect.CONNECT_PERMISSION
import com.jaquisoft.jaquisms.features.integrations.ApiKeySecretStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConnectionUiState(
    val loading: Boolean = true,
    val error: AppErrorCode? = null,
    val devices: List<DeviceSummary> = emptyList(),
    val selectedDeviceId: String? = null,
    val apiKeys: List<ApiKeyInfo> = emptyList(),
    val integrations: List<IntegrationApplication> = emptyList(),
    val integrationsLoading: Boolean = true,
    val integrationsError: AppErrorCode? = null,
    val apiBaseUrl: String = "",
    val canManage: Boolean = false,
    val canConnect: Boolean = false,
    val connectConnections: List<ConnectConnectionInfo> = emptyList(),
    val connectLoading: Boolean = true,
    val connectError: AppErrorCode? = null,
    val busy: Boolean = false,
    val goToSecret: Boolean = false,
) {
    val selectedDevice: DeviceSummary?
        get() = devices.firstOrNull { it.id == selectedDeviceId }

    val keysForDevice: List<ApiKeyInfo>
        get() = apiKeys.filter { key ->
            val deviceId = selectedDeviceId ?: return@filter true
            key.deviceAccessMode == DeviceAccessMode.ALL || deviceId in key.allowedDeviceIds
        }

    val primaryKey: ApiKeyInfo?
        get() = keysForDevice.firstOrNull { it.status == ApiKeyStatus.ACTIVE }
            ?: keysForDevice.firstOrNull()
}

@HiltViewModel
class ConnectionViewModel @Inject constructor(
    private val devices: DeviceRepository,
    private val apiKeys: ApiKeyRepository,
    private val connect: ConnectRepository,
    private val deviceContext: DeviceContextManager,
    private val session: SessionManager,
    private val settings: SettingsRepository,
    private val secretStore: ApiKeySecretStore,
) : ViewModel() {

    private val _state = MutableStateFlow(ConnectionUiState())
    val state: StateFlow<ConnectionUiState> = _state.asStateFlow()
    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            session.state.collect { auth ->
                _state.update {
                    it.copy(
                        canManage = auth is AuthState.Authenticated &&
                            auth.activeAccount.role.permissions().contains("api_keys:manage"),
                        canConnect = auth is AuthState.Authenticated &&
                            auth.activeAccount.role.permissions().contains(CONNECT_PERMISSION),
                    )
                }
            }
        }
        viewModelScope.launch {
            settings.settings.collect { current ->
                _state.update { it.copy(apiBaseUrl = current.apiBaseUrl) }
            }
        }
        viewModelScope.launch {
            deviceContext.link.collect { link ->
                _state.update { current ->
                    current.copy(
                        selectedDeviceId = current.selectedDeviceId
                            ?: current.devices.firstOrNull { it.id == link?.deviceId }?.id
                            ?: link?.deviceId,
                    )
                }
            }
        }
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    loading = true,
                    error = null,
                    integrationsLoading = true,
                    integrationsError = null,
                    connectLoading = true,
                    connectError = null,
                )
            }
            launch {
                when (val result = apiKeys.applications()) {
                    is ApiResult.Success -> _state.update {
                        it.copy(integrationsLoading = false, integrations = result.value)
                    }
                    is ApiResult.Failure -> _state.update {
                        it.copy(integrationsLoading = false, integrationsError = result.error.code)
                    }
                }
            }
            val auth = session.state.value as? AuthState.Authenticated
            if (auth?.activeAccount?.role?.permissions()?.contains(CONNECT_PERMISSION) == true) {
                launch {
                    when (val result = connect.listConnections()) {
                        is ApiResult.Success -> _state.update {
                            it.copy(connectLoading = false, connectConnections = result.value)
                        }
                        is ApiResult.Failure -> _state.update {
                            it.copy(connectLoading = false, connectError = result.error.code)
                        }
                    }
                }
            } else {
                _state.update { it.copy(connectLoading = false) }
            }
            if (auth?.activeAccount?.role?.permissions()?.contains("api_keys:manage") == true) {
                launch {
                    when (val result = apiKeys.list()) {
                        is ApiResult.Success -> _state.update { it.copy(apiKeys = result.value) }
                        is ApiResult.Failure -> _state.update { it.copy(error = result.error.code) }
                    }
                }
            }
            when (val result = devices.list()) {
                is ApiResult.Success -> {
                    _state.update { current ->
                        val selected = current.selectedDeviceId
                            ?.takeIf { id -> result.value.any { it.id == id } }
                            ?: result.value.firstOrNull()?.id
                        current.copy(loading = false, devices = result.value, selectedDeviceId = selected)
                    }
                }

                is ApiResult.Failure -> {
                    _state.update { it.copy(loading = false, error = result.error.code) }
                }
            }
        }
    }

    fun selectDevice(deviceId: String) = _state.update { it.copy(selectedDeviceId = deviceId) }

    fun replacePrimaryKey() {
        val key = _state.value.primaryKey ?: return
        if (!key.isMutable || _state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            when (val result = apiKeys.rotate(key.id)) {
                is ApiResult.Success -> {
                    secretStore.put(result.value)
                    _state.update { it.copy(busy = false, goToSecret = true) }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    fun consumeSecretNavigation() = _state.update { it.copy(goToSecret = false) }
}
