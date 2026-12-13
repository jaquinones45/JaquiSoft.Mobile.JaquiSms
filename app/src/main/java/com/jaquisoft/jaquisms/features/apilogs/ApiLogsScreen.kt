package com.jaquisoft.jaquisms.features.apilogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.EmptyState
import com.jaquisoft.jaquisms.core.designsystem.LoadingState
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.domain.model.ApiRequestLog
import com.jaquisoft.jaquisms.features.auth.message

@Composable
fun ApiLogsScreen(
    onBack: () -> Unit,
    viewModel: ApiLogsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    DetailScaffold(
        title = stringResource(R.string.apilogs_title),
        onBack = onBack,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.loading) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.apilogs_refresh))
            }
        },
    ) { padding ->
        when (state.enabled) {
            null -> LoadingState(
                label = stringResource(R.string.apilogs_loading),
                modifier = Modifier.padding(padding),
            )

            false -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(Spacing.lg),
            ) {
                Text(
                    text = stringResource(R.string.apilogs_disabled),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            true -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .testTag("api_logs_list"),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        EnvironmentChip(
                            label = stringResource(R.string.apilogs_env_all),
                            selected = state.environment == null,
                            onClick = { viewModel.setEnvironment(null) },
                        )
                        EnvironmentChip(
                            label = stringResource(R.string.apilogs_env_test),
                            selected = state.environment == "TEST",
                            onClick = { viewModel.setEnvironment("TEST") },
                        )
                        EnvironmentChip(
                            label = stringResource(R.string.apilogs_env_live),
                            selected = state.environment == "LIVE",
                            onClick = { viewModel.setEnvironment("LIVE") },
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = state.pathQuery,
                        onValueChange = viewModel::setPathQuery,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.apilogs_filter_path)) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { viewModel.search() }),
                        trailingIcon = {
                            IconButton(onClick = viewModel::search) {
                                Icon(
                                    Icons.Filled.Search,
                                    contentDescription = stringResource(R.string.apilogs_search),
                                )
                            }
                        },
                    )
                }
                item {
                    Text(
                        text = stringResource(R.string.apilogs_total, state.total),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.error?.let { error ->
                    item {
                        Column {
                            Text(
                                text = error.message(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                            TextButton(onClick = viewModel::refresh) {
                                Text(stringResource(R.string.common_retry))
                            }
                        }
                    }
                }
                if (state.loading) {
                    item { LoadingState(label = stringResource(R.string.apilogs_loading)) }
                } else if (state.items.isEmpty() && state.error == null) {
                    item {
                        EmptyState(
                            icon = Icons.Filled.Search,
                            title = stringResource(R.string.apilogs_empty),
                            body = stringResource(R.string.apilogs_empty_body),
                        )
                    }
                }
                items(state.items, key = { it.id }) { log -> ApiLogRow(log) }
                if (state.canLoadMore) {
                    item {
                        TextButton(
                            onClick = viewModel::loadMore,
                            enabled = !state.loadingMore,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                stringResource(
                                    if (state.loadingMore) R.string.apilogs_loading
                                    else R.string.apilogs_load_more,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EnvironmentChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@Composable
private fun ApiLogRow(log: ApiRequestLog) {
    val statusColor = if (log.statusCode >= 400) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = log.method,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = log.statusCode.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = statusColor,
                )
            }
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = log.path,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = buildString {
                    append(log.environment ?: "")
                    append(" · ")
                    append(log.durationMs)
                    append(" ms")
                    append(" · ")
                    append(TimeFormat.isoDateTime(log.createdAt))
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            log.errorCode?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = stringResource(R.string.apilogs_request_id, log.requestId),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}
