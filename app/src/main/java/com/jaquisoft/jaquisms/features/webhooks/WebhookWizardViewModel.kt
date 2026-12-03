package com.jaquisoft.jaquisms.features.webhooks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.network.webhooks.CreateWebhookRequest
import com.jaquisoft.jaquisms.data.repository.ApiKeyRepository
import com.jaquisoft.jaquisms.data.repository.DeviceRepository
import com.jaquisoft.jaquisms.data.repository.WebhookRepository
import com.jaquisoft.jaquisms.domain.model.ApiKeyInfo
import com.jaquisoft.jaquisms.domain.model.DeviceSummary
import com.jaquisoft.jaquisms.domain.model.WebhookEvents
import com.jaquisoft.jaquisms.domain.model.WebhookValidation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WebhookWizardUiState(
    val step: Int = 1,
    val name: String = "",
    val description: String = "",
    val url: String = "",
    val selectedEvents: Set<String> = WebhookEvents.RECOMMENDED.toSet(),
    val devices: List<DeviceSummary> = emptyList(),
    val apiKeys: List<ApiKeyInfo> = emptyList(),
    val selectedDeviceIds: Set<String> = emptySet(),
    val selectedApiKeyIds: Set<String> = emptySet(),
    val loadingRefs: Boolean = false,
    val submitting: Boolean = false,
    val error: AppErrorCode? = null,
    val stepError: Int? = null,
    val canManage: Boolean = false,
    val goToSecret: Boolean = false,
)

@HiltViewModel
class WebhookWizardViewModel @Inject constructor(
    private val webhooks: WebhookRepository,
    private val devices: DeviceRepository,
    private val apiKeys: ApiKeyRepository,
    session: SessionManager,
    private val secretStore: WebhookSecretStore,
) : ViewModel() {

    private val _state = MutableStateFlow(WebhookWizardUiState())
    val state: StateFlow<WebhookWizardUiState> = _state.asStateFlow()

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
        loadReferences()
    }

    fun setName(value: String) = _state.update { it.copy(name = value, stepError = null) }

    fun setDescription(value: String) = _state.update { it.copy(description = value) }

    fun setUrl(value: String) = _state.update { it.copy(url = value, stepError = null) }

    fun toggleEvent(event: String) = _state.update { current ->
        val next = if (event in current.selectedEvents) {
            current.selectedEvents - event
        } else {
            if (current.selectedEvents.size >= 20) return@update current
            current.selectedEvents + event
        }
        current.copy(selectedEvents = next, stepError = null)
    }

    fun toggleDevice(deviceId: String) = _state.update { current ->
        current.copy(
            selectedDeviceIds = if (deviceId in current.selectedDeviceIds) {
                current.selectedDeviceIds - deviceId
            } else {
                current.selectedDeviceIds + deviceId
            },
        )
    }

    fun toggleApiKey(apiKeyId: String) = _state.update { current ->
        current.copy(
            selectedApiKeyIds = if (apiKeyId in current.selectedApiKeyIds) {
                current.selectedApiKeyIds - apiKeyId
            } else {
                current.selectedApiKeyIds + apiKeyId
            },
        )
    }

    fun next() {
        val current = _state.value
        when (current.step) {
            1 -> {
                when {
                    !WebhookValidation.isValidName(current.name) -> setStepError(R.string.webhook_error_name)
                    !WebhookValidation.isValidUrl(current.url) -> setStepError(R.string.webhook_error_url)
                    else -> advance()
                }
            }

            2 -> {
                if (!WebhookValidation.isValidSelection(current.selectedEvents)) {
                    setStepError(R.string.webhook_error_events)
                } else {
                    advance()
                }
            }

            3 -> advance()
            4 -> advance()
        }
    }

    fun back() = _state.update { it.copy(step = (it.step - 1).coerceAtLeast(1), stepError = null, error = null) }

    fun consumeSecretNavigation() = _state.update { it.copy(goToSecret = false) }

    private fun setStepError(message: Int) = _state.update { it.copy(stepError = message) }

    private fun advance() = _state.update { it.copy(step = (it.step + 1).coerceAtMost(5), stepError = null) }

    fun submit() {
        val current = _state.value
        if (current.submitting || !current.canManage) return
        if (!WebhookValidation.isValidUrl(current.url) || !WebhookValidation.isValidSelection(current.selectedEvents)) {
            setStepError(R.string.webhook_error_review)
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(submitting = true, error = null) }
            val request = CreateWebhookRequest(
                name = current.name.trim(),
                description = current.description.trim().ifBlank { null },
                url = current.url.trim(),
                events = current.selectedEvents.toList(),
                deviceIds = current.selectedDeviceIds.toList(),
                apiKeyIds = current.selectedApiKeyIds.toList(),
            )
            when (val result = webhooks.create(request)) {
                is ApiResult.Success -> {
                    secretStore.put(result.value)
                    _state.update { it.copy(submitting = false, goToSecret = true) }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(submitting = false, error = result.error.code)
                }
            }
        }
    }

    private fun loadReferences() {
        if (_state.value.loadingRefs) return
        viewModelScope.launch {
            _state.update { it.copy(loadingRefs = true) }
            val deviceResult = devices.list()
            val keyResult = apiKeys.list()
            _state.update { current ->
                current.copy(
                    loadingRefs = false,
                    devices = (deviceResult as? ApiResult.Success)?.value ?: current.devices,
                    apiKeys = (keyResult as? ApiResult.Success)?.value ?: current.apiKeys,
                )
            }
        }
    }
}