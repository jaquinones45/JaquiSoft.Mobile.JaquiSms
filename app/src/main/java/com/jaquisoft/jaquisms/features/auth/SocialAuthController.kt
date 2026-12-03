package com.jaquisoft.jaquisms.features.auth

import android.app.Activity
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.jaquisoft.jaquisms.BuildConfig
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.auth.SocialProvider
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppError
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.network.auth.GoogleChallengeResponse
import com.jaquisoft.jaquisms.data.repository.AuthRepository
import com.jaquisoft.jaquisms.data.repository.SocialAuthOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import java.time.ZoneId

data class ProviderAvailability(val provider: SocialProvider, val enabled: Boolean)

sealed interface SocialAuthStatus {
    data object Idle : SocialAuthStatus
    data class InProgress(val provider: SocialProvider) : SocialAuthStatus
    data class AwaitingBrowser(val provider: SocialProvider) : SocialAuthStatus
    data class Error(val code: AppErrorCode) : SocialAuthStatus
    data class Linked(val provider: SocialProvider) : SocialAuthStatus
}

/**
 * Coordinates Google Credential Manager and the GitHub browser flow. Provider
 * secrets never reach the app: Google returns an ID token verified server-side
 * and GitHub returns a single-use code through a verified App Link.
 */
@Singleton
class SocialAuthController @Inject constructor(
    private val auth: AuthRepository,
    private val session: SessionManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _status = MutableStateFlow<SocialAuthStatus>(SocialAuthStatus.Idle)
    val status: StateFlow<SocialAuthStatus> = _status.asStateFlow()

    private data class PendingBrowser(val verifier: String)

    private val pendingBrowsers = ConcurrentHashMap<String, PendingBrowser>()

    fun clearStatus() {
        _status.value = SocialAuthStatus.Idle
    }

    suspend fun loadProviders(): List<ProviderAvailability> =
        when (val result = auth.providers()) {
            is ApiResult.Success -> result.value.mapNotNull { dto ->
                SocialProvider.fromApi(dto.id)?.let { ProviderAvailability(it, dto.enabled) }
            }

            is ApiResult.Failure -> emptyList()
        }

    suspend fun signInWithGoogle(activity: Activity, signUp: Boolean): SocialAuthStatus =
        googleFlow(activity, if (signUp) "SIGN_UP" else "SIGN_IN")

    suspend fun signInWithGithub(activity: Activity, signUp: Boolean): SocialAuthStatus =
        githubFlow(activity, if (signUp) "SIGN_UP" else "SIGN_IN")

    suspend fun linkGoogle(activity: Activity, currentPassword: String?): SocialAuthStatus =
        googleLinkFlow(activity, currentPassword)

    suspend fun linkGithub(activity: Activity, currentPassword: String?): SocialAuthStatus =
        githubLinkFlow(activity, currentPassword)

    fun handleIncomingLink(raw: String?) {
        val uri = parseCallback(raw) ?: return
        val error = uri.getQueryParameter("error")
        if (error != null) {
            _status.value = SocialAuthStatus.Error(AppErrorCode.fromApi(error))
            return
        }
        val code = uri.getQueryParameter("code")
        val transactionId = uri.getQueryParameter("tx")
        if (code.isNullOrBlank() || transactionId.isNullOrBlank()) {
            _status.value = SocialAuthStatus.Error(AppErrorCode.OAUTH_STATE_INVALID)
            return
        }
        val pending = pendingBrowsers.remove(transactionId)
        if (pending == null) {
            _status.value = SocialAuthStatus.Error(AppErrorCode.OAUTH_STATE_INVALID)
            return
        }
        scope.launch {
            _status.value = SocialAuthStatus.InProgress(SocialProvider.GITHUB)
            when (val result = auth.exchangeGithub(code, transactionId, pending.verifier)) {
                is ApiResult.Success -> _status.value = updateFromOutcome(result.value)
                is ApiResult.Failure -> _status.value = SocialAuthStatus.Error(result.error.code)
            }
        }
    }

    suspend fun completeRegistration(
        firstName: String,
        lastName: String,
        email: String?,
        acceptTerms: Boolean,
        acceptPrivacyPolicy: Boolean,
    ): ApiResult<Unit> {
        val draft = (session.state.value as? AuthState.SocialRegistrationRequired)?.draft
            ?: return ApiResult.Failure(AppError(AppErrorCode.SOCIAL_AUTH_FAILED))
        _status.value = SocialAuthStatus.InProgress(draft.provider)
        val result = auth.completeSocialRegistration(
            registrationToken = draft.registrationToken,
            firstName = firstName,
            lastName = lastName,
            email = email,
            acceptTerms = acceptTerms,
            acceptPrivacyPolicy = acceptPrivacyPolicy,
            locale = Locale.getDefault().toLanguageTag(),
            timezone = ZoneId.systemDefault().id,
        )
        _status.value = SocialAuthStatus.Idle
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Failure -> result
        }
    }

    fun cancelRegistration() {
        _status.value = SocialAuthStatus.Idle
        auth.cancelSocialRegistration()
    }

    private suspend fun googleFlow(
        activity: Activity,
        intent: String,
    ): SocialAuthStatus = withGoogle(activity) {
        val challenge = when (val result = auth.googleChallenge(intent)) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure -> return@withGoogle SocialAuthStatus.Error(result.error.code)
        }
        performGoogle(activity, challenge)
    }

    private suspend fun googleLinkFlow(
        activity: Activity,
        currentPassword: String?,
    ): SocialAuthStatus = withGoogle(activity) {
        when (val result = auth.linkProvider(SocialProvider.GOOGLE, null, currentPassword)) {
            is ApiResult.Success -> {
                val value = result.value
                val challengeId = value.challengeId
                val nonce = value.nonce
                if (value.provider != "google" || challengeId == null || nonce == null) {
                    SocialAuthStatus.Error(AppErrorCode.SOCIAL_AUTH_FAILED)
                } else {
                    performGoogle(
                        activity,
                        GoogleChallengeResponse(
                            challengeId = challengeId,
                            nonce = nonce,
                            serverClientId = value.serverClientId.orEmpty(),
                            expiresIn = value.expiresIn,
                        ),
                    )
                }
            }

            is ApiResult.Failure -> SocialAuthStatus.Error(result.error.code)
        }
    }

    private suspend fun withGoogle(
        activity: Activity,
        block: suspend () -> SocialAuthStatus,
    ): SocialAuthStatus {
        _status.value = SocialAuthStatus.InProgress(SocialProvider.GOOGLE)
        val result = try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: GetCredentialCancellationException) {
            SocialAuthStatus.Error(AppErrorCode.OAUTH_CANCELLED)
        } catch (_: NoCredentialException) {
            SocialAuthStatus.Error(AppErrorCode.SOCIAL_NO_CREDENTIALS)
        } catch (_: Exception) {
            SocialAuthStatus.Error(AppErrorCode.SOCIAL_AUTH_FAILED)
        }
        _status.value = result
        return result
    }

    private suspend fun performGoogle(
        activity: Activity,
        challenge: GoogleChallengeResponse,
    ): SocialAuthStatus {
        val clientId = challenge.serverClientId.ifBlank { BuildConfig.GOOGLE_WEB_CLIENT_ID }
        if (clientId.isBlank()) return SocialAuthStatus.Error(AppErrorCode.SOCIAL_AUTH_UNAVAILABLE)

        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(clientId)
            .setNonce(challenge.nonce)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val response = CredentialManager.create(activity).getCredential(activity, request)
        val credential = response.credential
        val idToken = if (
            credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            runCatching { GoogleIdTokenCredential.createFrom(credential.data).idToken }.getOrNull()
        } else {
            null
        } ?: return SocialAuthStatus.Error(AppErrorCode.SOCIAL_AUTH_FAILED)

        return when (val result = auth.googleSignIn(challenge.challengeId, challenge.nonce, idToken)) {
            is ApiResult.Success -> updateFromOutcome(result.value)
            is ApiResult.Failure -> SocialAuthStatus.Error(result.error.code)
        }
    }

    private suspend fun githubFlow(
        activity: Activity,
        intent: String,
    ): SocialAuthStatus {
        _status.value = SocialAuthStatus.InProgress(SocialProvider.GITHUB)
        val verifier = randomChallenge()
        val result = when (val start = auth.githubStart(intent, verifier)) {
            is ApiResult.Success -> openGithub(
                activity,
                start.value.transactionId,
                start.value.authorizationUrl,
                verifier,
            )

            is ApiResult.Failure -> SocialAuthStatus.Error(start.error.code)
        }
        _status.value = result
        return result
    }

    private suspend fun githubLinkFlow(
        activity: Activity,
        currentPassword: String?,
    ): SocialAuthStatus {
        _status.value = SocialAuthStatus.InProgress(SocialProvider.GITHUB)
        val verifier = randomChallenge()
        val result = when (val start = auth.linkProvider(SocialProvider.GITHUB, verifier, currentPassword)) {
            is ApiResult.Success -> {
                val transactionId = start.value.transactionId
                val url = start.value.authorizationUrl
                if (start.value.provider != "github" || transactionId == null || url == null) {
                    SocialAuthStatus.Error(AppErrorCode.SOCIAL_AUTH_FAILED)
                } else {
                    openGithub(activity, transactionId, url, verifier)
                }
            }

            is ApiResult.Failure -> SocialAuthStatus.Error(start.error.code)
        }
        _status.value = result
        return result
    }

    private fun openGithub(
        activity: Activity,
        transactionId: String,
        authorizationUrl: String,
        verifier: String,
    ): SocialAuthStatus {
        pendingBrowsers[transactionId] = PendingBrowser(verifier)
        return try {
            CustomTabsIntent.Builder()
                .setShowTitle(true)
                .setUrlBarHidingEnabled(true)
                .build()
                .launchUrl(activity, Uri.parse(authorizationUrl))
            SocialAuthStatus.AwaitingBrowser(SocialProvider.GITHUB)
        } catch (_: Exception) {
            pendingBrowsers.remove(transactionId)
            SocialAuthStatus.Error(AppErrorCode.SOCIAL_AUTH_UNAVAILABLE)
        }
    }

    private fun updateFromOutcome(outcome: SocialAuthOutcome): SocialAuthStatus = when (outcome) {
        SocialAuthOutcome.Authenticated,
        is SocialAuthOutcome.RegistrationRequired,
        is SocialAuthOutcome.EmailVerificationRequired,
        -> SocialAuthStatus.Idle

        is SocialAuthOutcome.Linked -> SocialAuthStatus.Linked(outcome.provider)
    }

    private fun parseCallback(raw: String?): Uri? {
        if (raw.isNullOrBlank()) return null
        val expected = BuildConfig.OAUTH_ANDROID_RETURN_URL.toHttpUrlOrNull() ?: return null
        val callback = raw.toHttpUrlOrNull() ?: return null
        if (callback.scheme != "https") return null
        if (callback.host != expected.host) return null
        if (callback.encodedPath != expected.encodedPath) return null
        return Uri.parse(callback.toString())
    }

    private fun randomChallenge(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

}