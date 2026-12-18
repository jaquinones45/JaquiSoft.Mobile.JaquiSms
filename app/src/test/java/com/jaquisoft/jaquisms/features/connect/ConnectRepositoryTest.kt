package com.jaquisoft.jaquisms.features.connect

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
import com.jaquisoft.jaquisms.data.repository.ConnectRepository
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.domain.model.ConnectConnectionStatus
import com.jaquisoft.jaquisms.domain.model.ConnectRequestStatus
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
class ConnectRepositoryTest {

    @get:Rule
    val keystore = SoftwareKeyStoreRule()

    private lateinit var db: JaquiSmsDatabase
    private lateinit var server: MockWebServer
    private lateinit var repository: ConnectRepository

    private val applicationJson = """{"code":"JAQUILEAD","name":"JaquiLead"}"""

    private val connectionJson = """
        {"id":"jqs_cnx_1","application":$applicationJson,"status":"ACTIVE",
         "device":{"id":"dev_1","name":"Pixel 8"},"sim":{"id":"sim_1","name":"SIM 1","operator":"Claro"},
         "apiKey":{"id":"key_1","name":"Connect","prefix":"jqs_live","last4":"9999"},
         "webhook":{"id":"wh_1","name":"Connect","url":"https://secret.example.com/hook"},
         "managedAutomatically":true,"credentialVersion":3,
         "connectedAt":"2026-11-28T00:00:00.000Z","lastVerifiedAt":"2026-11-28T01:00:00.000Z",
         "pausedAt":null,"suspendedAt":null,"revokedAt":null,"suspensionReason":null,
         "lastError":null,"createdAt":"2026-11-28T00:00:00.000Z","updatedAt":"2026-11-28T01:00:00.000Z"}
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
        repository = ConnectRepository(provider, json)
    }

    @After
    fun tearDown() {
        server.shutdown()
        db.close()
    }

    private fun enqueue(code: Int, body: String) {
        server.enqueue(
            MockResponse()
                .setResponseCode(code)
                .setBody(body)
                .addHeader("Content-Type", "application/json"),
        )
    }

    @Test
    fun `resolve parses pending device response and sends account header`() = runBlocking {
        enqueue(
            200,
            """{"requestId":"req_1","status":"PENDING_DEVICE","application":$applicationJson,
                "accountName":"Acme SAS","requestedScopes":["sms:send"],"expiresAt":"2026-11-28T00:10:00.000Z",
                "expiresIn":600}""",
        )

        val result = repository.resolve(code = "ABCD-EFGH")

        assertTrue(result is ApiResult.Success)
        val resolved = when (result) {
            is ApiResult.Success -> result.value
            is ApiResult.Failure -> error("unexpected ${result.error.code}")
        }
        assertEquals("req_1", resolved.requestId)
        assertEquals(ConnectRequestStatus.PENDING_DEVICE, resolved.status)
        assertTrue(resolved.isPendingDevice)
        assertEquals("JaquiLead", resolved.application.name)
        assertEquals("Acme SAS", resolved.accountName)
        assertEquals(listOf("sms:send"), resolved.requestedScopes)
        assertEquals(600L, resolved.expiresIn)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/connect/resolve", request.path)
        assertEquals("acc_1", request.getHeader("X-Account-Id"))
        assertEquals("Bearer access-1", request.getHeader("Authorization"))
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"code\":\"ABCD-EFGH\""))
        assertFalse(body.contains("deviceId"))
    }

    @Test
    fun `resolve accepts token and parses full request view`() = runBlocking {
        enqueue(
            200,
            """{"requestId":"req_2","status":"PENDING_APPROVAL","application":$applicationJson,
                "accountName":"Acme SAS","device":{"id":"dev_1","name":"Pixel 8"},
                "sim":{"id":"sim_1","name":"SIM 1","operator":"Claro"},
                "approvalExpiresAt":"2026-11-28T00:20:00.000Z"}""",
        )

        val result = repository.resolve(token = "jqc_ValidToken_1234567890")

        assertTrue(result is ApiResult.Success)
        val resolved = (result as ApiResult.Success).value
        assertEquals(ConnectRequestStatus.PENDING_APPROVAL, resolved.status)
        assertFalse(resolved.isPendingDevice)
        assertEquals("Pixel 8", resolved.device?.name)
        assertEquals("sim_1", resolved.sim?.id)

        val request = server.takeRequest()
        assertEquals("/api/v1/connect/resolve", request.path)
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"token\":\"jqc_ValidToken_1234567890\""))
        assertFalse(body.contains("\"code\""))
    }

    @Test
    fun `authorize sends device and sim and parses request result`() = runBlocking {
        enqueue(
            201,
            """{"requestId":"req_3","status":"PENDING_APPROVAL","application":$applicationJson,
                "accountName":"Acme SAS","device":{"id":"dev_1","name":"Pixel 8"},
                "sim":{"id":"sim_1","name":"SIM 1","operator":"Claro"},
                "authorizedAt":"2026-11-28T00:01:00.000Z","expiresAt":"2026-11-28T00:10:00.000Z",
                "approvalExpiresAt":"2026-11-28T00:20:00.000Z","connectionId":null,
                "failureCode":null,"createdAt":"2026-11-28T00:00:00.000Z",
                "updatedAt":"2026-11-28T00:01:00.000Z"}""",
        )

        val result = repository.authorize(
            code = "ABCD-EFGH",
            deviceId = "dev_1",
            simId = "sim_1",
        )

        assertTrue(result is ApiResult.Success)
        val requestInfo = (result as ApiResult.Success).value
        assertEquals("req_3", requestInfo.requestId)
        assertEquals(ConnectRequestStatus.PENDING_APPROVAL, requestInfo.status)
        assertTrue(requestInfo.status.isWaiting)
        assertEquals("dev_1", requestInfo.device?.id)
        assertEquals("sim_1", requestInfo.sim?.id)
        assertNull(requestInfo.connectionId)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/connect/authorize", request.path)
        assertEquals("acc_1", request.getHeader("X-Account-Id"))
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"code\":\"ABCD-EFGH\""))
        assertTrue(body.contains("\"deviceId\":\"dev_1\""))
        assertTrue(body.contains("\"simId\":\"sim_1\""))
    }

    @Test
    fun `get and cancel request use documented paths`() = runBlocking {
        val requestJson = """{"requestId":"req_4","status":"CONNECTED","application":$applicationJson,
            "connectionId":"jqs_cnx_1","connectedAt":"2026-11-28T00:05:00.000Z"}"""
        enqueue(200, requestJson)
        enqueue(200, """{"requestId":"req_4","status":"CANCELLED","application":$applicationJson}""")

        val fetched = repository.getRequest("req_4")
        val cancelled = repository.cancelRequest("req_4")

        assertTrue(fetched is ApiResult.Success)
        val info = (fetched as ApiResult.Success).value
        assertEquals(ConnectRequestStatus.CONNECTED, info.status)
        assertTrue(info.status.isConnected)
        assertEquals("jqs_cnx_1", info.connectionId)

        assertTrue(cancelled is ApiResult.Success)
        val cancelledInfo = (cancelled as ApiResult.Success).value
        assertEquals(ConnectRequestStatus.CANCELLED, cancelledInfo.status)
        assertTrue(cancelledInfo.status.isFailed)

        val getRequest = server.takeRequest()
        assertEquals("GET", getRequest.method)
        assertEquals("/api/v1/connect/requests/req_4", getRequest.path)
        assertEquals("acc_1", getRequest.getHeader("X-Account-Id"))

        val cancelRequest = server.takeRequest()
        assertEquals("POST", cancelRequest.method)
        assertEquals("/api/v1/connect/requests/req_4/cancel", cancelRequest.path)
    }

    @Test
    fun `list connections parses managed connection without api key or webhook`() = runBlocking {
        enqueue(200, """{"connections":[$connectionJson]}""")

        val result = repository.listConnections()

        assertTrue(result is ApiResult.Success)
        val connection = (result as ApiResult.Success).value.single()
        assertEquals("jqs_cnx_1", connection.id)
        assertEquals("JaquiLead", connection.application.name)
        assertEquals(ConnectConnectionStatus.ACTIVE, connection.status)
        assertEquals("dev_1", connection.device?.id)
        assertEquals("sim_1", connection.sim?.id)
        assertEquals("Claro", connection.sim?.operator)
        assertTrue(connection.managedAutomatically)
        assertEquals(3, connection.credentialVersion)
        assertEquals("2026-11-28T00:00:00.000Z", connection.connectedAt)
        assertEquals("2026-11-28T01:00:00.000Z", connection.lastVerifiedAt)

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/connect/connections", request.path)
        assertEquals("acc_1", request.getHeader("X-Account-Id"))
    }

    @Test
    fun `get pause resume and revoke connections use documented paths`() = runBlocking {
        enqueue(200, connectionJson)
        enqueue(200, connectionJson.replace("\"ACTIVE\"", "\"PAUSED\""))
        enqueue(200, connectionJson)
        enqueue(200, connectionJson.replace("\"ACTIVE\"", "\"REVOKED\""))

        val fetched = repository.getConnection("jqs_cnx_1")
        val paused = repository.pause("jqs_cnx_1")
        val resumed = repository.resume("jqs_cnx_1")
        val revoked = repository.revoke("jqs_cnx_1")

        assertTrue(fetched is ApiResult.Success)
        assertEquals(ConnectConnectionStatus.PAUSED, (paused as ApiResult.Success).value.status)
        assertTrue(paused.value.status.canResume)
        assertEquals(ConnectConnectionStatus.ACTIVE, (resumed as ApiResult.Success).value.status)
        assertTrue(resumed.value.status.canPause)
        assertEquals(ConnectConnectionStatus.REVOKED, (revoked as ApiResult.Success).value.status)
        assertFalse(revoked.value.status.canRevoke)

        val getRequest = server.takeRequest()
        assertEquals("GET", getRequest.method)
        assertEquals("/api/v1/connect/connections/jqs_cnx_1", getRequest.path)
        val pauseRequest = server.takeRequest()
        assertEquals("POST", pauseRequest.method)
        assertEquals("/api/v1/connect/connections/jqs_cnx_1/pause", pauseRequest.path)
        val resumeRequest = server.takeRequest()
        assertEquals("POST", resumeRequest.method)
        assertEquals("/api/v1/connect/connections/jqs_cnx_1/resume", resumeRequest.path)
        val revokeRequest = server.takeRequest()
        assertEquals("DELETE", revokeRequest.method)
        assertEquals("/api/v1/connect/connections/jqs_cnx_1", revokeRequest.path)
        listOf(getRequest, pauseRequest, resumeRequest, revokeRequest).forEach {
            assertEquals("acc_1", it.getHeader("X-Account-Id"))
        }
    }

    @Test
    fun `connect errors map to dedicated error codes`() = runBlocking {
        enqueue(409, """{"code":"CONNECT_CODE_ALREADY_USED","message":"Code already used"}""")
        enqueue(403, """{"code":"CONNECT_PERMISSION_REQUIRED","message":"No permission"}""")
        enqueue(409, """{"code":"CONNECT_PLAN_NOT_ELIGIBLE","message":"Plan not eligible"}""")
        enqueue(404, """{"code":"CONNECT_REQUEST_NOT_FOUND","message":"Not found"}""")
        enqueue(409, """{"code":"CONNECT_INVALID_CODE","message":"Invalid code"}""")
        enqueue(410, """{"code":"CONNECT_APPROVAL_EXPIRED","message":"Approval expired"}""")
        enqueue(409, """{"code":"CONNECT_SIM_UNAVAILABLE","message":"SIM unavailable"}""")
        enqueue(503, """{"code":"CONNECT_SERVICE_UNAVAILABLE","message":"Unavailable"}""")

        val failures = listOf(
            repository.resolve(code = "ABCD-EFGH"),
            repository.authorize(code = "ABCD-EFGH", deviceId = "dev_1"),
            repository.resume("jqs_cnx_1"),
            repository.getRequest("req_x"),
            repository.resolve(code = "WXYZ-2345"),
            repository.resolve(code = "WXYZ-2345"),
            repository.authorize(code = "ABCD-EFGH", deviceId = "dev_1", simId = "sim_x"),
            repository.listConnections(),
        ).map { result ->
            assertTrue(result is ApiResult.Failure)
            (result as ApiResult.Failure).error
        }

        assertEquals(AppErrorCode.CONNECT_CODE_ALREADY_USED, failures[0].code)
        assertEquals(409, failures[0].httpStatus)
        assertEquals(AppErrorCode.CONNECT_PERMISSION_REQUIRED, failures[1].code)
        assertEquals(AppErrorCode.CONNECT_PLAN_NOT_ELIGIBLE, failures[2].code)
        assertEquals(AppErrorCode.CONNECT_REQUEST_NOT_FOUND, failures[3].code)
        assertEquals(AppErrorCode.CONNECT_INVALID_CODE, failures[4].code)
        assertEquals(AppErrorCode.CONNECT_APPROVAL_EXPIRED, failures[5].code)
        assertEquals(AppErrorCode.CONNECT_SIM_UNAVAILABLE, failures[6].code)
        assertEquals(AppErrorCode.CONNECT_SERVICE_UNAVAILABLE, failures[7].code)
        assertTrue(failures[7].retryable)
    }

    @Test
    fun `connect device state errors map to dedicated codes`() = runBlocking {
        enqueue(409, """{"code":"CONNECT_DEVICE_REVOKED","message":"Phone revoked"}""")
        enqueue(403, """{"code":"CONNECT_DEVICE_NOT_AUTHORIZED","message":"Phone not in account"}""")

        val revoked = repository.authorize(code = "ABCD-EFGH", deviceId = "dev_revoked")
        val missing = repository.authorize(code = "ABCD-EFGH", deviceId = "dev_missing")

        assertEquals(
            AppErrorCode.CONNECT_DEVICE_REVOKED,
            (revoked as ApiResult.Failure).error.code,
        )
        assertEquals(
            AppErrorCode.CONNECT_DEVICE_NOT_AUTHORIZED,
            (missing as ApiResult.Failure).error.code,
        )
    }
}
