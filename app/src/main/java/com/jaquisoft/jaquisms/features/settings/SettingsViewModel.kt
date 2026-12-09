package com.jaquisoft.jaquisms.features.settings

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.auth.AccountRole
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.designsystem.AppLanguage
import com.jaquisoft.jaquisms.core.designsystem.ThemeMode
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.permissions.SimProvider
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionManager
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionStatus
import com.jaquisoft.jaquisms.core.update.UpdateManager
import com.jaquisoft.jaquisms.core.update.UpdateState
import com.jaquisoft.jaquisms.data.mapper.AppSettings
import com.jaquisoft.jaquisms.data.repository.DashboardRepository
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.data.repository.SmsRepository
import com.jaquisoft.jaquisms.domain.model.FeatureFlags
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettings? = null,
    val sims: List<SimSubscription> = emptyList(),
    val permission: SmsPermissionStatus? = null,
    val apiUrlDraft: String = "",
    val apiUrlError: Boolean = false,
    val apiUrlSaved: Boolean = false,
    val userName: String = "",
    val accountName: String = "",
    val role: AccountRole? = null,
    val authenticated: Boolean = false,
    val featureFlags: FeatureFlags? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val smsRepository: SmsRepository,
    private val simProvider: SimProvider,
    private val permissions: SmsPermissionManager,
    private val session: SessionManager,
    private val dashboard: DashboardRepository,
    private val updates: UpdateManager,
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    val updateState: StateFlow<UpdateState> = updates.state
    val updateSupported: Boolean = updates.enabled

    fun checkForUpdates() = updates.checkForUpdate(force = true)

    private var draftInitialized = false

    init {
        viewModelScope.launch {
            session.state.collect { auth ->
                if (auth is AuthState.Authenticated) {
                    _state.update {
                        it.copy(
                            userName = auth.user.displayName.ifBlank { auth.user.email },
                            accountName = auth.activeAccount.name,
                            role = auth.activeAccount.role,
                            authenticated = true,
                        )
                    }
                    if (_state.value.featureFlags == null) loadFeatureFlags()
                } else {
                    _state.update { it.copy(authenticated = false, featureFlags = null) }
                }
            }
        }
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _state.update { current ->
                    current.copy(
                        settings = settings,
                        apiUrlDraft = if (draftInitialized) current.apiUrlDraft else settings.apiBaseUrl,
                    )
                }
                draftInitialized = true
            }
        }
        refreshEnvironment(null)
    }

    private fun loadFeatureFlags() {
        viewModelScope.launch {
            when (val result = dashboard.features()) {
                is ApiResult.Success -> _state.update { it.copy(featureFlags = result.value) }
                is ApiResult.Failure -> Unit
            }
        }
    }

    fun refreshEnvironment(activity: Activity?) {
        viewModelScope.launch {
            val status = permissions.status(activity)
            val sims = if (status.telephonyAvailable && status.canReadSims) {
                simProvider.subscriptions()
            } else {
                emptyList()
            }
            _state.update { it.copy(permission = status, sims = sims) }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }

    fun setEngineEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setEngineEnabled(enabled) }
    }

    fun setDailySegmentLimit(limit: Int) {
        viewModelScope.launch { settingsRepository.setDailySegmentLimit(limit) }
    }

    fun setMonthlySegmentLimit(limit: Int) {
        viewModelScope.launch { settingsRepository.setMonthlySegmentLimit(limit) }
    }

    fun setMaxSegmentsPerMessage(max: Int) {
        viewModelScope.launch { settingsRepository.setMaxSegmentsPerMessage(max) }
    }

    fun setConfirmManualSend(confirm: Boolean) {
        viewModelScope.launch { settingsRepository.setConfirmManualSend(confirm) }
    }

    fun setHistoryRetentionDays(days: Int) {
        viewModelScope.launch { settingsRepository.setHistoryRetentionDays(days) }
    }

    fun onApiUrlChange(value: String) {
        _state.update { it.copy(apiUrlDraft = value, apiUrlError = false, apiUrlSaved = false) }
    }

    fun saveApiUrl() {
        val trimmed = _state.value.apiUrlDraft.trim()
        val normalized = if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        val valid = (normalized.startsWith("http://") || normalized.startsWith("https://")) &&
            trimmed.length > "https://".length
        if (!valid) {
            _state.update { it.copy(apiUrlError = true, apiUrlSaved = false) }
            return
        }
        viewModelScope.launch {
            settingsRepository.setApiBaseUrl(normalized)
            _state.update { it.copy(apiUrlDraft = normalized, apiUrlError = false, apiUrlSaved = true) }
        }
    }

    fun selectSim(subscriptionId: Int?) {
        viewModelScope.launch { settingsRepository.setSelectedSubscriptionId(subscriptionId) }
    }

    fun clearHistory() {
        viewModelScope.launch { smsRepository.clearHistory() }
    }

    fun openAppSettings() = permissions.openAppSettings()

    fun requiredPermissions(): Array<String> = permissions.requiredPermissions()
}