package com.jaquisoft.jaquisms.core.auth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.jaquisoft.jaquisms.core.security.SecureSecretStore
import com.jaquisoft.jaquisms.testing.SoftwareKeyStoreRule
import com.jaquisoft.jaquisms.testing.authTestJson
import com.jaquisoft.jaquisms.testing.testAccount
import com.jaquisoft.jaquisms.testing.testTokens
import com.jaquisoft.jaquisms.testing.testUser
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
class SessionManagerTest {

    @get:Rule
    val keystore = SoftwareKeyStoreRule()

    private lateinit var context: Context
    private lateinit var storage: SecureTokenStorage
    private lateinit var session: SessionManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        storage = SecureTokenStorage(context, SecureSecretStore(context))
        storage.clearSession()
        session = SessionManager(storage, authTestJson())
    }

    @Test
    fun `single account session becomes authenticated and scopes writes to the account`() {
        val account = testAccount()

        session.applySession(testTokens(), testUser(), listOf(account))

        val state = session.state.value
        assertTrue(state is AuthState.Authenticated)
        assertEquals(account, (state as AuthState.Authenticated).activeAccount)
        assertEquals("ACC:acc_1", session.scope.value)
        assertEquals("access-1", session.accessToken())
        assertEquals("ses_1", session.sessionId())
        assertEquals("acc_1", session.activeAccountId())
    }

    @Test
    fun `multiple accounts without a preference require an explicit selection`() {
        session.applySession(
            testTokens(),
            testUser(),
            listOf(testAccount("acc_1"), testAccount("acc_2", "Beta")),
        )

        assertTrue(session.state.value is AuthState.AccountSelectionRequired)
        assertNull(session.activeAccountId())
        assertEquals("USR:usr_1", session.scope.value)
    }

    @Test
    fun `stored account preference is restored when it still exists`() {
        storage.saveActiveAccountId("acc_2")

        session.applySession(
            testTokens(),
            testUser(),
            listOf(testAccount("acc_1"), testAccount("acc_2", "Beta")),
        )

        assertEquals("acc_2", session.activeAccountId())
        assertEquals("ACC:acc_2", session.scope.value)
    }

    @Test
    fun `selecting another account switches the local scope and snapshot`() {
        session.applySession(
            testTokens(),
            testUser(),
            listOf(testAccount("acc_1"), testAccount("acc_2", "Beta")),
            preferredAccountId = "acc_1",
        )

        assertTrue(session.selectAccount("acc_2"))

        assertEquals("ACC:acc_2", session.scope.value)
        assertEquals("acc_2", session.activeAccountId())
        assertEquals("acc_2", session.activeAccount()?.id)
        assertEquals("acc_2", storage.activeAccountId())
        assertFalse(session.selectAccount("missing"))
    }

    @Test
    fun `permissions follow the active account role`() {
        session.applySession(testTokens(), testUser(), listOf(testAccount("acc_1", role = AccountRole.VIEWER)))

        assertTrue(session.can("account:view"))
        assertTrue(session.can("history:view"))
        assertFalse(session.can("sms:send"))
        assertFalse(session.can("members:manage"))

        session.selectAccount("acc_1")
        session.applyProfile(
            testUser(),
            listOf(testAccount("acc_1", role = AccountRole.OPERATOR)),
        )
        assertTrue(session.can("sms:send"))
        assertFalse(session.can("owners:manage"))
    }

    @Test
    fun `cached snapshot restores user accounts and scope after a restart`() {
        session.applySession(
            testTokens(),
            testUser(),
            listOf(testAccount("acc_1"), testAccount("acc_2", "Beta")),
            preferredAccountId = "acc_2",
        )

        val restarted = SessionManager(storage, authTestJson())
        val cached = restarted.restoreCached()

        assertEquals("usr_1", cached?.user?.id)
        assertEquals(2, cached?.accounts?.size)
        assertEquals("acc_2", restarted.activeAccountId())
        assertEquals("ACC:acc_2", restarted.scope.value)
    }

    @Test
    fun `expired session clears secrets and moves to the expired state`() {
        session.applySession(testTokens(), testUser(), listOf(testAccount()))

        session.clearSession(expired = true)

        assertTrue(session.state.value is AuthState.SessionExpired)
        assertNull(session.user.value)
        assertTrue(session.accounts.value.isEmpty())
        assertNull(session.accessToken())
        assertNull(storage.refreshToken())
        assertEquals(LOCAL_SCOPE, session.scope.value)

        session.acknowledgeSessionExpiry()
        assertTrue(session.state.value is AuthState.Unauthenticated)
    }

    @Test
    fun `account rename keeps state and snapshot in sync`() {
        session.applySession(testTokens(), testUser(), listOf(testAccount("acc_1", "Acme")))

        session.applyAccountName("acc_1", "Acme Renombrada")

        val state = session.state.value as AuthState.Authenticated
        assertEquals("Acme Renombrada", state.activeAccount.name)
        assertEquals("Acme Renombrada", session.accounts.value.single().name)
        val restarted = SessionManager(storage, authTestJson()).restoreCached()
        assertEquals("Acme Renombrada", restarted?.accounts?.single()?.name)
    }

    @Test
    fun `email verification gate keeps no access token`() {
        session.applySession(testTokens(), testUser(), listOf(testAccount()))

        session.requireEmailVerification("ANA@Example.com ")

        val state = session.state.value
        assertTrue(state is AuthState.EmailVerificationRequired)
        assertEquals("ana@example.com", (state as AuthState.EmailVerificationRequired).email)
        assertNull(session.accessToken())

        session.onEmailVerified()
        assertTrue(session.state.value is AuthState.Unauthenticated)
    }
}