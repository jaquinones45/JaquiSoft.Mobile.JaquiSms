package com.jaquisoft.jaquisms.testing

import android.content.Context
import com.jaquisoft.jaquisms.core.auth.AccountRole
import com.jaquisoft.jaquisms.core.auth.AccountSummary
import com.jaquisoft.jaquisms.core.auth.AuthTokens
import com.jaquisoft.jaquisms.core.auth.AuthUser
import com.jaquisoft.jaquisms.core.auth.SecureTokenStorage
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.network.auth.TokenPairDto
import com.jaquisoft.jaquisms.core.security.SecureSecretStore
import kotlinx.serialization.json.Json
import org.junit.rules.ExternalResource

fun authTestJson(): Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

fun testSessionManager(context: Context): SessionManager = SessionManager(
    storage = SecureTokenStorage(context, SecureSecretStore(context)),
    json = authTestJson(),
)

fun testUser(
    id: String = "usr_1",
    email: String = "ana@example.com",
): AuthUser = AuthUser(
    id = id,
    firstName = "Ana",
    lastName = "Perez",
    email = email,
    emailVerified = true,
)

fun testAccount(
    id: String = "acc_1",
    name: String = "Acme",
    role: AccountRole = AccountRole.OWNER,
): AccountSummary = AccountSummary(id = id, name = name, role = role)

fun testTokens(
    access: String = "access-1",
    refresh: String = "refresh-1",
    sessionId: String = "ses_1",
): AuthTokens = AuthTokens(
    accessToken = access,
    refreshToken = refresh,
    expiresIn = 900,
    sessionId = sessionId,
)

fun tokenPairJson(
    access: String = "access-2",
    refresh: String = "refresh-2",
    sessionId: String = "ses_1",
): String {
    val dto = TokenPairDto(accessToken = access, refreshToken = refresh, expiresIn = 900, sessionId = sessionId)
    return authTestJson().encodeToString(TokenPairDto.serializer(), dto)
}

/** Installs the software AndroidKeyStore replacement for the test class. */
class SoftwareKeyStoreRule : ExternalResource() {
    override fun before() = AndroidKeyStoreTestSupport.install()
    override fun after() = AndroidKeyStoreTestSupport.restore()
}