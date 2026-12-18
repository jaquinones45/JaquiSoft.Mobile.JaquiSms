package com.jaquisoft.jaquisms.features.devices

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.deviceauth.DeviceContextManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionManager
import com.jaquisoft.jaquisms.data.repository.DeviceRegistrationRepository
import com.jaquisoft.jaquisms.data.repository.DeviceRepository
import com.jaquisoft.jaquisms.data.repository.ApiKeyRepository
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.domain.model.ApiKeyInfo
import com.jaquisoft.jaquisms.domain.model.DeviceDetail
import com.jaquisoft.jaquisms.domain.model.DeviceSim
import com.jaquisoft.jaquisms.domain.model.DeviceStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DeviceDetailUiState(
    val loading: Boolean = true,
    val error: AppErrorCode? = null,
    val device: DeviceDetail? = null,
    val sims: List<DeviceSim> = emptyList(),
    val authorizedKeys: List<ApiKeyInfo> = emptyList(),
    val keysLoading: Boolean = false,
    val canManage: Boolean = false,
    val isCurrentDevice: Boolean = false,
    val busy: Boolean = false,
    val notice: Int? = null,
    val localEngineAvailable: Boolean = false,
    val engineEnabled: Boolean = true,
    val deleted: Boolean = false,
)

@HiltViewModel
class DeviceDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val devices: DeviceRepository,
    private val registration: DeviceRegistrationRepository,
    private val apiKeys: ApiKeyRepository,
    private val session: SessionManager,
    private val deviceContext: DeviceContextManager,
    private val permissions: SmsPermissionManager,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val deviceId: String = savedStateHandle.get<String>("deviceId").orEmpty()

    private val _state = MutableStateFlow(DeviceDetailUiState())
    val state: StateFlow<DeviceDetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            session.state.collect { auth ->
                _state.update {
                    it.copy(
                        canManage = auth is AuthState.Authenticated &&
                            auth.activeAccount.role.permissions().contains("devices:manage"),
                    )
                }
            }
        }
        viewModelScope.launch {
            deviceContext.link.collect { link ->
                _state.update { it.copy(isCurrentDevice = link?.deviceId == deviceId) }
            }
        }
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _state.update { it.copy(engineEnabled = settings.engineEnabled) }
            }
        }
        load()
    }

    fun load() {
        if (deviceId.isBlank()) {
            _state.update { it.copy(loading = false, error = AppErrorCode.DEVICE_NOT_FOUND) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = devices.detail(deviceId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        loading = false,
                        device = result.value.device,
                        sims = result.value.sims,
                        localEngineAvailable = permissions.canSendSms(),
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
            loadKeys()
        }
    }

    private suspend fun loadKeys() {
        _state.update { it.copy(keysLoading = true) }
        when (val result = apiKeys.list()) {
            is ApiResult.Success -> _state.update {
                it.copy(
                    keysLoading = false,
                    authorizedKeys = result.value.filter { key ->
                        key.deviceAccessMode.name == "ALL" || deviceId in key.allowedDeviceIds
                    },
                )
            }

            is ApiResult.Failure -> _state.update { it.copy(keysLoading = false) }
        }
    }

    fun clearNotice() = _state.update { it.copy(notice = null) }

    fun rename(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || _state.value.busy) return
        act(notice = R.string.device_renamed_notice) { devices.update(deviceId, name = trimmed) }
    }

    fun pause() = act(notice = R.string.device_paused_notice) { devices.pause(deviceId) }

    fun resume() = act(notice = R.string.device_resumed_notice) { devices.resume(deviceId) }

    fun revoke() {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            when (val result = devices.revoke(deviceId)) {
                is ApiResult.Success -> {
                    if (_state.value.isCurrentDevice) registration.unlinkLocally()
                    _state.update {
                        it.copy(
                            busy = false,
                            notice = R.string.device_revoked_notice,
                            device = result.value,
                        )
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    fun delete() {
        if (_state.value.busy) return
        if (_state.value.device?.status != DeviceStatus.REVOKED) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (val result = devices.delete(deviceId)) {
                is ApiResult.Success -> {
                    if (_state.value.isCurrentDevice) registration.unlinkLocally()
                    _state.update { it.copy(busy = false, deleted = true) }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    fun recoverCredentials() {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            when (val result = registration.recover(deviceId)) {
                is ApiResult.Success -> _state.update {
                    if (result.value.credentials != null) {
                        it.copy(busy = false, notice = R.string.device_credential_issued)
                    } else {
                        it.copy(
                            busy = false,
                            error = AppErrorCode.fromApi(result.value.reason),
                        )
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    fun setServerGatewayEnabled(enabled: Boolean) {
        val current = _state.value
        val device = current.device ?: return
        if (!current.canManage || current.busy) return
        if (device.status == DeviceStatus.REVOKED) return
        if (enabled && !device.remoteSmsAvailable) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (val result = devices.updateSettings(deviceId, gatewayEnabled = enabled)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        busy = false,
                        device = result.value,
                        notice = if (result.value.settings.gatewayEnabled) {
                            R.string.device_remote_sms_authorized_notice
                        } else {
                            R.string.device_remote_sms_revoked_notice
                        },
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    private fun act(
        notice: Int,
        request: suspend () -> ApiResult<DeviceDetail>,
    ) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            when (val result = request()) {
                is ApiResult.Success -> _state.update {
                    it.copy(busy = false, notice = notice, device = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    fun canRecoverCredentials(): Boolean {
        val device = _state.value.device ?: return false
        return _state.value.isCurrentDevice && device.status != DeviceStatus.REVOKED
    }
}
