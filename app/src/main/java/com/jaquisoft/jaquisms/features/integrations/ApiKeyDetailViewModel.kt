package com.jaquisoft.jaquisms.features.integrations

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AuditEntry
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.network.apikeys.UpdateApiKeyRequest
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.ApiKeyRepository
import com.jaquisoft.jaquisms.domain.model.ApiKeyInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ApiKeyDetailUiState(
    val loading: Boolean = false,
    val error: AppErrorCode? = null,
    val apiKey: ApiKeyInfo? = null,
    val activity: List<AuditEntry> = emptyList(),
    val activityLoading: Boolean = false,
    val canManage: Boolean = false,
    val busy: Boolean = false,
    val notice: Int? = null,
    val goToSecret: Boolean = false,
) {
    val isMutable: Boolean get() = apiKey?.isMutable == true
}

@HiltViewModel
class ApiKeyDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val apiKeys: ApiKeyRepository,
    private val secretStore: ApiKeySecretStore,
    session: SessionManager,
) : ViewModel() {

    private val apiKeyId: String = savedStateHandle["apiKeyId"] ?: ""

    private val _state = MutableStateFlow(ApiKeyDetailUiState())
    val state: StateFlow<ApiKeyDetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            session.state.collect { auth ->
                _state.update {
                    it.copy(
                        canManage = auth is AuthState.Authenticated &&
                            auth.activeAccount.role.permissions().contains("api_keys:manage"),
                    )
                }
            }
        }
        load()
    }

    fun load() {
        if (_state.value.loading || apiKeyId.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = apiKeys.detail(apiKeyId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, apiKey = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
            loadActivity()
        }
    }

    private fun loadActivity() {
        if (_state.value.activityLoading) return
        viewModelScope.launch {
            _state.update { it.copy(activityLoading = true) }
            when (val result = apiKeys.activity(apiKeyId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(activityLoading = false, activity = result.value)
                }

                is ApiResult.Failure -> _state.update { it.copy(activityLoading = false) }
            }
        }
    }

    fun clearNotice() = _state.update { it.copy(notice = null) }

    fun consumeSecretNavigation() = _state.update { it.copy(goToSecret = false) }

    fun saveEdits(
        name: String,
        description: String?,
        scopes: List<String>,
        deviceAccessMode: String,
        allowedDeviceIds: List<String>,
        logoUrl: String?,
    ) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            val request = UpdateApiKeyRequest(
                name = name.trim(),
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                scopes = scopes,
                deviceAccessMode = deviceAccessMode,
                allowedDeviceIds = allowedDeviceIds,
                logoUrl = logoUrl,
            )
            when (val result = apiKeys.update(apiKeyId, request)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        busy = false,
                        apiKey = result.value,
                        notice = R.string.apikey_updated_notice,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    fun pause() = action(R.string.apikey_paused_notice) { apiKeys.pause(apiKeyId) }

    fun resume() = action(R.string.apikey_resumed_notice) { apiKeys.resume(apiKeyId) }

    fun rotate() {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (val result = apiKeys.rotate(apiKeyId)) {
                is ApiResult.Success -> {
                    secretStore.put(result.value)
                    _state.update {
                        it.copy(busy = false, apiKey = result.value.apiKey, goToSecret = true)
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    fun revoke() {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (val result = apiKeys.revoke(apiKeyId)) {
                is ApiResult.Success -> {
                    _state.update { current ->
                        current.copy(
                            busy = false,
                            apiKey = current.apiKey?.copy(
                                status = com.jaquisoft.jaquisms.domain.model.ApiKeyStatus.REVOKED,
                            ),
                            notice = R.string.apikey_revoked_notice,
                        )
                    }
                    loadActivity()
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    private fun action(notice: Int, request: suspend () -> ApiResult<ApiKeyInfo>) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (val result = request()) {
                is ApiResult.Success -> _state.update {
                    it.copy(busy = false, apiKey = result.value, notice = notice)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }
}
