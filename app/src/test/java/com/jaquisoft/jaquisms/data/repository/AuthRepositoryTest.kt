package com.jaquisoft.jaquisms.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.LOCAL_SCOPE
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.database.JaquiSmsDatabase
import com.jaquisoft.jaquisms.core.deviceauth.DeviceRefreshService
import com.jaquisoft.jaquisms.core.deviceauth.DeviceSessionManager
import com.jaquisoft.jaquisms.core.deviceauth.DeviceTokenAuthenticator
import com.jaquisoft.jaquisms.core.deviceauth.SecureDeviceTokenStorage
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.AuthInterceptor
import com.jaquisoft.jaquisms.core.network.auth.RefreshTokenService
import com.jaquisoft.jaquisms.core.network.auth.TokenAuthenticator
import com.jaquisoft.jaquisms.core.network.deviceauth.DeviceAuthInterceptor
import com.jaquisoft.jaquisms.core.security.SecureSecretStore
import com.jaquisoft.jaquisms.testing.SoftwareKeyStoreRule
import com.jaquisoft.jaquisms.testing.authTestJson
import com.jaquisoft.jaquisms.testing.testAccount
import com.jaquisoft.jaquisms.testing.testSessionManager
import com.jaquisoft.jaquisms.testing.testTokens
import com.jaquisoft.jaquisms.testing.testUser
import com.jaquisoft.jaquisms.testing.tokenPairJson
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
class AuthRepositoryTest {

    @get:Rule
    val keystore = SoftwareKeyStoreRule()

    private lateinit var db: JaquiSmsDatabase
    private lateinit var server: MockWebServer
    private lateinit var session: SessionManager
    private lateinit var repository: AuthRepository

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        session = testSessionManager(context)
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
        repository = AuthRepository(
            provider = provider,
            session = session,
            refresher = RefreshTokenService(baseClient, json, settings, session),
            json = json,
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
        db.close()
    }

    private fun loginJson() = """
        {"accessToken":"access-1","refreshToken":"refresh-1","expiresIn":900,"sessionId":"ses_1",
         "user":{"id":"usr_1","firstName":"Ana","lastName":"Perez","email":"ana@example.com"},
         "accounts":[{"id":"acc_1","name":"Acme","role":"OWNER"}]}
    """.trimIndent()

    private fun meJson(accounts: String = """[{"id":"acc_1","name":"Acme","role":"OWNER"}]""") = """
        {"user":{"id":"usr_1","firstName":"Ana","lastName":"Perez","email":"ana@example.com"},
         "accounts":$accounts}
    """.trimIndent()

    private fun error(code: String, status: Int = 400) =
        """{"statusCode":$status,"code":"$code","message":"$code"}"""

