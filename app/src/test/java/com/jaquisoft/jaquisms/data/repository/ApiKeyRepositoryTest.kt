package com.jaquisoft.jaquisms.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jaquisoft.jaquisms.core.database.JaquiSmsDatabase
import com.jaquisoft.jaquisms.core.deviceauth.DeviceRefreshService
import com.jaquisoft.jaquisms.core.deviceauth.DeviceSessionManager
import com.jaquisoft.jaquisms.core.deviceauth.DeviceTokenAuthenticator
import com.jaquisoft.jaquisms.core.deviceauth.SecureDeviceTokenStorage
import com.jaquisoft.jaquisms.core.network.apikeys.CreateApiKeyRequest
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.AuthInterceptor
import com.jaquisoft.jaquisms.core.network.auth.RefreshTokenService
import com.jaquisoft.jaquisms.core.network.auth.TokenAuthenticator
import com.jaquisoft.jaquisms.core.network.deviceauth.DeviceAuthInterceptor
import com.jaquisoft.jaquisms.core.security.SecureSecretStore
import com.jaquisoft.jaquisms.domain.model.ApiKeyEnvironment
import com.jaquisoft.jaquisms.domain.model.ApiKeyStatus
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
class ApiKeyRepositoryTest {

    @get:Rule
    val keystore = SoftwareKeyStoreRule()

    private lateinit var db: JaquiSmsDatabase
    private lateinit var server: MockWebServer
    private lateinit var repository: ApiKeyRepository

    private val apiKeyJson = """
        {"id":"key_1","name":"JaquiLead","description":"CRM",
         "environment":"LIVE","status":"ACTIVE","maskedKey":"jqs_live_••••abcd",
         "scopes":["integration:validate"],"deviceAccessMode":"SELECTED",
         "allowedDeviceIds":["dev_1"],"allowedSimIds":["sim_1"],
         "createdAt":"2026-11-01T00:00:00.000Z"}
    """.trimIndent()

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
        repository = ApiKeyRepository(provider, json)
    }

    @After
    fun tearDown() {
        server.shutdown()
        db.close()
    }

    @Test
    fun `list maps metadata and sends account header`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"apiKeys":[$apiKeyJson]}""")
                .addHeader("Content-Type", "application/json"),
        )

        val result = repository.list()

        assertTrue(result is ApiResult.Success)
        val key = when (result) {
            is ApiResult.Success -> result.value.single()
            is ApiResult.Failure -> error("unexpected ${result.error.code}")
        }
        assertEquals("key_1", key.id)
        assertEquals("jqs_live_••••abcd", key.maskedKey)
        assertEquals(ApiKeyEnvironment.LIVE, key.environment)
        assertEquals(ApiKeyStatus.ACTIVE, key.status)
        assertEquals(listOf("dev_1"), key.allowedDeviceIds)

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/api-keys", request.path)
        assertEquals("acc_1", request.getHeader("X-Account-Id"))
        assertTrue(request.getHeader("Authorization")!!.startsWith("Bearer "))
    }

    @Test
    fun `applications reads integration activity scoped to the active account`() = runBlocking {
        val connectedAt = "2026-11-01T12:00:00.000Z"
        val lastUsedAt = "2026-11-02T12:00:00.000Z"
        val logoUrl = "https://example.com/logo.png"
        server.enqueue(
            MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(
                """{"items":[{"id":"key_2","name":"Mi tienda","environment":"LIVE","status":"PAUSED",
                    "integrationConnectedAt":"$connectedAt","lastUsedAt":"$lastUsedAt","logoUrl":"$logoUrl"}]}""",
            ),
        )

        val app = when (val result = repository.applications()) {
            is ApiResult.Success -> result.value.single()
            is ApiResult.Failure -> error("unexpected ${result.error.code}")
        }
        assertEquals("Mi tienda", app.name)
        assertEquals(ApiKeyStatus.PAUSED, app.status)
        assertEquals(connectedAt, app.integrationConnectedAt)
        assertEquals(lastUsedAt, app.lastUsedAt)
        assertEquals(logoUrl, app.logoUrl)
        val request = server.takeRequest()
        assertEquals("/api/v1/api-keys/applications", request.path)
        assertEquals("acc_1", request.getHeader("X-Account-Id"))
    }

    @Test
    fun `create returns the full key exactly once`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """{"apiKey":$apiKeyJson,"apiKeyValue":"jqs_live_fullsecret",
                        "warning":"shown once"}""",
                )
                .addHeader("Content-Type", "application/json"),
        )

        val result = repository.create(
            CreateApiKeyRequest(
                name = "JaquiLead",
                environment = "LIVE",
                scopes = listOf("integration:validate"),
                deviceAccessMode = "SELECTED",
                allowedDeviceIds = listOf("dev_1"),
            ),
        )

        assertTrue(result is ApiResult.Success)
        val issued = when (result) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure -> error("unexpected ${result.error.code}")
        }
        assertEquals("jqs_live_fullsecret", issued.value)
        assertEquals("jqs_live_••••abcd", issued.apiKey.maskedKey)

        val request = server.takeRequest()
        assertEquals("/api/v1/api-keys", request.path)
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"integration:validate\""))
        assertTrue(body.contains("\"dev_1\""))
    }

    @Test
    fun `detail response never exposes the full key`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"apiKey":$apiKeyJson}""")
                .addHeader("Content-Type", "application/json"),
        )

        val result = repository.detail("key_1")

        assertTrue(result is ApiResult.Success)
        val detail = when (result) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure -> error("unexpected ${result.error.code}")
        }
        assertEquals("jqs_live_••••abcd", detail.maskedKey)
        assertEquals("/api/v1/api-keys/key_1", server.takeRequest().path)
    }

    @Test
    fun `rotate issues a new value and revoke uses delete`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """{"apiKey":$apiKeyJson,"apiKeyValue":"jqs_live_rotated",
                        "warning":"shown once"}""",
                )
                .addHeader("Content-Type", "application/json"),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"revoked":true}""")
                .addHeader("Content-Type", "application/json"),
        )

        val rotated = repository.rotate("key_1")
        val revoked = repository.revoke("key_1")

        assertTrue(rotated is ApiResult.Success)
        val rotatedKey = when (rotated) {
            is ApiResult.Success -> rotated.value
            is ApiResult.Failure -> error("unexpected ${rotated.error.code}")
        }
        assertEquals("jqs_live_rotated", rotatedKey.value)

        val rotateRequest = server.takeRequest()
        assertEquals("POST", rotateRequest.method)
        assertEquals("/api/v1/api-keys/key_1/rotate", rotateRequest.path)

        assertTrue(revoked is ApiResult.Success)
        val revokeRequest = server.takeRequest()
        assertEquals("DELETE", revokeRequest.method)
        assertEquals("/api/v1/api-keys/key_1", revokeRequest.path)
    }
}
