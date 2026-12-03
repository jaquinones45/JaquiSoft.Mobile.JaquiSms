package com.jaquisoft.jaquisms.features.devices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.deviceauth.DeviceContextManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.DeviceRegistrationRepository
import com.jaquisoft.jaquisms.data.repository.DeviceRepository
import com.jaquisoft.jaquisms.domain.model.DeviceConnectionStatus
import com.jaquisoft.jaquisms.domain.model.DeviceStatus
import com.jaquisoft.jaquisms.domain.model.DeviceSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DevicesUiState(
    val loading: Boolean = false,
    val error: AppErrorCode? = null,
    val devices: List<DeviceSummary> = emptyList(),
    val query: String = "",
    val statusFilter: DeviceStatus? = null,
    val connectionFilter: DeviceConnectionStatus? = null,
    val currentDeviceId: String? = null,
    val canManage: Boolean = false,
    val busyDeviceId: String? = null,
    val notice: Int? = null,
) {
    val filtered: List<DeviceSummary>
        get() {
            val text = query.trim()
            return devices.filter { device ->
                (statusFilter == null || device.status == statusFilter) &&
                    (connectionFilter == null || device.connectionStatus == connectionFilter) &&
                    (text.isBlank() ||
                        device.name.contains(text, ignoreCase = true) ||
                        device.id.contains(text, ignoreCase = true))
            }
        }

    val filtersActive: Boolean
        get() = statusFilter != null || connectionFilter != null
}

@HiltViewModel
class DevicesViewModel @Inject constructor(
    private val devices: DeviceRepository,
    private val registration: DeviceRegistrationRepository,
    private val session: SessionManager,
    private val deviceContext: DeviceContextManager,
) : ViewModel() {

    private val _state = MutableStateFlow(DevicesUiState())
    val state: StateFlow<DevicesUiState> = _state.asStateFlow()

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
                _state.update { it.copy(currentDeviceId = link?.deviceId) }
            }
        }
        load()
    }

    fun load() {
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = devices.list()) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, devices = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }

    fun setQuery(value: String) = _state.update { it.copy(query = value) }

    fun applyFilters(status: DeviceStatus?, connection: DeviceConnectionStatus?) =
        _state.update { it.copy(statusFilter = status, connectionFilter = connection) }

    fun clearFilters() = _state.update {
        it.copy(statusFilter = null, connectionFilter = null)
    }

    fun clearNotice() = _state.update { it.copy(notice = null) }

    fun pause(deviceId: String) = act(deviceId, R.string.device_paused_notice, pause = true)

    fun resume(deviceId: String) = act(deviceId, R.string.device_resumed_notice, pause = false)

    private fun act(deviceId: String, notice: Int, pause: Boolean) {
        if (_state.value.busyDeviceId != null) return
        viewModelScope.launch {
            _state.update { it.copy(busyDeviceId = deviceId) }
            val result = if (pause) devices.pause(deviceId) else devices.resume(deviceId)
            when (result) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        busyDeviceId = null,
                        notice = notice,
                        devices = current.devices.map {
                            if (it.id == deviceId) {
                                it.copy(status = result.value.status, connectionStatus = result.value.connectionStatus)
                            } else {
                                it
                            }
                        },
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busyDeviceId = null, error = result.error.code)
                }
            }
        }
    }

    fun revoke(deviceId: String) {
        if (_state.value.busyDeviceId != null) return
        viewModelScope.launch {
            _state.update { it.copy(busyDeviceId = deviceId) }
            when (val result = devices.revoke(deviceId)) {
                is ApiResult.Success -> {
                    if (deviceId == _state.value.currentDeviceId) registration.unlinkLocally()
                    _state.update { current ->
                        current.copy(
                            busyDeviceId = null,
                            notice = R.string.device_revoked_notice,
                            devices = current.devices.map {
                                if (it.id == deviceId) {
                                    it.copy(status = result.value.status, connectionStatus = result.value.connectionStatus)
                                } else {
                                    it
                                }
                            },
                        )
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busyDeviceId = null, error = result.error.code)
                }
            }
        }
    }

    fun rename(deviceId: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(busyDeviceId = deviceId) }
            when (val result = devices.update(deviceId, name = trimmed)) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        busyDeviceId = null,
                        notice = R.string.device_renamed_notice,
                        devices = current.devices.map {
                            if (it.id == deviceId) it.copy(name = result.value.name) else it
                        },
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busyDeviceId = null, error = result.error.code)
                }
            }
        }
    }
}
