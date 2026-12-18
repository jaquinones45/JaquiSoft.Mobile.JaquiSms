package com.jaquisoft.jaquisms.features.auth

import android.app.Activity
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.auth.SocialProvider
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject

private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
private val LANGUAGE_TAG_REGEX = Regex("^[a-z]{2,3}$")
private val REGION_TAG_REGEX = Regex("^[A-Z]{2}$")

internal const val NEW_PASSWORD_MIN_LENGTH = 10

internal fun isValidEmail(value: String): Boolean = EMAIL_REGEX.matches(value.trim())

/** Android's Locale.toLanguageTag() can emit es-419 or bare es; the API stores language-REGION. */
internal fun appLocaleTag(locale: Locale = Locale.getDefault()): String? {
    val language = locale.language.lowercase(Locale.ROOT)
    val region = locale.country.uppercase(Locale.ROOT)
    if (!LANGUAGE_TAG_REGEX.matches(language) || !REGION_TAG_REGEX.matches(region)) return null
    return "$language-$region"
}

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val loading: Boolean = false,
    val emailError: Int? = null,
    val passwordError: Int? = null,
    val error: AppErrorCode? = null,
    val providers: List<ProviderAvailability> = emptyList(),
    val socialBusy: SocialProvider? = null,
    val socialError: AppErrorCode? = null,
    val awaitingBrowser: Boolean = false,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val social: SocialAuthController,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.update { it.copy(providers = social.loadProviders()) }
        }
        viewModelScope.launch {
            social.status.collect { status -> _state.update { it.withSocialStatus(status) } }
        }
    }

    fun onEmailChange(value: String) =
        _state.update { it.copy(email = value, emailError = null, error = null) }

    fun onPasswordChange(value: String) =
        _state.update { it.copy(password = value, passwordError = null, error = null) }

    fun submit() {
        val current = _state.value
        val emailError = if (isValidEmail(current.email)) null else R.string.validation_email
        val passwordError = if (current.password.length >= MIN_PASSWORD) {
            null
        } else {
            R.string.validation_password_length
        }
        if (emailError != null || passwordError != null) {
            _state.update { it.copy(emailError = emailError, passwordError = passwordError) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = auth.login(current.email, current.password)) {
                is ApiResult.Success -> Unit
                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }

    fun signInWithGoogle(activity: Activity) {
        _state.update { it.copy(socialError = null) }
        viewModelScope.launch { social.signInWithGoogle(activity, signUp = false) }
    }

    fun signInWithGithub(activity: Activity) {
        _state.update { it.copy(socialError = null) }
        viewModelScope.launch { social.signInWithGithub(activity, signUp = false) }
    }

    fun clearSocialError() = _state.update { it.copy(socialError = null) }

    companion object {
        const val MIN_PASSWORD = 8
    }
}

private fun LoginUiState.withSocialStatus(status: SocialAuthStatus): LoginUiState = when (status) {
    SocialAuthStatus.Idle -> copy(socialBusy = null, awaitingBrowser = false)
    is SocialAuthStatus.InProgress -> copy(socialBusy = status.provider, awaitingBrowser = false)
    is SocialAuthStatus.AwaitingBrowser -> copy(socialBusy = null, awaitingBrowser = true)
    is SocialAuthStatus.Error -> copy(
        socialBusy = null,
        awaitingBrowser = false,
        socialError = status.code,
    )

    is SocialAuthStatus.Linked -> copy(socialBusy = null, awaitingBrowser = false)
}

data class RegisterUiState(
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val loading: Boolean = false,
    val firstNameError: Int? = null,
    val lastNameError: Int? = null,
    val emailError: Int? = null,
    val passwordError: Int? = null,
    val confirmError: Int? = null,
    val error: AppErrorCode? = null,
    val providers: List<ProviderAvailability> = emptyList(),
    val socialBusy: SocialProvider? = null,
    val socialError: AppErrorCode? = null,
    val awaitingBrowser: Boolean = false,
)

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val social: SocialAuthController,
) : ViewModel() {

    private val _state = MutableStateFlow(RegisterUiState())
    val state: StateFlow<RegisterUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.update { it.copy(providers = social.loadProviders()) }
        }
        viewModelScope.launch {
            social.status.collect { status ->
                _state.update { current ->
                    when (status) {
                        SocialAuthStatus.Idle -> current.copy(
                            socialBusy = null,
                            awaitingBrowser = false,
                        )

                        is SocialAuthStatus.InProgress -> current.copy(
                            socialBusy = status.provider,
                            awaitingBrowser = false,
                        )

                        is SocialAuthStatus.AwaitingBrowser -> current.copy(
                            socialBusy = null,
                            awaitingBrowser = true,
                        )

                        is SocialAuthStatus.Error -> current.copy(
                            socialBusy = null,
                            awaitingBrowser = false,
                            socialError = status.code,
                        )

                        is SocialAuthStatus.Linked -> current.copy(
                            socialBusy = null,
                            awaitingBrowser = false,
                        )
                    }
                }
            }
        }
    }

    fun onFirstNameChange(value: String) =
        _state.update { it.copy(firstName = value, firstNameError = null, error = null) }

    fun onLastNameChange(value: String) =
        _state.update { it.copy(lastName = value, lastNameError = null, error = null) }

    fun onEmailChange(value: String) =
        _state.update { it.copy(email = value, emailError = null, error = null) }

    fun onPasswordChange(value: String) =
        _state.update { it.copy(password = value, passwordError = null, error = null) }

    fun onConfirmChange(value: String) =
        _state.update { it.copy(confirmPassword = value, confirmError = null, error = null) }

    fun submit() {
        val current = _state.value
        val firstNameError = if (current.firstName.isBlank()) R.string.validation_required else null
        val lastNameError = if (current.lastName.isBlank()) R.string.validation_required else null
        val emailError = if (isValidEmail(current.email)) null else R.string.validation_email
        val passwordError = if (current.password.length >= NEW_PASSWORD_MIN_LENGTH) {
            null
        } else {
            R.string.validation_password_setup_length
        }
        val confirmError = if (current.password == current.confirmPassword) {
            null
        } else {
            R.string.validation_password_mismatch
        }
        if (firstNameError != null || lastNameError != null || emailError != null ||
            passwordError != null || confirmError != null
        ) {
            _state.update {
                it.copy(
                    firstNameError = firstNameError,
                    lastNameError = lastNameError,
                    emailError = emailError,
                    passwordError = passwordError,
                    confirmError = confirmError,
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val result = auth.register(
                firstName = current.firstName,
                lastName = current.lastName,
                email = current.email,
                password = current.password,
                locale = appLocaleTag(),
                timezone = ZoneId.systemDefault().id,
            )
            if (result is ApiResult.Failure) {
                _state.update { it.copy(loading = false, error = result.error.code) }
            }
        }
    }

    fun signInWithGoogle(activity: Activity) {
        _state.update { it.copy(socialError = null) }
        viewModelScope.launch { social.signInWithGoogle(activity, signUp = true) }
    }

    fun signInWithGithub(activity: Activity) {
        _state.update { it.copy(socialError = null) }
        viewModelScope.launch { social.signInWithGithub(activity, signUp = true) }
    }

    fun clearSocialError() = _state.update { it.copy(socialError = null) }
}

data class VerificationUiState(
    val code: String = "",
    val loading: Boolean = false,
    val resending: Boolean = false,
    val resendCooldown: Int = 0,
    val codeError: Int? = null,
    val error: AppErrorCode? = null,
    val notice: Int? = null,
)

@HiltViewModel
class EmailVerificationViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val auth: AuthRepository,
) : ViewModel() {

    val email: String = savedStateHandle.get<String>("email").orEmpty()

    private val _state = MutableStateFlow(VerificationUiState())
    val state: StateFlow<VerificationUiState> = _state.asStateFlow()

    fun onCodeChange(value: String) =
        _state.update { it.copy(code = value.filter(Char::isDigit).take(6), codeError = null, error = null) }

    fun verify(email: String = this.email) {
        val code = _state.value.code
        if (code.length != 6) {
            _state.update { it.copy(codeError = R.string.validation_code_length) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = auth.verifyEmail(email, code)) {
                is ApiResult.Success -> _state.update { it.copy(loading = false) }
                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }

    fun resend(email: String = this.email) {
        if (_state.value.resendCooldown > 0 || _state.value.resending) return
        viewModelScope.launch {
            _state.update { it.copy(resending = true, error = null, notice = null) }
            when (val result = auth.resendVerification(email)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(resending = false, notice = R.string.auth_code_resent) }
                    startCooldown()
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(resending = false, error = result.error.code)
                }
            }
        }
    }

    private fun startCooldown() {
        viewModelScope.launch {
            for (remaining in RESEND_COOLDOWN_SECONDS downTo 1) {
                _state.update { it.copy(resendCooldown = remaining) }
                delay(1_000)
            }
            _state.update { it.copy(resendCooldown = 0) }
        }
    }

    companion object {
        const val RESEND_COOLDOWN_SECONDS = 30
    }
}

