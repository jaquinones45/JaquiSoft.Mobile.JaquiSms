package com.jaquisoft.jaquisms.features.devtools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing

/** Sandbox is driven by TEST API Keys; it never reaches the phone. */
@Composable
fun SandboxInfoScreen(
    onBack: () -> Unit,
    onOpenPlayground: () -> Unit,
    onCreateTestKey: () -> Unit,
) {
    DetailScaffold(title = stringResource(R.string.sandbox_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            SectionCard(title = stringResource(R.string.sandbox_title)) {
                Text(
                    text = stringResource(R.string.sandbox_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            PrimaryActionButton(
                text = stringResource(R.string.sandbox_create_test_key),
                onClick = onCreateTestKey,
            )
            PrimaryActionButton(
                text = stringResource(R.string.sandbox_open_playground),
                onClick = onOpenPlayground,
            )
        }
    }
}
