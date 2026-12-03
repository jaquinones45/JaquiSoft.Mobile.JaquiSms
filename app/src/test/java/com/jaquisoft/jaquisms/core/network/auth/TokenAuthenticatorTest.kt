package com.jaquisoft.jaquisms.core.network.auth

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.database.JaquiSmsDatabase
import com.jaquisoft.jaquisms.core.deviceauth.DeviceRefreshService
import com.jaquisoft.jaquisms.core.deviceauth.DeviceSessionManager
import com.jaquisoft.jaquisms.core.deviceauth.DeviceTokenAuthenticator
import com.jaquisoft.jaquisms.core.deviceauth.SecureDeviceTokenStorage
import com.jaquisoft.jaquisms.core.network.deviceauth.DeviceAuthInterceptor
import com.jaquisoft.jaquisms.core.security.SecureSecretStore
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.testing.SoftwareKeyStoreRule
import com.jaquisoft.jaquisms.testing.authTestJson
import com.jaquisoft.jaquisms.testing.testAccount
import com.jaquisoft.jaquisms.testing.testSessionManager
import com.jaquisoft.jaquisms.testing.testTokens
import com.jaquisoft.jaquisms.testing.testUser
import com.jaquisoft.jaquisms.testing.tokenPairJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TokenAuthenticatorTest {

    @get:Rule
    val keystore = SoftwareKeyStoreRule()

    private lateinit var db: JaquiSmsDatabase
    private lateinit var server: MockWebServer
    private lateinit var session: SessionManager
    private lateinit var api: AuthApi
    private val refreshCalls = AtomicInteger(0)

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        session = testSessionManager(context)
        session.applySession(testTokens(), testUser(), listOf(testAccount("acc_1")))
        db = Room.inMemoryDatabaseBuilder(context, JaquiSmsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        server = MockWebServer().also { it.start() }
        val json = authTestJson()
        val settings = SettingsRepository(db.gatewaySettingsDao(), server.url("/").toString())
        val baseClient = OkHttpClient()
        val deviceSession = DeviceSessionManager(
            SecureDeviceTokenStorage(SecureSecretStore(context), json),
            session,
        )
        val provider = AuthApiProvider(
            baseClient = baseClient,
            json = json,
            settingsRepository = settings,
            authInterceptor = AuthInterceptor(session),
            tokenAuthenticator = TokenAuthenticator(
                session = session,
                refresher = RefreshTokenService(baseClient, json, settings, session),
            ),
            deviceAuthInterceptor = DeviceAuthInterceptor(deviceSession),
            deviceTokenAuthenticator = DeviceTokenAuthenticator(
                session = deviceSession,
                refresher = DeviceRefreshService(baseClient, json, settings, deviceSession),
            ),
        )
        api = runBlocking { provider.api() }
    }

    @After
    fun tearDown() {
        server.shutdown()
        db.close()
    }

    private fun meJson() = """
        {"user":{"id":"usr_1","firstName":"Ana","lastName":"Perez","email":"ana@example.com"},
         "accounts":[{"id":"acc_1","name":"Acme","role":"OWNER"}]}
    """.trimIndent()

    private fun errorJson(code: String) = """{"statusCode":401,"code":"$code","message":"$code"}"""

    private fun respondMe(request: RecordedRequest, validAccess: String): MockResponse =
        if (request.getHeader("Authorization") == "Bearer $validAccess") {
            MockResponse().setResponseCode(200).setBody(meJson())
        } else {
            MockResponse().setResponseCode(401).setBody(errorJson("UNAUTHENTICATED"))
        }

    @Test
    fun `401 triggers a single refresh then retries with the rotated token`() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/api/v1/users/me" -> respondMe(request, validAccess = "access-2")
                "/api/v1/auth/refresh" -> {
                    refreshCalls.incrementAndGet()
                    MockResponse().setResponseCode(200).setBody(tokenPairJson())
                }

                else -> MockResponse().setResponseCode(404)
            }
        }

        val response = runBlocking { api.me() }

        assertTrue(response.isSuccessful)
        assertEquals(3, server.requestCount)
        assertEquals(1, refreshCalls.get())
        assertEquals("access-2", session.accessToken())
        assertEquals("refresh-2", session.refreshToken())
        assertTrue(session.state.value is AuthState.Authenticated)
    }

    @Test
    fun `concurrent 401s share one single flight refresh`() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/api/v1/users/me" -> respondMe(request, validAccess = "access-2")
                "/api/v1/auth/refresh" -> {
                    refreshCalls.incrementAndGet()
                    Thread.sleep(300)
                    MockResponse().setResponseCode(200).setBody(tokenPairJson())
                }

                else -> MockResponse().setResponseCode(404)
            }
        }

        runBlocking {
            val first = async(Dispatchers.IO) { api.me() }
            val second = async(Dispatchers.IO) { api.me() }
            assertTrue(first.await().isSuccessful)
            assertTrue(second.await().isSuccessful)
        }

        assertEquals(1, refreshCalls.get())
        assertEquals("access-2", session.accessToken())
    }

    @Test
    fun `grace window REFRESH_RETRY gets one delayed retry`() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/api/v1/users/me" -> respondMe(request, validAccess = "access-2")
                "/api/v1/auth/refresh" -> {
                    val attempt = refreshCalls.incrementAndGet()
                    if (attempt == 1) {
                        MockResponse().setResponseCode(409).setBody(errorJson("REFRESH_RETRY"))
                    } else {
                        MockResponse().setResponseCode(200).setBody(tokenPairJson())
                    }
                }

                else -> MockResponse().setResponseCode(404)
            }
        }

        val response = runBlocking { api.me() }

        assertTrue(response.isSuccessful)
        assertEquals(2, refreshCalls.get())
        assertEquals("access-2", session.accessToken())
    }

    @Test
    fun `transient refresh failure never signs the user out`() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/api/v1/users/me" -> respondMe(request, validAccess = "unreachable")
                "/api/v1/auth/refresh" -> {
                    refreshCalls.incrementAndGet()
                    MockResponse().setResponseCode(500).setBody(errorJson("INTERNAL_ERROR"))
                }

                else -> MockResponse().setResponseCode(404)
            }
        }

        val response = runBlocking { api.me() }

        assertEquals(401, response.code())
        assertTrue(session.state.value is AuthState.Authenticated)
        assertEquals("refresh-1", session.refreshToken())
        assertEquals("access-1", session.accessToken())
    }

    @Test
    fun `definitive refresh rejection expires the session`() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/api/v1/users/me" -> respondMe(request, validAccess = "unreachable")
                "/api/v1/auth/refresh" -> {
                    refreshCalls.incrementAndGet()
                    MockResponse().setResponseCode(401).setBody(errorJson("SESSION_EXPIRED"))
                }

                else -> MockResponse().setResponseCode(404)
            }
        }

        val response = runBlocking { api.me() }

        assertEquals(401, response.code())
        assertTrue(session.state.value is AuthState.SessionExpired)
        assertNull(session.refreshToken())
        assertNull(session.accessToken())
    }

    @Test
    fun `the refresh endpoint never re-enters the authenticator`() {
        val hits = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                hits.incrementAndGet()
                return MockResponse().setResponseCode(401).setBody(errorJson("SESSION_REVOKED"))
            }
        }

        val response = runBlocking { api.refresh(RefreshRequest("refresh-1")) }

        assertEquals(401, response.code())
        assertEquals(1, hits.get())
    }
}