data class RecoveryUiState(
    val step: Int = 0,
    val email: String = "",
    val code: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val loading: Boolean = false,
    val emailError: Int? = null,
    val codeError: Int? = null,
    val passwordError: Int? = null,
    val confirmError: Int? = null,
    val error: AppErrorCode? = null,
    val done: Boolean = false,
)

@HiltViewModel
class PasswordRecoveryViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(RecoveryUiState())
    val state: StateFlow<RecoveryUiState> = _state.asStateFlow()

    fun onEmailChange(value: String) =
        _state.update { it.copy(email = value, emailError = null, error = null) }

    fun onCodeChange(value: String) =
        _state.update { it.copy(code = value.filter(Char::isDigit).take(6), codeError = null, error = null) }

    fun onPasswordChange(value: String) =
        _state.update { it.copy(password = value, passwordError = null, error = null) }

    fun onConfirmChange(value: String) =
        _state.update { it.copy(confirmPassword = value, confirmError = null, error = null) }

    fun requestCode() {
        if (!isValidEmail(_state.value.email)) {
            _state.update { it.copy(emailError = R.string.validation_email) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = auth.forgotPassword(_state.value.email)) {
                is ApiResult.Success -> _state.update { it.copy(loading = false, step = 1) }
                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }

    fun confirmCode() {
        if (_state.value.code.length != 6) {
            _state.update { it.copy(codeError = R.string.validation_code_length) }
            return
        }
        _state.update { it.copy(step = 2) }
    }

    fun resetPassword() {
        val current = _state.value
        val passwordError = if (current.password.length >= NEW_PASSWORD_MIN_LENGTH) {
            null
        } else {
            R.string.validation_password_setup_length
        }
        val confirmError = if (current.password == current.confirmPassword) {
            null
        } else {
            R.string.validation_password_mismatch
        }
        if (passwordError != null || confirmError != null) {
            _state.update { it.copy(passwordError = passwordError, confirmError = confirmError) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val result = auth.resetPassword(current.email, current.code, current.password)
            _state.update {
                when (result) {
                    is ApiResult.Success -> it.copy(loading = false, done = true)
                    is ApiResult.Failure -> it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }

    fun backToStep(step: Int) = _state.update { it.copy(step = step, error = null) }
}

data class AccountSetupUiState(
    val organizationName: String = "",
    val invitationCode: String = "",
    val loading: Boolean = false,
    val nameError: Int? = null,
    val codeError: Int? = null,
    val error: AppErrorCode? = null,
    val successMessage: String? = null,
)

@HiltViewModel
class AccountSetupViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val session: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(AccountSetupUiState())
    val state: StateFlow<AccountSetupUiState> = _state.asStateFlow()

    fun onNameChange(value: String) =
        _state.update { it.copy(organizationName = value, nameError = null, error = null) }

    fun onCodeChange(value: String) =
        _state.update { it.copy(invitationCode = value.trim().uppercase(), codeError = null, error = null) }

    fun createAccount() {
        if (_state.value.organizationName.isBlank()) {
            _state.update { it.copy(nameError = R.string.validation_required) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = auth.createAccount(_state.value.organizationName)) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, successMessage = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }

    fun acceptInvitation() {
        if (_state.value.invitationCode.isBlank()) {
            _state.update { it.copy(codeError = R.string.validation_required) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = auth.acceptInvitation(_state.value.invitationCode)) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, successMessage = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }

    fun dismissSuccess() = _state.update { it.copy(successMessage = null) }

    fun select(accountId: String) {
        session.selectAccount(accountId)
    }
}