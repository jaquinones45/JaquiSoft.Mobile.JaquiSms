package com.jaquisoft.jaquisms.core.network.deviceauth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.deviceauth.DeviceSessionManager
import com.jaquisoft.jaquisms.core.deviceauth.SecureDeviceTokenStorage
import com.jaquisoft.jaquisms.core.security.SecureSecretStore
import com.jaquisoft.jaquisms.domain.model.DeviceCredentials
import com.jaquisoft.jaquisms.testing.SoftwareKeyStoreRule
import com.jaquisoft.jaquisms.testing.authTestJson
import com.jaquisoft.jaquisms.testing.testAccount
import com.jaquisoft.jaquisms.testing.testSessionManager
import com.jaquisoft.jaquisms.testing.testTokens
import com.jaquisoft.jaquisms.testing.testUser
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DeviceAuthInterceptorTest {

    @get:Rule
    val keystore = SoftwareKeyStoreRule()

    private lateinit var server: MockWebServer
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val session: SessionManager = testSessionManager(context)
        session.applySession(testTokens(), testUser(), listOf(testAccount("acc_1")))
        val deviceSession = DeviceSessionManager(
            SecureDeviceTokenStorage(SecureSecretStore(context), authTestJson()),
            session,
        )
        deviceSession.apply(
            DeviceCredentials(
                accountId = "acc_1",
                deviceId = "dev_1",
                accessToken = "device-access-1",
                refreshToken = "device-refresh-1",
                expiresAtMillis = System.currentTimeMillis() + 900_000,
            ),
        )
        server = MockWebServer().also { it.start() }
        client = OkHttpClient.Builder().addInterceptor(DeviceAuthInterceptor(deviceSession)).build()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun authorizationFor(path: String): String? {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        client.newCall(Request.Builder().url(server.url(path)).build()).execute().close()
        return server.takeRequest().getHeader("Authorization")
    }

    @Test
    fun `adds the device token to device self endpoints`() {
        assertEquals("Bearer device-access-1", authorizationFor("/api/v1/device/me"))
        assertEquals("Bearer device-access-1", authorizationFor("/api/v1/device/me/sims"))
    }

    @Test
    fun `adds the device token to device logout`() {
        assertEquals("Bearer device-access-1", authorizationFor("/api/v1/device-auth/logout"))
    }

    @Test
    fun `never adds the device token to account administration routes`() {
        assertNull(authorizationFor("/api/v1/devices"))
        assertNull(authorizationFor("/api/v1/api-keys"))
        assertNull(authorizationFor("/api/v1/device-auth/refresh"))
    }
}
