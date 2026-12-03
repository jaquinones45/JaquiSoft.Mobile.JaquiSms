package com.jaquisoft.jaquisms.features.auth

import android.app.Activity
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
fun RegisterScreen(
    onBackToLogin: () -> Unit,
    viewModel: RegisterViewModel = hiltViewModel(),
) {
    SecureWindowEffect()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity

    AuthScaffold(
        title = stringResource(R.string.auth_register_title),
        subtitle = stringResource(R.string.auth_register_subtitle),
        onBack = onBackToLogin,
    ) {
        AuthTextField(
            value = state.firstName,
            onValueChange = viewModel::onFirstNameChange,
            label = stringResource(R.string.auth_first_name),
            error = state.firstNameError,
        )
        Spacer(Modifier.height(Spacing.md))
        AuthTextField(
            value = state.lastName,
            onValueChange = viewModel::onLastNameChange,
            label = stringResource(R.string.auth_last_name),
            error = state.lastNameError,
        )
        Spacer(Modifier.height(Spacing.md))
        AuthTextField(
            value = state.email,
            onValueChange = viewModel::onEmailChange,
            label = stringResource(R.string.auth_email),
            keyboardType = KeyboardType.Email,
            error = state.emailError,
        )
        Spacer(Modifier.height(Spacing.md))
        AuthTextField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = stringResource(R.string.auth_password),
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
            onDone = viewModel::submit,
        )
        if (state.error != null) {
            Spacer(Modifier.height(Spacing.md))
            FormError(state.error)
        }
        Spacer(Modifier.height(Spacing.md))
        Text(
            text = stringResource(R.string.auth_terms_note),
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.lg))
        PrimaryActionButton(
            text = stringResource(R.string.auth_register_action),
            onClick = viewModel::submit,
            loading = state.loading,
        )
        if (activity != null) {
            SocialAuthButtons(
                providers = state.providers,
                busy = state.socialBusy,
                onGoogle = { viewModel.signInWithGoogle(activity) },
                onGithub = { viewModel.signInWithGithub(activity) },
            )
        }
        if (state.awaitingBrowser) {
            Spacer(Modifier.height(Spacing.md))
            Text(
                text = stringResource(R.string.auth_social_continue_browser),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.socialError != null) {
            Spacer(Modifier.height(Spacing.md))
            FormError(state.socialError)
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