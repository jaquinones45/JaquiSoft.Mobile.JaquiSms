package com.jaquisoft.jaquisms.features.connect

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.designsystem.ConfirmDialog
import com.jaquisoft.jaquisms.core.designsystem.DangerActionButton
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.InlineError
import com.jaquisoft.jaquisms.core.designsystem.LoadingState
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SecondaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusRow
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.data.repository.ConnectRepository
import com.jaquisoft.jaquisms.domain.model.ConnectConnectionInfo
import com.jaquisoft.jaquisms.domain.model.ConnectConnectionStatus
import com.jaquisoft.jaquisms.features.auth.message
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ConnectActionNotice { PAUSED, RESUMED, REVOKED }

data class ConnectConnectionDetailUiState(
    val loading: Boolean = true,
    val error: AppErrorCode? = null,
    val connection: ConnectConnectionInfo? = null,
    val canManage: Boolean = false,
    val busy: Boolean = false,
    val actionError: AppErrorCode? = null,
    val notice: ConnectActionNotice? = null,
)

@HiltViewModel
class ConnectConnectionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ConnectRepository,
    session: SessionManager,
) : ViewModel() {

    private val connectionId: String = checkNotNull(savedStateHandle["connectionId"])
    private val _state = MutableStateFlow(ConnectConnectionDetailUiState())
    val state: StateFlow<ConnectConnectionDetailUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            session.state.collect { auth ->
                val allowed = auth is AuthState.Authenticated &&
                    auth.activeAccount.role.permissions().contains(CONNECT_PERMISSION)
                _state.update { current ->
                    current.copy(
                        canManage = allowed,
                        loading = if (!allowed) false else current.loading,
                    )
                }
            }
        }
    }

    fun refresh() {
        if (loadJob?.isActive == true) return
        if (!_state.value.canManage) {
            _state.update { it.copy(loading = false) }
            return
        }
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = repository.getConnection(connectionId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, error = null, connection = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }

    fun pause() = runAction(ConnectActionNotice.PAUSED) { repository.pause(connectionId) }

    fun resume() = runAction(ConnectActionNotice.RESUMED) { repository.resume(connectionId) }

    fun revoke() = runAction(ConnectActionNotice.REVOKED) { repository.revoke(connectionId) }

    private fun runAction(
        notice: ConnectActionNotice,
        call: suspend () -> ApiResult<ConnectConnectionInfo>,
    ) {
        if (_state.value.busy || !_state.value.canManage) return
        val connection = _state.value.connection ?: return
        val allowed = when (notice) {
            ConnectActionNotice.PAUSED -> connection.status.canPause
            ConnectActionNotice.RESUMED -> connection.status.canResume
            ConnectActionNotice.REVOKED -> connection.status.canRevoke
        }
        if (!allowed) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, actionError = null, notice = null) }
            when (val result = call()) {
                is ApiResult.Success -> _state.update {
                    it.copy(busy = false, connection = result.value, notice = notice)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, actionError = result.error.code)
                }
            }
        }
    }

    fun dismissNotice() = _state.update { it.copy(notice = null) }
}

