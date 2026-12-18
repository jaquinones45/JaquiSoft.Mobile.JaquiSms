package com.jaquisoft.jaquisms.core.network.auth

import com.jaquisoft.jaquisms.core.auth.SessionManager
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Adds the access token to authenticated calls and the active account header to
 * account-scoped routes. The header is never sent to /accounts (list/create)
 * because that endpoint has no account context.
 */
@Singleton
class AuthInterceptor @Inject constructor(
    private val session: SessionManager,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val path = original.url.encodedPath
        val builder = original.newBuilder()

        if (path != PUBLIC_REFRESH_PATH) {
            val token = session.accessToken()
            if (!token.isNullOrBlank() && original.header("Authorization") == null) {
                builder.header("Authorization", "Bearer $token")
            }
        }

        val accountId = session.activeAccountId()
        if (accountId != null && isAccountScopedPath(path)) {
            builder.header(ACCOUNT_HEADER, accountId)
        }

        return chain.proceed(builder.build())
    }

    private fun isAccountScopedPath(path: String): Boolean {
        val accountPrefix = "$API_PREFIX/accounts/"
        if (path.startsWith(accountPrefix)) {
            return path.removePrefix(accountPrefix).substringBefore('/').isNotBlank()
        }
        return path == "$API_PREFIX/devices" ||
            path.startsWith("$API_PREFIX/devices/") ||
            path == "$API_PREFIX/api-keys" ||
            path.startsWith("$API_PREFIX/api-keys/") ||
            path == "$API_PREFIX/webhooks" ||
            path.startsWith("$API_PREFIX/webhooks/") ||
            path == "$API_PREFIX/connect" ||
            path.startsWith("$API_PREFIX/connect/") ||
            path == "$API_PREFIX/dashboard" ||
            path.startsWith("$API_PREFIX/dashboard/") ||
            path == "$API_PREFIX/usage" ||
            path.startsWith("$API_PREFIX/usage/")
    }

    companion object {
        const val ACCOUNT_HEADER = "X-Account-Id"
        const val API_PREFIX = "/api/v1"
        private const val PUBLIC_REFRESH_PATH = "$API_PREFIX/auth/refresh"
    }
}