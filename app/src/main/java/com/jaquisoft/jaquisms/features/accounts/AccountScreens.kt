package com.jaquisoft.jaquisms.features.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AccountRole
import com.jaquisoft.jaquisms.core.auth.MemberInfo
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.features.auth.AuthTextField
import com.jaquisoft.jaquisms.features.auth.FormError
import com.jaquisoft.jaquisms.features.auth.label

@Composable
fun AccountSettingsScreen(
    onBack: () -> Unit,
    viewModel: AccountSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    DetailScaffold(title = stringResource(R.string.account_settings_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            if (state.loading) {
                CircularProgressIndicator()
                return@Column
            }
            SectionCard {
                AuthTextField(
                    value = state.name,
                    onValueChange = viewModel::onNameChange,
                    label = stringResource(R.string.account_name),
                )
                Spacer(Modifier.height(Spacing.md))
                AuthTextField(
                    value = state.defaultCountry,
                    onValueChange = viewModel::onCountryChange,
                    label = stringResource(R.string.account_default_country),
                )
                Spacer(Modifier.height(Spacing.md))
                AuthTextField(
                    value = state.timezone,
                    onValueChange = viewModel::onTimezoneChange,
                    label = stringResource(R.string.account_timezone),
                )
                Spacer(Modifier.height(Spacing.md))
                AuthTextField(
                    value = state.locale,
                    onValueChange = viewModel::onLocaleChange,
                    label = stringResource(R.string.account_locale),
                )
                if (state.error != null) {
                    Spacer(Modifier.height(Spacing.md))
                    FormError(state.error)
                }
                if (state.saved) {
                    Spacer(Modifier.height(Spacing.md))
                    Text(
                        text = stringResource(R.string.account_saved),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(Spacing.lg))
                PrimaryActionButton(
                    text = stringResource(R.string.account_save),
                    onClick = viewModel::save,
                    loading = state.saving,
                )
            }
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

@Composable
fun MembersScreen(
    onBack: () -> Unit,
    viewModel: MembersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var memberToRemove by remember { mutableStateOf<MemberInfo?>(null) }

    memberToRemove?.let { member ->
        AlertDialog(
            onDismissRequest = { memberToRemove = null },
            title = { Text(stringResource(R.string.members_remove_title)) },
            text = { Text(stringResource(R.string.members_remove_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.remove(member.id)
                        memberToRemove = null
                    },
                ) {
                    Text(stringResource(R.string.members_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { memberToRemove = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    DetailScaffold(title = stringResource(R.string.members_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            if (state.loading) {
                CircularProgressIndicator()
                return@Column
            }
            FormError(state.error)
            FormError(state.actionError)
            state.notice?.let {
                Text(
                    text = stringResource(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(Spacing.sm))
            }

            if (state.members.isEmpty()) {
                Text(
                    text = stringResource(R.string.members_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.members.forEach { member ->
                    SectionCard(modifier = Modifier.padding(vertical = Spacing.xs)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = member.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = member.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (member.joinedAt != null) {
                                    Text(
                                        text = TimeFormat.isoDateTime(member.joinedAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            StatusChip(text = member.role.label(), tone = StatusTone.NEUTRAL)
                        }
                        if (state.canManage) {
                            Spacer(Modifier.height(Spacing.sm))
                            RolePicker(
                                selected = member.role,
                                allowOwner = false,
                                onSelect = { viewModel.updateRole(member.id, it) },
                            )
                            TextButton(onClick = { memberToRemove = member }) {
                                Text(stringResource(R.string.members_remove))
                            }
                        }
                    }
                }
            }

            if (state.canManage) {
                Spacer(Modifier.height(Spacing.md))
                SectionCard(title = stringResource(R.string.members_invite_title)) {
                    AuthTextField(
                        value = state.inviteEmail,
                        onValueChange = viewModel::onInviteEmailChange,
                        label = stringResource(R.string.members_invite_email),
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        text = stringResource(R.string.members_invite_role),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    RolePicker(
                        selected = state.inviteRole,
                        allowOwner = false,
                        onSelect = viewModel::onRoleChange,
                    )
                    if (state.inviteError != null) {
                        Spacer(Modifier.height(Spacing.sm))
                        FormError(state.inviteError)
                    }
                    Spacer(Modifier.height(Spacing.md))
                    PrimaryActionButton(
                        text = stringResource(R.string.members_invite_action),
                        onClick = viewModel::invite,
                        loading = state.inviting,
                    )
                }
            }
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

@Composable
fun InvitationsScreen(
    onBack: () -> Unit,
    viewModel: InvitationsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    DetailScaffold(title = stringResource(R.string.invitations_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            if (state.loading) {
                CircularProgressIndicator()
                return@Column
            }
            FormError(state.error)
            FormError(state.actionError)
            state.notice?.let {
                Text(
                    text = stringResource(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(Spacing.sm))
            }

            if (state.invitations.isEmpty()) {
                Text(
                    text = stringResource(R.string.invitations_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.invitations.forEach { invitation ->
                    SectionCard(modifier = Modifier.padding(vertical = Spacing.xs)) {
                        Text(
                            text = invitation.email,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(Spacing.xs))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${stringResource(R.string.invitations_role)}: " +
                                    invitation.role.label(),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            StatusChip(
                                text = invitation.status,
                                tone = if (invitation.status == "PENDING") {
                                    StatusTone.WARNING
                                } else {
                                    StatusTone.NEUTRAL
                                },
                            )
                        }
                        Text(
                            text = "${stringResource(R.string.invitations_expires)}: " +
                                TimeFormat.isoDateTime(invitation.expiresAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.canManage) {
                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                TextButton(onClick = { viewModel.resend(invitation.id) }) {
                                    Text(stringResource(R.string.invitations_resend))
                                }
                                TextButton(onClick = { viewModel.revoke(invitation.id) }) {
                                    Text(stringResource(R.string.invitations_revoke))
                                }
                            }
                        }
                    }
                }
            }

            if (state.canManage) {
                Spacer(Modifier.height(Spacing.md))
                SectionCard(title = stringResource(R.string.members_invite_title)) {
                    AuthTextField(
                        value = state.email,
                        onValueChange = viewModel::onEmailChange,
                        label = stringResource(R.string.members_invite_email),
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    RolePicker(
                        selected = state.role,
                        allowOwner = false,
                        onSelect = viewModel::onRoleChange,
                    )
                    if (state.sendError != null) {
                        Spacer(Modifier.height(Spacing.sm))
                        FormError(state.sendError)
                    }
                    Spacer(Modifier.height(Spacing.md))
                    PrimaryActionButton(
                        text = stringResource(R.string.members_invite_action),
                        onClick = viewModel::send,
                        loading = state.sending,
                    )
                }
            }
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

@Composable
private fun RolePicker(
    selected: AccountRole,
    allowOwner: Boolean,
    onSelect: (AccountRole) -> Unit,
) {
    val roles = AccountRole.entries.filter { allowOwner || it != AccountRole.OWNER }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        roles.forEach { role ->
            FilterChip(
                selected = role == selected,
                onClick = { onSelect(role) },
                label = { Text(role.label()) },
            )
        }
    }
}