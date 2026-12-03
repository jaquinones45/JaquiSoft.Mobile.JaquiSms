package com.jaquisoft.jaquisms.features.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AuditEntry
import com.jaquisoft.jaquisms.core.auth.SessionInfo
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.AccountRepository
import com.jaquisoft.jaquisms.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SessionsUiState(
    val sessions: List<SessionInfo> = emptyList(),
    val loading: Boolean = true,
    val error: AppErrorCode? = null,
    val revokingId: String? = null,
    val notice: Int? = null,
)

@HiltViewModel
class SecuritySessionsViewModel @Inject constructor(
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SessionsUiState())
    val state: StateFlow<SessionsUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = auth.sessions()) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, sessions = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }

    fun revoke(sessionId: String) {
        viewModelScope.launch {
            _state.update { it.copy(revokingId = sessionId, error = null) }
            when (val result = auth.revokeSession(sessionId)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            revokingId = null,
                            sessions = it.sessions.filterNot { session -> session.id == sessionId },
                            notice = R.string.session_revoked,
                        )
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(revokingId = null, error = result.error.code)
                }
            }
        }
    }

    fun logoutAll() {
        viewModelScope.launch { auth.logoutAll() }
    }
}

data class AuditUiState(
    val entries: List<AuditEntry> = emptyList(),
    val page: Int = 1,
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val error: AppErrorCode? = null,
    val canView: Boolean = false,
    val hasMore: Boolean = true,
)

@HiltViewModel
class AuditViewModel @Inject constructor(
    private val accounts: AccountRepository,
    session: SessionManager,
) : ViewModel() {

    private val accountId: String? = session.activeAccountId()
    private val canView = session.can("audit:view")

    private val _state = MutableStateFlow(AuditUiState(canView = canView))
    val state: StateFlow<AuditUiState> = _state.asStateFlow()

    init {
        if (canView) load()
    }

    fun load() {
        val id = accountId ?: return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = accounts.audit(id, page = 1, limit = PAGE_SIZE)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        loading = false,
                        entries = result.value,
                        page = 1,
                        hasMore = result.value.size == PAGE_SIZE,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }

    fun loadMore() {
        val id = accountId ?: return
        val current = _state.value
        if (!current.hasMore || current.loadingMore) return
        viewModelScope.launch {
            _state.update { it.copy(loadingMore = true, error = null) }
            val nextPage = current.page + 1
            when (val result = accounts.audit(id, page = nextPage, limit = PAGE_SIZE)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        loadingMore = false,
                        entries = it.entries + result.value,
                        page = nextPage,
                        hasMore = result.value.size == PAGE_SIZE,
                    )
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loadingMore = false, error = result.error.code)
                }
            }
        }
    }

    private companion object {
        const val PAGE_SIZE = 20
    }
}