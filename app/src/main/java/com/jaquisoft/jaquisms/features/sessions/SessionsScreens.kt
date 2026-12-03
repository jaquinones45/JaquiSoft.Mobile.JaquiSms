package com.jaquisoft.jaquisms.features.sessions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.features.auth.FormError

@Composable
fun SecuritySessionsScreen(
    onBack: () -> Unit,
    onOpenAudit: () -> Unit,
    onOpenAccessMethods: () -> Unit,
    viewModel: SecuritySessionsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmLogoutAll by remember { mutableStateOf(false) }

    if (confirmLogoutAll) {
        AlertDialog(
            onDismissRequest = { confirmLogoutAll = false },
            title = { Text(stringResource(R.string.sessions_logout_all_title)) },
            text = { Text(stringResource(R.string.sessions_logout_all_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLogoutAll = false
                        viewModel.logoutAll()
                    },
                ) {
                    Text(stringResource(R.string.auth_logout_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogoutAll = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    DetailScaffold(title = stringResource(R.string.security_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            Text(
                text = stringResource(R.string.sessions_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(Spacing.sm))

            if (state.loading) {
                CircularProgressIndicator()
            } else {
                FormError(state.error)
                state.notice?.let {
                    Text(
                        text = stringResource(it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(Spacing.sm))
                }
                if (state.sessions.isEmpty()) {
                    Text(
                        text = stringResource(R.string.sessions_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.sessions.forEach { session ->
                    SectionCard(modifier = Modifier.padding(vertical = Spacing.xs)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = session.deviceName ?: session.platform ?: session.id,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${stringResource(R.string.sessions_created)}: " +
                                        TimeFormat.isoDateTime(session.createdAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${stringResource(R.string.sessions_last_activity)}: " +
                                        TimeFormat.isoDateTime(session.lastActivityAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (session.current) {
                                StatusChip(
                                    text = stringResource(R.string.sessions_current),
                                    tone = StatusTone.SUCCESS,
                                )
                            }
                        }
                        if (!session.current) {
                            TextButton(
                                onClick = { viewModel.revoke(session.id) },
                                enabled = state.revokingId == null,
                            ) {
                                Text(stringResource(R.string.sessions_revoke))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(Spacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedButton(
                    onClick = { viewModel.load() },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.common_refresh))
                }
                OutlinedButton(
                    onClick = onOpenAudit,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.security_open_audit))
                }
            }
            Spacer(Modifier.height(Spacing.sm))
            OutlinedButton(
                onClick = onOpenAccessMethods,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.security_open_access_methods))
            }
            Spacer(Modifier.height(Spacing.sm))
            OutlinedButton(
                onClick = { confirmLogoutAll = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.auth_logout_all))
            }
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

@Composable
fun AuditScreen(
    onBack: () -> Unit,
    viewModel: AuditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    DetailScaffold(title = stringResource(R.string.audit_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            if (!state.canView) {
                Text(
                    text = stringResource(R.string.audit_denied),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                return@Column
            }
            if (state.loading) {
                CircularProgressIndicator()
                return@Column
            }
            FormError(state.error)
            if (state.entries.isEmpty()) {
                Text(
                    text = stringResource(R.string.audit_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.entries.forEach { entry ->
                SectionCard(modifier = Modifier.padding(vertical = Spacing.xs)) {
                    Text(
                        text = entry.action,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (entry.resourceType != null) {
                        Text(
                            text = "${stringResource(R.string.audit_resource)}: " +
                                entry.resourceType,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (entry.actorUserId != null) {
                        Text(
                            text = "${stringResource(R.string.audit_actor)}: ${entry.actorUserId}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = TimeFormat.isoDateTime(entry.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (state.hasMore) {
                Spacer(Modifier.height(Spacing.md))
                OutlinedButton(
                    onClick = viewModel::loadMore,
                    enabled = !state.loadingMore,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.audit_load_more))
                }
            }
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}