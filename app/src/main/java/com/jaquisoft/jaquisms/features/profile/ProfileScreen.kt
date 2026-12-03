package com.jaquisoft.jaquisms.features.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.features.auth.AuthTextField
import com.jaquisoft.jaquisms.features.auth.FormError

@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    DetailScaffold(title = stringResource(R.string.profile_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            SectionCard(title = stringResource(R.string.profile_personal)) {
                InfoRow(label = stringResource(R.string.profile_email), value = state.email)
                Spacer(Modifier.height(Spacing.sm))
                AuthTextField(
                    value = state.firstName,
                    onValueChange = viewModel::onFirstNameChange,
                    label = stringResource(R.string.profile_first_name),
                )
                Spacer(Modifier.height(Spacing.md))
                AuthTextField(
                    value = state.lastName,
                    onValueChange = viewModel::onLastNameChange,
                    label = stringResource(R.string.profile_last_name),
                )
                Spacer(Modifier.height(Spacing.md))
                AuthTextField(
                    value = state.locale,
                    onValueChange = viewModel::onLocaleChange,
                    label = stringResource(R.string.profile_locale),
                )
                Spacer(Modifier.height(Spacing.md))
                AuthTextField(
                    value = state.timezone,
                    onValueChange = viewModel::onTimezoneChange,
                    label = stringResource(R.string.profile_timezone),
                )
                if (state.saveError != null) {
                    Spacer(Modifier.height(Spacing.md))
                    FormError(state.saveError)
                }
                state.savedNotice?.let {
                    Spacer(Modifier.height(Spacing.md))
                    Text(
                        text = stringResource(it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(Spacing.lg))
                PrimaryActionButton(
                    text = stringResource(R.string.profile_save),
                    onClick = viewModel::saveProfile,
                    loading = state.saving,
                )
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.profile_password_title)) {
                AuthTextField(
                    value = state.currentPassword,
                    onValueChange = viewModel::onCurrentPasswordChange,
                    label = stringResource(R.string.profile_current_password),
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                )
                Spacer(Modifier.height(Spacing.md))
                AuthTextField(
                    value = state.newPassword,
                    onValueChange = viewModel::onNewPasswordChange,
                    label = stringResource(R.string.profile_new_password),
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                )
                if (state.passwordError != null) {
                    Spacer(Modifier.height(Spacing.md))
                    FormError(state.passwordError)
                }
                Spacer(Modifier.height(Spacing.lg))
                PrimaryActionButton(
                    text = stringResource(R.string.profile_change_password),
                    onClick = viewModel::changePassword,
                    loading = state.passwordLoading,
                )
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.profile_email_change_title)) {
                AuthTextField(
                    value = state.newEmail,
                    onValueChange = viewModel::onNewEmailChange,
                    label = stringResource(R.string.profile_new_email),
                    keyboardType = KeyboardType.Email,
                )
                Spacer(Modifier.height(Spacing.md))
                AuthTextField(
                    value = state.newEmailPassword,
                    onValueChange = viewModel::onNewEmailPasswordChange,
                    label = stringResource(R.string.profile_current_password),
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                )
                if (state.emailError != null) {
                    Spacer(Modifier.height(Spacing.md))
                    FormError(state.emailError)
                }
                if (state.emailChangeSent) {
                    Spacer(Modifier.height(Spacing.md))
                    Text(
                        text = stringResource(R.string.profile_email_change_sent),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    AuthTextField(
                        value = state.emailCode,
                        onValueChange = viewModel::onEmailCodeChange,
                        label = stringResource(R.string.profile_email_change_code),
                        keyboardType = KeyboardType.NumberPassword,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    PrimaryActionButton(
                        text = stringResource(R.string.profile_verify_email_change),
                        onClick = viewModel::verifyEmailChange,
                        loading = state.verifyingEmail,
                    )
                } else {
                    Spacer(Modifier.height(Spacing.lg))
                    PrimaryActionButton(
                        text = stringResource(R.string.profile_change_email),
                        onClick = viewModel::requestEmailChange,
                        loading = state.emailLoading,
                    )
                }
            }
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}