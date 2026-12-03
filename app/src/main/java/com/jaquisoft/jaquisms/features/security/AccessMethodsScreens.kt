package com.jaquisoft.jaquisms.features.security

import android.app.Activity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.SocialProvider
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.features.auth.FormError

private fun providerName(provider: SocialProvider): String = when (provider) {
    SocialProvider.GOOGLE -> "Google"
    SocialProvider.GITHUB -> "GitHub"
}

@Composable
fun AccessMethodsScreen(
    onBack: () -> Unit,
    onOpenPasswordSetup: () -> Unit,
    viewModel: AccessMethodsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.load()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DetailScaffold(title = stringResource(R.string.access_methods_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            Text(
                text = stringResource(R.string.access_methods_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            state.notice?.let { notice ->
                Spacer(Modifier.height(Spacing.md))
                val name = providerName(
                    when (notice) {
                        is AccessNotice.Linked -> notice.provider
                        is AccessNotice.Unlinked -> notice.provider
                    },
                )
                val text = when (notice) {
                    is AccessNotice.Linked -> stringResource(R.string.access_methods_linked_notice, name)
                    is AccessNotice.Unlinked -> stringResource(R.string.access_methods_unlinked_notice, name)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = text,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(onClick = viewModel::dismissNotice) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            }

            state.error?.let {
                Spacer(Modifier.height(Spacing.md))
                FormError(it)
            }

            Spacer(Modifier.height(Spacing.lg))
            if (state.loading) {
                CircularProgressIndicator()
            } else {
                LocalAccessCard(
                    state = state,
                    onOpenPasswordSetup = onOpenPasswordSetup,
                )
                Spacer(Modifier.height(Spacing.md))
                if (!state.linkingEnabled) {
                    Text(
                        text = stringResource(R.string.access_methods_linking_disabled),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Spacing.md))
                }
                SocialProvider.entries.forEach { provider ->
                    ProviderCard(
                        provider = provider,
                        state = state,
                        onLink = { if (activity != null) viewModel.requestLink(activity, provider) },
                        onUnlink = { viewModel.requestUnlink(provider) },
                    )
                    Spacer(Modifier.height(Spacing.md))
                }
            }

            if (state.awaitingBrowser) {
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.auth_social_continue_browser),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    val promptProvider = state.passwordPrompt
    if (promptProvider != null && activity != null) {
        PasswordPromptDialog(
            provider = promptProvider,
            onDismiss = viewModel::cancelPasswordPrompt,
            onConfirm = { password -> viewModel.confirmPassword(activity, password) },
        )
    }

    state.unlinkTarget?.let { target ->
        AlertDialog(
            onDismissRequest = viewModel::cancelUnlink,
            title = {
                Text(stringResource(R.string.access_methods_unlink_title, providerName(target)))
            },
            text = { Text(stringResource(R.string.access_methods_unlink_body)) },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmUnlink(target) }) {
                    Text(stringResource(R.string.access_methods_unlink))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelUnlink) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun LocalAccessCard(state: AccessMethodsUiState, onOpenPasswordSetup: () -> Unit) {
    SectionCard(title = stringResource(R.string.access_methods_local)) {
        InfoRow(
            label = stringResource(R.string.auth_email),
            value = state.local?.email ?: stringResource(R.string.common_unknown),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (state.local?.configured == true) {
                    stringResource(R.string.access_methods_password_configured)
                } else {
                    stringResource(R.string.access_methods_password_missing)
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            StatusChip(
                text = if (state.local?.configured == true) {
                    stringResource(R.string.access_methods_linked)
                } else {
                    stringResource(R.string.access_methods_not_linked)
                },
                tone = if (state.local?.configured == true) StatusTone.SUCCESS else StatusTone.NEUTRAL,
            )
        }
        if (state.local?.configured == false && state.local?.enabled == true) {
            Spacer(Modifier.height(Spacing.sm))
            OutlinedButton(onClick = onOpenPasswordSetup, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.access_methods_setup_password))
            }
        }
    }
}

@Composable
private fun ProviderCard(
    provider: SocialProvider,
    state: AccessMethodsUiState,
    onLink: () -> Unit,
    onUnlink: () -> Unit,
) {
    val linked = state.linked.firstOrNull {
        it.provider == provider.apiValue && it.status == "ACTIVE"
    }
    SectionCard(title = providerName(provider)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = linked?.providerEmail ?: providerName(provider),
                    style = MaterialTheme.typography.bodyMedium,
                )
                linked?.lastLoginAt?.let {
                    Text(
                        text = stringResource(
                            R.string.access_methods_last_login,
                            TimeFormat.isoDateTime(it),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            StatusChip(
                text = if (linked != null) {
                    stringResource(R.string.access_methods_linked)
                } else {
                    stringResource(R.string.access_methods_not_linked)
                },
                tone = if (linked != null) StatusTone.SUCCESS else StatusTone.NEUTRAL,
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        val busy = state.busy == provider
        if (linked == null) {
            OutlinedButton(
                onClick = onLink,
                enabled = state.linkingEnabled &&
                    !busy &&
                    (state.enabled.isEmpty() || state.enabled.contains(provider)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(stringResource(R.string.access_methods_link))
                }
            }
        } else {
            OutlinedButton(
                onClick = onUnlink,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.access_methods_unlink),
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun PasswordPromptDialog(
    provider: SocialProvider,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.access_methods_confirm_password_title)) },
        text = {
            Column {
                Text(
                    stringResource(
                        R.string.access_methods_confirm_password_body,
                        providerName(provider),
                    ),
                )
                Spacer(Modifier.height(Spacing.sm))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.auth_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(password) },
                enabled = password.isNotBlank(),
            ) {
                Text(stringResource(R.string.auth_login_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}
