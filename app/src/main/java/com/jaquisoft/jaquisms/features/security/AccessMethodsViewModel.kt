package com.jaquisoft.jaquisms.features.security

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.auth.SocialProvider
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.network.auth.LinkedProviderDto
import com.jaquisoft.jaquisms.core.network.auth.LocalAccessDto
import com.jaquisoft.jaquisms.data.repository.AuthRepository
import com.jaquisoft.jaquisms.features.auth.SocialAuthController
import com.jaquisoft.jaquisms.features.auth.SocialAuthStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AccessNotice {
    data class Linked(val provider: SocialProvider) : AccessNotice
    data class Unlinked(val provider: SocialProvider) : AccessNotice
}

data class AccessMethodsUiState(
    val loading: Boolean = true,
    val local: LocalAccessDto? = null,
    val linked: List<LinkedProviderDto> = emptyList(),
    val enabled: Set<SocialProvider> = emptySet(),
    val linkingEnabled: Boolean = true,
    val busy: SocialProvider? = null,
    val awaitingBrowser: Boolean = false,
    val error: AppErrorCode? = null,
    val notice: AccessNotice? = null,
    val passwordPrompt: SocialProvider? = null,
    val unlinkTarget: SocialProvider? = null,
)

@HiltViewModel
class AccessMethodsViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val social: SocialAuthController,
) : ViewModel() {

    private val _state = MutableStateFlow(AccessMethodsUiState())
    val state: StateFlow<AccessMethodsUiState> = _state.asStateFlow()

    init {
        load()
        viewModelScope.launch {
            social.status.collect { status ->
                when (status) {
                    SocialAuthStatus.Idle -> _state.update { it.copy(busy = null) }

                    is SocialAuthStatus.InProgress -> _state.update {
                        it.copy(busy = status.provider, awaitingBrowser = false, error = null)
                    }

                    is SocialAuthStatus.AwaitingBrowser -> _state.update {
                        it.copy(busy = null, awaitingBrowser = true)
                    }

                    is SocialAuthStatus.Error -> _state.update {
                        it.copy(busy = null, awaitingBrowser = false, error = status.code)
                    }

                    is SocialAuthStatus.Linked -> {
                        _state.update {
                            it.copy(
                                busy = null,
                                awaitingBrowser = false,
                                error = null,
                                notice = AccessNotice.Linked(status.provider),
                            )
                        }
                        social.clearStatus()
                        load()
                    }
                }
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            when (val result = auth.accessMethods()) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        loading = false,
                        local = result.value.local,
                        linked = result.value.providers,
                        linkingEnabled = result.value.linkingEnabled,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
            when (val providers = auth.providers()) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        enabled = providers.value
                            .filter { it.enabled }
                            .mapNotNull { SocialProvider.fromApi(it.id) }
                            .toSet(),
                    )
                }

                is ApiResult.Failure -> Unit
            }
        }
    }

    fun requestLink(activity: Activity, provider: SocialProvider) {
        _state.update { it.copy(error = null, notice = null) }
        if (_state.value.local?.configured == true) {
            _state.update { it.copy(passwordPrompt = provider) }
        } else {
            startLink(activity, provider, null)
        }
    }

    fun cancelPasswordPrompt() = _state.update { it.copy(passwordPrompt = null) }

    fun confirmPassword(activity: Activity, password: String) {
        val provider = _state.value.passwordPrompt ?: return
        _state.update { it.copy(passwordPrompt = null) }
        startLink(activity, provider, password)
    }

    fun requestUnlink(provider: SocialProvider) =
        _state.update { it.copy(unlinkTarget = provider) }

    fun cancelUnlink() = _state.update { it.copy(unlinkTarget = null) }

    fun confirmUnlink(provider: SocialProvider) {
        _state.update { it.copy(unlinkTarget = null, error = null, notice = null) }
        viewModelScope.launch {
            when (val result = auth.unlinkProvider(provider)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(notice = AccessNotice.Unlinked(provider)) }
                    load()
                }

                is ApiResult.Failure -> _state.update { it.copy(error = result.error.code) }
            }
        }
    }

    fun dismissNotice() = _state.update { it.copy(notice = null) }

    private fun startLink(activity: Activity, provider: SocialProvider, password: String?) {
        viewModelScope.launch {
            _state.update { it.copy(busy = provider, error = null, awaitingBrowser = false) }
            val status = when (provider) {
                SocialProvider.GOOGLE -> social.linkGoogle(activity, password)
                SocialProvider.GITHUB -> social.linkGithub(activity, password)
            }
            if (status is SocialAuthStatus.Error) {
                _state.update { it.copy(busy = null, error = status.code) }
            } else if (status is SocialAuthStatus.Linked) {
                _state.update {
                    it.copy(busy = null, notice = AccessNotice.Linked(status.provider))
                }
                social.clearStatus()
                load()
            }
        }
    }

}
