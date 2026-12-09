package com.jaquisoft.jaquisms.core.network.auth

import com.jaquisoft.jaquisms.core.auth.AuthTokens
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface RefreshOutcome {
    data object Success : RefreshOutcome
    /** Refresh token definitively invalid: the user must sign in again. */
    data object SignedOut : RefreshOutcome
    /** Rotation grace window: a concurrent refresh won, retry once. */
    data object Retry : RefreshOutcome
    /** Network/server failure: never clear the session for this. */
    data object Transient : RefreshOutcome
}

/**
 * Performs the refresh call with a bare OkHttp client so it cannot re-enter the
 * authenticator (no loops). Rotation and reuse detection are handled by the API.
 */
@Singleton
class RefreshTokenService @Inject constructor(
    private val client: OkHttpClient,
    private val json: Json,
    private val settingsRepository: SettingsRepository,
    private val session: SessionManager,
) {
    suspend fun refresh(): RefreshOutcome {
        val refreshToken = session.refreshToken() ?: return RefreshOutcome.SignedOut
        val baseUrl = AuthApiProvider.resolveBaseUrl(settingsRepository.current().apiBaseUrl)
        val body = json.encodeToString(RefreshRequest.serializer(), RefreshRequest(refreshToken))
            .toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url("${baseUrl}auth/refresh")
            .post(body)
            .header("Accept", "application/json")
            .build()

        // OkHttp's execute() is blocking; bootstrap calls this from the main dispatcher.
        val response = withContext(Dispatchers.IO) {
            try {
                client.newCall(request).execute()
            } catch (_: IOException) {
                null
            }
        } ?: return RefreshOutcome.Transient
        response.use {
            if (it.isSuccessful) {
                val payload = it.body?.string()
                val tokens = payload?.let { raw ->
                    runCatching { json.decodeFromString(TokenPairDto.serializer(), raw) }.getOrNull()
                } ?: return RefreshOutcome.Transient
                session.updateTokens(
                    AuthTokens(
                        accessToken = tokens.accessToken,
                        refreshToken = tokens.refreshToken,
                        expiresIn = tokens.expiresIn,
                        sessionId = tokens.sessionId,
                    ),
                )
                return RefreshOutcome.Success
            }

            val error = parseError(json, it)
            return when {
                error.code == AppErrorCode.REFRESH_RETRY -> RefreshOutcome.Retry
                it.code == 401 || error.code in DEFINITIVE_SIGNOUT -> {
                    session.markSessionExpired()
                    RefreshOutcome.SignedOut
                }

                else -> RefreshOutcome.Transient
            }
        }
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        val DEFINITIVE_SIGNOUT = setOf(
            AppErrorCode.SESSION_EXPIRED,
            AppErrorCode.SESSION_REVOKED,
            AppErrorCode.TOKEN_REUSE_DETECTED,
            AppErrorCode.UNAUTHENTICATED,
            AppErrorCode.USER_DISABLED,
            AppErrorCode.ACCOUNT_SUSPENDED,
        )
    }
}