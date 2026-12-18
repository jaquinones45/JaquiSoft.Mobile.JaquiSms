package com.jaquisoft.jaquisms.features.gateway

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.database.entity.GatewayCommandEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayConnectionEventEntity
import com.jaquisoft.jaquisms.core.deviceauth.DeviceSessionManager
import com.jaquisoft.jaquisms.core.gateway.DeviceGatewayStatusDto
import com.jaquisoft.jaquisms.core.gateway.GatewayManager
import com.jaquisoft.jaquisms.core.gateway.GatewayRuntimeState
import com.jaquisoft.jaquisms.core.gateway.GatewayService
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.DeviceRepository
import com.jaquisoft.jaquisms.data.repository.GatewayRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GatewayStatusUiState(
    val runtime: GatewayRuntimeState = GatewayRuntimeState(),
    val serverStatus: DeviceGatewayStatusDto? = null,
    val events: List<GatewayConnectionEventEntity> = emptyList(),
    val commands: List<GatewayCommandEntity> = emptyList(),
    val busy: Boolean = false,
    val notice: Int? = null,
    val error: Boolean = false,
    val linkedDeviceId: String? = null,
    val canManageRemote: Boolean = false,
    val serverGatewayEnabled: Boolean? = null,
    val serverRemoteSmsAvailable: Boolean? = null,
    val serverAuthorizationLoading: Boolean = false,
    val serverAuthorizationBusy: Boolean = false,
    val serverAuthorizationError: AppErrorCode? = null,
)

@HiltViewModel
class GatewayStatusViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val manager: GatewayManager,
    private val repository: GatewayRepository,
    private val devices: DeviceRepository,
    private val deviceSession: DeviceSessionManager,
    private val session: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(GatewayStatusUiState())
    val state: StateFlow<GatewayStatusUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            manager.state.collect { runtime -> _state.update { it.copy(runtime = runtime) } }
        }
        viewModelScope.launch {
            repository.observeEvents(50).collect { events -> _state.update { it.copy(events = events) } }
        }
        viewModelScope.launch {
            repository.observeCommands(30).collect { commands ->
                _state.update { it.copy(commands = commands) }
            }
        }
        viewModelScope.launch {
            session.state.collect { auth ->
                _state.update {
                    it.copy(
                        canManageRemote = auth is AuthState.Authenticated &&
                            auth.activeAccount.role.permissions().contains("devices:manage"),
                    )
                }
            }
        }
        viewModelScope.launch {
            deviceSession.link.collect { link ->
                _state.update {
                    it.copy(
                        linkedDeviceId = link?.deviceId,
                        serverGatewayEnabled = if (link == null) null else it.serverGatewayEnabled,
                        serverRemoteSmsAvailable = if (link == null) null else it.serverRemoteSmsAvailable,
                    )
                }
                if (link != null) loadServerAuthorization()
            }
        }
        refresh()
    }

    fun setEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val accepted = manager.setManualEnabled(enabled)
            when {
                !accepted -> Unit
                enabled -> GatewayService.start(context)
                else -> GatewayService.stop(context)
            }
        }
    }

    fun setServerGatewayEnabled(enabled: Boolean) {
        val current = _state.value
        val deviceId = current.linkedDeviceId ?: return
        if (!current.canManageRemote || current.serverAuthorizationBusy) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    serverAuthorizationBusy = true,
                    serverAuthorizationError = null,
                )
            }
            when (val result = devices.updateSettings(deviceId, gatewayEnabled = enabled)) {
                is ApiResult.Success -> {
                    manager.refreshConfiguration()
                    _state.update {
                        it.copy(
                            serverAuthorizationBusy = false,
                            serverGatewayEnabled = result.value.settings.gatewayEnabled,
                            serverRemoteSmsAvailable = result.value.remoteSmsAvailable,
                            notice = if (result.value.settings.gatewayEnabled) {
                                R.string.gateway_remote_sms_authorized_notice
                            } else {
                                R.string.gateway_remote_sms_revoked_notice
                            },
                        )
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(
                        serverAuthorizationBusy = false,
                        serverAuthorizationError = result.error.code,
                    )
                }
            }
        }
    }

    private fun loadServerAuthorization() {
        val deviceId = _state.value.linkedDeviceId ?: return
        viewModelScope.launch {
            _state.update { it.copy(serverAuthorizationLoading = true) }
            val result = devices.detail(deviceId)
            if (_state.value.linkedDeviceId != deviceId) return@launch
            when (result) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        serverAuthorizationLoading = false,
                        serverGatewayEnabled = result.value.device.settings.gatewayEnabled,
                        serverRemoteSmsAvailable = result.value.device.remoteSmsAvailable,
                        serverAuthorizationError = null,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(
                        serverAuthorizationLoading = false,
                        serverAuthorizationError = result.error.code,
                    )
                }
            }
        }
    }

    fun retry() {
        manager.retryNow()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = false) }
            val status = (manager.fetchServerStatus() as? ApiResult.Success)?.value
            if (status == null) _state.update { it.copy(error = true) }
            manager.refreshConfiguration()
            _state.update { it.copy(serverStatus = status ?: it.serverStatus, busy = false) }
            loadServerAuthorization()
        }
    }

    fun uploadDiagnostics() {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val notice = if (manager.reportDiagnostics().isSuccess) {
                R.string.gateway_diagnostics_sent
            } else {
                R.string.gateway_diagnostics_failed
            }
            _state.update { it.copy(busy = false, notice = notice) }
        }
    }

    fun clearNotice() {
        _state.update { it.copy(notice = null) }
    }
}
