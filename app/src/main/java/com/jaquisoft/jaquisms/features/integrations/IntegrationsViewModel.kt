package com.jaquisoft.jaquisms.features.integrations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.deviceauth.DeviceContextManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.network.devices.DeviceConnectionDto
import com.jaquisoft.jaquisms.data.repository.ApiKeyRepository
import com.jaquisoft.jaquisms.data.repository.DashboardRepository
import com.jaquisoft.jaquisms.data.repository.DeviceRepository
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.domain.model.ApiKeyInfo
import com.jaquisoft.jaquisms.domain.model.ApiKeyStatus
import com.jaquisoft.jaquisms.domain.model.DeviceAccessMode
import com.jaquisoft.jaquisms.domain.model.DeviceSummary
import com.jaquisoft.jaquisms.domain.model.FeatureFlags
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class IntegrationsUiState(
    val loading: Boolean = false,
    val error: AppErrorCode? = null,
    val devices: List<DeviceSummary> = emptyList(),
    val selectedDeviceId: String? = null,
    val currentDeviceId: String? = null,
    val apiKeys: List<ApiKeyInfo> = emptyList(),
    val keysLoading: Boolean = false,
    val canManage: Boolean = false,
    val busyKeyId: String? = null,
    val notice: Int? = null,
    val apiBaseUrl: String = "",
    val goToSecret: Boolean = false,
    val testingDeviceId: String? = null,
    val testResult: DeviceConnectionDto? = null,
    val features: FeatureFlags? = null,
) {
    val selectedDevice: DeviceSummary? get() = devices.firstOrNull { it.id == selectedDeviceId }

    val keysForDevice: List<ApiKeyInfo>
        get() = apiKeys.filter { key ->
            val deviceId = selectedDeviceId ?: return@filter true
            key.deviceAccessMode == DeviceAccessMode.ALL || deviceId in key.allowedDeviceIds
        }
}

@HiltViewModel
class IntegrationsViewModel @Inject constructor(
    private val devices: DeviceRepository,
    private val apiKeys: ApiKeyRepository,
    private val deviceContext: DeviceContextManager,
    private val session: SessionManager,
    private val settingsRepository: SettingsRepository,
    private val secretStore: ApiKeySecretStore,
    private val dashboard: DashboardRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(IntegrationsUiState())
    val state: StateFlow<IntegrationsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            session.state.collect { auth ->
                _state.update {
                    it.copy(
                        canManage = auth is AuthState.Authenticated &&
                            auth.activeAccount.role.permissions().contains("api_keys:manage"),
                    )
                }
            }
        }
        viewModelScope.launch {
            deviceContext.link.collect { link ->
                _state.update { current ->
                    current.copy(
                        currentDeviceId = link?.deviceId,
                        selectedDeviceId = current.selectedDeviceId
                            ?: current.devices.firstOrNull { it.id == link?.deviceId }?.id,
                    )
                }
            }
        }
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _state.update { it.copy(apiBaseUrl = settings.apiBaseUrl) }
            }
        }
        load()
        loadFeatures()
    }

    private fun loadFeatures() {
        viewModelScope.launch {
            when (val result = dashboard.features()) {
                is ApiResult.Success -> _state.update { it.copy(features = result.value) }
                is ApiResult.Failure -> Unit
            }
        }
    }

    fun load() {
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val devicesResult = devices.list()) {
                is ApiResult.Success -> {
                    _state.update { current ->
                        val selected = current.selectedDeviceId
                            ?.takeIf { id -> devicesResult.value.any { it.id == id } }
                            ?: current.currentDeviceId
                                ?.takeIf { id -> devicesResult.value.any { it.id == id } }
                            ?: devicesResult.value.firstOrNull()?.id
                        current.copy(loading = false, devices = devicesResult.value, selectedDeviceId = selected)
                    }
                }

                is ApiResult.Failure -> {
                    _state.update { it.copy(loading = false, error = devicesResult.error.code) }
                    return@launch
                }
            }
            loadKeys()
        }
    }

    fun loadKeys() {
        if (_state.value.keysLoading) return
        viewModelScope.launch {
            _state.update { it.copy(keysLoading = true) }
            when (val result = apiKeys.list()) {
                is ApiResult.Success -> _state.update {
                    it.copy(keysLoading = false, apiKeys = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(keysLoading = false, error = result.error.code)
                }
            }
        }
    }

    fun selectDevice(deviceId: String) = _state.update { it.copy(selectedDeviceId = deviceId) }

    fun testConnection(deviceId: String) {
        if (_state.value.testingDeviceId != null) return
        viewModelScope.launch {
            _state.update { it.copy(testingDeviceId = deviceId, testResult = null) }
            when (val result = devices.connection(deviceId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(testingDeviceId = null, testResult = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(testingDeviceId = null, notice = R.string.integrations_test_failed)
                }
            }
        }
    }

    fun clearNotice() = _state.update { it.copy(notice = null) }

    fun consumeSecretNavigation() = _state.update { it.copy(goToSecret = false) }

    fun pauseKey(apiKeyId: String) = keyAction(apiKeyId, R.string.apikey_paused_notice) {
        apiKeys.pause(apiKeyId)
    }

    fun resumeKey(apiKeyId: String) = keyAction(apiKeyId, R.string.apikey_resumed_notice) {
        apiKeys.resume(apiKeyId)
    }

    private fun keyAction(
        apiKeyId: String,
        notice: Int,
        request: suspend () -> ApiResult<ApiKeyInfo>,
    ) {
        if (_state.value.busyKeyId != null) return
        viewModelScope.launch {
            _state.update { it.copy(busyKeyId = apiKeyId) }
            when (val result = request()) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        busyKeyId = null,
                        notice = notice,
                        apiKeys = current.apiKeys.map {
                            if (it.id == apiKeyId) result.value else it
                        },
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busyKeyId = null, error = result.error.code)
                }
            }
        }
    }

    fun revokeKey(apiKeyId: String) {
        if (_state.value.busyKeyId != null) return
        viewModelScope.launch {
            _state.update { it.copy(busyKeyId = apiKeyId) }
            when (val result = apiKeys.revoke(apiKeyId)) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        busyKeyId = null,
                        notice = R.string.apikey_revoked_notice,
                        apiKeys = current.apiKeys.map {
                            if (it.id == apiKeyId) {
                                it.copy(status = ApiKeyStatus.REVOKED)
                            } else {
                                it
                            }
                        },
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busyKeyId = null, error = result.error.code)
                }
            }
        }
    }

    fun rotateKey(apiKeyId: String) {
        if (_state.value.busyKeyId != null) return
        viewModelScope.launch {
            _state.update { it.copy(busyKeyId = apiKeyId) }
            when (val result = apiKeys.rotate(apiKeyId)) {
                is ApiResult.Success -> {
                    secretStore.put(result.value)
                    _state.update { it.copy(busyKeyId = null) }
                    loadKeys()
                    _state.update { it.copy(goToSecret = true) }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busyKeyId = null, error = result.error.code)
                }
            }
        }
    }
}
