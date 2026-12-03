package com.jaquisoft.jaquisms.core.network.auth

import com.jaquisoft.jaquisms.core.auth.SessionManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 401 handling with a single-flight refresh: concurrent 401s wait on one mutex,
 * the first rotates the token and the rest reuse the new token. At most one
 * retry per call, never on the refresh endpoint itself, and transient network
 * failures never sign the user out.
 */
@Singleton
class TokenAuthenticator @Inject constructor(
    private val session: SessionManager,
    private val refresher: RefreshTokenService,
) : Authenticator {

    private val mutex = Mutex()

    override fun authenticate(route: Route?, response: Response): Request? {
        val request = response.request
        val authorization = request.header("Authorization") ?: return null
        if (request.url.encodedPath.endsWith("/auth/refresh")) return null
        if (responseCount(response) >= MAX_ATTEMPTS) return null

        val failedToken = authorization.removePrefix("Bearer ").trim()
        val token = runBlocking {
            mutex.withLock {
                val current = session.accessToken()
                if (!current.isNullOrBlank() && current != failedToken) {
                    current
                } else {
                    refreshWithRetry()
                }
            }
        } ?: return null

        return request.newBuilder()
            .header("Authorization", "Bearer $token")
            .build()
    }

    private suspend fun refreshWithRetry(): String? {
        repeat(2) {
            when (refresher.refresh()) {
                RefreshOutcome.Success -> return session.accessToken()
                RefreshOutcome.Retry -> delay(GRACE_RETRY_DELAY_MS)
                else -> return null
            }
        }
        return null
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    private companion object {
        const val MAX_ATTEMPTS = 2
        const val GRACE_RETRY_DELAY_MS = 400L
    }
}