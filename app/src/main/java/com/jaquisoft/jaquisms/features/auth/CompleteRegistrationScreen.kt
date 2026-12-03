package com.jaquisoft.jaquisms.features.auth

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.SocialProvider
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.security.SecureWindowEffect

@Composable
fun CompleteRegistrationScreen(
    viewModel: CompleteRegistrationViewModel = hiltViewModel(),
) {
    SecureWindowEffect()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val draft = viewModel.draft
    val providerName = when (draft?.provider) {
        SocialProvider.GOOGLE -> "Google"
        SocialProvider.GITHUB -> "GitHub"
        null -> ""
    }

    AuthScaffold(
        title = stringResource(R.string.auth_social_complete_title),
        subtitle = stringResource(R.string.auth_social_complete_subtitle, providerName),
        onBack = viewModel::cancel,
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
        if (state.emailLocked) {
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = stringResource(R.string.auth_social_email_from_provider),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Spacing.md))
        ConsentRow(
            checked = state.acceptTerms,
            onCheckedChange = viewModel::onAcceptTermsChange,
            label = stringResource(R.string.auth_social_terms),
        )
        Spacer(Modifier.height(Spacing.sm))
        ConsentRow(
            checked = state.acceptPrivacy,
            onCheckedChange = viewModel::onAcceptPrivacyChange,
            label = stringResource(R.string.auth_social_privacy),
        )
        if (state.acceptError != null) {
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = stringResource(state.acceptError!!),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (state.error != null) {
            Spacer(Modifier.height(Spacing.md))
            FormError(state.error)
        }
        Spacer(Modifier.height(Spacing.lg))
        PrimaryActionButton(
            text = stringResource(R.string.auth_social_complete_action),
            onClick = viewModel::submit,
            loading = state.loading,
        )
        Spacer(Modifier.height(Spacing.sm))
        TextButton(
            onClick = viewModel::cancel,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text(stringResource(R.string.auth_back_to_login))
        }
        Spacer(Modifier.height(Spacing.xs))
    }
}

@Composable
private fun ConsentRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
) {
    Row(
        modifier = Modifier
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.height(Spacing.xs))
        Text(text = label, style = MaterialTheme.typography.bodySmall)
    }
}