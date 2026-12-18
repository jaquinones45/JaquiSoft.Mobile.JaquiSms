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
import androidx.compose.runtime.LaunchedEffect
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
import com.jaquisoft.jaquisms.core.designsystem.ConfirmDialog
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
import com.jaquisoft.jaquisms.domain.model.ConnectRequestInfo
import com.jaquisoft.jaquisms.domain.model.ConnectRequestStatus
import com.jaquisoft.jaquisms.features.auth.message
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConnectPendingUiState(
    val loading: Boolean = true,
    val error: AppErrorCode? = null,
    val request: ConnectRequestInfo? = null,
    val cancelling: Boolean = false,
    val cancelError: AppErrorCode? = null,
    val finishedRequestId: String? = null,
)

@HiltViewModel
class ConnectPendingViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ConnectRepository,
    private val flowStore: ConnectFlowStore,
) : ViewModel() {

    private val requestId: String = checkNotNull(savedStateHandle["requestId"])
    private val _state = MutableStateFlow(ConnectPendingUiState())
    val state: StateFlow<ConnectPendingUiState> = _state.asStateFlow()

    private var pollJob: Job? = null

    /** Starts polling every ~3s while the screen is resumed. */
    fun start() {
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (isActive) {
                val keepPolling = pollOnce()
                if (!keepPolling) break
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
    }

    fun retry() {
        _state.update { it.copy(loading = true, error = null) }
        start()
    }

    private suspend fun pollOnce(): Boolean {
        if (_state.value.finishedRequestId != null) return false
        return when (val result = repository.getRequest(requestId)) {
            is ApiResult.Success -> {
                val request = result.value
                flowStore.clear()
                _state.update { it.copy(loading = false, error = null, request = request) }
                if (request.status.isConnected || request.status.isFailed) {
                    _state.update { it.copy(finishedRequestId = request.requestId) }
                    false
                } else {
                    true
                }
            }

            is ApiResult.Failure -> {
                if (_state.value.request == null) {
                    _state.update { it.copy(loading = false, error = result.error.code) }
                    false
                } else {
                    // Transient failures keep the last known state and keep polling.
                    true
                }
            }
        }
    }

    fun cancelRequest() {
        if (_state.value.cancelling) return
        viewModelScope.launch {
            _state.update { it.copy(cancelling = true, cancelError = null) }
            when (val result = repository.cancelRequest(requestId)) {
                is ApiResult.Success -> {
                    pollJob?.cancel()
                    pollJob = null
                    _state.update {
                        it.copy(
                            cancelling = false,
                            request = result.value,
                            finishedRequestId = result.value.requestId,
                        )
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(cancelling = false, cancelError = result.error.code)
                }
            }
        }
    }

    fun consumeFinished() = _state.update { it.copy(finishedRequestId = null) }

    private companion object {
        const val POLL_INTERVAL_MS = 3000L
    }
}

@Composable
fun ConnectPendingScreen(
    onGoHome: () -> Unit,
    onFinished: (String) -> Unit,
    viewModel: ConnectPendingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showCancelDialog by remember { mutableStateOf(false) }

    LifecycleResumeEffect(viewModel) {
        viewModel.start()
        onPauseOrDispose { viewModel.stop() }
    }

    LaunchedEffect(state.finishedRequestId) {
        val requestId = state.finishedRequestId
        if (requestId != null) {
            viewModel.consumeFinished()
            onFinished(requestId)
        }
    }

    DetailScaffold(
        title = stringResource(R.string.connect_pending_title),
        onBack = onGoHome,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            when {
                state.loading && state.request == null -> LoadingState(
                    label = stringResource(R.string.connect_authorize_loading),
                )

                state.request == null -> {
                    Text(
                        text = state.error?.message() ?: stringResource(R.string.connect_pending_not_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    PrimaryActionButton(
                        text = stringResource(R.string.common_retry),
                        onClick = viewModel::retry,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    SecondaryActionButton(
                        text = stringResource(R.string.connect_pending_go_home),
                        onClick = onGoHome,
                    )
                }

                else -> state.request?.let { request ->
                    PendingContent(
                        request = request,
                        cancelling = state.cancelling,
                        cancelError = state.cancelError,
                        onCancel = { showCancelDialog = true },
                    )
                    Spacer(Modifier.height(Spacing.md))
                    SecondaryActionButton(
                        text = stringResource(R.string.connect_pending_go_home),
                        onClick = onGoHome,
                    )
                }
            }
        }
    }

    if (showCancelDialog) {
        ConfirmDialog(
            title = stringResource(R.string.connect_pending_cancel_confirm_title),
            body = stringResource(R.string.connect_pending_cancel_confirm_body),
            confirmLabel = stringResource(R.string.connect_pending_cancel),
            dismissLabel = stringResource(R.string.connect_pending_cancel_keep),
            destructive = true,
            onConfirm = {
                showCancelDialog = false
                viewModel.cancelRequest()
            },
            onDismiss = { showCancelDialog = false },
        )
    }
}

@Composable
private fun PendingContent(
    request: ConnectRequestInfo,
    cancelling: Boolean,
    cancelError: AppErrorCode?,
    onCancel: () -> Unit,
) {
    SectionCard {
        ConnectAppHeader(application = request.application)
        Spacer(Modifier.height(Spacing.sm))
        StatusRow(
            label = stringResource(R.string.connect_pending_status_label),
            value = request.status.label(),
            tone = request.status.tone(),
        )
        InfoRow(
            label = stringResource(R.string.connect_pending_device_label),
            value = request.device?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.common_unknown),
        )
        request.sim?.let { sim ->
            InfoRow(
                label = stringResource(R.string.connect_pending_sim_label),
                value = sim.name.takeIf { it.isNotBlank() } ?: stringResource(R.string.common_unknown),
            )
        }
        request.approvalExpiresAt?.let { expires ->
            InfoRow(
                label = stringResource(R.string.connect_pending_expires),
                value = TimeFormat.isoDateTime(expires),
            )
        }
    }
    Spacer(Modifier.height(Spacing.md))

    SectionCard {
        Text(
            text = stringResource(R.string.connect_pending_body),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(Spacing.sm))
        Text(
            text = stringResource(R.string.connect_pending_refresh_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        cancelError?.let { error ->
            Spacer(Modifier.height(Spacing.md))
            InlineError(text = error.message())
        }
        if (request.status == ConnectRequestStatus.PENDING_APPROVAL) {
            Spacer(Modifier.height(Spacing.md))
            SecondaryActionButton(
                text = stringResource(R.string.connect_pending_cancel),
                onClick = onCancel,
                enabled = !cancelling,
            )
        }
    }
}
