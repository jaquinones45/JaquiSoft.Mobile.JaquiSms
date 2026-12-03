package com.jaquisoft.jaquisms.features.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.data.repository.DashboardRepository
import com.jaquisoft.jaquisms.data.repository.SmsMessageDetail
import com.jaquisoft.jaquisms.data.repository.SmsRepository
import com.jaquisoft.jaquisms.domain.model.ServerMessage
import com.jaquisoft.jaquisms.domain.model.ServerMessageEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ServerDetailUiState(
    val loading: Boolean = true,
    val message: ServerMessage? = null,
    val events: List<ServerMessageEvent> = emptyList(),
    val error: String? = null,
    val notice: String? = null,
    val cancelling: Boolean = false,
)

@HiltViewModel
class MessageDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val smsRepository: SmsRepository,
    private val dashboard: DashboardRepository,
) : ViewModel() {

    val messageId: String = savedStateHandle.get<String>("messageId").orEmpty()

    val detail: StateFlow<SmsMessageDetail?> = smsRepository.observeDetail(messageId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _server = MutableStateFlow(ServerDetailUiState())
    val server: StateFlow<ServerDetailUiState> = _server.asStateFlow()

    init {
        loadServer()
    }

    fun loadServer() {
        if (messageId.isBlank()) return
        viewModelScope.launch {
            _server.update { it.copy(loading = true, error = null) }
            val messageDeferred = async { dashboard.message(messageId) }
            val eventsDeferred = async { dashboard.messageEvents(messageId) }
            val message = messageDeferred.await()
            val events = eventsDeferred.await()
            if (message is ApiResult.Success) {
                _server.update {
                    it.copy(
                        loading = false,
                        message = message.value,
                        events = (events as? ApiResult.Success)?.value.orEmpty(),
                    )
                }
            } else {
                _server.update {
                    it.copy(
                        loading = false,
                        error = (message as? ApiResult.Failure)?.error?.message,
                    )
                }
            }
        }
    }

    fun cancel() {
        viewModelScope.launch { smsRepository.cancel(messageId) }
    }

    fun cancelServer() {
        val current = _server.value
        if (current.cancelling || current.message == null) return
        viewModelScope.launch {
            _server.update { it.copy(cancelling = true, notice = null) }
            when (val result = dashboard.cancel(messageId, null)) {
                is ApiResult.Success -> {
                    _server.update {
                        it.copy(cancelling = false, message = result.value, notice = "cancelled")
                    }
                    loadServer()
                }

                is ApiResult.Failure -> _server.update {
                    it.copy(
                        cancelling = false,
                        notice = "not_cancellable",
                    )
                }
            }
        }
    }

    fun clearNotice() {
        _server.update { it.copy(notice = null) }
    }
}