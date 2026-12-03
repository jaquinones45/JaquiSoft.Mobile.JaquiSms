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
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.AuthInterceptor
import com.jaquisoft.jaquisms.core.network.auth.RefreshTokenService
import com.jaquisoft.jaquisms.core.network.auth.TokenAuthenticator
import com.jaquisoft.jaquisms.core.network.deviceauth.DeviceAuthInterceptor
import com.jaquisoft.jaquisms.core.network.webhooks.CreateWebhookRequest
import com.jaquisoft.jaquisms.core.security.SecureSecretStore
import com.jaquisoft.jaquisms.domain.model.DeliveryStatus
import com.jaquisoft.jaquisms.domain.model.WebhookStatus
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WebhookRepositoryTest {

    @get:Rule
    val keystore = SoftwareKeyStoreRule()

    private lateinit var db: JaquiSmsDatabase
    private lateinit var server: MockWebServer
    private lateinit var repository: WebhookRepository

    private val webhookJson = """
        {"id":"jqs_wh_1","name":"CRM","description":"Leads","url":"https://example.com/hooks",
         "events":["sms.delivered","sms.failed"],"deviceIds":["jqs_dev_1"],"apiKeyIds":[],
         "status":"ACTIVE","payloadVersion":"1.0","secretMasked":"jqs_whsec_••••",
         "secretVersion":1,"createdAt":"2026-11-28T00:00:00.000Z"}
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
        repository = WebhookRepository(provider, json)
    }

    @After
    fun tearDown() {
        server.shutdown()
        db.close()
    }

    @Test
    fun `list maps subscriptions without exposing any secret`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"webhooks":[$webhookJson]}""")
                .addHeader("Content-Type", "application/json"),
        )

        val result = repository.list()

        assertTrue(result is ApiResult.Success)
        val webhook = when (result) {
            is ApiResult.Success -> result.value.single()
            is ApiResult.Failure -> error("unexpected ${result.error.code}")
        }
        assertEquals("jqs_wh_1", webhook.id)
        assertEquals(WebhookStatus.ACTIVE, webhook.status)
        assertEquals(listOf("sms.delivered", "sms.failed"), webhook.events)
        assertFalse(webhook.secretMasked.contains("whsec_1"))

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/webhooks", request.path)
        assertEquals("acc_1", request.getHeader("X-Account-Id"))
    }

    @Test
    fun `create returns the signing secret exactly once`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setBody(
                    """{"webhook":$webhookJson,"signingSecret":"jqs_whsec_full",
                        "warning":"shown once"}""",
                )
                .addHeader("Content-Type", "application/json"),
        )

        val result = repository.create(
            CreateWebhookRequest(
                name = "CRM",
                url = "https://example.com/hooks",
                events = listOf("sms.delivered"),
                deviceIds = listOf("jqs_dev_1"),
            ),
        )

        assertTrue(result is ApiResult.Success)
        val issued = when (result) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure -> error("unexpected ${result.error.code}")
        }
        assertEquals("jqs_whsec_full", issued.secret)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/webhooks", request.path)
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"sms.delivered\""))
        assertTrue(body.contains("\"jqs_dev_1\""))
    }

    @Test
    fun `deliveries and retry use the documented paths`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """{"items":[{"id":"jqs_dlv_1","eventType":"sms.delivered",
                        "status":"FAILED","attempts":8,"maxAttempts":8}],
                        "total":1,"page":1,"limit":25}""",
                )
                .addHeader("Content-Type", "application/json"),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"retried":true,"deliveryId":"jqs_dlv_1"}""")
                .addHeader("Content-Type", "application/json"),
        )

        val deliveries = repository.deliveries("jqs_wh_1")
        val retry = repository.retryDelivery("jqs_dlv_1")

        assertTrue(deliveries is ApiResult.Success)
        val delivery = when (deliveries) {
            is ApiResult.Success -> deliveries.value.single()
            is ApiResult.Failure -> error("unexpected ${deliveries.error.code}")
        }
        assertEquals(DeliveryStatus.FAILED, delivery.status)
        assertTrue(delivery.status.isRetryable)

        val listRequest = server.takeRequest()
        assertEquals("/api/v1/webhooks/jqs_wh_1/deliveries?page=1&limit=25", listRequest.path)

        assertTrue(retry is ApiResult.Success)
        val retryRequest = server.takeRequest()
        assertEquals("POST", retryRequest.method)
        assertEquals("/api/v1/webhooks/deliveries/jqs_dlv_1/retry", retryRequest.path)
    }

    @Test
    fun `test event returns the queued event id`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(202)
                .setBody("""{"eventId":"jqs_evt_1","deliveryId":"jqs_dlv_9"}""")
                .addHeader("Content-Type", "application/json"),
        )

        val result = repository.test("jqs_wh_1", "hola")

        assertTrue(result is ApiResult.Success)
        assertEquals("jqs_evt_1", (result as ApiResult.Success).value)
        val request = server.takeRequest()
        assertEquals("/api/v1/webhooks/jqs_wh_1/test", request.path)
        assertTrue(request.body.readUtf8().contains("\"hola\""))
    }
}