    private fun happyPathDispatcher(): Dispatcher = object : Dispatcher() {
        override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
            "/api/v1/auth/login" -> MockResponse().setResponseCode(200).setBody(loginJson())
            "/api/v1/auth/refresh" -> MockResponse().setResponseCode(200).setBody(tokenPairJson())
            "/api/v1/users/me" -> MockResponse().setResponseCode(200).setBody(meJson())
            else -> MockResponse().setResponseCode(404).setBody(error("NOT_FOUND", 404))
        }
    }

    @Test
    fun `login stores the session and selects the only account`() {
        server.dispatcher = happyPathDispatcher()

        val result = runBlocking { repository.login("  Ana@Example.com ", "password123") }

        assertTrue(result is ApiResult.Success)
        val state = session.state.value as AuthState.Authenticated
        assertEquals("ana@example.com", state.user.email)
        assertEquals("acc_1", state.activeAccount.id)
        assertEquals("ACC:acc_1", session.scope.value)
        assertEquals("refresh-1", session.refreshToken())
        val recorded = server.takeRequest()
        assertTrue(recorded.body.readUtf8().contains("\"email\":\"ana@example.com\""))
    }

    @Test
    fun `unverified login opens the verification gate`() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) =
                MockResponse().setResponseCode(403).setBody(error("EMAIL_NOT_VERIFIED", 403))
        }

        val result = runBlocking { repository.login("ana@example.com", "password123") }

        assertTrue(result is ApiResult.Failure)
        assertEquals(AppErrorCode.EMAIL_NOT_VERIFIED, (result as ApiResult.Failure).error.code)
        val state = session.state.value
        assertTrue(state is AuthState.EmailVerificationRequired)
        assertEquals("ana@example.com", (state as AuthState.EmailVerificationRequired).email)
        assertNull(session.accessToken())
    }

    @Test
    fun `invalid credentials surface a typed error`() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) =
                MockResponse().setResponseCode(401).setBody(error("INVALID_CREDENTIALS", 401))
        }

        val result = runBlocking { repository.login("ana@example.com", "wrongpass1") }

        assertEquals(AppErrorCode.INVALID_CREDENTIALS, (result as ApiResult.Failure).error.code)
        assertNull(session.refreshToken())
    }

    @Test
    fun `register moves to the email verification state`() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) =
                MockResponse().setResponseCode(201).setBody(
                    """{"user":{"id":"usr_2","firstName":"Ana","lastName":"Perez","email":"ana@example.com"},
                        "account":{"id":"acc_9","name":"Acme","role":"OWNER"},"verificationRequired":true}""",
                )
        }

        val result = runBlocking {
            repository.register("Ana", "Perez", "ana@example.com", "password123", "es-CO", "America/Bogota")
        }

        assertTrue(result is ApiResult.Success)
        assertTrue(session.state.value is AuthState.EmailVerificationRequired)
        val request = server.takeRequest()
        assertTrue(request.body.readUtf8().contains("\"acceptTerms\":true"))
    }

    @Test
    fun `generic ERROR code falls back to the HTTP status validation code`() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse()
                .setResponseCode(400)
                .setBody(
                    """{"statusCode":400,"code":"ERROR","message":"password must be longer than or equal to 10 characters"}""",
                )
        }

        val result = runBlocking {
            repository.register("Ana", "Perez", "ana@example.com", "short123", "es-CO", "America/Bogota")
        }

        val failure = result as ApiResult.Failure
        assertEquals(AppErrorCode.VALIDATION_ERROR, failure.error.code)
        assertEquals("password must be longer than or equal to 10 characters", failure.error.message)
    }

    @Test
    fun `verify email leaves the gate and returns to sign in`() {
        runBlocking {
            session.requireEmailVerification("ana@example.com")
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"verified":true}"""))

            val result = repository.verifyEmail("ana@example.com", "123456")

            assertTrue(result is ApiResult.Success)
            assertTrue(session.state.value is AuthState.Unauthenticated)
        }
    }

    @Test
    fun `password recovery runs the two API steps`() {
        runBlocking {
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"requested":true}"""))
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"reset":true}"""))

            assertTrue(repository.forgotPassword("ana@example.com") is ApiResult.Success)
            assertTrue(repository.resetPassword("ana@example.com", "123456", "newpassword1") is ApiResult.Success)
        }
    }

    @Test
    fun `logout clears the session and the local scope returns to device`() {
        runBlocking {
            server.enqueue(MockResponse().setResponseCode(200).setBody(loginJson()))
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"loggedOut":true}"""))
            repository.login("ana@example.com", "password123")

            repository.logout()

            assertTrue(session.state.value is AuthState.Unauthenticated)
            assertNull(session.refreshToken())
            assertEquals(LOCAL_SCOPE, session.scope.value)
        }
    }

    @Test
    fun `bootstrap validates the refresh token and loads the profile`() {
        runBlocking {
            session.applySession(testTokens(), testUser(), listOf(testAccount("acc_1")))
            server.enqueue(MockResponse().setResponseCode(200).setBody(tokenPairJson()))
            server.enqueue(MockResponse().setResponseCode(200).setBody(meJson()))

            repository.bootstrap()

            assertTrue(session.state.value is AuthState.Authenticated)
            assertEquals("access-2", session.accessToken())
            assertEquals("refresh-2", session.refreshToken())
        }
    }

    @Test
    fun `bootstrap transient failure keeps the cached session`() {
        runBlocking {
            session.applySession(testTokens(), testUser(), listOf(testAccount("acc_1")))
            server.enqueue(MockResponse().setResponseCode(500).setBody(error("INTERNAL_ERROR", 500)))

            repository.bootstrap()

            assertTrue(session.state.value is AuthState.Authenticated)
            assertEquals("refresh-1", session.refreshToken())
            assertEquals("usr_1", session.user.value?.id)
        }
    }

    @Test
    fun `bootstrap definitive rejection expires the session`() {
        runBlocking {
            session.applySession(testTokens(), testUser(), listOf(testAccount("acc_1")))
            server.enqueue(MockResponse().setResponseCode(401).setBody(error("TOKEN_REUSE_DETECTED", 401)))

            repository.bootstrap()

            assertTrue(session.state.value is AuthState.SessionExpired)
            assertNull(session.refreshToken())
        }
    }

    @Test
    fun `bootstrap without a refresh token stays signed out`() {
        runBlocking {
            repository.bootstrap()

            assertTrue(session.state.value is AuthState.Unauthenticated)
        }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `revoking the current session signs the device out`() {
        runBlocking {
            session.applySession(testTokens(), testUser(), listOf(testAccount("acc_1")))
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"revoked":true}"""))

            val result = repository.revokeSession("ses_1")

            assertTrue(result is ApiResult.Success)
            assertTrue(session.state.value is AuthState.Unauthenticated)
            assertNull(session.refreshToken())
        }
    }

    @Test
    fun `accepting an invitation switches to the new account`() {
        runBlocking {
            session.applySession(
                testTokens(),
                testUser(),
                listOf(testAccount("acc_1"), testAccount("acc_2", "Beta", com.jaquisoft.jaquisms.core.auth.AccountRole.VIEWER)),
                preferredAccountId = "acc_1",
            )
            server.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """{"account":{"accountId":"acc_2","name":"Beta","role":"VIEWER"}}""",
                ),
            )
            server.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    meJson(
                        """[{"id":"acc_1","name":"Acme","role":"OWNER"},
                            {"id":"acc_2","name":"Beta","role":"VIEWER"}]""",
                    ),
                ),
            )

            val result = repository.acceptInvitation("abc123")

            assertTrue(result is ApiResult.Success)
            assertEquals("acc_2", session.activeAccountId())
            assertEquals("ACC:acc_2", session.scope.value)
        }
    }

    @Test
    fun `recovery request counts are independent of connectivity loss`() {
        val requests = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requests.incrementAndGet()
                return MockResponse().setResponseCode(503).setBody(error("SERVICE_UNAVAILABLE", 503))
            }
        }

        val result = runBlocking { repository.forgotPassword("ana@example.com") }

        assertEquals(AppErrorCode.SERVICE_UNAVAILABLE, (result as ApiResult.Failure).error.code)
        assertTrue(result.error.retryable)
        assertEquals(1, requests.get())
    }
}