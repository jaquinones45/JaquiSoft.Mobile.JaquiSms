package com.jaquisoft.jaquisms.features.gateway

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.database.entity.GatewayCommandEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayConnectionEventEntity
import com.jaquisoft.jaquisms.core.gateway.DeviceGatewayStatusDto
import com.jaquisoft.jaquisms.core.gateway.GatewayManager
import com.jaquisoft.jaquisms.core.gateway.GatewayRuntimeState
import com.jaquisoft.jaquisms.core.gateway.GatewayService
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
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
)

@HiltViewModel
class GatewayStatusViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val manager: GatewayManager,
    private val repository: GatewayRepository,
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
