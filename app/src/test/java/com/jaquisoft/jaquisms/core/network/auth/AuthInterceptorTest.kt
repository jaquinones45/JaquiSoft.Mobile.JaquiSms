package com.jaquisoft.jaquisms.core.network.auth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.testing.SoftwareKeyStoreRule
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
class AuthInterceptorTest {

    @get:Rule
    val keystore = SoftwareKeyStoreRule()

    private lateinit var server: MockWebServer
    private lateinit var session: SessionManager
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        session = testSessionManager(context)
        session.applySession(testTokens(), testUser(), listOf(testAccount("acc_1")))
        server = MockWebServer().also { it.start() }
        client = OkHttpClient.Builder().addInterceptor(AuthInterceptor(session)).build()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun call(path: String) {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        client.newCall(Request.Builder().url(server.url(path)).build()).execute().close()
    }

    @Test
    fun `adds bearer token to authenticated routes`() {
        call("/api/v1/users/me")

        assertEquals("Bearer access-1", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `never adds bearer token to the public refresh route`() {
        call("/api/v1/auth/refresh")

        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `does not send account header to the account list`() {
        call("/api/v1/accounts")

        val request = server.takeRequest()
        assertEquals("Bearer access-1", request.getHeader("Authorization"))
        assertNull(request.getHeader(AuthInterceptor.ACCOUNT_HEADER))
    }

    @Test
    fun `sends account header to account scoped routes`() {
        call("/api/v1/accounts/acc_1/members")
        call("/api/v1/accounts/acc_1")

        assertEquals("acc_1", server.takeRequest().getHeader(AuthInterceptor.ACCOUNT_HEADER))
        assertEquals("acc_1", server.takeRequest().getHeader(AuthInterceptor.ACCOUNT_HEADER))
    }

    @Test
    fun `sends account header to device administration routes`() {
        call("/api/v1/devices")
        call("/api/v1/devices/dev_1")

        assertEquals("acc_1", server.takeRequest().getHeader(AuthInterceptor.ACCOUNT_HEADER))
        assertEquals("acc_1", server.takeRequest().getHeader(AuthInterceptor.ACCOUNT_HEADER))
    }

    @Test
    fun `sends account header to api key routes`() {
        call("/api/v1/api-keys")
        call("/api/v1/api-keys/key_1")

        assertEquals("acc_1", server.takeRequest().getHeader(AuthInterceptor.ACCOUNT_HEADER))
        assertEquals("acc_1", server.takeRequest().getHeader(AuthInterceptor.ACCOUNT_HEADER))
    }

    @Test
    fun `sends account header to dashboard routes`() {
        call("/api/v1/dashboard/summary")
        call("/api/v1/dashboard/messages/msg_1/events")

        assertEquals("acc_1", server.takeRequest().getHeader(AuthInterceptor.ACCOUNT_HEADER))
        assertEquals("acc_1", server.takeRequest().getHeader(AuthInterceptor.ACCOUNT_HEADER))
    }

    @Test
    fun `sends account header to usage routes`() {
        call("/api/v1/usage/summary")
        call("/api/v1/usage/limits")

        assertEquals("acc_1", server.takeRequest().getHeader(AuthInterceptor.ACCOUNT_HEADER))
        assertEquals("acc_1", server.takeRequest().getHeader(AuthInterceptor.ACCOUNT_HEADER))
    }

    @Test
    fun `sends account header to connect routes`() {
        call("/api/v1/connect/resolve")
        call("/api/v1/connect/authorize")
        call("/api/v1/connect/requests/req_1")
        call("/api/v1/connect/requests/req_1/cancel")
        call("/api/v1/connect/connections")
        call("/api/v1/connect/connections/cnx_1")
        call("/api/v1/connect/connections/cnx_1/pause")
        call("/api/v1/connect/connections/cnx_1/resume")

        repeat(8) {
            assertEquals("acc_1", server.takeRequest().getHeader(AuthInterceptor.ACCOUNT_HEADER))
        }
    }

    @Test
    fun `does not treat device self routes as account scoped`() {
        call("/api/v1/device/me")

        val request = server.takeRequest()
        assertEquals("Bearer access-1", request.getHeader("Authorization"))
        assertNull(request.getHeader(AuthInterceptor.ACCOUNT_HEADER))
    }

    @Test
    fun `omits both headers for anonymous requests`() {
        session.clearSession(expired = false)

        call("/api/v1/accounts/acc_1/members")

        val request = server.takeRequest()
        assertNull(request.getHeader("Authorization"))
        assertNull(request.getHeader(AuthInterceptor.ACCOUNT_HEADER))
    }
}