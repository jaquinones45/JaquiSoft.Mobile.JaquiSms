package com.jaquisoft.jaquisms.features.webhooks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.network.apikeys.UpdateApiKeyRequest
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.network.webhooks.CreateWebhookRequest
import com.jaquisoft.jaquisms.core.network.webhooks.UpdateWebhookRequest
import com.jaquisoft.jaquisms.data.repository.ApiKeyRepository
import com.jaquisoft.jaquisms.data.repository.DeviceRepository
import com.jaquisoft.jaquisms.data.repository.WebhookRepository
import com.jaquisoft.jaquisms.domain.model.ApiKeyInfo
import com.jaquisoft.jaquisms.domain.model.ApiKeyScopes
import com.jaquisoft.jaquisms.domain.model.DeviceSummary
import com.jaquisoft.jaquisms.domain.model.WebhookEvents
import com.jaquisoft.jaquisms.domain.model.WebhookInfo
import com.jaquisoft.jaquisms.domain.model.WebhookSmsScope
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
    /** Selected API Keys that will receive `sms:read` when saving. */
    val smsReadGrants: Set<String> = emptySet(),
    val editing: Boolean = false,
    val existing: WebhookInfo? = null,
    val loadingRefs: Boolean = false,
    val loadingExisting: Boolean = false,
    val submitting: Boolean = false,
    val error: AppErrorCode? = null,
    val stepError: Int? = null,
    val canManage: Boolean = false,
    val canManageKeys: Boolean = false,
    val scopeError: AppErrorCode? = null,
    val goToSecret: Boolean = false,
    val saved: Boolean = false,
)

@HiltViewModel
class WebhookWizardViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val webhooks: WebhookRepository,
    private val devices: DeviceRepository,
    private val apiKeys: ApiKeyRepository,
    session: SessionManager,
    private val secretStore: WebhookSecretStore,
) : ViewModel() {

    private val webhookId: String? =
        savedStateHandle.get<String>("webhookId")?.takeIf { it.isNotBlank() }

    private val _state = MutableStateFlow(WebhookWizardUiState())
    val state: StateFlow<WebhookWizardUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            session.state.collect { auth ->
                val permissions = (auth as? AuthState.Authenticated)
                    ?.activeAccount?.role?.permissions()
                    .orEmpty()
                _state.update {
                    it.copy(
                        canManage = "webhooks:manage" in permissions,
                        canManageKeys = "api_keys:manage" in permissions,
                    )
                }
            }
        }
        load()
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
        if (apiKeyId in current.selectedApiKeyIds) {
            current.copy(
                selectedApiKeyIds = current.selectedApiKeyIds - apiKeyId,
                smsReadGrants = current.smsReadGrants - apiKeyId,
            )
        } else {
            val key = current.apiKeys.firstOrNull { it.id == apiKeyId }
            val eligible = key != null &&
                key.isMutable &&
                ApiKeyScopes.SMS_READ !in key.scopes
            current.copy(
                selectedApiKeyIds = current.selectedApiKeyIds + apiKeyId,
                smsReadGrants = if (eligible) current.smsReadGrants + apiKeyId else current.smsReadGrants,
            )
        }
    }

    fun toggleSmsReadGrant(apiKeyId: String) = _state.update { current ->
        if (apiKeyId !in current.selectedApiKeyIds) return@update current
        current.copy(
            smsReadGrants = if (apiKeyId in current.smsReadGrants) {
                current.smsReadGrants - apiKeyId
            } else {
                current.smsReadGrants + apiKeyId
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
        if (current.editing && current.existing == null) return
        if (!WebhookValidation.isValidUrl(current.url) || !WebhookValidation.isValidSelection(current.selectedEvents)) {
            setStepError(R.string.webhook_error_review)
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(submitting = true, error = null) }
            if (current.editing) {
                val request = UpdateWebhookRequest(
                    name = current.name.trim(),
                    description = current.description.trim(),
                    url = current.url.trim(),
                    events = current.selectedEvents.toList(),
                    deviceIds = current.selectedDeviceIds.toList(),
                    apiKeyIds = current.selectedApiKeyIds.toList(),
                )
                when (val result = webhooks.update(checkNotNull(webhookId), request)) {
                    is ApiResult.Success -> {
                        val scopeError = applySmsReadGrants(current)
                        _state.update {
                            it.copy(
                                submitting = false,
                                saved = scopeError == null,
                                existing = result.value,
                                scopeError = scopeError,
                            )
                        }
                    }

                    is ApiResult.Failure -> _state.update {
                        it.copy(submitting = false, error = result.error.code)
                    }
                }
                return@launch
            }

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
                    val scopeError = applySmsReadGrants(current)
                    secretStore.put(result.value)
                    if (scopeError != null) secretStore.markScopeFailed()
                    _state.update { it.copy(submitting = false, goToSecret = true) }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(submitting = false, error = result.error.code)
                }
            }
        }
    }

    private suspend fun applySmsReadGrants(state: WebhookWizardUiState): AppErrorCode? {
        if (!state.canManageKeys || state.smsReadGrants.isEmpty()) return null
        val keysById = state.apiKeys.associateBy { it.id }
        state.smsReadGrants.forEach { keyId ->
            val key = keysById[keyId] ?: return@forEach
            if (!key.isMutable || ApiKeyScopes.SMS_READ in key.scopes) return@forEach
            when (val result = apiKeys.update(
                keyId,
                UpdateApiKeyRequest(scopes = (key.scopes + ApiKeyScopes.SMS_READ).distinct()),
            )) {
                is ApiResult.Success -> Unit
                is ApiResult.Failure -> return result.error.code
            }
        }
        return null
    }

    fun load() {
        if (_state.value.loadingRefs) return
        _state.update { it.copy(loadingRefs = true, loadingExisting = webhookId != null, error = null) }
        viewModelScope.launch {
            val deviceResult = devices.list()
            val keyResult = apiKeys.list()
            val existingResult = webhookId?.let { webhooks.detail(it) }
            val keys = (keyResult as? ApiResult.Success)?.value.orEmpty()
            _state.update { current ->
                val existing = (existingResult as? ApiResult.Success)?.value
                val selection = existing?.apiKeyIds?.toSet() ?: current.selectedApiKeyIds
                current.copy(
                    loadingRefs = false,
                    loadingExisting = false,
                    devices = (deviceResult as? ApiResult.Success)?.value ?: current.devices,
                    apiKeys = keys.ifEmpty { current.apiKeys },
                    editing = webhookId != null,
                    existing = existing ?: current.existing,
                    name = existing?.name ?: current.name,
                    description = existing?.description ?: current.description,
                    url = existing?.url ?: current.url,
                    selectedEvents = existing?.events?.toSet() ?: current.selectedEvents,
                    selectedDeviceIds = existing?.deviceIds?.toSet() ?: current.selectedDeviceIds,
                    selectedApiKeyIds = selection,
                    smsReadGrants = WebhookSmsScope.missingSmsRead(keys, selection)
                        .map { it.id }
                        .toSet(),
                    error = (existingResult as? ApiResult.Failure)?.error?.code ?: current.error,
                )
            }
        }
    }
}
