package com.jaquisoft.jaquisms.core.auth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.jaquisoft.jaquisms.core.security.SecureSecretStore
import com.jaquisoft.jaquisms.testing.AndroidKeyStoreTestSupport
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SecureTokenStorageTest {

    companion object {
        @BeforeClass
        @JvmStatic
        fun installKeystore() = AndroidKeyStoreTestSupport.install()

        @AfterClass
        @JvmStatic
        fun restoreKeystore() = AndroidKeyStoreTestSupport.restore()
    }

    private lateinit var context: Context
    private lateinit var storage: SecureTokenStorage

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        storage = SecureTokenStorage(context, SecureSecretStore(context))
        storage.clearSession()
    }

    @Test
    fun `refresh token round trips through encrypted storage`() {
        storage.saveRefreshToken("opaque-refresh-token")

        assertEquals("opaque-refresh-token", storage.refreshToken())
    }

    @Test
    fun `refresh token is never written in plaintext`() {
        val token = "plaintext-should-not-appear"
        storage.saveRefreshToken(token)

        val raw = context
            .getSharedPreferences("jaquisms_secure", Context.MODE_PRIVATE)
            .getString("auth_refresh_token", null)

        assertTrue(raw != null)
        assertNotEquals(token, raw)
        assertFalse(raw!!.contains(token))
    }

    @Test
    fun `cached session and active account round trip`() {
        storage.saveCachedSession("""{"user":{"id":"usr_1"}}""")
        storage.saveActiveAccountId("acc_1")

        assertEquals("""{"user":{"id":"usr_1"}}""", storage.cachedSession())
        assertEquals("acc_1", storage.activeAccountId())
    }

    @Test
    fun `clearSession removes secrets but keeps installation id`() {
        val installationId = storage.installationId()
        storage.saveRefreshToken("token")
        storage.saveCachedSession("{}")
        storage.saveActiveAccountId("acc_1")

        storage.clearSession()

        assertNull(storage.refreshToken())
        assertNull(storage.cachedSession())
        assertNull(storage.activeAccountId())
        assertEquals(installationId, storage.installationId())
    }

    @Test
    fun `installation id is stable and has the expected prefix`() {
        val first = storage.installationId()
        val second = storage.installationId()

        assertEquals(first, second)
        assertTrue(first.startsWith("install_"))
    }
}