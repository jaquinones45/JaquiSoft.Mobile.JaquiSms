package com.jaquisoft.jaquisms.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.auth.SocialProvider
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
import com.jaquisoft.jaquisms.testing.testSessionManager
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SocialAuthRepositoryTest {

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

    private fun error(code: String, status: Int = 400) =
        """{"statusCode":$status,"code":"$code","message":"$code"}"""

    private fun authenticatedJson() = """
        {"status":"AUTHENTICATED","accessToken":"access-9","refreshToken":"refresh-9",
         "expiresIn":900,"sessionId":"ses_9",
         "user":{"id":"usr_9","firstName":"Ana","lastName":"Perez","email":"ana@example.com",
                 "emailVerified":true,"hasPassword":false,"lastAuthProvider":"google",
                 "avatarUrl":"https://cdn.example/ana.png"},
         "accounts":[{"id":"acc_1","name":"Acme","role":"OWNER"}]}
    """.trimIndent()

    @Test
    fun `providers exposes the enabled social providers`() {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"providers":[{"id":"local","enabled":true},{"id":"google","enabled":true},{"id":"github","enabled":false}]}""",
            ),
        )

        val result = runBlocking { repository.providers() }

        val providers = (result as ApiResult.Success).value
        assertEquals(3, providers.size)
        assertTrue(providers.first { it.id == "google" }.enabled)
        assertFalse(providers.first { it.id == "github" }.enabled)
    }

    @Test
    fun `google challenge posts the requested intent`() {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"provider":"google","challengeId":"chl_1","nonce":"nonce-1",
                    "serverClientId":"client.apps.googleusercontent.com","expiresIn":600}""",
            ),
        )

        val result = runBlocking { repository.googleChallenge("SIGN_UP") }

        val challenge = (result as ApiResult.Success).value
        assertEquals("nonce-1", challenge.nonce)
        assertEquals("client.apps.googleusercontent.com", challenge.serverClientId)
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/oauth/google/challenge", request.path)
        assertTrue(request.body.readUtf8().contains("\"intent\":\"SIGN_UP\""))
    }

    @Test
    fun `google sign in stores the session and provider metadata`() {
        server.enqueue(MockResponse().setResponseCode(200).setBody(authenticatedJson()))

        val result = runBlocking {
            repository.googleSignIn("chl_1", "nonce-1", "id-token")
        }

        assertEquals(ApiResult.Success(SocialAuthOutcome.Authenticated), result)
        val state = session.state.value as AuthState.Authenticated
        assertEquals("ana@example.com", state.user.email)
        assertFalse(state.user.hasPassword)
        assertEquals("google", state.user.lastAuthProvider)
        assertEquals("refresh-9", session.refreshToken())
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/oauth/google", request.path)
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"challengeId\":\"chl_1\""))
        assertTrue(body.contains("\"idToken\":\"id-token\""))
    }

    @Test
    fun `social registration keeps a draft without issuing tokens`() {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"status":"REGISTRATION_REQUIRED","registrationToken":"reg_1","provider":"github",
                    "email":"ana@example.com","emailVerified":true,"emailRequired":false,
                    "suggested":{"firstName":"Ana","lastName":"Perez"},
                    "expiresIn":900}""",
            ),
        )

        val result = runBlocking { repository.exchangeGithub("code-1", "tx_1", "verifier-1") }

        val outcome = (result as ApiResult.Success).value as SocialAuthOutcome.RegistrationRequired
        assertEquals(SocialProvider.GITHUB, outcome.draft.provider)
        assertEquals("reg_1", outcome.draft.registrationToken)
        assertEquals("Ana", outcome.draft.suggestedFirstName)
        val state = session.state.value as AuthState.SocialRegistrationRequired
        assertEquals("ana@example.com", state.draft.email)
        assertNull(session.refreshToken())
    }

    @Test
    fun `github exchange reports a linked identity`() {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody("""{"status":"LINKED","provider":"github"}"""),
        )

        val result = runBlocking { repository.exchangeGithub("code-1", "tx_1", "verifier-1") }

        assertEquals(
            SocialAuthOutcome.Linked(SocialProvider.GITHUB),
            (result as ApiResult.Success).value,
        )
        assertNull(session.refreshToken())
    }

    @Test
    fun `replayed oauth transaction surfaces a typed error`() {
        server.enqueue(MockResponse().setResponseCode(409).setBody(error("OAUTH_REPLAY_DETECTED", 409)))

        val result = runBlocking { repository.exchangeGithub("code-1", "tx_1", "verifier-1") }

        assertEquals(
            AppErrorCode.OAUTH_REPLAY_DETECTED,
            (result as ApiResult.Failure).error.code,
        )
    }

    @Test
    fun `access methods parse the local method and linked providers`() {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"local":{"enabled":true,"configured":false,"email":"ana@example.com"},
                    "providers":[{"provider":"google","status":"ACTIVE",
                                  "providerEmail":"ana@gmail.com",
                                  "linkedAt":"2026-11-01T10:00:00Z",
                                  "lastLoginAt":"2026-11-28T10:00:00Z"}],
                    "linkingEnabled":true}""",
            ),
        )

        val result = runBlocking { repository.accessMethods() }

        val methods = (result as ApiResult.Success).value
        assertFalse(methods.local.configured)
        assertEquals(1, methods.providers.size)
        assertEquals("ACTIVE", methods.providers.first().status)
        assertTrue(methods.linkingEnabled)
    }

    @Test
    fun `password setup posts the new password and maps success to unit`() {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"configured":true}"""))

        val result = runBlocking {
            repository.setupPassword("nuevaClave123", "nuevaClave123", null)
        }

        assertTrue(result is ApiResult.Success)
        val request = server.takeRequest()
        assertEquals("/api/v1/users/me/password/setup", request.path)
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"newPassword\":\"nuevaClave123\""))
        assertFalse(body.contains("currentPassword"))
    }

    @Test
    fun `password setup rejects an existing local password`() {
        server.enqueue(
            MockResponse().setResponseCode(409).setBody(error("AUTH_PASSWORD_ALREADY_CONFIGURED", 409)),
        )

        val result = runBlocking {
            repository.setupPassword("nuevaClave123", "nuevaClave123", null)
        }

        assertEquals(
            AppErrorCode.AUTH_PASSWORD_ALREADY_CONFIGURED,
            (result as ApiResult.Failure).error.code,
        )
    }

    @Test
    fun `completing social registration signs the user in`() {
        session.requireSocialRegistration(
            com.jaquisoft.jaquisms.core.auth.SocialRegistrationDraft(
                registrationToken = "reg_1",
                provider = SocialProvider.GOOGLE,
                email = "ana@example.com",
                emailVerified = true,
                emailRequired = false,
            ),
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody(authenticatedJson()))

        val result = runBlocking {
            repository.completeSocialRegistration(
                registrationToken = "reg_1",
                firstName = "Ana",
                lastName = "Perez",
                email = "ana@example.com",
                acceptTerms = true,
                acceptPrivacyPolicy = true,
                locale = "es-CO",
                timezone = "America/Bogota",
            )
        }

        assertEquals(ApiResult.Success(SocialAuthOutcome.Authenticated), result)
        assertTrue(session.state.value is AuthState.Authenticated)
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/oauth/complete-registration", request.path)
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"registrationToken\":\"reg_1\""))
        assertTrue(body.contains("\"acceptTerms\":true"))
        assertTrue(body.contains("\"acceptPrivacyPolicy\":true"))
    }

    @Test
    fun `cancelling registration returns to sign in`() {
        session.requireSocialRegistration(
            com.jaquisoft.jaquisms.core.auth.SocialRegistrationDraft(
                registrationToken = "reg_2",
                provider = SocialProvider.GITHUB,
                email = null,
                emailVerified = false,
                emailRequired = true,
            ),
        )

        repository.cancelSocialRegistration()

        assertTrue(session.state.value is AuthState.Unauthenticated)
    }
}