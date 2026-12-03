package com.jaquisoft.jaquisms.features.pending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.data.repository.DashboardRepository
import com.jaquisoft.jaquisms.domain.model.ServerMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PendingUiState(
    val loading: Boolean = false,
    val items: List<ServerMessage> = emptyList(),
    val error: String? = null,
    val notice: String? = null,
    val cancellingId: String? = null,
)

@HiltViewModel
class PendingViewModel @Inject constructor(
    private val dashboard: DashboardRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PendingUiState())
    val state: StateFlow<PendingUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = dashboard.pendingMessages()) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, items = result.value.items)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.message)
                }
            }
        }
    }

    fun cancel(messageId: String, reason: String?, onDone: (Boolean) -> Unit) {
        if (_state.value.cancellingId != null) return
        viewModelScope.launch {
            _state.update { it.copy(cancellingId = messageId, notice = null) }
            when (val result = dashboard.cancel(messageId, reason)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            cancellingId = null,
                            items = it.items.filterNot { item -> item.messageId == messageId },
                            notice = "cancelled",
                        )
                    }
                    onDone(true)
                }

                is ApiResult.Failure -> {
                    _state.update {
                        it.copy(
                            cancellingId = null,
                            notice = if (it.items.any { item -> item.messageId == messageId }) {
                                "not_cancellable"
                            } else {
                                result.error.code.name
                            },
                        )
                    }
                    onDone(false)
                }
            }
        }
    }

    fun clearNotice() {
        _state.update { it.copy(notice = null) }
    }
}