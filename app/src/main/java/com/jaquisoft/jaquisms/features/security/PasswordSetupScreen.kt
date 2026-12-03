package com.jaquisoft.jaquisms.features.security

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.features.auth.AuthTextField
import com.jaquisoft.jaquisms.features.auth.FormError

@Composable
fun PasswordSetupScreen(
    onBack: () -> Unit,
    viewModel: PasswordSetupViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    DetailScaffold(title = stringResource(R.string.password_setup_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(Spacing.xl),
        ) {
            Text(
                text = stringResource(R.string.password_setup_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.lg))

            when {
                state.loading -> CircularProgressIndicator()

                state.alreadyConfigured -> Text(
                    text = stringResource(R.string.password_setup_existing),
                    style = MaterialTheme.typography.bodyMedium,
                )

                state.saved -> Text(
                    text = stringResource(R.string.password_setup_success),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                )

                else -> {
                    FormError(state.error)
                    if (state.error != null) Spacer(Modifier.height(Spacing.md))
                    AuthTextField(
                        value = state.newPassword,
                        onValueChange = viewModel::updateNewPassword,
                        label = stringResource(R.string.auth_new_password),
                        isPassword = true,
                        error = R.string.validation_password_setup_length.takeIf { state.lengthError },
                    )
                    Spacer(Modifier.height(Spacing.md))
                    AuthTextField(
                        value = state.confirmPassword,
                        onValueChange = viewModel::updateConfirmPassword,
                        label = stringResource(R.string.auth_password),
                        isPassword = true,
                        error = R.string.validation_password_mismatch.takeIf { state.mismatchError },
                        imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                        onDone = viewModel::submit,
                    )
                    Spacer(Modifier.height(Spacing.lg))
                    PrimaryActionButton(
                        text = stringResource(R.string.password_setup_action),
                        onClick = viewModel::submit,
                        loading = state.submitting,
                    )
                }
            }
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}