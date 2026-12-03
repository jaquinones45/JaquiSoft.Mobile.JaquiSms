package com.jaquisoft.jaquisms.core.auth

import javax.inject.Inject
import javax.inject.Singleton

/** Account-aware authorization helper for UI and repositories. Never trusted by the API. */
@Singleton
class AccountContextManager @Inject constructor(
    private val session: SessionManager,
) {
    fun activeAccount(): AccountSummary? = session.activeAccount()

    fun accountId(): String? = session.activeAccountId()

    fun scopeKey(): String = session.current()

    fun permissions(): Set<String> = session.permissions()

    fun can(permission: String): Boolean = session.can(permission)

    /** The server re-validates membership on every request; this only updates local context. */
    fun switchTo(accountId: String): Boolean = session.selectAccount(accountId)
}