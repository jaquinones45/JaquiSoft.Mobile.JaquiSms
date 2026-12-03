package com.jaquisoft.jaquisms.core.network.deviceauth

import com.jaquisoft.jaquisms.core.deviceauth.DeviceSessionManager
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Adds the Device access token to device self endpoints. User endpoints never
 * receive it, and the refresh endpoint is anonymous because it carries the
 * opaque refresh token in the body.
 */
@Singleton
class DeviceAuthInterceptor @Inject constructor(
    private val session: DeviceSessionManager,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val path = original.url.encodedPath
        if (!isDevicePath(path) || original.header("Authorization") != null) {
            return chain.proceed(original)
        }
        val token = session.accessToken()
        val request = if (token.isNullOrBlank()) {
            original
        } else {
            original.newBuilder().header("Authorization", "Bearer $token").build()
        }
        return chain.proceed(request)
    }

    private fun isDevicePath(path: String): Boolean =
        path == "$API_PREFIX/device-auth/logout" ||
            path.startsWith("$API_PREFIX/device/")

    private companion object {
        const val API_PREFIX = "/api/v1"
    }
}
