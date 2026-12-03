package com.jaquisoft.jaquisms.core.deviceauth

import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.domain.model.DeviceCredentials
import com.jaquisoft.jaquisms.domain.model.DeviceLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Holds the Device credentials of the active account in memory (decrypted from
 * the Keystore on account change) so requests never touch disk. Device tokens
 * are deliberately independent from the user session.
 */
@Singleton
class DeviceSessionManager @Inject constructor(
    private val storage: SecureDeviceTokenStorage,
    private val session: SessionManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _link = MutableStateFlow<DeviceLink?>(null)
    val link: StateFlow<DeviceLink?> = _link.asStateFlow()

    @Volatile
    private var boundAccountId: String? = null

    @Volatile
    private var activeCredentials: DeviceCredentials? = null

    @Volatile
    private var wasAuthenticated = false

    init {
        wasAuthenticated = session.state.value.isSignedIn
        bindAccount(session.activeAccountId())
        scope.launch {
            session.state.collect { auth ->
                if (auth is AuthState.Unauthenticated || auth is AuthState.SessionExpired) {
                    // Logout, logout-all, revocation and expiry must never leave
                    // device credentials reachable by the next user of the phone.
                    if (wasAuthenticated) clearAll()
                    wasAuthenticated = false
                } else {
                    wasAuthenticated = auth.isSignedIn
                }
                bindAccount(session.activeAccountId())
            }
        }
    }

    fun activeAccountId(): String? = boundAccountId

    fun credentials(): DeviceCredentials? = activeCredentials

    fun accessToken(): String? = activeCredentials?.accessToken

    fun refreshToken(): String? = activeCredentials?.refreshToken

    fun isLinked(): Boolean = activeCredentials != null

    fun apply(credentials: DeviceCredentials) {
        storage.save(credentials)
        boundAccountId = credentials.accountId
        activeCredentials = credentials
        publishLink()
    }

    fun updateTokens(accessToken: String, refreshToken: String, expiresIn: Long) {
        val current = activeCredentials ?: return
        val updated = current.copy(
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresAtMillis = System.currentTimeMillis() + expiresIn * 1000L,
        )
        storage.save(updated)
        activeCredentials = updated
        publishLink()
    }

    fun linkFor(accountId: String): DeviceLink? =
        storage.credentials(accountId)?.toLink()

    fun clear(accountId: String) {
        storage.clear(accountId)
        if (activeCredentials?.accountId == accountId) {
            activeCredentials = null
            _link.value = null
        }
    }

    fun clearAll() {
        storage.clearAll()
        activeCredentials = null
        _link.value = null
    }

    private fun bindAccount(accountId: String?) {
        if (accountId == boundAccountId) return
        boundAccountId = accountId
        activeCredentials = accountId?.let(storage::credentials)
        publishLink()
    }

    private fun publishLink() {
        _link.value = activeCredentials?.toLink()
    }

    private fun DeviceCredentials.toLink() = DeviceLink(
        accountId = accountId,
        deviceId = deviceId,
        expiresAtMillis = expiresAtMillis,
    )

    private val AuthState.isSignedIn: Boolean
        get() = this is AuthState.Authenticated || this is AuthState.AccountSelectionRequired
}
