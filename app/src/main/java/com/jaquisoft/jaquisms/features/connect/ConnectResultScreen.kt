package com.jaquisoft.jaquisms.features.connect

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.LoadingState
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SecondaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusRow
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.ConnectRepository
import com.jaquisoft.jaquisms.domain.model.ConnectConnectionInfo
import com.jaquisoft.jaquisms.domain.model.ConnectRequestInfo
import com.jaquisoft.jaquisms.domain.model.ConnectRequestStatus
import com.jaquisoft.jaquisms.features.auth.message
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConnectResultUiState(
    val loading: Boolean = true,
    val error: AppErrorCode? = null,
    val request: ConnectRequestInfo? = null,
    val connection: ConnectConnectionInfo? = null,
)

@HiltViewModel
class ConnectResultViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ConnectRepository,
    private val flowStore: ConnectFlowStore,
) : ViewModel() {

    private val requestId: String = checkNotNull(savedStateHandle["requestId"])
    private val _state = MutableStateFlow(ConnectResultUiState())
    val state: StateFlow<ConnectResultUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = repository.getRequest(requestId)) {
                is ApiResult.Success -> {
                    val request = result.value
                    flowStore.clear()
                    _state.update { it.copy(loading = false, request = request) }
                    val connectionId = request.connectionId
                    if (request.status.isConnected && !connectionId.isNullOrBlank()) {
                        when (val connection = repository.getConnection(connectionId)) {
                            is ApiResult.Success -> _state.update {
                                it.copy(connection = connection.value)
                            }

                            is ApiResult.Failure -> Unit
                        }
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }
}

@Composable
fun ConnectResultScreen(
    onGoHome: () -> Unit,
    onRetry: () -> Unit,
    onOpenConnection: (String) -> Unit,
    viewModel: ConnectResultViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    DetailScaffold(
        title = stringResource(R.string.connect_result_title),
        onBack = onGoHome,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                state.loading && state.request == null -> LoadingState(
                    label = stringResource(R.string.connect_result_loading),
                )

                state.request == null -> {
                    Text(
                        text = state.error?.message() ?: stringResource(R.string.connect_pending_not_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    PrimaryActionButton(
                        text = stringResource(R.string.common_retry),
                        onClick = viewModel::load,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    SecondaryActionButton(
                        text = stringResource(R.string.connect_result_go_home),
                        onClick = onGoHome,
                    )
                }

                else -> state.request?.let { request ->
                    if (request.status == ConnectRequestStatus.CONNECTED) {
                        SuccessContent(
                            request = request,
                            connection = state.connection,
                            onOpenConnection = onOpenConnection,
                            onGoHome = onGoHome,
                        )
                    } else {
                        FailureContent(
                            request = request,
                            onRetry = onRetry,
                            onGoHome = onGoHome,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SuccessContent(
    request: ConnectRequestInfo,
    connection: ConnectConnectionInfo?,
    onOpenConnection: (String) -> Unit,
    onGoHome: () -> Unit,
) {
    Icon(
        imageVector = Icons.Default.CheckCircle,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(Spacing.xxl + Spacing.lg),
    )
    Spacer(Modifier.height(Spacing.md))
    Text(
        text = stringResource(R.string.connect_result_success_title),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(Spacing.sm))
    Text(
        text = stringResource(R.string.connect_result_success_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(Spacing.lg))

    connection?.let { linked ->
        SectionCard {
            ConnectAppHeader(application = linked.application, status = linked.status)
            Spacer(Modifier.height(Spacing.xs))
            if (linked.device != null) {
                InfoRow(
                    label = stringResource(R.string.connect_detail_device_label),
                    value = connectDeviceName(linked.device),
                )
            }
            linked.sim?.let { sim ->
                InfoRow(
                    label = stringResource(R.string.connect_detail_sim_label),
                    value = sim.name.takeIf { it.isNotBlank() } ?: stringResource(R.string.connect_authorize_no_sim),
                )
            }
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = stringResource(R.string.connect_detail_managed_by),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Spacing.lg))
    }

    val connectionId = request.connectionId ?: connection?.id
    PrimaryActionButton(
        text = stringResource(R.string.connect_result_view_connection),
        enabled = !connectionId.isNullOrBlank(),
        onClick = { connectionId?.let(onOpenConnection) },
    )
    Spacer(Modifier.height(Spacing.md))
    SecondaryActionButton(
        text = stringResource(R.string.connect_result_go_home),
        onClick = onGoHome,
    )
}

@Composable
private fun FailureContent(
    request: ConnectRequestInfo,
    onRetry: () -> Unit,
    onGoHome: () -> Unit,
) {
    Icon(
        imageVector = Icons.Default.ErrorOutline,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier.size(Spacing.xxl + Spacing.lg),
    )
    Spacer(Modifier.height(Spacing.md))
    Text(
        text = stringResource(R.string.connect_result_failure_title),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(Spacing.sm))
    Text(
        text = connectFailureBody(request.status),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(Spacing.md))
    StatusRow(
        label = stringResource(R.string.connect_pending_status_label),
        value = request.status.label(),
        tone = request.status.tone(),
    )
    Spacer(Modifier.height(Spacing.lg))
    PrimaryActionButton(
        text = stringResource(R.string.connect_result_retry),
        onClick = onRetry,
    )
    Spacer(Modifier.height(Spacing.md))
    SecondaryActionButton(
        text = stringResource(R.string.connect_result_go_home),
        onClick = onGoHome,
    )
}

@Composable
private fun connectFailureBody(status: ConnectRequestStatus): String = when (status) {
    ConnectRequestStatus.CANCELLED -> stringResource(R.string.connect_result_body_cancelled)
    ConnectRequestStatus.REJECTED -> stringResource(R.string.connect_result_body_rejected)
    ConnectRequestStatus.EXPIRED -> stringResource(R.string.connect_result_body_expired)
    ConnectRequestStatus.FAILED -> stringResource(R.string.connect_result_body_failed)
    else -> stringResource(R.string.connect_result_body_failed)
}
