package com.jaquisoft.jaquisms.core.auth

import kotlinx.coroutines.flow.StateFlow

/**
 * Which local SMS data context is active: an account ("ACC:acc_..."), an
 * authenticated user without account ("USR:usr_...") or the device-local
 * context ("LOCAL", used before signing in).
 */
interface LocalScopeProvider {
    val scope: StateFlow<String>

    fun current(): String = scope.value
}

const val LOCAL_SCOPE = "LOCAL"

fun accountScope(accountId: String): String = "ACC:$accountId"

fun userScope(userId: String): String = "USR:$userId"