package com.jaquisoft.jaquisms.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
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
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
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
class DeviceRepositoryTest {

    @get:Rule
    val keystore = SoftwareKeyStoreRule()

    private lateinit var db: JaquiSmsDatabase
    private lateinit var server: MockWebServer
    private lateinit var repository: DeviceRepository

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val session = testSessionManager(context)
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
        repository = DeviceRepository(provider, json)
    }

    @After
    fun tearDown() {
        server.shutdown()
        db.close()
    }

    @Test
    fun `delete sends DELETE to the device endpoint within the active account`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """{"deleted":true,"deviceId":"jqs_dev_1",
                        "simsDeleted":2,"sessionsDeleted":3}""",
                )
                .addHeader("Content-Type", "application/json"),
        )

        val result = repository.delete("jqs_dev_1")

        assertTrue(result is ApiResult.Success)
        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/api/v1/devices/jqs_dev_1", request.path)
        assertEquals("acc_1", request.getHeader("X-Account-Id"))
    }

    @Test
    fun `delete surfaces a conflict when the device is not revoked`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(409)
                .setBody(
                    """{"code":"CONFLICT",
                        "message":"Solo se pueden eliminar dispositivos revocados."}""",
                )
                .addHeader("Content-Type", "application/json"),
        )

        val result = repository.delete("jqs_dev_1")

        assertTrue(result is ApiResult.Failure)
        val failure = result as ApiResult.Failure
        assertEquals(AppErrorCode.CONFLICT, failure.error.code)
    }

    @Test
    fun `updateSettings sends only the explicit gateway authorization within the active account`() =
        runBlocking {
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(
                        """{"device":{"id":"jqs_dev_1","name":"Phone",
                            "status":"ACTIVE","connectionStatus":"ONLINE",
                            "settings":{"gatewayEnabled":true},
                            "remoteSmsAvailable":true}}""",
                    )
                    .addHeader("Content-Type", "application/json"),
            )

            val result = repository.updateSettings("jqs_dev_1", gatewayEnabled = true)

            assertTrue(result is ApiResult.Success)
            val detail = (result as ApiResult.Success).value
            assertEquals(true, detail.settings.gatewayEnabled)
            assertEquals(true, detail.remoteSmsAvailable)
            val request = server.takeRequest()
            assertEquals("PATCH", request.method)
            assertEquals("/api/v1/devices/jqs_dev_1/settings", request.path)
            assertEquals("acc_1", request.getHeader("X-Account-Id"))
            assertEquals("""{"gatewayEnabled":true}""", request.body.readUtf8())
        }

    @Test
    fun `updateSettings surfaces SMS_REMOTE_DISABLED from the server`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(409)
                .setBody(
                    """{"code":"SMS_REMOTE_DISABLED",
                        "message":"El envío remoto de SMS no está habilitado en este servidor."}""",
                )
                .addHeader("Content-Type", "application/json"),
        )

        val result = repository.updateSettings("jqs_dev_1", gatewayEnabled = true)

        assertTrue(result is ApiResult.Failure)
        val failure = result as ApiResult.Failure
        assertEquals(AppErrorCode.SMS_REMOTE_DISABLED, failure.error.code)
    }
}
