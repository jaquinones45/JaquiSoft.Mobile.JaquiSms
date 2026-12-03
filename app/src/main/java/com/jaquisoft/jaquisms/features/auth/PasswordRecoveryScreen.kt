package com.jaquisoft.jaquisms.features.auth

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.security.SecureWindowEffect

@Composable
fun PasswordRecoveryScreen(
    onBackToLogin: () -> Unit,
    viewModel: PasswordRecoveryViewModel = hiltViewModel(),
) {
    SecureWindowEffect()
    val state by viewModel.state.collectAsStateWithLifecycle()

    AuthScaffold(
        title = stringResource(R.string.auth_recovery_title),
        subtitle = when (state.step) {
            0 -> stringResource(R.string.auth_recovery_step_email)
            1 -> stringResource(R.string.auth_recovery_step_code)
            else -> stringResource(R.string.auth_recovery_step_password)
        },
        step = if (state.done) {
            null
        } else {
            stringResource(R.string.auth_step_indicator, state.step + 1, 3)
        },
        onBack = {
            if (state.step == 0) {
                onBackToLogin()
            } else {
                viewModel.backToStep(state.step - 1)
            }
        },
    ) {
        if (state.done) {
            Text(
                text = stringResource(R.string.auth_password_reset_done),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(Spacing.xl))
            PrimaryActionButton(
                text = stringResource(R.string.auth_back_to_login),
                onClick = onBackToLogin,
            )
            return@AuthScaffold
        }

        when (state.step) {
            0 -> {
                AuthTextField(
                    value = state.email,
                    onValueChange = viewModel::onEmailChange,
                    label = stringResource(R.string.auth_email),
                    keyboardType = KeyboardType.Email,
                    error = state.emailError,
                    imeAction = ImeAction.Done,
                    onDone = viewModel::requestCode,
                )
                if (state.error != null) {
                    Spacer(Modifier.height(Spacing.md))
                    FormError(state.error)
                }
                Spacer(Modifier.height(Spacing.xl))
                PrimaryActionButton(
                    text = stringResource(R.string.auth_send_code),
                    onClick = viewModel::requestCode,
                    loading = state.loading,
                )
            }

            1 -> {
                AuthTextField(
                    value = state.code,
                    onValueChange = viewModel::onCodeChange,
                    label = stringResource(R.string.auth_code),
                    keyboardType = KeyboardType.NumberPassword,
                    error = state.codeError,
                    imeAction = ImeAction.Done,
                    onDone = viewModel::confirmCode,
                )
                Spacer(Modifier.height(Spacing.xl))
                PrimaryActionButton(
                    text = stringResource(R.string.common_continue),
                    onClick = viewModel::confirmCode,
                )
            }

            else -> {
                AuthTextField(
                    value = state.password,
                    onValueChange = viewModel::onPasswordChange,
                    label = stringResource(R.string.auth_new_password),
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                    error = state.passwordError,
                )
                Spacer(Modifier.height(Spacing.md))
                AuthTextField(
                    value = state.confirmPassword,
                    onValueChange = viewModel::onConfirmChange,
                    label = stringResource(R.string.auth_password_confirm),
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                    error = state.confirmError,
                    imeAction = ImeAction.Done,
                    onDone = viewModel::resetPassword,
                )
                if (state.error != null) {
                    Spacer(Modifier.height(Spacing.md))
                    FormError(state.error)
                }
                Spacer(Modifier.height(Spacing.xl))
                PrimaryActionButton(
                    text = stringResource(R.string.auth_reset_password_action),
                    onClick = viewModel::resetPassword,
                    loading = state.loading,
                )
            }
        }

        Spacer(Modifier.height(Spacing.sm))
        TextButton(
            onClick = onBackToLogin,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text(stringResource(R.string.auth_back_to_login))
        }
    }
}