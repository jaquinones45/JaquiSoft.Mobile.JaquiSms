package com.jaquisoft.jaquisms.features.integrations

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.network.apikeys.CreateApiKeyRequest
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.ApiKeyRepository
import com.jaquisoft.jaquisms.data.repository.DeviceRepository
import com.jaquisoft.jaquisms.domain.model.ApiKeyEnvironment
import com.jaquisoft.jaquisms.domain.model.ApiKeyScopes
import com.jaquisoft.jaquisms.domain.model.DeviceAccessMode
import com.jaquisoft.jaquisms.domain.model.DeviceSim
import com.jaquisoft.jaquisms.domain.model.DeviceSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class WizardIssue {
    NAME_REQUIRED,
    SCOPES_REQUIRED,
    DEVICES_REQUIRED,
    LIMITS_INVALID,
    EXPIRY_INVALID,
}

data class ApiKeyWizardUiState(
    val step: Int = 1,
    val devices: List<DeviceSummary> = emptyList(),
    val loadingDevices: Boolean = false,
    val name: String = "",
    val description: String = "",
    val environment: ApiKeyEnvironment = ApiKeyEnvironment.LIVE,
    val deviceAccessMode: DeviceAccessMode = DeviceAccessMode.SELECTED,
    val selectedDeviceIds: Set<String> = emptySet(),
    val selectedSimIds: Set<String> = emptySet(),
    val scopes: Set<String> = setOf(ApiKeyScopes.INTEGRATION_VALIDATE),
    val dailyLimit: String = "",
    val monthlyLimit: String = "",
    val rpmLimit: String = "",
    val countries: String = "",
    val expiresAt: String = "",
    val submitting: Boolean = false,
    val error: AppErrorCode? = null,
    val issue: WizardIssue? = null,
    val canManage: Boolean = false,
    val goToSecret: Boolean = false,
) {
    val selectedDevices: List<DeviceSummary>
        get() = devices.filter { it.id in selectedDeviceIds }

    val availableSims: List<DeviceSim>
        get() = selectedDevices.flatMap { it.sims }.distinctBy { it.id }

    val parsedCountries: List<String>
        get() = countries.split(',', ' ', ';')
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }

    val countriesValid: Boolean
        get() = parsedCountries.all { it.length == 2 && it.all(Char::isLetter) }

    val limitsValid: Boolean
        get() = listOf(dailyLimit, monthlyLimit, rpmLimit).all { raw ->
            raw.isBlank() || raw.trim().toIntOrNull()?.let { it >= 1 } == true
        }

    val expiryValid: Boolean
        get() = expiresAt.isBlank() || runCatching { LocalDate.parse(expiresAt.trim()) }.isSuccess
}

