package com.jaquisoft.jaquisms.features.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.data.repository.DashboardRepository
import com.jaquisoft.jaquisms.data.repository.MessageQuery
import com.jaquisoft.jaquisms.domain.model.ServerMessage
import dagger.hilt.android.lifecycle.HiltViewModel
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
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val items: List<ServerMessage> = emptyList(),
    val nextCursor: String? = null,
    val query: String = "",
    val status: ServerHistoryStatus = ServerHistoryStatus.ALL,
    val rangeDays: Int? = 30,
    val error: String? = null,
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
            rangeDays = savedStateHandle.get<Int>(KEY_RANGE).takeIf {
                savedStateHandle.contains(KEY_RANGE)
            } ?: 30,
        ),
    )
    val state: StateFlow<ServerHistoryUiState> = _state.asStateFlow()

    init {
        load(reset = true)
    }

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

    fun applyFilters() = load(reset = true)

    fun clearFilters() {
        _state.update {
            it.copy(
                query = "",
                status = ServerHistoryStatus.ALL,
                rangeDays = 30,
            )
        }
        savedStateHandle[KEY_QUERY] = ""
        savedStateHandle[KEY_STATUS] = ServerHistoryStatus.ALL.name
        savedStateHandle[KEY_RANGE] = 30
        load(reset = true)
    }

    fun loadMore() {
        val next = _state.value.nextCursor ?: return
        load(reset = false, cursor = next)
    }

    private fun load(reset: Boolean, cursor: String? = null) {
        val current = _state.value
        if (current.loading || current.loadingMore) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    loading = reset,
                    loadingMore = !reset,
                    error = null,
                )
            }
            val range = current.rangeDays
            val from = range?.let {
                Instant.now().minus(it.toLong(), ChronoUnit.DAYS).toString()
            }
            val result = dashboard.messages(
                MessageQuery(
                    status = current.status.apiValue,
                    search = current.query.trim().takeIf { it.isNotEmpty() },
                    from = from,
                    limit = 20,
                    cursor = if (reset) null else cursor,
                ),
            )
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
                        error = result.error.message,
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