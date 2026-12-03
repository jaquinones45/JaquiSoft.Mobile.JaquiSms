package com.jaquisoft.jaquisms.features.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.auth.SocialRegistrationDraft
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CompleteRegistrationUiState(
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val emailLocked: Boolean = false,
    val acceptTerms: Boolean = false,
    val acceptPrivacy: Boolean = false,
    val loading: Boolean = false,
    val firstNameError: Int? = null,
    val lastNameError: Int? = null,
    val emailError: Int? = null,
    val acceptError: Int? = null,
    val error: AppErrorCode? = null,
)

@HiltViewModel
class CompleteRegistrationViewModel @Inject constructor(
    session: SessionManager,
    private val social: SocialAuthController,
) : ViewModel() {

    val draft: SocialRegistrationDraft? =
        (session.state.value as? AuthState.SocialRegistrationRequired)?.draft

    private val _state = MutableStateFlow(
        CompleteRegistrationUiState(
            firstName = draft?.suggestedFirstName.orEmpty(),
            lastName = draft?.suggestedLastName.orEmpty(),
            email = draft?.email.orEmpty(),
            emailLocked = draft?.email != null && draft.emailVerified,
        ),
    )
    val state: StateFlow<CompleteRegistrationUiState> = _state.asStateFlow()

    fun onFirstNameChange(value: String) =
        _state.update { it.copy(firstName = value, firstNameError = null, error = null) }

    fun onLastNameChange(value: String) =
        _state.update { it.copy(lastName = value, lastNameError = null, error = null) }

    fun onEmailChange(value: String) {
        if (_state.value.emailLocked) return
        _state.update { it.copy(email = value, emailError = null, error = null) }
    }

    fun onAcceptTermsChange(value: Boolean) =
        _state.update { it.copy(acceptTerms = value, acceptError = null) }

    fun onAcceptPrivacyChange(value: Boolean) =
        _state.update { it.copy(acceptPrivacy = value, acceptError = null) }

    fun submit() {
        val currentDraft = draft ?: run {
            _state.update { it.copy(error = AppErrorCode.SOCIAL_AUTH_FAILED) }
            return
        }
        val current = _state.value
        val firstNameError = if (current.firstName.isBlank()) R.string.validation_required else null
        val lastNameError = if (current.lastName.isBlank()) R.string.validation_required else null
        val email = if (current.emailLocked) currentDraft.email.orEmpty() else current.email
        val emailError = when {
            currentDraft.emailVerified && currentDraft.email != null -> null
            !isValidEmail(email) -> R.string.validation_email
            else -> null
        }
        val acceptError = if (current.acceptTerms && current.acceptPrivacy) {
            null
        } else {
            R.string.auth_social_accept_required
        }
        if (firstNameError != null || lastNameError != null || emailError != null || acceptError != null) {
            _state.update {
                it.copy(
                    firstNameError = firstNameError,
                    lastNameError = lastNameError,
                    emailError = emailError,
                    acceptError = acceptError,
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val result = social.completeRegistration(
                firstName = current.firstName,
                lastName = current.lastName,
                email = email.takeIf { !current.emailLocked },
                acceptTerms = current.acceptTerms,
                acceptPrivacyPolicy = current.acceptPrivacy,
            )
            if (result is ApiResult.Failure) {
                _state.update { it.copy(loading = false, error = result.error.code) }
            }
        }
    }

    fun cancel() = social.cancelRegistration()
}