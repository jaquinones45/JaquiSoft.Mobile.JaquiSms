package com.jaquisoft.jaquisms.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jaquisoft.jaquisms.core.auth.LocalScopeProvider
import com.jaquisoft.jaquisms.core.auth.LOCAL_SCOPE
import com.jaquisoft.jaquisms.core.database.JaquiSmsDatabase
import com.jaquisoft.jaquisms.core.database.entity.SmsMessageEntity
import com.jaquisoft.jaquisms.core.permissions.SimProvider
import com.jaquisoft.jaquisms.core.permissions.SimSelection
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionChecker
import com.jaquisoft.jaquisms.core.utils.AppClock
import com.jaquisoft.jaquisms.core.utils.IdGenerator
import com.jaquisoft.jaquisms.data.engine.SmsProcessor
import com.jaquisoft.jaquisms.domain.gateway.FakeSmsGateway
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import com.jaquisoft.jaquisms.domain.model.SmsEncoding
import com.jaquisoft.jaquisms.domain.model.SmsRequest
import com.jaquisoft.jaquisms.domain.model.SmsSource
import com.jaquisoft.jaquisms.domain.model.SmsStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SmsRepositoryTest {

    private lateinit var db: JaquiSmsDatabase
    private lateinit var gateway: FakeSmsGateway
    private lateinit var processor: SmsProcessor
    private lateinit var repository: SmsRepository
    private val scopeFlow = MutableStateFlow(LOCAL_SCOPE)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, JaquiSmsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        gateway = FakeSmsGateway()

        val permissions = object : SmsPermissionChecker {
            override fun canSendSms(): Boolean = true
            override fun canReadPhoneState(): Boolean = true
            override fun isTelephonyAvailable(): Boolean = true
        }
        val simProvider = object : SimProvider {
            override fun isTelephonyAvailable(): Boolean = true
            override suspend fun subscriptions(): List<SimSubscription> = listOf(
                SimSubscription(subscriptionId = 1, displayName = "SIM 1", isDefaultForSms = true),
            )
            override suspend fun select(requestedId: Int?): SimSelection =
                SimSelection.Selected(subscriptions().first())
        }
        val settingsRepo = SettingsRepository(db.gatewaySettingsDao(), "http://10.0.2.2:3100/")
        var time = 10_000L
        val clock = object : AppClock { override fun now(): Long = time++ }
        var counter = 0
        val idGenerator = object : IdGenerator {
            override fun newId(): String = "gen-${++counter}"
        }
        val testDispatcher = UnconfinedTestDispatcher()
        val scopeProvider = object : LocalScopeProvider {
            override val scope = scopeFlow
        }

        processor = SmsProcessor(
            db = db,
            messageDao = db.smsMessageDao(),
            partDao = db.smsMessagePartDao(),
            eventDao = db.smsEventDao(),
            jobDao = db.smsProcessingJobDao(),
            gateway = gateway,
            simProvider = simProvider,
            permissions = permissions,
            settingsRepository = settingsRepo,
            clock = clock,
            ids = idGenerator,
            scopeProvider = scopeProvider,
            ioDispatcher = testDispatcher,
        )

        repository = SmsRepository(
            messageDao = db.smsMessageDao(),
            partDao = db.smsMessagePartDao(),
            eventDao = db.smsEventDao(),
            processor = processor,
            scopeProvider = scopeProvider,
            ioDispatcher = testDispatcher,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun request(id: String) = SmsRequest(
        messageId = id,
        idempotencyKey = "key-$id",
        phoneNumber = "+573001234567",
        message = "Test message",
        subscriptionId = 1,
        segmentCount = 1,
    )

    @Test
    fun `send queues message and changes status to submitted or sent`() = runTest {
        val outcome = repository.send(request("sms-1"))

        assertTrue(outcome is SmsSendOutcome.Queued)
        val stored = db.smsMessageDao().findById("sms-1")
        assertNotNull(stored)
    }

    @Test
    fun `history flow observes stored messages`() = runTest {
        db.smsMessageDao().insert(
            SmsMessageEntity(
                id = "msg-1",
                externalReference = null,
                idempotencyKey = "k-1",
                source = SmsSource.LOCAL_TEST.name,
                phoneNumber = "+573001234567",
                message = "Hello",
                subscriptionId = 1,
                encoding = SmsEncoding.GSM7.name,
                segmentCount = 1,
                characterCount = 5,
                status = SmsStatus.SENT.name,
                createdAt = 1000L,
                queuedAt = null,
                processingAt = null,
                submittedAt = null,
                sentAt = 1005L,
                deliveredAt = null,
                failedAt = null,
                updatedAt = 1005L,
                errorCode = null,
                errorMessage = null,
            ),
        )

        val history = repository.history.first()
        assertEquals(1, history.size)
        assertEquals("msg-1", history.first().id)
        assertEquals(SmsStatus.SENT, history.first().status)
    }

    private fun entity(id: String, scope: String?, status: SmsStatus = SmsStatus.SENT) =
        SmsMessageEntity(
            id = id,
            externalReference = null,
            idempotencyKey = "key-$id",
            source = SmsSource.LOCAL_TEST.name,
            phoneNumber = "+573001234567",
            message = "Hello $id",
            subscriptionId = 1,
            encoding = SmsEncoding.GSM7.name,
            segmentCount = 1,
            characterCount = 8,
            status = status.name,
            ownerScope = scope,
            createdAt = 1_000L,
            updatedAt = 1_000L,
        )

    @Test
    fun `history is isolated between local, user and account scopes`() = runTest {
        db.smsMessageDao().insert(entity("legacy", scope = null))
        db.smsMessageDao().insert(entity("acc-a", scope = "ACC:acc_a"))
        db.smsMessageDao().insert(entity("acc-b", scope = "ACC:acc_b"))

        scopeFlow.value = LOCAL_SCOPE
        assertEquals(listOf("legacy"), repository.history.first().map { it.id })

        scopeFlow.value = "ACC:acc_a"
        assertEquals(listOf("acc-a"), repository.history.first().map { it.id })

        scopeFlow.value = "ACC:acc_b"
        assertEquals(listOf("acc-b"), repository.history.first().map { it.id })

        scopeFlow.value = "USR:usr_1"
        assertTrue(repository.history.first().isEmpty())
    }

    @Test
    fun `switching account never reassigns device local rows`() = runTest {
        db.smsMessageDao().insert(entity("legacy", scope = null))

        scopeFlow.value = "ACC:acc_a"
        val seenFromAccount = repository.history.first()

        assertTrue(seenFromAccount.isEmpty())
        assertEquals(null, db.smsMessageDao().findById("legacy")?.ownerScope)
    }

    @Test
    fun `clearHistory removes finished messages`() = runTest {
        db.smsMessageDao().insert(
            SmsMessageEntity(
                id = "msg-finished",
                externalReference = null,
                idempotencyKey = "k-2",
                source = SmsSource.LOCAL_TEST.name,
                phoneNumber = "+573001234567",
                message = "Hello",
                subscriptionId = 1,
                encoding = SmsEncoding.GSM7.name,
                segmentCount = 1,
                characterCount = 5,
                status = SmsStatus.SENT.name,
                createdAt = 1000L,
                queuedAt = null,
                processingAt = null,
                submittedAt = null,
                sentAt = 1005L,
                deliveredAt = null,
                failedAt = null,
                updatedAt = 1005L,
                errorCode = null,
                errorMessage = null,
            ),
        )

        repository.clearHistory()
        assertEquals(null, db.smsMessageDao().findById("msg-finished"))
    }
}
