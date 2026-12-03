package com.jaquisoft.jaquisms.core.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single source of truth for the authenticated session. The access token lives
 * only in memory; the refresh token and the cached profile snapshot are stored
 * encrypted by [SecureTokenStorage]. Every UI state is derived from [state].
 */
@Singleton
class SessionManager @Inject constructor(
    private val storage: SecureTokenStorage,
    private val json: Json,
) : LocalScopeProvider {

    private val _state = MutableStateFlow<AuthState>(AuthState.Initializing)
    val state: StateFlow<AuthState> = _state.asStateFlow()

    private val _user = MutableStateFlow<AuthUser?>(null)
    val user: StateFlow<AuthUser?> = _user.asStateFlow()

    private val _accounts = MutableStateFlow<List<AccountSummary>>(emptyList())
    val accounts: StateFlow<List<AccountSummary>> = _accounts.asStateFlow()

    private val _scope = MutableStateFlow(LOCAL_SCOPE)
    override val scope: StateFlow<String> = _scope.asStateFlow()

    @Volatile
    private var access: String? = null

    @Volatile
    private var currentSessionId: String? = null

    @Volatile
    private var activeId: String? = null

    fun refreshToken(): String? = storage.refreshToken()

    fun hasRefreshToken(): Boolean = storage.refreshToken() != null

    fun accessToken(): String? = access

    fun sessionId(): String? = currentSessionId

    fun activeAccountId(): String? = activeId

    fun activeAccount(): AccountSummary? =
        activeId?.let { id -> _accounts.value.firstOrNull { it.id == id } }

    fun permissions(): Set<String> = activeAccount()?.role?.permissions() ?: emptySet()

    fun can(permission: String): Boolean = permission in permissions()

    fun installationId(): String = storage.installationId()

    /** Loads the encrypted snapshot so the UI can render while the network is checked. */
    fun restoreCached(): CachedSession? {
        val raw = storage.cachedSession() ?: return null
        return runCatching { json.decodeFromString(CachedSession.serializer(), raw) }
            .getOrNull()
            ?.also { cached ->
                _user.value = cached.user
                _accounts.value = cached.accounts
                activeId = cached.activeAccountId
                publishScope()
            }
    }

    fun markUnauthenticated() {
        access = null
        currentSessionId = null
        activeId = null
        _user.value = null
        _accounts.value = emptyList()
        publishScope()
        _state.value = AuthState.Unauthenticated
    }

    fun requireEmailVerification(email: String) {
        access = null
        currentSessionId = null
        _state.value = AuthState.EmailVerificationRequired(email.trim().lowercase())
    }

    fun onEmailVerified() {
        _state.value = AuthState.Unauthenticated
    }

    fun requireSocialRegistration(draft: SocialRegistrationDraft) {
        _state.value = AuthState.SocialRegistrationRequired(draft)
    }

    fun cancelSocialRegistration() {
        _state.value = AuthState.Unauthenticated
    }

    fun applySession(
        tokens: AuthTokens,
        user: AuthUser,
        accounts: List<AccountSummary>,
        preferredAccountId: String? = null,
    ) {
        access = tokens.accessToken
        currentSessionId = tokens.sessionId
        storage.saveRefreshToken(tokens.refreshToken)
        _user.value = user
        _accounts.value = accounts

        val requested = preferredAccountId ?: storage.activeAccountId()
        val selected = when {
            accounts.size == 1 -> accounts.first()
            requested != null -> accounts.firstOrNull { it.id == requested }
            else -> null
        }
        activeId = selected?.id
        storage.saveActiveAccountId(activeId)
        persistSnapshot(user, accounts, activeId)
        publishScope()
        _state.value = if (selected != null) {
            AuthState.Authenticated(user, accounts, selected)
        } else {
            AuthState.AccountSelectionRequired(user, accounts)
        }
    }

    fun updateTokens(tokens: AuthTokens) {
        access = tokens.accessToken
        currentSessionId = tokens.sessionId
        storage.saveRefreshToken(tokens.refreshToken)
        val user = _user.value ?: return
        persistSnapshot(user, _accounts.value, activeId)
    }

    fun applyProfile(user: AuthUser, accounts: List<AccountSummary>, preferredAccountId: String? = null) {
        _user.value = user
        _accounts.value = accounts

        val requested = preferredAccountId ?: activeId ?: storage.activeAccountId()
        val current = when {
            accounts.size == 1 -> accounts.first()
            requested != null -> accounts.firstOrNull { it.id == requested }
            else -> null
        }
        activeId = current?.id
        storage.saveActiveAccountId(activeId)
        persistSnapshot(user, accounts, activeId)
        publishScope()
        _state.value = if (current != null) {
            AuthState.Authenticated(user, accounts, current)
        } else {
            AuthState.AccountSelectionRequired(user, accounts)
        }
    }

    fun selectAccount(accountId: String): Boolean {
        val account = _accounts.value.firstOrNull { it.id == accountId } ?: return false
        val user = _user.value ?: return false
        activeId = account.id
        storage.saveActiveAccountId(activeId)
        persistSnapshot(user, _accounts.value, activeId)
        publishScope()
        _state.value = AuthState.Authenticated(user, _accounts.value, account)
        return true
    }

    /** Keeps the cached account name in sync after an account update. */
    fun applyAccountName(accountId: String, name: String) {
        val updated = _accounts.value.map { if (it.id == accountId) it.copy(name = name) else it }
        _accounts.value = updated
        val user = _user.value ?: return
        persistSnapshot(user, updated, activeId)
        val active = updated.firstOrNull { it.id == activeId }
        if (active != null) {
            _state.value = AuthState.Authenticated(user, updated, active)
        }
    }

    fun clearSession(expired: Boolean) {
        storage.clearSession()
        access = null
        currentSessionId = null
        activeId = null
        _user.value = null
        _accounts.value = emptyList()
        publishScope()
        _state.value = if (expired) AuthState.SessionExpired else AuthState.Unauthenticated
    }

    fun acknowledgeSessionExpiry() {
        if (_state.value is AuthState.SessionExpired) _state.value = AuthState.Unauthenticated
    }

    fun markSessionExpired() = clearSession(expired = true)

    private fun publishScope() {
        val key = when {
            activeId != null -> accountScope(activeId!!)
            _user.value != null -> userScope(_user.value!!.id)
            else -> LOCAL_SCOPE
        }
        _scope.value = key
    }

    private fun persistSnapshot(user: AuthUser, accounts: List<AccountSummary>, activeAccountId: String?) {
        val snapshot = CachedSession(user, accounts, activeAccountId)
        storage.saveCachedSession(json.encodeToString(CachedSession.serializer(), snapshot))
    }
}