package com.jaquisoft.jaquisms.features.webhooks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.WebhookRepository
import com.jaquisoft.jaquisms.domain.model.WebhookDeliveryDetail
import com.jaquisoft.jaquisms.domain.model.WebhookDeliveryInfo
import com.jaquisoft.jaquisms.domain.model.WebhookInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WebhookDetailUiState(
    val loading: Boolean = false,
    val error: AppErrorCode? = null,
    val webhook: WebhookInfo? = null,
    val deliveries: List<WebhookDeliveryInfo> = emptyList(),
    val canManage: Boolean = false,
    val busy: Boolean = false,
    val notice: Int? = null,
    val goToSecret: Boolean = false,
    val deleted: Boolean = false,
    val deliveryDetail: WebhookDeliveryDetail? = null,
    val loadingDelivery: Boolean = false,
)

@HiltViewModel
class WebhookDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val webhooks: WebhookRepository,
    session: SessionManager,
    private val secretStore: WebhookSecretStore,
) : ViewModel() {

    private val webhookId: String = checkNotNull(savedStateHandle["webhookId"])

    private val _state = MutableStateFlow(WebhookDetailUiState())
    val state: StateFlow<WebhookDetailUiState> = _state.asStateFlow()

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
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val result = webhooks.detail(webhookId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, webhook = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
            loadDeliveries()
        }
    }

    private fun loadDeliveries() {
        viewModelScope.launch {
            when (val result = webhooks.deliveries(webhookId)) {
                is ApiResult.Success -> _state.update { it.copy(deliveries = result.value) }
                is ApiResult.Failure -> Unit
            }
        }
    }

    fun clearNotice() = _state.update { it.copy(notice = null) }

    fun consumeSecretNavigation() = _state.update { it.copy(goToSecret = false) }

    fun test(message: String?) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (val result = webhooks.test(webhookId, message?.trim()?.ifBlank { null })) {
                is ApiResult.Success -> _state.update {
                    it.copy(busy = false, notice = R.string.webhook_test_sent)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    fun pause() = updateWebhook(R.string.webhook_paused_notice) { webhooks.pause(webhookId) }

    fun resume() = updateWebhook(R.string.webhook_resumed_notice) { webhooks.resume(webhookId) }

    fun rotateSecret() {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (val result = webhooks.rotateSecret(webhookId)) {
                is ApiResult.Success -> {
                    secretStore.put(result.value)
                    _state.update { current ->
                        current.copy(busy = false, webhook = result.value.webhook, goToSecret = true)
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    fun delete() {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (val result = webhooks.delete(webhookId)) {
                is ApiResult.Success -> _state.update { it.copy(busy = false, deleted = true) }
                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    fun openDelivery(deliveryId: String) {
        viewModelScope.launch {
            _state.update { it.copy(loadingDelivery = true) }
            when (val result = webhooks.deliveryDetail(deliveryId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(loadingDelivery = false, deliveryDetail = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loadingDelivery = false, error = result.error.code)
                }
            }
        }
    }

    fun closeDelivery() = _state.update { it.copy(deliveryDetail = null) }

    fun retryDelivery(deliveryId: String) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (val result = webhooks.retryDelivery(deliveryId)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(busy = false, notice = R.string.webhook_delivery_retried) }
                    loadDeliveries()
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    private fun updateWebhook(notice: Int, request: suspend () -> ApiResult<WebhookInfo>) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (val result = request()) {
                is ApiResult.Success -> _state.update {
                    it.copy(busy = false, notice = notice, webhook = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }
}