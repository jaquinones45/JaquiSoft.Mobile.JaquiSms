package com.jaquisoft.jaquisms.features.accounts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AccountSummary
import com.jaquisoft.jaquisms.core.auth.AuthUser
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.ScreenTitle
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.features.auth.AccountSetupViewModel
import com.jaquisoft.jaquisms.features.auth.AuthTextField
import com.jaquisoft.jaquisms.features.auth.FormError
import com.jaquisoft.jaquisms.features.auth.label

@Composable
fun AccountSelectionScreen(
    user: AuthUser,
    accounts: List<AccountSummary>,
    onSignOut: () -> Unit,
    viewModel: AccountSetupViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xl),
    ) {
        ScreenTitle(
            title = stringResource(R.string.account_selection_title),
            subtitle = stringResource(R.string.account_selection_subtitle),
        )
        Spacer(Modifier.height(Spacing.sm))
        Text(
            text = user.displayName.ifBlank { user.email },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.lg))

        accounts.forEach { account ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Spacing.xs)
                    .clickable { viewModel.select(account.id) },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(
                    modifier = Modifier.padding(Spacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = account.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(Spacing.xs))
                        Text(
                            text = account.role.label(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = stringResource(R.string.common_continue),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        Spacer(Modifier.height(Spacing.lg))
        SectionCard(title = stringResource(R.string.auth_create_org_title)) {
            Text(
                text = stringResource(R.string.auth_create_org_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.sm))
            AuthTextField(
                value = state.organizationName,
                onValueChange = viewModel::onNameChange,
                label = stringResource(R.string.auth_org_name),
                error = state.nameError,
            )
            Spacer(Modifier.height(Spacing.sm))
            PrimaryActionButton(
                text = stringResource(R.string.account_create_new),
                onClick = viewModel::createAccount,
                loading = state.loading,
            )
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.auth_join_invitation_title)) {
            Text(
                text = stringResource(R.string.auth_join_invitation_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.sm))
            AuthTextField(
                value = state.invitationCode,
                onValueChange = viewModel::onCodeChange,
                label = stringResource(R.string.auth_invitation_code),
                error = state.codeError,
            )
            Spacer(Modifier.height(Spacing.sm))
            PrimaryActionButton(
                text = stringResource(R.string.auth_accept_invitation),
                onClick = viewModel::acceptInvitation,
                loading = state.loading,
            )
        }

        if (state.error != null) {
            Spacer(Modifier.height(Spacing.md))
            FormError(state.error)
        }

        Spacer(Modifier.height(Spacing.lg))
        TextButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.auth_logout))
        }
        Spacer(Modifier.height(Spacing.xl))
    }
}