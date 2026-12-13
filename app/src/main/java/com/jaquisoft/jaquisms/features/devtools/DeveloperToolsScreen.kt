package com.jaquisoft.jaquisms.features.devtools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing

/**
 * Single entry point for developer features. Entries are hidden when the
 * backend flag is off; actual authorization always happens server-side.
 */
@Composable
fun DeveloperToolsScreen(
    onBack: () -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenWebhooks: () -> Unit,
    onOpenDocs: () -> Unit,
    onOpenExamples: () -> Unit,
    onOpenPlayground: () -> Unit,
    onOpenApiLogs: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenSandbox: () -> Unit,
    viewModel: DeveloperToolsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val flags = state.flags

    DetailScaffold(title = stringResource(R.string.devtools_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                text = stringResource(R.string.devtools_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SectionCard(title = stringResource(R.string.devtools_section_credentials)) {
                ToolRow(
                    title = stringResource(R.string.devtools_api_keys),
                    subtitle = stringResource(R.string.devtools_api_keys_sub),
                    enabled = true,
                    onClick = onOpenIntegrations,
                )
                ToolRow(
                    title = stringResource(R.string.devtools_webhooks),
                    subtitle = stringResource(R.string.devtools_webhooks_sub),
                    enabled = flags.webhooksUiEnabled,
                    onClick = onOpenWebhooks,
                )
            }

            SectionCard(title = stringResource(R.string.devtools_section_testing)) {
                ToolRow(
                    title = stringResource(R.string.devtools_playground),
                    subtitle = stringResource(R.string.devtools_playground_sub),
                    enabled = flags.apiPlaygroundEnabled,
                    onClick = onOpenPlayground,
                )
                ToolRow(
                    title = stringResource(R.string.devtools_sandbox),
                    subtitle = stringResource(R.string.devtools_sandbox_sub),
                    enabled = flags.sandboxEnabled,
                    onClick = onOpenSandbox,
                )
                ToolRow(
                    title = stringResource(R.string.devtools_api_logs),
                    subtitle = stringResource(R.string.devtools_api_logs_sub),
                    enabled = flags.apiLogsEnabled,
                    onClick = onOpenApiLogs,
                )
                ToolRow(
                    title = stringResource(R.string.devtools_diagnostics),
                    subtitle = stringResource(R.string.devtools_diagnostics_sub),
                    enabled = flags.deviceDiagnosticsEnabled,
                    onClick = onOpenDiagnostics,
                )
            }

            SectionCard(title = stringResource(R.string.devtools_section_docs)) {
                ToolRow(
                    title = stringResource(R.string.devtools_docs),
                    subtitle = stringResource(R.string.devtools_docs_sub),
                    enabled = flags.publicApiDocsEnabled,
                    onClick = onOpenDocs,
                )
                ToolRow(
                    title = stringResource(R.string.devtools_examples),
                    subtitle = stringResource(R.string.devtools_examples_sub),
                    enabled = flags.publicApiDocsEnabled,
                    onClick = onOpenExamples,
                )
            }
        }
    }
}

@Composable
private fun ToolRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyLarge,
            )
            if (!enabled) {
                Spacer(Modifier.height(Spacing.xs))
            }
            Text(
                text = if (enabled) subtitle else stringResource(R.string.devtools_disabled),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
