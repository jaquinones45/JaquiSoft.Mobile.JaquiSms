package com.jaquisoft.jaquisms.data.repository

import com.jaquisoft.jaquisms.core.auth.AccountDetails
import com.jaquisoft.jaquisms.core.auth.AccountRole
import com.jaquisoft.jaquisms.core.auth.AuditEntry
import com.jaquisoft.jaquisms.core.auth.InvitationInfo
import com.jaquisoft.jaquisms.core.auth.MemberInfo
import com.jaquisoft.jaquisms.core.auth.PermissionsInfo
import com.jaquisoft.jaquisms.core.network.auth.AccountSettingsRequest
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.core.network.auth.CreateInvitationRequest
import com.jaquisoft.jaquisms.core.network.auth.UpdateAccountRequest
import com.jaquisoft.jaquisms.core.network.auth.UpdateMemberRoleRequest
import com.jaquisoft.jaquisms.core.network.auth.apiCall
import com.jaquisoft.jaquisms.data.mapper.auditEntry
import com.jaquisoft.jaquisms.data.mapper.invitationInfo
import com.jaquisoft.jaquisms.data.mapper.memberInfo
import com.jaquisoft.jaquisms.data.mapper.permissionsInfo
import com.jaquisoft.jaquisms.data.mapper.toDomain
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AccountRepository @Inject constructor(
    private val provider: AuthApiProvider,
    private val json: Json,
) {
    suspend fun details(accountId: String): ApiResult<AccountDetails> {
        val api = provider.api()
        return when (val result = apiCall(json) { api.account(accountId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.account.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun update(
        accountId: String,
        name: String? = null,
        defaultCountry: String? = null,
        timezone: String? = null,
        locale: String? = null,
    ): ApiResult<AccountDetails> {
        val api = provider.api()
        val settings = if (defaultCountry == null && timezone == null && locale == null) {
            null
        } else {
            AccountSettingsRequest(defaultCountry, timezone, locale)
        }
        return when (val result = apiCall(json) {
            api.updateAccount(accountId, UpdateAccountRequest(name?.trim(), settings))
        }) {
            is ApiResult.Success -> ApiResult.Success(result.value.account.toDomain())
            is ApiResult.Failure -> result
        }
    }

    suspend fun permissions(accountId: String): ApiResult<PermissionsInfo> {
        val api = provider.api()
        return when (val result = apiCall(json) { api.permissions(accountId) }) {
            is ApiResult.Success -> ApiResult.Success(permissionsInfo(result.value))
            is ApiResult.Failure -> result
        }
    }

    suspend fun members(accountId: String): ApiResult<List<MemberInfo>> {
        val api = provider.api()
        return when (val result = apiCall(json) { api.members(accountId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.items.map(::memberInfo))
            is ApiResult.Failure -> result
        }
    }

    suspend fun updateMemberRole(accountId: String, memberId: String, role: AccountRole): ApiResult<MemberInfo> {
        val api = provider.api()
        return when (val result = apiCall(json) {
            api.updateMemberRole(accountId, memberId, UpdateMemberRoleRequest(role.name))
        }) {
            is ApiResult.Success -> ApiResult.Success(memberInfo(result.value.member))
            is ApiResult.Failure -> result
        }
    }

    suspend fun removeMember(accountId: String, memberId: String): ApiResult<Unit> {
        val api = provider.api()
        return when (val result = apiCall(json) { api.removeMember(accountId, memberId) }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Failure -> result
        }
    }

    suspend fun invitations(accountId: String): ApiResult<List<InvitationInfo>> {
        val api = provider.api()
        return when (val result = apiCall(json) { api.invitations(accountId) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.items.map(::invitationInfo))
            is ApiResult.Failure -> result
        }
    }

    suspend fun invite(accountId: String, email: String, role: AccountRole): ApiResult<InvitationInfo> {
        val api = provider.api()
        return when (val result = apiCall(json) {
            api.createInvitation(accountId, CreateInvitationRequest(email.trim(), role.name))
        }) {
            is ApiResult.Success -> ApiResult.Success(invitationInfo(result.value.invitation))
            is ApiResult.Failure -> result
        }
    }

    suspend fun resendInvitation(accountId: String, invitationId: String): ApiResult<InvitationInfo> {
        val api = provider.api()
        return when (val result = apiCall(json) { api.resendInvitation(accountId, invitationId) }) {
            is ApiResult.Success -> ApiResult.Success(invitationInfo(result.value.invitation))
            is ApiResult.Failure -> result
        }
    }

    suspend fun revokeInvitation(accountId: String, invitationId: String): ApiResult<Unit> {
        val api = provider.api()
        return when (val result = apiCall(json) { api.revokeInvitation(accountId, invitationId) }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Failure -> result
        }
    }

    suspend fun audit(
        accountId: String,
        page: Int = 1,
        limit: Int = 20,
        action: String? = null,
    ): ApiResult<List<AuditEntry>> {
        val api = provider.api()
        return when (val result = apiCall(json) { api.audit(accountId, page, limit, action) }) {
            is ApiResult.Success -> ApiResult.Success(result.value.items.map(::auditEntry))
            is ApiResult.Failure -> result
        }
    }
}