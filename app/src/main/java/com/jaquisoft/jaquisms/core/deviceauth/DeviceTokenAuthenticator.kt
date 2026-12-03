package com.jaquisoft.jaquisms.core.deviceauth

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

/** 401 handling for device requests with a single-flight refresh and one retry. */
@Singleton
class DeviceTokenAuthenticator @Inject constructor(
    private val session: DeviceSessionManager,
    private val refresher: DeviceRefreshService,
) : Authenticator {

    private val mutex = Mutex()

    override fun authenticate(route: Route?, response: Response): Request? {
        val request = response.request
        val authorization = request.header("Authorization") ?: return null
        if (request.url.encodedPath.endsWith(REFRESH_PATH)) return null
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
                DeviceRefreshOutcome.Success -> return session.accessToken()
                DeviceRefreshOutcome.Retry -> delay(GRACE_RETRY_DELAY_MS)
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
        const val REFRESH_PATH = "/device-auth/refresh"
    }
}
