package com.jaquisoft.jaquisms.features.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PasswordSetupUiState(
    val loading: Boolean = true,
    val alreadyConfigured: Boolean = false,
    val newPassword: String = "",
    val confirmPassword: String = "",
    val lengthError: Boolean = false,
    val mismatchError: Boolean = false,
    val submitting: Boolean = false,
    val saved: Boolean = false,
    val error: AppErrorCode? = null,
)

@HiltViewModel
class PasswordSetupViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PasswordSetupUiState())
    val state: StateFlow<PasswordSetupUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val configured = when (val result = auth.accessMethods()) {
                is ApiResult.Success -> result.value.local?.configured == true
                is ApiResult.Failure -> false
            }
            _state.update { it.copy(loading = false, alreadyConfigured = configured) }
        }
    }

    fun updateNewPassword(value: String) = _state.update {
        it.copy(newPassword = value, lengthError = false, mismatchError = false, error = null)
    }

    fun updateConfirmPassword(value: String) = _state.update {
        it.copy(confirmPassword = value, mismatchError = false, error = null)
    }

    fun submit() {
        val current = _state.value
        if (current.submitting || current.alreadyConfigured) return
        val tooShort = current.newPassword.length < MIN_LENGTH
        val mismatch = current.newPassword != current.confirmPassword
        if (tooShort || mismatch) {
            _state.update { it.copy(lengthError = tooShort, mismatchError = mismatch) }
            return
        }
        _state.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            when (val result = auth.setupPassword(current.newPassword, current.confirmPassword, null)) {
                is ApiResult.Success -> _state.update {
                    it.copy(submitting = false, saved = true, newPassword = "", confirmPassword = "")
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(
                        submitting = false,
                        error = result.error.code,
                        alreadyConfigured = result.error.code == AppErrorCode.AUTH_PASSWORD_ALREADY_CONFIGURED,
                    )
                }
            }
        }
    }

    companion object {
        const val MIN_LENGTH = 10
    }
}