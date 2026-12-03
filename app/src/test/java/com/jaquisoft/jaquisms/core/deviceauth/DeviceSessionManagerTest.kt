package com.jaquisoft.jaquisms.core.deviceauth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.security.SecureSecretStore
import com.jaquisoft.jaquisms.domain.model.DeviceCredentials
import com.jaquisoft.jaquisms.testing.SoftwareKeyStoreRule
import com.jaquisoft.jaquisms.testing.authTestJson
import com.jaquisoft.jaquisms.testing.testAccount
import com.jaquisoft.jaquisms.testing.testSessionManager
import com.jaquisoft.jaquisms.testing.testTokens
import com.jaquisoft.jaquisms.testing.testUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
class DeviceSessionManagerTest {

    @get:Rule
    val keystore = SoftwareKeyStoreRule()

    private lateinit var session: SessionManager
    private lateinit var storage: SecureDeviceTokenStorage

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        session = testSessionManager(context)
        storage = SecureDeviceTokenStorage(SecureSecretStore(context), authTestJson())
    }

    private fun manager() = DeviceSessionManager(storage, session)

    private fun credentials(
        accountId: String = "acc_1",
        deviceId: String = "dev_1",
    ) = DeviceCredentials(
        accountId = accountId,
        deviceId = deviceId,
        accessToken = "device-access-1",
        refreshToken = "device-refresh-1",
        expiresAtMillis = System.currentTimeMillis() + 900_000,
    )

    private fun signIn(vararg accountIds: String) {
        session.applySession(
            tokens = testTokens(),
            user = testUser(),
            accounts = accountIds.map { testAccount(id = it) },
            preferredAccountId = accountIds.firstOrNull(),
        )
    }

    private fun await(manager: DeviceSessionManager, deviceId: String?) = runBlocking {
        withTimeout(3_000) {
            while (manager.link.value?.deviceId != deviceId) delay(10)
        }
    }

    @Test
    fun `binds the stored device link of the signed in account`() {
        storage.save(credentials(accountId = "acc_1", deviceId = "dev_1"))
        val manager = manager()

        signIn("acc_1")

        await(manager, "dev_1")
        assertEquals("acc_1", manager.activeAccountId())
        assertTrue(manager.isLinked())
    }

    @Test
    fun `rebinds the link when the active account changes`() {
        storage.save(credentials(accountId = "acc_1", deviceId = "dev_1"))
        storage.save(credentials(accountId = "acc_2", deviceId = "dev_2"))
        val manager = manager()
        signIn("acc_1", "acc_2")
        await(manager, "dev_1")

        session.selectAccount("acc_2")

        await(manager, "dev_2")
        assertEquals("acc_2", manager.activeAccountId())
    }

    @Test
    fun `never reuses another tenant device when the account has no link`() {
        storage.save(credentials(accountId = "acc_1", deviceId = "dev_1"))
        val manager = manager()
        signIn("acc_1", "acc_2")
        await(manager, "dev_1")

        session.selectAccount("acc_2")

        await(manager, null)
        assertFalse(manager.isLinked())
        assertNull(manager.accessToken())
    }

    @Test
    fun `logout wipes every stored device credential`() {
        storage.save(credentials(accountId = "acc_1", deviceId = "dev_1"))
        storage.save(credentials(accountId = "acc_2", deviceId = "dev_2"))
        val manager = manager()
        signIn("acc_1")
        await(manager, "dev_1")

        session.clearSession(expired = false)

        await(manager, null)
        assertTrue(session.state.value is AuthState.Unauthenticated)
        assertNull(storage.credentials("acc_1"))
        assertNull(storage.credentials("acc_2"))
    }

    @Test
    fun `updateTokens rotates and persists the encrypted pair`() {
        val manager = manager()
        manager.apply(credentials())

        manager.updateTokens(accessToken = "access-2", refreshToken = "refresh-2", expiresIn = 900)

        val stored = storage.credentials("acc_1")
        assertEquals("access-2", stored?.accessToken)
        assertEquals("refresh-2", stored?.refreshToken)
        assertEquals("dev_1", manager.link.value?.deviceId)
    }

    @Test
    fun `clear only removes the given account`() {
        storage.save(credentials(accountId = "acc_1", deviceId = "dev_1"))
        storage.save(credentials(accountId = "acc_2", deviceId = "dev_2"))

        storage.clear("acc_1")

        assertNull(storage.credentials("acc_1"))
        assertEquals("dev_2", storage.credentials("acc_2")?.deviceId)
    }

    @Test
    fun `credentials never cross an account boundary`() {
        storage.save(credentials(accountId = "acc_1", deviceId = "dev_1"))

        assertNull(storage.credentials("acc_2"))
        assertEquals("dev_1", storage.credentials("acc_1")?.deviceId)
    }
}
