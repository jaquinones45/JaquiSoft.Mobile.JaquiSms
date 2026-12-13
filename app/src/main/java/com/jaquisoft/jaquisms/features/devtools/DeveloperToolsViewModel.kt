package com.jaquisoft.jaquisms.features.devtools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.data.repository.DashboardRepository
import com.jaquisoft.jaquisms.domain.model.FeatureFlags
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DeveloperToolsUiState(
    val flags: FeatureFlags = FeatureFlags(),
    val loading: Boolean = true,
)

@HiltViewModel
class DeveloperToolsViewModel @Inject constructor(
    private val dashboard: DashboardRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(DeveloperToolsUiState())
    val state: StateFlow<DeveloperToolsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            when (val result = dashboard.features()) {
                is ApiResult.Success -> _state.update { it.copy(flags = result.value, loading = false) }
                is ApiResult.Failure -> _state.update { it.copy(loading = false) }
            }
        }
    }
}
