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

@Composable
fun EmailVerificationScreen(
    onBackToLogin: () -> Unit,
    initialEmail: String? = null,
    viewModel: EmailVerificationViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val email = initialEmail?.takeIf { it.isNotBlank() } ?: viewModel.email

    AuthScaffold(
        title = stringResource(R.string.auth_verify_title),
        subtitle = stringResource(R.string.auth_verify_subtitle, email),
        onBack = onBackToLogin,
    ) {
        AuthTextField(
            value = state.code,
            onValueChange = viewModel::onCodeChange,
            label = stringResource(R.string.auth_code),
            keyboardType = KeyboardType.NumberPassword,
            error = state.codeError,
            imeAction = ImeAction.Done,
            onDone = { viewModel.verify(email) },
        )
        if (state.error != null) {
            Spacer(Modifier.height(Spacing.md))
            FormError(state.error)
        }
        if (state.notice != null) {
            Spacer(Modifier.height(Spacing.md))
            Text(
                text = stringResource(state.notice!!),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(Spacing.xl))
        PrimaryActionButton(
            text = stringResource(R.string.auth_verify_action),
            onClick = { viewModel.verify(email) },
            loading = state.loading,
        )
        Spacer(Modifier.height(Spacing.sm))
        TextButton(
            onClick = { viewModel.resend(email) },
            enabled = state.resendCooldown == 0 && !state.resending,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text(
                if (state.resendCooldown > 0) {
                    "${stringResource(R.string.auth_resend_code)} (${state.resendCooldown})"
                } else {
                    stringResource(R.string.auth_resend_code)
                },
            )
        }
    }
}