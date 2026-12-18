package com.jaquisoft.jaquisms.features.connect

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.EmptyState
import com.jaquisoft.jaquisms.core.designsystem.InlineError
import com.jaquisoft.jaquisms.core.designsystem.LoadingState
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.ConnectRepository
import com.jaquisoft.jaquisms.domain.model.ConnectConnectionInfo
import com.jaquisoft.jaquisms.features.auth.message
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConnectConnectionsUiState(
    val loading: Boolean = true,
    val error: AppErrorCode? = null,
    val connections: List<ConnectConnectionInfo> = emptyList(),
    val canManage: Boolean = false,
)

@HiltViewModel
class ConnectConnectionsViewModel @Inject constructor(
    private val repository: ConnectRepository,
    session: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(ConnectConnectionsUiState())
    val state: StateFlow<ConnectConnectionsUiState> = _state.asStateFlow()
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
            when (val result = repository.listConnections()) {
                is ApiResult.Success -> _state.update {
                    it.copy(loading = false, error = null, connections = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }
}

@Composable
fun ConnectConnectionsScreen(
    onBack: () -> Unit,
    onOpenConnection: (String) -> Unit,
    onLinkApplication: () -> Unit,
    viewModel: ConnectConnectionsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    DetailScaffold(
        title = stringResource(R.string.connect_connections_title),
        onBack = onBack,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            Text(
                text = stringResource(R.string.connect_connections_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.lg))

            when {
                !state.canManage -> EmptyState(
                    icon = Icons.Default.Link,
                    title = stringResource(R.string.connect_connections_forbidden_title),
                    body = stringResource(R.string.connect_connections_forbidden_body),
                )

                state.loading && state.connections.isEmpty() -> LoadingState(
                    label = stringResource(R.string.connect_connections_loading),
                )

                state.error != null && state.connections.isEmpty() -> InlineError(
                    text = state.error?.message().orEmpty(),
                    retryLabel = stringResource(R.string.common_retry),
                    onRetry = viewModel::refresh,
                )

                state.connections.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Default.Link,
                        title = stringResource(R.string.connect_connections_empty_title),
                        body = stringResource(R.string.connect_connections_empty_body),
                    )
                    PrimaryActionButton(
                        text = stringResource(R.string.connect_connections_link_cta),
                        onClick = onLinkApplication,
                    )
                }

                else -> {
                    state.error?.let { error ->
                        InlineError(
                            text = error.message(),
                            retryLabel = stringResource(R.string.common_retry),
                            onRetry = viewModel::refresh,
                        )
                        Spacer(Modifier.height(Spacing.md))
                    }
                    state.connections.forEach { connection ->
                        ConnectionCard(
                            connection = connection,
                            onClick = { onOpenConnection(connection.id) },
                        )
                        Spacer(Modifier.height(Spacing.md))
                    }
                    PrimaryActionButton(
                        text = stringResource(R.string.connect_connections_link_cta),
                        onClick = onLinkApplication,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectionCard(
    connection: ConnectConnectionInfo,
    onClick: () -> Unit,
) {
    SectionCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                ConnectAppHeader(
                    application = connection.application,
                    status = connection.status,
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = connectionSummary(connection),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.connect_detail_managed_by),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(Spacing.lg),
            )
        }
    }
}

@Composable
private fun connectionSummary(connection: ConnectConnectionInfo): String {
    val device = connection.device?.name?.takeIf { it.isNotBlank() }
    val sim = connection.sim?.name?.takeIf { it.isNotBlank() }
    return listOfNotNull(device, sim).joinToString(" · ").ifBlank {
        stringResource(R.string.common_unknown)
    }
}
