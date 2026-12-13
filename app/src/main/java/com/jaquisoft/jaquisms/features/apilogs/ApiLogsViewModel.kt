package com.jaquisoft.jaquisms.features.apilogs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.ApiLogsRepository
import com.jaquisoft.jaquisms.data.repository.DashboardRepository
import com.jaquisoft.jaquisms.domain.model.ApiLogQuery
import com.jaquisoft.jaquisms.domain.model.ApiRequestLog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ApiLogsUiState(
    val enabled: Boolean? = null,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: AppErrorCode? = null,
    val items: List<ApiRequestLog> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val environment: String? = null,
    val pathQuery: String = "",
) {
    val canLoadMore: Boolean get() = items.size < total
}

@HiltViewModel
class ApiLogsViewModel @Inject constructor(
    private val logs: ApiLogsRepository,
    private val dashboard: DashboardRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ApiLogsUiState())
    val state: StateFlow<ApiLogsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val enabled = when (val result = dashboard.features()) {
                is ApiResult.Success -> result.value.apiLogsEnabled
                is ApiResult.Failure -> false
            }
            _state.update { it.copy(enabled = enabled) }
            if (enabled) load(reset = true)
        }
    }

    fun setEnvironment(environment: String?) {
        if (_state.value.environment == environment) return
        _state.update { it.copy(environment = environment) }
        load(reset = true)
    }

    fun setPathQuery(value: String) {
        _state.update { it.copy(pathQuery = value) }
    }

    fun search() = load(reset = true)

    fun refresh() = load(reset = true)

    fun loadMore() {
        val current = _state.value
        if (current.loading || current.loadingMore || !current.canLoadMore) return
        load(reset = false)
    }

    private fun load(reset: Boolean) {
        val current = _state.value
        if (current.enabled != true) return
        if (current.loading || current.loadingMore) return
        val page = if (reset) 1 else current.page + 1
        _state.update {
            it.copy(
                loading = reset,
                loadingMore = !reset,
                error = null,
            )
        }
        viewModelScope.launch {
            when (
                val result = logs.list(
                    ApiLogQuery(
                        environment = current.environment,
                        path = current.pathQuery.ifBlank { null },
                        page = page,
                        limit = PAGE_SIZE,
                    ),
                )
            ) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        loading = false,
                        loadingMore = false,
                        items = if (reset) result.value.items else it.items + result.value.items,
                        total = result.value.total,
                        page = result.value.page,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, loadingMore = false, error = result.error.code)
                }
            }
        }
    }

    private companion object {
        const val PAGE_SIZE = 20
    }
}
