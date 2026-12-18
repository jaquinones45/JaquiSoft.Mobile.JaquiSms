package com.jaquisoft.jaquisms.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.AuthRepository
import com.jaquisoft.jaquisms.features.auth.NEW_PASSWORD_MIN_LENGTH
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val locale: String = "es-CO",
    val timezone: String = "America/Bogota",
    val saving: Boolean = false,
    val saveError: AppErrorCode? = null,
    val savedNotice: Int? = null,
    val currentPassword: String = "",
    val newPassword: String = "",
    val passwordLoading: Boolean = false,
    val passwordError: AppErrorCode? = null,
    val newEmail: String = "",
    val newEmailPassword: String = "",
    val emailLoading: Boolean = false,
    val emailError: AppErrorCode? = null,
    val emailChangeSent: Boolean = false,
    val emailCode: String = "",
    val verifyingEmail: Boolean = false,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val auth: AuthRepository,
    session: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(
        session.user.value?.let { user ->
            ProfileUiState(
                firstName = user.firstName,
                lastName = user.lastName,
                email = user.email,
                locale = user.locale,
                timezone = user.timezone,
            )
        } ?: ProfileUiState(),
    )
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    fun onFirstNameChange(value: String) = _state.update { it.copy(firstName = value) }
    fun onLastNameChange(value: String) = _state.update { it.copy(lastName = value) }
    fun onLocaleChange(value: String) = _state.update { it.copy(locale = value) }
    fun onTimezoneChange(value: String) = _state.update { it.copy(timezone = value) }

    fun saveProfile() {
        val current = _state.value
        viewModelScope.launch {
            _state.update { it.copy(saving = true, saveError = null, savedNotice = null) }
            when (
                val result = auth.updateProfile(
                    firstName = current.firstName.trim(),
                    lastName = current.lastName.trim(),
                    locale = current.locale.trim(),
                    timezone = current.timezone.trim(),
                )
            ) {
                is ApiResult.Success -> _state.update {
                    it.copy(saving = false, savedNotice = R.string.profile_saved)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(saving = false, saveError = result.error.code)
                }
            }
        }
    }

    fun onCurrentPasswordChange(value: String) = _state.update { it.copy(currentPassword = value) }
    fun onNewPasswordChange(value: String) = _state.update { it.copy(newPassword = value) }

    fun changePassword() {
        val current = _state.value
        if (current.newPassword.length < NEW_PASSWORD_MIN_LENGTH) {
            _state.update { it.copy(passwordError = AppErrorCode.VALIDATION_ERROR) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(passwordLoading = true, passwordError = null) }
            when (
                val result = auth.changePassword(current.currentPassword, current.newPassword)
            ) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        passwordLoading = false,
                        currentPassword = "",
                        newPassword = "",
                        savedNotice = R.string.profile_password_changed,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(passwordLoading = false, passwordError = result.error.code)
                }
            }
        }
    }

    fun onNewEmailChange(value: String) = _state.update { it.copy(newEmail = value) }
    fun onNewEmailPasswordChange(value: String) =
        _state.update { it.copy(newEmailPassword = value) }

    fun requestEmailChange() {
        val current = _state.value
        if (current.newEmail.isBlank() || current.newEmailPassword.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(emailLoading = true, emailError = null) }
            when (val result = auth.changeEmail(current.newEmail, current.newEmailPassword)) {
                is ApiResult.Success -> _state.update {
                    it.copy(emailLoading = false, emailChangeSent = true)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(emailLoading = false, emailError = result.error.code)
                }
            }
        }
    }

    fun onEmailCodeChange(value: String) =
        _state.update { it.copy(emailCode = value.filter(Char::isDigit).take(6)) }

    fun verifyEmailChange() {
        val current = _state.value
        if (current.emailCode.length != 6) return
        viewModelScope.launch {
            _state.update { it.copy(verifyingEmail = true, emailError = null) }
            when (val result = auth.verifyEmailChange(current.emailCode)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        verifyingEmail = false,
                        emailChangeSent = false,
                        emailCode = "",
                        newEmail = "",
                        newEmailPassword = "",
                        email = it.newEmail.ifBlank { it.email },
                        savedNotice = R.string.profile_saved,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(verifyingEmail = false, emailError = result.error.code)
                }
            }
        }
    }
}