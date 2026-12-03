package com.jaquisoft.jaquisms.features.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AccountDetails
import com.jaquisoft.jaquisms.core.auth.AccountRole
import com.jaquisoft.jaquisms.core.auth.InvitationInfo
import com.jaquisoft.jaquisms.core.auth.MemberInfo
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AccountSettingsUiState(
    val details: AccountDetails? = null,
    val name: String = "",
    val defaultCountry: String = "CO",
    val timezone: String = "America/Bogota",
    val locale: String = "es-CO",
    val loading: Boolean = true,
    val saving: Boolean = false,
    val error: AppErrorCode? = null,
    val saved: Boolean = false,
)

@HiltViewModel
class AccountSettingsViewModel @Inject constructor(
    private val accounts: AccountRepository,
    private val session: SessionManager,
) : ViewModel() {

    private val accountId: String? = session.activeAccountId()

    private val _state = MutableStateFlow(AccountSettingsUiState())
    val state: StateFlow<AccountSettingsUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        val id = accountId ?: return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = accounts.details(id)) {
                is ApiResult.Success -> {
                    val details = result.value
                    _state.update {
                        it.copy(
                            loading = false,
                            details = details,
                            name = details.name,
                            defaultCountry = details.settings.defaultCountry,
                            timezone = details.settings.timezone,
                            locale = details.settings.locale,
                        )
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }

    fun onNameChange(value: String) = _state.update { it.copy(name = value, saved = false) }
    fun onCountryChange(value: String) = _state.update { it.copy(defaultCountry = value, saved = false) }
    fun onTimezoneChange(value: String) = _state.update { it.copy(timezone = value, saved = false) }
    fun onLocaleChange(value: String) = _state.update { it.copy(locale = value, saved = false) }

    fun save() {
        val id = accountId ?: return
        val current = _state.value
        if (current.name.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true, error = null) }
            val result = accounts.update(
                accountId = id,
                name = current.name,
                defaultCountry = current.defaultCountry.trim().uppercase(),
                timezone = current.timezone.trim(),
                locale = current.locale.trim(),
            )
            when (result) {
                is ApiResult.Success -> {
                    session.applyAccountName(id, result.value.name)
                    _state.update { it.copy(saving = false, details = result.value, saved = true) }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(saving = false, error = result.error.code)
                }
            }
        }
    }
}

data class MembersUiState(
    val members: List<MemberInfo> = emptyList(),
    val loading: Boolean = true,
    val error: AppErrorCode? = null,
    val inviteEmail: String = "",
    val inviteRole: AccountRole = AccountRole.OPERATOR,
    val inviting: Boolean = false,
    val inviteError: AppErrorCode? = null,
    val notice: Int? = null,
    val actionError: AppErrorCode? = null,
    val canManage: Boolean = false,
)

@HiltViewModel
class MembersViewModel @Inject constructor(
    private val accounts: AccountRepository,
    private val session: SessionManager,
) : ViewModel() {

    private val accountId: String? = session.activeAccountId()

    private val _state = MutableStateFlow(
        MembersUiState(canManage = session.can("members:manage")),
    )
    val state: StateFlow<MembersUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        val id = accountId ?: return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = accounts.members(id)) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, members = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }

    fun onInviteEmailChange(value: String) =
        _state.update { it.copy(inviteEmail = value, inviteError = null, notice = null) }

    fun onRoleChange(role: AccountRole) = _state.update { it.copy(inviteRole = role) }

    fun invite() {
        val id = accountId ?: return
        val current = _state.value
        if (current.inviteEmail.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(inviting = true, inviteError = null, notice = null) }
            when (val result = accounts.invite(id, current.inviteEmail, current.inviteRole)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            inviting = false,
                            inviteEmail = "",
                            notice = R.string.members_invitation_sent,
                        )
                    }
                    load()
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(inviting = false, inviteError = result.error.code)
                }
            }
        }
    }

    fun updateRole(memberId: String, role: AccountRole) {
        val id = accountId ?: return
        viewModelScope.launch {
            when (val result = accounts.updateMemberRole(id, memberId, role)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            members = it.members.map { member ->
                                if (member.id == memberId) result.value else member
                            },
                            notice = R.string.members_role_updated,
                        )
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(actionError = result.error.code)
                }
            }
        }
    }

    fun remove(memberId: String) {
        val id = accountId ?: return
        viewModelScope.launch {
            when (val result = accounts.removeMember(id, memberId)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            members = it.members.filterNot { member -> member.id == memberId },
                            notice = R.string.members_removed,
                        )
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(actionError = result.error.code)
                }
            }
        }
    }

    fun clearNotice() = _state.update { it.copy(notice = null) }
}

data class InvitationsUiState(
    val invitations: List<InvitationInfo> = emptyList(),
    val loading: Boolean = true,
    val error: AppErrorCode? = null,
    val email: String = "",
    val role: AccountRole = AccountRole.OPERATOR,
    val sending: Boolean = false,
    val sendError: AppErrorCode? = null,
    val notice: Int? = null,
    val actionError: AppErrorCode? = null,
    val canManage: Boolean = false,
)

@HiltViewModel
class InvitationsViewModel @Inject constructor(
    private val accounts: AccountRepository,
    private val session: SessionManager,
) : ViewModel() {

    private val accountId: String? = session.activeAccountId()

    private val _state = MutableStateFlow(
        InvitationsUiState(canManage = session.can("members:manage")),
    )
    val state: StateFlow<InvitationsUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        val id = accountId ?: return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = accounts.invitations(id)) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, invitations = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }

    fun onEmailChange(value: String) =
        _state.update { it.copy(email = value, sendError = null, notice = null) }

    fun onRoleChange(role: AccountRole) = _state.update { it.copy(role = role) }

    fun send() {
        val id = accountId ?: return
        val current = _state.value
        if (current.email.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(sending = true, sendError = null, notice = null) }
            when (val result = accounts.invite(id, current.email, current.role)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            sending = false,
                            email = "",
                            notice = R.string.members_invitation_sent,
                        )
                    }
                    load()
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(sending = false, sendError = result.error.code)
                }
            }
        }
    }

    fun resend(invitationId: String) {
        val id = accountId ?: return
        viewModelScope.launch {
            when (val result = accounts.resendInvitation(id, invitationId)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(notice = R.string.invitations_resent) }
                    load()
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(actionError = result.error.code)
                }
            }
        }
    }

    fun revoke(invitationId: String) {
        val id = accountId ?: return
        viewModelScope.launch {
            when (val result = accounts.revokeInvitation(id, invitationId)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            invitations = it.invitations.filterNot { inv -> inv.id == invitationId },
                            notice = R.string.invitations_revoked,
                        )
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(actionError = result.error.code)
                }
            }
        }
    }

    fun clearNotice() = _state.update { it.copy(notice = null) }
}