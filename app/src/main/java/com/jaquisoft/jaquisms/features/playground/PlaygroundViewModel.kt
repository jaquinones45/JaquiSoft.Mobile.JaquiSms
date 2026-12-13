package com.jaquisoft.jaquisms.features.playground

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.data.repository.PlaygroundRepository
import com.jaquisoft.jaquisms.data.repository.PlaygroundResult
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import javax.inject.Inject

data class PlaygroundUiState(
    val endpoint: PlaygroundEndpoint = PlaygroundEndpoint.VALIDATE,
    val apiKey: String = "",
    val deviceId: String = "",
    val messageId: String = "",
    val body: String = "",
    val running: Boolean = false,
    val result: PlaygroundResult? = null,
    val validationError: PlaygroundValidationError? = null,
    val confirmLiveSend: Boolean = false,
)

@HiltViewModel
class PlaygroundViewModel @Inject constructor(
    private val repository: PlaygroundRepository,
    settingsRepository: SettingsRepository,
    private val json: Json,
) : ViewModel() {

    val baseUrl: StateFlow<String> = settingsRepository.settings
        .map { AuthApiProvider.resolveBaseUrl(it.apiBaseUrl).trimEnd('/') }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    private val _state = MutableStateFlow(PlaygroundUiState())
    val state: StateFlow<PlaygroundUiState> = _state.asStateFlow()

    fun selectEndpoint(endpoint: PlaygroundEndpoint) {
        _state.value = _state.value.copy(
            endpoint = endpoint,
            body = when (endpoint) {
                PlaygroundEndpoint.SEND -> PlaygroundPolicy.defaultBody()
                PlaygroundEndpoint.ESTIMATE -> PlaygroundPolicy.estimateBody()
                else -> ""
            },
            result = null,
            validationError = null,
        )
    }

    fun setApiKey(value: String) { _state.value = _state.value.copy(apiKey = value) }

    fun setDeviceId(value: String) { _state.value = _state.value.copy(deviceId = value) }

    fun setMessageId(value: String) { _state.value = _state.value.copy(messageId = value) }

    fun setBody(value: String) { _state.value = _state.value.copy(body = value) }

    fun execute() {
        val current = _state.value
        if (current.running) return
        val error = PlaygroundPolicy.validate(
            current.endpoint,
            current.apiKey,
            current.deviceId,
            current.messageId,
            current.body,
            json,
        )
        if (error != null) {
            _state.value = current.copy(validationError = error)
            return
        }
        _state.value = current.copy(validationError = null)
        if (current.endpoint.sendsSms) {
            _state.value = _state.value.copy(confirmLiveSend = true)
        } else {
            runRequest()
        }
    }

    fun confirmLiveSend() {
        _state.value = _state.value.copy(confirmLiveSend = false)
        runRequest()
    }

    fun dismissLiveSend() {
        _state.value = _state.value.copy(confirmLiveSend = false)
    }

    private fun runRequest() {
        val current = _state.value
        _state.value = current.copy(running = true, result = null)
        viewModelScope.launch {
            val result = repository.execute(
                baseUrl = baseUrl.value,
                endpoint = current.endpoint,
                apiKey = current.apiKey,
                deviceId = current.deviceId,
                messageId = current.messageId,
                body = current.body,
            )
            _state.value = _state.value.copy(running = false, result = result)
        }
    }

    override fun onCleared() {
        // Never keep the ephemeral API Key in memory beyond this screen.
        _state.value = _state.value.copy(apiKey = "")
        super.onCleared()
    }
}