@Composable
fun ConnectConnectionDetailScreen(
    onBack: () -> Unit,
    viewModel: ConnectConnectionDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showRevokeDialog by remember { mutableStateOf(false) }

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    DetailScaffold(
        title = stringResource(R.string.connect_detail_title),
        onBack = {
            viewModel.dismissNotice()
            onBack()
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            when {
                !state.canManage -> {
                    Text(
                        text = stringResource(R.string.connect_detail_readonly),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                state.loading && state.connection == null -> LoadingState(
                    label = stringResource(R.string.connect_connections_loading),
                )

                state.connection == null -> {
                    InlineError(
                        text = state.error?.message()
                            ?: stringResource(R.string.error_connect_connection_not_found),
                        retryLabel = stringResource(R.string.common_retry),
                        onRetry = viewModel::refresh,
                    )
                }

                else -> state.connection?.let { connection ->
                    DetailContent(
                        connection = connection,
                        busy = state.busy,
                        actionError = state.actionError,
                        notice = state.notice,
                        onPause = viewModel::pause,
                        onResume = viewModel::resume,
                        onRevoke = { showRevokeDialog = true },
                    )
                }
            }
        }
    }

    if (showRevokeDialog) {
        ConfirmDialog(
            title = stringResource(R.string.connect_detail_revoke_title),
            body = stringResource(R.string.connect_detail_revoke_body),
            confirmLabel = stringResource(R.string.connect_detail_revoke_confirm),
            dismissLabel = stringResource(R.string.common_cancel),
            destructive = true,
            onConfirm = {
                showRevokeDialog = false
                viewModel.revoke()
            },
            onDismiss = { showRevokeDialog = false },
        )
    }
}

@Composable
private fun DetailContent(
    connection: ConnectConnectionInfo,
    busy: Boolean,
    actionError: AppErrorCode?,
    notice: ConnectActionNotice?,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRevoke: () -> Unit,
) {
    SectionCard {
        ConnectAppHeader(application = connection.application, status = connection.status)
        Spacer(Modifier.height(Spacing.sm))
        InfoRow(
            label = stringResource(R.string.connect_detail_app_label),
            value = connectApplicationName(connection.application),
        )
        InfoRow(
            label = stringResource(R.string.connect_detail_device_label),
            value = connectDeviceName(connection.device),
        )
        InfoRow(
            label = stringResource(R.string.connect_detail_sim_label),
            value = connectSimName(connection.sim),
        )
        StatusRow(
            label = stringResource(R.string.connect_detail_status_label),
            value = connection.status.label(),
            tone = connection.status.tone(),
        )
        connection.connectedAt?.let { value ->
            InfoRow(
                label = stringResource(R.string.connect_detail_connected_at),
                value = TimeFormat.isoDateTime(value),
            )
        }
        connection.lastVerifiedAt?.let { value ->
            InfoRow(
                label = stringResource(R.string.connect_detail_last_verified),
                value = TimeFormat.isoDateTime(value),
            )
        }
        connection.pausedAt?.let { value ->
            InfoRow(
                label = stringResource(R.string.connect_detail_paused_at),
                value = TimeFormat.isoDateTime(value),
            )
        }
        connection.suspendedAt?.let { value ->
            InfoRow(
                label = stringResource(R.string.connect_detail_suspended_at),
                value = TimeFormat.isoDateTime(value),
            )
        }
        connection.revokedAt?.let { value ->
            InfoRow(
                label = stringResource(R.string.connect_detail_revoked_at),
                value = TimeFormat.isoDateTime(value),
            )
        }
        connection.suspensionReason?.takeIf { it.isNotBlank() }?.let { reason ->
            InfoRow(
                label = stringResource(R.string.connect_detail_suspension_reason),
                value = reason,
            )
        }
        connection.lastError?.takeIf { it.isNotBlank() }?.let { lastError ->
            InfoRow(
                label = stringResource(R.string.connect_detail_last_error),
                value = lastError,
            )
        }
    }
    Spacer(Modifier.height(Spacing.md))

    SectionCard(title = stringResource(R.string.connect_detail_managed_by)) {
        Text(
            text = stringResource(R.string.connect_detail_managed_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(Spacing.md))

    notice?.let { current ->
        val noticeText = when (current) {
            ConnectActionNotice.PAUSED -> stringResource(R.string.connect_detail_paused_notice)
            ConnectActionNotice.RESUMED -> stringResource(R.string.connect_detail_resumed_notice)
            ConnectActionNotice.REVOKED -> stringResource(R.string.connect_detail_revoked_notice)
        }
        Text(
            text = noticeText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(Spacing.md))
    }

    SectionCard(title = stringResource(R.string.connect_detail_actions_title)) {
        when {
            connection.status == ConnectConnectionStatus.SUSPENDED -> {
                Text(
                    text = stringResource(R.string.connect_detail_suspended_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            connection.status == ConnectConnectionStatus.REVOKED -> {
                Text(
                    text = stringResource(R.string.connect_detail_revoked_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (connection.status == ConnectConnectionStatus.PAUSED) {
            Text(
                text = stringResource(R.string.connect_detail_pause_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        actionError?.let { error ->
            Spacer(Modifier.height(Spacing.sm))
            InlineError(text = error.message())
        }

        if (connection.status.canPause) {
            Spacer(Modifier.height(Spacing.sm))
            PrimaryActionButton(
                text = stringResource(R.string.connect_detail_pause),
                onClick = onPause,
                enabled = !busy,
            )
        }
        if (connection.status.canResume) {
            Spacer(Modifier.height(Spacing.sm))
            PrimaryActionButton(
                text = stringResource(R.string.connect_detail_resume),
                onClick = onResume,
                enabled = !busy,
            )
        }
        if (connection.status.canRevoke) {
            Spacer(Modifier.height(Spacing.sm))
            DangerActionButton(
                text = stringResource(R.string.connect_detail_revoke),
                onClick = onRevoke,
                enabled = !busy,
            )
        }
        if (!connection.status.canPause &&
            !connection.status.canResume &&
            !connection.status.canRevoke &&
            connection.status != ConnectConnectionStatus.SUSPENDED &&
            connection.status != ConnectConnectionStatus.REVOKED
        ) {
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = stringResource(R.string.connect_pending_refresh_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
