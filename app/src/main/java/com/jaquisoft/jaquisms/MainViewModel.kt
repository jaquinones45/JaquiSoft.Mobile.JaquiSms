package com.jaquisoft.jaquisms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.update.UpdateManager
import com.jaquisoft.jaquisms.core.update.UpdateState
import com.jaquisoft.jaquisms.core.websocket.ConnectionState
import com.jaquisoft.jaquisms.core.websocket.GatewayWebSocketClient
import com.jaquisoft.jaquisms.data.mapper.AppSettings
import com.jaquisoft.jaquisms.data.repository.AuthRepository
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.features.connect.ConnectDeepLinkHolder
import com.jaquisoft.jaquisms.features.connect.ConnectFlowStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val session: SessionManager,
    private val webSocketClient: GatewayWebSocketClient,
    private val updates: UpdateManager,
    private val connectDeepLinkHolder: ConnectDeepLinkHolder,
    private val connectFlowStore: ConnectFlowStore,
) : ViewModel() {

    val settings: StateFlow<AppSettings?> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val authState: StateFlow<AuthState> = authRepository.state

    /** Token from a JaquiSMS Connect App Link; memory only, cleared once consumed. */
    val pendingConnectToken: StateFlow<String?> = connectDeepLinkHolder.pendingToken

    val wsState: StateFlow<ConnectionState> = webSocketClient.state

    val updateState: StateFlow<UpdateState> = updates.state

    init {
        viewModelScope.launch { authRepository.bootstrap() }
        updates.checkForUpdate(force = false)
    }

    fun startUpdateDownload() = updates.startDownload()

    fun installUpdate() = updates.install()

    fun retryUpdate() = updates.retry()

    fun dismissUpdate() = updates.dismiss()

    fun completeOnboarding() {
        viewModelScope.launch { settingsRepository.setOnboardingCompleted(true) }
    }

    fun logout() {
        connectDeepLinkHolder.clear()
        connectFlowStore.clear()
        viewModelScope.launch { authRepository.logout() }
    }

    fun acknowledgeSessionExpiry() = authRepository.acknowledgeSessionExpiry()

    fun cancelEmailVerification() = authRepository.cancelEmailVerification()

    fun selectAccount(accountId: String) {
        session.selectAccount(accountId)
    }

    /** Diagnostic socket is only connected while the app is in the foreground. */
    fun connectDiagnostics() {
        if (BuildConfig.WS_DIAGNOSTIC_TOKEN.isBlank()) return
        viewModelScope.launch {
            val current = settingsRepository.current()
            webSocketClient.connect(
                apiBaseUrl = current.apiBaseUrl,
                path = BuildConfig.WS_PATH,
                token = BuildConfig.WS_DIAGNOSTIC_TOKEN,
            )
        }
    }

    fun disconnectDiagnostics() = webSocketClient.disconnect()
}