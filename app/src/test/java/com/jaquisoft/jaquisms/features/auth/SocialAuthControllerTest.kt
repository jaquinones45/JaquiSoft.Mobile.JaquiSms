package com.jaquisoft.jaquisms.features.auth

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jaquisoft.jaquisms.BuildConfig
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.database.JaquiSmsDatabase
import com.jaquisoft.jaquisms.core.deviceauth.DeviceRefreshService
import com.jaquisoft.jaquisms.core.deviceauth.DeviceSessionManager
import com.jaquisoft.jaquisms.core.deviceauth.DeviceTokenAuthenticator
import com.jaquisoft.jaquisms.core.deviceauth.SecureDeviceTokenStorage
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.AuthInterceptor
import com.jaquisoft.jaquisms.core.network.auth.RefreshTokenService
import com.jaquisoft.jaquisms.core.network.auth.TokenAuthenticator
import com.jaquisoft.jaquisms.core.network.deviceauth.DeviceAuthInterceptor
import com.jaquisoft.jaquisms.core.security.SecureSecretStore
import com.jaquisoft.jaquisms.data.repository.AuthRepository
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.testing.SoftwareKeyStoreRule
import com.jaquisoft.jaquisms.testing.authTestJson
import com.jaquisoft.jaquisms.testing.testSessionManager
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SocialAuthControllerTest {

    @get:Rule
    val keystore = SoftwareKeyStoreRule()

    private lateinit var db: JaquiSmsDatabase
    private lateinit var server: MockWebServer
    private lateinit var session: SessionManager
    private lateinit var controller: SocialAuthController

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
        val repository = AuthRepository(
            provider = provider,
            session = session,
            refresher = RefreshTokenService(baseClient, json, settings, session),
            json = json,
        )
        controller = SocialAuthController(repository, session)
    }

    @After
    fun tearDown() {
        server.shutdown()
        db.close()
    }

    private val callback = BuildConfig.OAUTH_ANDROID_RETURN_URL

    @Test
    fun `provider errors from the callback surface as typed failures`() {
        controller.handleIncomingLink("$callback?error=OAUTH_CANCELLED&tx=tx_1")

        assertEquals(
            SocialAuthStatus.Error(AppErrorCode.OAUTH_CANCELLED),
            controller.status.value,
        )
    }

    @Test
    fun `callbacks from another host are ignored`() {
        controller.handleIncomingLink("https://evil.example/auth/mobile/callback?error=OAUTH_CANCELLED")

        assertEquals(SocialAuthStatus.Idle, controller.status.value)
    }

    @Test
    fun `callbacks with another path are ignored`() {
        controller.handleIncomingLink("https://api.jaquisms.jaquisoft.com/auth/other?code=abc&tx=tx_1")

        assertEquals(SocialAuthStatus.Idle, controller.status.value)
    }

    @Test
    fun `callback without transaction id is rejected`() {
        controller.handleIncomingLink("$callback?code=abc")

        assertEquals(
            SocialAuthStatus.Error(AppErrorCode.OAUTH_STATE_INVALID),
            controller.status.value,
        )
    }

    @Test
    fun `callback with an unknown transaction is rejected`() {
        controller.handleIncomingLink("$callback?code=abc&tx=missing")

        assertEquals(
            SocialAuthStatus.Error(AppErrorCode.OAUTH_STATE_INVALID),
            controller.status.value,
        )
    }

    @Test
    fun `cancelled registration restores the sign in screen`() {
        session.requireSocialRegistration(
            com.jaquisoft.jaquisms.core.auth.SocialRegistrationDraft(
                registrationToken = "reg_9",
                provider = com.jaquisoft.jaquisms.core.auth.SocialProvider.GOOGLE,
                email = "ana@example.com",
                emailVerified = true,
                emailRequired = false,
            ),
        )

        controller.cancelRegistration()

        assertTrue(session.state.value is com.jaquisoft.jaquisms.core.auth.AuthState.Unauthenticated)
        assertEquals(SocialAuthStatus.Idle, controller.status.value)
    }
}