package com.jaquisoft.jaquisms.data.repository

import android.os.Build
import com.jaquisoft.jaquisms.BuildConfig
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.AuthTokens
import com.jaquisoft.jaquisms.core.auth.CachedSession
import com.jaquisoft.jaquisms.core.auth.SessionInfo
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.auth.SocialProvider
import com.jaquisoft.jaquisms.core.auth.SocialRegistrationDraft
import com.jaquisoft.jaquisms.core.network.auth.AcceptInvitationRequest
import com.jaquisoft.jaquisms.core.network.auth.AccessMethodsResponse
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.ChangeEmailRequest
import com.jaquisoft.jaquisms.core.network.auth.ChangePasswordRequest
import com.jaquisoft.jaquisms.core.network.auth.CompleteRegistrationRequest
import com.jaquisoft.jaquisms.core.network.auth.CreateAccountRequest
import com.jaquisoft.jaquisms.core.network.auth.ForgotPasswordRequest
import com.jaquisoft.jaquisms.core.network.auth.GithubStartRequest
import com.jaquisoft.jaquisms.core.network.auth.GoogleChallengeRequest
import com.jaquisoft.jaquisms.core.network.auth.GoogleChallengeResponse
import com.jaquisoft.jaquisms.core.network.auth.GoogleLoginRequest
import com.jaquisoft.jaquisms.core.network.auth.LinkProviderRequest
import com.jaquisoft.jaquisms.core.network.auth.LinkStartResponse
import com.jaquisoft.jaquisms.core.network.auth.LoginRequest
import com.jaquisoft.jaquisms.core.network.auth.MeResponse
import com.jaquisoft.jaquisms.core.network.auth.OAuthExchangeRequest
import com.jaquisoft.jaquisms.core.network.auth.OAuthResultDto
import com.jaquisoft.jaquisms.core.network.auth.ProviderStatusDto
import com.jaquisoft.jaquisms.core.network.auth.RefreshOutcome
import com.jaquisoft.jaquisms.core.network.auth.RefreshTokenService
import com.jaquisoft.jaquisms.core.network.auth.RegisterRequest
import com.jaquisoft.jaquisms.core.network.auth.ResendVerificationRequest
import com.jaquisoft.jaquisms.core.network.auth.ResetPasswordRequest
import com.jaquisoft.jaquisms.core.network.auth.SetupPasswordRequest
import com.jaquisoft.jaquisms.core.network.auth.UpdateProfileRequest
import com.jaquisoft.jaquisms.core.network.auth.UnlinkResponse
import com.jaquisoft.jaquisms.core.network.auth.VerifyEmailChangeRequest
import com.jaquisoft.jaquisms.core.network.auth.VerifyEmailRequest
import com.jaquisoft.jaquisms.core.network.auth.apiCall
import com.jaquisoft.jaquisms.data.mapper.sessionInfo
import com.jaquisoft.jaquisms.data.mapper.toDomain
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val provider: AuthApiProvider,
    private val session: SessionManager,
    private val refresher: RefreshTokenService,
    private val json: Json,
) {
    val state: StateFlow<AuthState> = session.state

    private val bootstrapGuard = AtomicBoolean(false)

    /**
     * Cold start: restores the encrypted snapshot, then validates the refresh
     * token. Transient failures keep the session (no logout) and fall back to
     * the cached profile; only definitive API errors show SESSION_EXPIRED.
     */
    suspend fun bootstrap() {
        if (!bootstrapGuard.compareAndSet(false, true)) return
        try {
            val cached = session.restoreCached()
            if (!session.hasRefreshToken()) {
                session.markUnauthenticated()
                return
            }
            when (refresher.refresh()) {
                RefreshOutcome.Success -> when (val me = fetchMe()) {
                    is ApiResult.Success -> applyMe(me.value, preferredAccountId = null)
                    is ApiResult.Failure -> restoreOffline(cached)
                }

                RefreshOutcome.SignedOut ->
                    if (session.state.value is AuthState.Initializing) session.markUnauthenticated()

                RefreshOutcome.Retry, RefreshOutcome.Transient -> restoreOffline(cached)
            }
        } catch (_: Exception) {
            // Startup must never crash or leave the splash spinning; the stored
            // session is kept so the next launch retries.
            if (session.state.value is AuthState.Initializing) session.markUnauthenticated()
        }
    }

    suspend fun login(email: String, password: String): ApiResult<Unit> {
        val api = provider.api()
        val result = apiCall(json) {
            api.login(
                LoginRequest(
                    email = email.trim().lowercase(),
                    password = password,
                    installationId = session.installationId(),
                    deviceName = Build.MODEL,
                    appVersion = BuildConfig.VERSION_NAME,
                ),
            )
        }
        return when (result) {
            is ApiResult.Success -> {
                val value = result.value
                applyLogin(
                    accessToken = value.accessToken,
                    refreshToken = value.refreshToken,
                    expiresIn = value.expiresIn,
                    sessionId = value.sessionId,
                    user = value.user.toDomain(),
                    accounts = value.accounts.map { it.toDomain() },
                )
                ApiResult.Success(Unit)
            }

            is ApiResult.Failure -> {
                if (result.error.code == AppErrorCode.EMAIL_NOT_VERIFIED) {
                    session.requireEmailVerification(email)
                }
                result
            }
        }
    }

    suspend fun register(
        firstName: String,
        lastName: String,
        email: String,
        password: String,
        locale: String?,
        timezone: String,
    ): ApiResult<Unit> {
        val api = provider.api()
        val result = apiCall(json) {
            api.register(
                RegisterRequest(
                    firstName = firstName.trim(),
                    lastName = lastName.trim(),
                    email = email.trim(),
                    password = password,
                    acceptTerms = true,
                    acceptPrivacyPolicy = true,
                    locale = locale,
                    timezone = timezone,
                ),
            )
        }
        return when (result) {
            is ApiResult.Success -> {
                session.requireEmailVerification(email)
                ApiResult.Success(Unit)
            }

            is ApiResult.Failure -> result
        }
    }

    suspend fun verifyEmail(email: String, code: String): ApiResult<Unit> {
        val api = provider.api()
        val result = apiCall(json) { api.verifyEmail(VerifyEmailRequest(email.trim(), code.trim())) }
        return if (result is ApiResult.Success) {
            session.onEmailVerified()
            ApiResult.Success(Unit)
        } else {
            result as ApiResult.Failure
        }
    }

    suspend fun resendVerification(email: String): ApiResult<Unit> {
        val api = provider.api()
        val result = apiCall(json) {
            api.resendVerification(ResendVerificationRequest(email.trim()))
        }
        return result.toUnit()
    }

    suspend fun forgotPassword(email: String): ApiResult<Unit> {
        val api = provider.api()
        val result = apiCall(json) { api.forgotPassword(ForgotPasswordRequest(email.trim())) }
        return result.toUnit()
    }

    suspend fun resetPassword(email: String, code: String, newPassword: String): ApiResult<Unit> {
        val api = provider.api()
        val result = apiCall(json) {
            api.resetPassword(ResetPasswordRequest(email.trim(), code.trim(), newPassword))
        }
        return result.toUnit()
    }

    suspend fun logout() {
        runCatching { provider.api().logout() }
        session.clearSession(expired = false)
    }

    suspend fun logoutAll(): ApiResult<Unit> {
        val api = provider.api()
        val result = apiCall(json) { api.logoutAll() }
        session.clearSession(expired = false)
        return result.toUnit()
    }

    suspend fun me(): ApiResult<MeResponse> = refreshProfile()

    suspend fun updateProfile(
        firstName: String?,
        lastName: String?,
        locale: String?,
        timezone: String?,
    ): ApiResult<Unit> {
        val api = provider.api()
        val result = apiCall(json) {
            api.updateProfile(UpdateProfileRequest(firstName, lastName, locale, timezone))
        }
        return when (result) {
            is ApiResult.Success -> {
                session.applyProfile(
                    user = result.value.user.toDomain(),
                    accounts = session.accounts.value,
                )
                ApiResult.Success(Unit)
            }

            is ApiResult.Failure -> result
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): ApiResult<Unit> {
        val api = provider.api()
        val result = apiCall(json) {
            api.changePassword(ChangePasswordRequest(currentPassword, newPassword))
        }
        return result.toUnit()
    }

    suspend fun changeEmail(newEmail: String, currentPassword: String): ApiResult<Unit> {
        val api = provider.api()
        val result = apiCall(json) {
            api.changeEmail(ChangeEmailRequest(newEmail.trim(), currentPassword))
        }
        return result.toUnit()
    }

    suspend fun verifyEmailChange(code: String): ApiResult<Unit> {
        val api = provider.api()
        val result = apiCall(json) { api.verifyEmailChange(VerifyEmailChangeRequest(code.trim())) }
        if (result is ApiResult.Success) refreshProfile()
        return result.toUnit()
    }

    suspend fun sessions(): ApiResult<List<SessionInfo>> {
        val api = provider.api()
        return when (val result = apiCall(json) { api.sessions() }) {
            is ApiResult.Success -> ApiResult.Success(result.value.map(::sessionInfo))
            is ApiResult.Failure -> result
        }
    }

    suspend fun revokeSession(sessionId: String): ApiResult<Unit> {
        val api = provider.api()
        val result = apiCall(json) { api.revokeSession(sessionId) }
        if (result is ApiResult.Success && session.sessionId() == sessionId) {
            session.clearSession(expired = false)
        }
        return result.toUnit()
    }

    suspend fun acceptInvitation(code: String): ApiResult<String> {
        val api = provider.api()
        return when (val result = apiCall(json) {
            api.acceptInvitation(AcceptInvitationRequest(code.trim().uppercase()))
        }) {
            is ApiResult.Success -> {
                refreshProfile(preferredAccountId = result.value.account.accountId)
                ApiResult.Success(result.value.account.name)
            }

            is ApiResult.Failure -> result
        }
    }

    suspend fun createAccount(name: String): ApiResult<String> {
        val api = provider.api()
        return when (val result = apiCall(json) { api.createAccount(CreateAccountRequest(name.trim())) }) {
            is ApiResult.Success -> {
                refreshProfile(preferredAccountId = result.value.account.id)
                ApiResult.Success(result.value.account.id)
            }

            is ApiResult.Failure -> result
        }
    }

    fun acknowledgeSessionExpiry() = session.acknowledgeSessionExpiry()

    /** Leaves the email-verification gate and returns to the sign-in screen. */
    fun cancelEmailVerification() = session.onEmailVerified()

    fun cancelSocialRegistration() = session.cancelSocialRegistration()

    suspend fun providers(): ApiResult<List<ProviderStatusDto>> {
        val api = provider.api()
        return when (val result = apiCall(json) { api.providers() }) {
            is ApiResult.Success -> ApiResult.Success(result.value.providers)
            is ApiResult.Failure -> result
        }
    }

    suspend fun googleChallenge(intent: String): ApiResult<GoogleChallengeResponse> {
        val api = provider.api()
        return apiCall(json) {
            api.googleChallenge(
                GoogleChallengeRequest(
                    intent = intent,
                    installationId = session.installationId(),
                    deviceName = Build.MODEL,
                    appVersion = BuildConfig.VERSION_NAME,
                ),
            )
        }
    }

    suspend fun googleSignIn(
        challengeId: String,
        nonce: String,
        idToken: String,
    ): ApiResult<SocialAuthOutcome> {
        val api = provider.api()
        val result = apiCall(json) {
            api.googleLogin(
                GoogleLoginRequest(
                    challengeId = challengeId,
                    nonce = nonce,
                    idToken = idToken,
                    installationId = session.installationId(),
                    deviceName = Build.MODEL,
                    appVersion = BuildConfig.VERSION_NAME,
                ),
            )
        }
        return result.applyOAuthOutcome()
    }

    suspend fun githubStart(
        intent: String,
        returnChallenge: String,
    ): ApiResult<com.jaquisoft.jaquisms.core.network.auth.GithubStartResponse> {
        val api = provider.api()
        return apiCall(json) {
            api.githubStart(
                GithubStartRequest(
                    intent = intent,
                    returnChallenge = returnChallenge,
                    installationId = session.installationId(),
                    deviceName = Build.MODEL,
                    appVersion = BuildConfig.VERSION_NAME,
                ),
            )
        }
    }

    suspend fun exchangeGithub(
        code: String,
        transactionId: String,
        verifier: String,
    ): ApiResult<SocialAuthOutcome> {
        val api = provider.api()
        val result = apiCall(json) {
            api.oauthExchange(OAuthExchangeRequest(code, transactionId, verifier))
        }
        return result.applyOAuthOutcome()
    }

    suspend fun completeSocialRegistration(
        registrationToken: String,
        firstName: String,
        lastName: String,
        email: String?,
        acceptTerms: Boolean,
        acceptPrivacyPolicy: Boolean,
        locale: String?,
        timezone: String,
    ): ApiResult<SocialAuthOutcome> {
        val api = provider.api()
        val result = apiCall(json) {
            api.completeRegistration(
                CompleteRegistrationRequest(
                    registrationToken = registrationToken,
                    firstName = firstName.trim(),
                    lastName = lastName.trim(),
                    email = email?.trim()?.takeIf { it.isNotBlank() },
                    acceptTerms = acceptTerms,
                    acceptPrivacyPolicy = acceptPrivacyPolicy,
                    locale = locale,
                    timezone = timezone,
                ),
            )
        }
        return result.applyOAuthOutcome()
    }

    suspend fun accessMethods(): ApiResult<AccessMethodsResponse> {
        val api = provider.api()
        return apiCall(json) { api.accessMethods() }
    }

    suspend fun linkProvider(
        providerId: SocialProvider,
        returnChallenge: String?,
        currentPassword: String?,
    ): ApiResult<LinkStartResponse> {
        val api = provider.api()
        return apiCall(json) {
            api.linkProvider(
                providerId.apiValue,
                LinkProviderRequest(returnChallenge = returnChallenge, currentPassword = currentPassword),
            )
        }
    }

    suspend fun unlinkProvider(providerId: SocialProvider): ApiResult<UnlinkResponse> {
        val api = provider.api()
        return apiCall(json) { api.unlinkProvider(providerId.apiValue) }
    }

    suspend fun setupPassword(
        newPassword: String,
        confirmPassword: String,
        currentPassword: String?,
    ): ApiResult<Unit> {
        val api = provider.api()
        val result = apiCall(json) {
            api.setupPassword(SetupPasswordRequest(newPassword, confirmPassword, currentPassword))
        }
        return result.toUnit()
    }

    private fun applyLogin(
        accessToken: String,
        refreshToken: String,
        expiresIn: Long,
        sessionId: String,
        user: com.jaquisoft.jaquisms.core.auth.AuthUser,
        accounts: List<com.jaquisoft.jaquisms.core.auth.AccountSummary>,
    ) {
        session.applySession(
            tokens = AuthTokens(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresIn = expiresIn,
                sessionId = sessionId,
            ),
            user = user,
            accounts = accounts,
        )
    }

    private fun ApiResult<OAuthResultDto>.applyOAuthOutcome(): ApiResult<SocialAuthOutcome> {
        val result = this
        if (result is ApiResult.Failure) return result
        result as ApiResult.Success
        val dto = result.value
        return when (dto.status) {
            "AUTHENTICATED" -> {
                val user = dto.user
                val accessToken = dto.accessToken
                val refreshToken = dto.refreshToken
                val sessionId = dto.sessionId
                if (user == null || accessToken == null || refreshToken == null || sessionId == null) {
                    ApiResult.Failure(
                        com.jaquisoft.jaquisms.core.network.auth.AppError(
                            AppErrorCode.INTERNAL_ERROR,
                            "Respuesta de autenticación incompleta",
                        ),
                    )
                } else {
                    applyLogin(
                        accessToken = accessToken,
                        refreshToken = refreshToken,
                        expiresIn = dto.expiresIn ?: 0,
                        sessionId = sessionId,
                        user = user.toDomain(),
                        accounts = dto.accounts.map { it.toDomain() },
                    )
                    ApiResult.Success(SocialAuthOutcome.Authenticated)
                }
            }

            "REGISTRATION_REQUIRED" -> {
                val providerId = SocialProvider.fromApi(dto.provider)
                val token = dto.registrationToken
                if (providerId == null || token == null) {
                    ApiResult.Failure(
                        com.jaquisoft.jaquisms.core.network.auth.AppError(
                            AppErrorCode.INTERNAL_ERROR,
                            "Respuesta de registro incompleta",
                        ),
                    )
                } else {
                    val draft = SocialRegistrationDraft(
                        registrationToken = token,
                        provider = providerId,
                        email = dto.email,
                        emailVerified = dto.emailVerified == true,
                        emailRequired = dto.emailRequired == true,
                        suggestedFirstName = dto.suggested?.firstName,
                        suggestedLastName = dto.suggested?.lastName,
                        suggestedAvatarUrl = dto.suggested?.avatarUrl,
                    )
                    session.requireSocialRegistration(draft)
                    ApiResult.Success(SocialAuthOutcome.RegistrationRequired(draft))
                }
            }

            "LINKED" -> ApiResult.Success(
                SocialAuthOutcome.Linked(SocialProvider.fromApi(dto.provider) ?: SocialProvider.GOOGLE),
            )

            "EMAIL_VERIFICATION_REQUIRED" -> {
                val email = dto.email.orEmpty()
                session.requireEmailVerification(email)
                ApiResult.Success(SocialAuthOutcome.EmailVerificationRequired(email))
            }

            else -> ApiResult.Failure(
                com.jaquisoft.jaquisms.core.network.auth.AppError(
                    AppErrorCode.INTERNAL_ERROR,
                    "Estado de autenticación desconocido: ${dto.status}",
                ),
            )
        }
    }

    private suspend fun fetchMe(): ApiResult<MeResponse> {
        val api = provider.api()
        return apiCall(json) { api.me() }
    }

    private suspend fun refreshProfile(preferredAccountId: String? = null): ApiResult<MeResponse> {
        val result = fetchMe()
        if (result is ApiResult.Success) {
            applyMe(result.value, preferredAccountId)
        }
        return result
    }

    private fun applyMe(me: MeResponse, preferredAccountId: String?) {
        session.applyProfile(
            user = me.user.toDomain(),
            accounts = me.accounts.map { it.toDomain() },
            preferredAccountId = preferredAccountId,
        )
    }

    private fun restoreOffline(cached: CachedSession?) {
        if (cached != null) {
            session.applyProfile(cached.user, cached.accounts, cached.activeAccountId)
        } else {
            session.markUnauthenticated()
        }
    }

    private fun ApiResult<*>.toUnit(): ApiResult<Unit> = when (this) {
        is ApiResult.Success -> ApiResult.Success(Unit)
        is ApiResult.Failure -> this
    }
}
sealed interface SocialAuthOutcome {
    data object Authenticated : SocialAuthOutcome
    data class RegistrationRequired(val draft: SocialRegistrationDraft) : SocialAuthOutcome
    data class Linked(val provider: SocialProvider) : SocialAuthOutcome
    data class EmailVerificationRequired(val email: String) : SocialAuthOutcome
}
