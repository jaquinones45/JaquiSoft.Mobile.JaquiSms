package com.jaquisoft.jaquisms.features.onboarding

import android.app.Activity
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.deviceauth.DeviceContextManager
import com.jaquisoft.jaquisms.core.network.apikeys.CreateApiKeyRequest
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.permissions.SimProvider
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionManager
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionStatus
import com.jaquisoft.jaquisms.data.repository.ApiKeyRepository
import com.jaquisoft.jaquisms.data.repository.DeviceRegistrationRepository
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.domain.model.ApiKeyScopes
import com.jaquisoft.jaquisms.domain.model.DeviceAccessMode
import com.jaquisoft.jaquisms.domain.model.IssuedApiKey
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import com.jaquisoft.jaquisms.features.integrations.ApiKeySecretStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SetupStep { PERMISSIONS, DEVICE, CREDENTIALS, DONE }

data class SetupWizardUiState(
    val step: SetupStep = SetupStep.PERMISSIONS,
    val permission: SmsPermissionStatus? = null,
    val sims: List<SimSubscription> = emptyList(),
    val selectedSimId: Int? = null,
    val deviceName: String = defaultDeviceName(),
    val linkedDeviceId: String? = null,
    val deviceRegistered: Boolean = false,
    val connectionName: String = DEFAULT_CONNECTION_NAME,
    val apiBaseUrl: String = "",
    val issued: IssuedApiKey? = null,
    val busy: Boolean = false,
    val error: AppErrorCode? = null,
) {
    val stepNumber: Int
        get() = when (step) {
            SetupStep.PERMISSIONS -> 1
            SetupStep.DEVICE -> 2
            SetupStep.CREDENTIALS -> 3
            SetupStep.DONE -> 3
        }

    val permissionsReady: Boolean
        get() {
            val status = permission ?: return false
            return !status.telephonyAvailable || (status.canSendSms && status.canReadSims)
        }

    val permissionsPermanentlyDenied: Boolean
        get() = permission?.isPermanentlyDenied == true
}

@HiltViewModel
class SetupWizardViewModel @Inject constructor(
    private val permissions: SmsPermissionManager,
    private val simProvider: SimProvider,
    private val registration: DeviceRegistrationRepository,
    private val deviceContext: DeviceContextManager,
    private val apiKeys: ApiKeyRepository,
    private val secretStore: ApiKeySecretStore,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SetupWizardUiState())
    val state: StateFlow<SetupWizardUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _state.update {
                    it.copy(
                        apiBaseUrl = settings.apiBaseUrl,
                        selectedSimId = it.selectedSimId ?: settings.selectedSubscriptionId,
                    )
                }
            }
        }
        viewModelScope.launch {
            deviceContext.link.collect { link ->
                _state.update {
                    it.copy(
                        linkedDeviceId = link?.deviceId,
                        deviceRegistered = link != null,
                    )
                }
            }
        }
        refreshEnvironment(null)
    }

    fun refreshEnvironment(activity: Activity?) {
        viewModelScope.launch {
            val status = permissions.status(activity)
            val sims = if (status.telephonyAvailable && status.canReadSims) {
                simProvider.subscriptions()
            } else {
                emptyList()
            }
            _state.update { current ->
                current.copy(
                    permission = status,
                    sims = sims,
                    selectedSimId = current.selectedSimId
                        ?: sims.firstOrNull { it.isDefaultForSms }?.subscriptionId
                        ?: sims.firstOrNull()?.subscriptionId,
                )
            }
        }
    }

    fun selectSim(subscriptionId: Int) {
        _state.update { it.copy(selectedSimId = subscriptionId) }
        viewModelScope.launch {
            // Persist the choice as a non-sensitive default.
            simProvider.select(subscriptionId)
        }
    }

    fun requiredPermissions(): Array<String> = permissions.requiredPermissions()

    fun openAppSettings() = permissions.openAppSettings()

    fun onDeviceNameChange(value: String) = _state.update { it.copy(deviceName = value) }

    fun onConnectionNameChange(value: String) = _state.update { it.copy(connectionName = value) }

    fun continueFromPermissions() {
        if (!_state.value.permissionsReady) return
        _state.update { it.copy(step = SetupStep.DEVICE, error = null) }
    }

    fun registerDevice() {
        val current = _state.value
        if (current.busy) return
        if (current.deviceRegistered) {
            _state.update { it.copy(step = SetupStep.CREDENTIALS, error = null) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (val result = registration.register(current.deviceName)) {
                is ApiResult.Success -> {
                    runCatching { deviceContext.sync() }
                    _state.update {
                        it.copy(
                            busy = false,
                            deviceRegistered = true,
                            linkedDeviceId = result.value.device.id,
                            step = SetupStep.CREDENTIALS,
                        )
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    fun createCredential() {
        val current = _state.value
        if (current.busy) return
        val deviceId = current.linkedDeviceId ?: deviceContext.currentDeviceId()
        if (deviceId == null) {
            _state.update { it.copy(error = AppErrorCode.NOT_FOUND) }
            return
        }
        val name = current.connectionName.trim().ifBlank { DEFAULT_CONNECTION_NAME }
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            val request = CreateApiKeyRequest(
                name = name,
                environment = "LIVE",
                scopes = listOf(
                    ApiKeyScopes.INTEGRATION_VALIDATE,
                    ApiKeyScopes.DEVICES_READ,
                    ApiKeyScopes.SMS_SEND,
                ),
                deviceAccessMode = DeviceAccessMode.SELECTED.name,
                allowedDeviceIds = listOf(deviceId),
            )
            when (val result = apiKeys.create(request)) {
                is ApiResult.Success -> {
                    secretStore.put(result.value)
                    _state.update {
                        it.copy(busy = false, issued = result.value, step = SetupStep.DONE)
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, error = result.error.code)
                }
            }
        }
    }

    fun discardSecret() {
        secretStore.clear()
        _state.update { it.copy(issued = null) }
    }
}

private const val DEFAULT_CONNECTION_NAME = "JaquiLead"

private fun defaultDeviceName(): String =
    Build.MODEL?.trim()?.takeIf { it.isNotEmpty() } ?: "Android"