@HiltViewModel
class ApiKeyWizardViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val apiKeys: ApiKeyRepository,
    private val devices: DeviceRepository,
    private val secretStore: ApiKeySecretStore,
    private val session: SessionManager,
) : ViewModel() {

    private val preselectedDeviceId: String? =
        savedStateHandle.get<String>("deviceId")?.takeIf { it.isNotBlank() }

    private val _state = MutableStateFlow(
        ApiKeyWizardUiState(
            selectedDeviceIds = preselectedDeviceId?.let(::setOf) ?: emptySet(),
        ),
    )
    val state: StateFlow<ApiKeyWizardUiState> = _state.asStateFlow()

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
        viewModelScope.launch {
            _state.update { it.copy(loadingDevices = true) }
            when (val result = devices.list()) {
                is ApiResult.Success -> _state.update { current ->
                    val active = result.value.filter { it.status.name == "ACTIVE" }
                    val selection = current.selectedDeviceIds
                        .intersect(active.map { it.id }.toSet())
                        .ifEmpty { preselectedDeviceId?.let(::setOf) ?: emptySet() }
                    current.copy(loadingDevices = false, devices = active, selectedDeviceIds = selection)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loadingDevices = false, error = result.error.code)
                }
            }
        }
    }

    fun setName(value: String) = _state.update { it.copy(name = value, issue = null) }

    fun setDescription(value: String) = _state.update { it.copy(description = value) }

    fun setEnvironment(value: ApiKeyEnvironment) = _state.update { it.copy(environment = value) }

    fun setDeviceAccessMode(value: DeviceAccessMode) = _state.update {
        it.copy(
            deviceAccessMode = value,
            issue = null,
        )
    }

    fun toggleDevice(deviceId: String) = _state.update { current ->
        val selection = if (deviceId in current.selectedDeviceIds) {
            current.selectedDeviceIds - deviceId
        } else {
            current.selectedDeviceIds + deviceId
        }
        val simIds = current.devices
            .filter { it.id in selection }
            .flatMap { device -> device.sims.map { it.id } }
            .toSet()
        current.copy(
            selectedDeviceIds = selection,
            selectedSimIds = current.selectedSimIds.intersect(simIds),
            issue = null,
        )
    }

    fun toggleSim(simId: String) = _state.update { current ->
        current.copy(
            selectedSimIds = if (simId in current.selectedSimIds) {
                current.selectedSimIds - simId
            } else {
                current.selectedSimIds + simId
            },
        )
    }

    fun toggleScope(scope: String) = _state.update { current ->
        if (scope in ApiKeyScopes.reserved) return@update current
        current.copy(
            scopes = if (scope in current.scopes) current.scopes - scope else current.scopes + scope,
            issue = null,
        )
    }

    fun setDailyLimit(value: String) = _state.update { it.copy(dailyLimit = value, issue = null) }

    fun setMonthlyLimit(value: String) = _state.update { it.copy(monthlyLimit = value, issue = null) }

    fun setRpmLimit(value: String) = _state.update { it.copy(rpmLimit = value, issue = null) }

    fun setCountries(value: String) = _state.update { it.copy(countries = value, issue = null) }

    fun setExpiresAt(value: String) = _state.update { it.copy(expiresAt = value, issue = null) }

    fun back() = _state.update { it.copy(step = (it.step - 1).coerceAtLeast(1), issue = null) }

    fun next() {
        val issue = validate(_state.value.step)
        if (issue != null) {
            _state.update { it.copy(issue = issue) }
            return
        }
        _state.update { it.copy(step = (it.step + 1).coerceAtMost(LAST_STEP), issue = null) }
    }

    fun submit() {
        val current = _state.value
        if (current.submitting) return
        for (step in 1..LAST_STEP) {
            val issue = validate(step)
            if (issue != null) {
                _state.update { it.copy(step = step, issue = issue) }
                return
            }
        }
        viewModelScope.launch {
            _state.update { it.copy(submitting = true, error = null) }
            val request = CreateApiKeyRequest(
                name = current.name.trim(),
                description = current.description.trim().ifBlank { null },
                environment = current.environment.name,
                scopes = ApiKeyScopes.selectable.filter { it in current.scopes },
                deviceAccessMode = current.deviceAccessMode.name,
                allowedDeviceIds = current.selectedDeviceIds.toList(),
                allowedSimIds = current.selectedSimIds.toList(),
                allowedCountries = current.parsedCountries,
                dailySegmentLimit = current.dailyLimit.trim().toIntOrNull(),
                monthlySegmentLimit = current.monthlyLimit.trim().toIntOrNull(),
                requestsPerMinute = current.rpmLimit.trim().toIntOrNull(),
                expiresAt = current.expiresAt.trim()
                    .takeIf { it.isNotBlank() }
                    ?.let { "${it}T23:59:59.000Z" },
            )
            when (val result = apiKeys.create(request)) {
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

    fun consumeSecretNavigation() = _state.update { it.copy(goToSecret = false) }

    private fun validate(step: Int): WizardIssue? {
        val state = _state.value
        return when (step) {
            1 -> if (state.name.isBlank()) WizardIssue.NAME_REQUIRED else null
            2 -> if (state.deviceAccessMode == DeviceAccessMode.SELECTED &&
                state.selectedDeviceIds.isEmpty()
            ) {
                WizardIssue.DEVICES_REQUIRED
            } else {
                null
            }

            3 -> if (state.scopes.isEmpty()) WizardIssue.SCOPES_REQUIRED else null
            4 -> if (!state.limitsValid) {
                WizardIssue.LIMITS_INVALID
            } else if (!state.countriesValid) {
                WizardIssue.LIMITS_INVALID
            } else if (!state.expiryValid) {
                WizardIssue.EXPIRY_INVALID
            } else {
                null
            }

            else -> null
        }
    }

    fun requiresDeviceSelection(): Boolean =
        _state.value.deviceAccessMode == DeviceAccessMode.SELECTED

    private companion object {
        const val LAST_STEP = 5
    }
}
