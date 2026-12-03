package com.jaquisoft.jaquisms.features.consent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InlineError
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.utils.TimeFormat

@Composable
fun ConsentScreen(
    onBack: () -> Unit,
    viewModel: ConsentViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var consentPhone by remember { mutableStateOf("") }
    var consentSource by remember { mutableStateOf("dashboard") }
    var consentPurpose by remember { mutableStateOf("transactional") }
    var suppressPhone by remember { mutableStateOf("") }
    var suppressReason by remember { mutableStateOf("") }
    var revokeTarget by remember { mutableStateOf<String?>(null) }
    var revokePhone by remember { mutableStateOf("") }

    DetailScaffold(title = stringResource(R.string.consent_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        ) {
            Text(
                text = stringResource(R.string.consent_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.error?.let {
                Spacer(Modifier.height(Spacing.sm))
                InlineError(
                    text = it,
                    retryLabel = stringResource(R.string.common_retry),
                    onRetry = viewModel::load,
                )
            }
            state.notice?.let { notice ->
                Spacer(Modifier.height(Spacing.sm))
                val text = when (notice) {
                    "consent_saved" -> stringResource(R.string.consent_saved)
                    "invalid_phone" -> stringResource(R.string.consent_invalid_phone)
                    "suppression_added" -> stringResource(R.string.suppression_added)
                    else -> notice
                }
                InlineError(text = text)
                TextButton(onClick = viewModel::clearNotice) {
                    Text(stringResource(R.string.common_close))
                }
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.consent_list_title)) {
                if (state.consents.isEmpty()) {
                    Text(
                        text = stringResource(R.string.consent_list_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.consents.forEach { consent ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = consent.phoneMasked,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = "${consent.source} · ${consent.purpose}" +
                                        (consent.grantedAt?.let { " · ${TimeFormat.isoDateTime(it)}" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusChip(
                                text = if (consent.status == "REVOKED" || consent.status == "revoked") {
                                    stringResource(R.string.consent_status_revoked)
                                } else {
                                    stringResource(R.string.consent_status_granted)
                                },
                                tone = if (consent.status == "REVOKED" || consent.status == "revoked") {
                                    StatusTone.NEUTRAL
                                } else {
                                    StatusTone.SUCCESS
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(Spacing.xs))
                    OutlinedButton(
                        onClick = {
                            revokeTarget = "consent"
                            revokePhone = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.consent_revoke))
                    }
                }
                Spacer(Modifier.height(Spacing.md))
                OutlinedTextField(
                    value = consentPhone,
                    onValueChange = { consentPhone = it },
                    label = { Text(stringResource(R.string.consent_phone)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Spacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedTextField(
                        value = consentSource,
                        onValueChange = { consentSource = it },
                        label = { Text(stringResource(R.string.consent_source)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = consentPurpose,
                        onValueChange = { consentPurpose = it },
                        label = { Text(stringResource(R.string.consent_purpose)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(Spacing.sm))
                Button(
                    onClick = {
                        viewModel.registerConsent(consentPhone, consentSource, consentPurpose)
                        consentPhone = ""
                    },
                    enabled = !state.saving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.consent_add))
                }
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.suppression_list_title)) {
                if (state.suppressions.isEmpty()) {
                    Text(
                        text = stringResource(R.string.suppression_list_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.suppressions.forEach { suppression ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = suppression.phoneMasked,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = suppression.reason +
                                        (suppression.createdAt?.let {
                                            " · ${TimeFormat.isoDateTime(it)}"
                                        } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(Spacing.xs))
                    OutlinedButton(
                        onClick = {
                            revokeTarget = "suppression"
                            revokePhone = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.suppression_remove))
                    }
                }
                Spacer(Modifier.height(Spacing.md))
                OutlinedTextField(
                    value = suppressPhone,
                    onValueChange = { suppressPhone = it },
                    label = { Text(stringResource(R.string.consent_phone)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Spacing.sm))
                OutlinedTextField(
                    value = suppressReason,
                    onValueChange = { suppressReason = it },
                    label = { Text(stringResource(R.string.suppression_reason)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Spacing.sm))
                Button(
                    onClick = {
                        viewModel.suppress(suppressPhone, suppressReason)
                        suppressPhone = ""
                        suppressReason = ""
                    },
                    enabled = !state.saving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.suppression_add))
                }
            }
            Spacer(Modifier.height(Spacing.lg))
        }
    }

    revokeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { revokeTarget = null },
            title = {
                Text(
                    stringResource(
                        if (target == "consent") {
                            R.string.consent_revoke_title
                        } else {
                            R.string.pending_cancel_title
                        },
                    ),
                )
            },
            text = {
                Column {
                    Text(
                        text = stringResource(
                            if (target == "consent") {
                                R.string.consent_revoke_body
                            } else {
                                R.string.suppression_removed
                            },
                        ),
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    OutlinedTextField(
                        value = revokePhone,
                        onValueChange = { revokePhone = it },
                        label = { Text(stringResource(R.string.consent_phone)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (target == "consent") {
                            viewModel.revokeConsent(revokePhone)
                        } else {
                            viewModel.unsuppress(revokePhone)
                        }
                        revokeTarget = null
                    },
                ) {
                    Text(stringResource(R.string.common_continue))
                }
            },
            dismissButton = {
                TextButton(onClick = { revokeTarget = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}