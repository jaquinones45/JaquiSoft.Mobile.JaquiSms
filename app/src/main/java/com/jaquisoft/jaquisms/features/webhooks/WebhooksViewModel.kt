package com.jaquisoft.jaquisms.features.webhooks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.WebhookRepository
import com.jaquisoft.jaquisms.domain.model.WebhookInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WebhooksUiState(
    val loading: Boolean = false,
    val error: AppErrorCode? = null,
    val webhooks: List<WebhookInfo> = emptyList(),
    val canManage: Boolean = false,
)

@HiltViewModel
class WebhooksViewModel @Inject constructor(
    private val webhooks: WebhookRepository,
    session: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(WebhooksUiState())
    val state: StateFlow<WebhooksUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            session.state.collect { auth ->
                _state.update {
                    it.copy(
                        canManage = auth is AuthState.Authenticated &&
                            auth.activeAccount.role.permissions().contains("webhooks:manage"),
                    )
                }
            }
        }
        load()
    }

    fun load() {
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = webhooks.list()) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, webhooks = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }
}