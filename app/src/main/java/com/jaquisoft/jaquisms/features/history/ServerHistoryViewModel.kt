package com.jaquisoft.jaquisms.features.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.DashboardRepository
import com.jaquisoft.jaquisms.data.repository.MessageQuery
import com.jaquisoft.jaquisms.domain.model.ServerMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject

enum class ServerHistoryStatus(val label: String, val apiValue: String?) {
    ALL("all", null),
    PENDING("pending", DashboardRepository.PENDING_STATUSES),
    DELIVERED("delivered", "DELIVERED"),
    FAILED("failed", "FAILED"),
    CANCELLED("cancelled", "CANCELLED"),
    UNKNOWN("unknown", "UNKNOWN"),
}

data class ServerHistoryUiState(
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val items: List<ServerMessage> = emptyList(),
    val nextCursor: String? = null,
    val query: String = "",
    val status: ServerHistoryStatus = ServerHistoryStatus.ALL,
    val rangeDays: Int? = null,
    val error: AppErrorCode? = null,
)

@HiltViewModel
class ServerHistoryViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val dashboard: DashboardRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(
        ServerHistoryUiState(
            query = savedStateHandle.get<String>(KEY_QUERY).orEmpty(),
            status = savedStateHandle.get<String>(KEY_STATUS)
                ?.let { stored -> ServerHistoryStatus.entries.firstOrNull { it.name == stored } }
                ?: ServerHistoryStatus.ALL,
            rangeDays = savedStateHandle.get<Int>(KEY_RANGE),
        ),
    )
    val state: StateFlow<ServerHistoryUiState> = _state.asStateFlow()

    private var request: Job? = null
    private var appliedQuery: MessageQuery? = null

    fun setQuery(value: String) {
        _state.update { it.copy(query = value) }
        savedStateHandle[KEY_QUERY] = value
    }

    fun setStatus(status: ServerHistoryStatus) {
        _state.update { it.copy(status = status) }
        savedStateHandle[KEY_STATUS] = status.name
    }

    fun setRangeDays(days: Int?) {
        _state.update { it.copy(rangeDays = days) }
        savedStateHandle[KEY_RANGE] = days
    }

    fun applyFilters() {
        val current = _state.value
        val query = MessageQuery(
            status = current.status.apiValue,
            search = current.query.trim().ifBlank { null },
            from = current.rangeDays?.let { Instant.now().minus(it.toLong(), ChronoUnit.DAYS).toString() },
            limit = 20,
        )
        request?.cancel()
        appliedQuery = query
        load(query)
    }

    fun clearFilters() {
        _state.update {
            it.copy(
                query = "",
                status = ServerHistoryStatus.ALL,
                rangeDays = null,
            )
        }
        savedStateHandle[KEY_QUERY] = ""
        savedStateHandle[KEY_STATUS] = ServerHistoryStatus.ALL.name
        savedStateHandle.remove<Int>(KEY_RANGE)
        applyFilters()
    }

    fun loadMore() {
        val next = _state.value.nextCursor ?: return
        val query = appliedQuery ?: return
        if (request?.isActive == true) return
        load(query.copy(cursor = next))
    }

    private fun load(query: MessageQuery) {
        val reset = query.cursor == null
        _state.update {
            it.copy(
                loading = reset,
                loadingMore = !reset,
                items = if (reset) emptyList() else it.items,
                nextCursor = if (reset) null else it.nextCursor,
                error = null,
            )
        }
        request = viewModelScope.launch {
            val result = dashboard.messages(query)
            when (result) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        loading = false,
                        loadingMore = false,
                        items = if (reset) {
                            result.value.items
                        } else {
                            it.items + result.value.items
                        },
                        nextCursor = result.value.nextCursor,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(
                        loading = false,
                        loadingMore = false,
                        error = result.error.code,
                    )
                }
            }
        }
    }

    companion object {
        private const val KEY_QUERY = "server_history_query"
        private const val KEY_STATUS = "server_history_status"
        private const val KEY_RANGE = "server_history_range"
    }
}
