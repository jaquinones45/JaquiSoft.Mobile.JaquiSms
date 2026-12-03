package com.jaquisoft.jaquisms.features.sms

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.designsystem.toneColor
import com.jaquisoft.jaquisms.core.utils.PhoneCountries
import com.jaquisoft.jaquisms.core.utils.PhoneValidationError
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import com.jaquisoft.jaquisms.domain.model.SmsErrorCode

@Composable
fun SendSmsScreen(
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: SendSmsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.refreshEnvironment(activity) }

    LaunchedEffect(Unit) { viewModel.refreshEnvironment(activity) }

    if (state.showConfirm) {
        ConfirmSendDialog(
            preview = state.message,
            number = state.normalizedNumber ?: state.nationalNumber,
            simLabel = state.sims.firstOrNull { it.subscriptionId == state.selectedSimId }
                ?.let(::simLabel)
                ?: stringResource(R.string.history_sim_unknown),
            segments = state.segment.segments,
            onConfirm = viewModel::confirmSend,
            onDismiss = viewModel::dismissConfirm,
        )
    }

    DetailScaffold(title = stringResource(R.string.send_sms_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
        ) {
            val permission = state.permission
            if (!state.canSend) {
                SectionCard {
                    Text(
                        text = stringResource(R.string.dashboard_no_sms_permission),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                return@Column
            }
            if (permission != null && !permission.canSendSms) {
                SectionCard {
                    Text(
                        text = stringResource(
                            if (permission.isPermanentlyDenied) {
                                R.string.send_sms_permission_permanently_denied
                            } else {
                                R.string.send_sms_permission_required
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    OutlinedButton(
                        onClick = {
                            if (permission.isPermanentlyDenied) {
                                viewModel.openAppSettings()
                            } else {
                                permissionLauncher.launch(viewModel.requiredPermissions())
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(
                                if (permission.isPermanentlyDenied) {
                                    R.string.send_sms_open_app_settings
                                } else {
                                    R.string.send_sms_request_permission
                                },
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(Spacing.lg))
            }

            if (permission != null && !permission.telephonyAvailable) {
                NoticeCard(
                    text = stringResource(R.string.sms_error_not_supported),
                    tone = StatusTone.ERROR,
                )
                Spacer(Modifier.height(Spacing.lg))
            }

            if (!state.engineEnabled) {
                SectionCard {
                    Text(
                        text = stringResource(R.string.send_sms_engine_paused),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.send_sms_open_settings))
                    }
                }
                Spacer(Modifier.height(Spacing.lg))
            }

            CountrySelector(
                selectedLabel = "${state.country.label} (+${state.country.dialCode})",
                onSelect = viewModel::onCountrySelected,
            )

            Spacer(Modifier.height(Spacing.md))
            OutlinedTextField(
                value = state.nationalNumber,
                onValueChange = viewModel::onNumberChange,
                label = { Text(stringResource(R.string.send_sms_number)) },
                placeholder = { Text(stringResource(R.string.send_sms_number_hint)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                isError = state.numberError != null && state.nationalNumber.isNotBlank(),
                supportingText = {
                    val normalized = state.normalizedNumber
                    val error = state.numberError
                    when {
                        normalized != null ->
                            Text(stringResource(R.string.send_sms_normalized, normalized))

                        error == PhoneValidationError.TOO_SHORT ->
                            Text(stringResource(R.string.send_sms_number_too_short))

                        error == PhoneValidationError.SPECIAL_DESTINATION ->
                            Text(stringResource(R.string.sms_error_special_destination))

                        error != null || (state.nationalNumber.isNotBlank() && normalized == null) ->
                            Text(stringResource(R.string.send_sms_invalid_number))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(Spacing.lg))
            OutlinedTextField(
                value = state.message,
                onValueChange = viewModel::onMessageChange,
                label = { Text(stringResource(R.string.send_sms_message)) },
                minLines = 5,
                supportingText = {
                    Column {
                        Text(
                            stringResource(
                                R.string.send_sms_counter,
                                state.segment.characters,
                                state.segment.segments,
                                smsEncodingLabel(state.segment.encoding),
                            ),
                        )
                        if (state.segment.characters > 0) {
                            Text(
                                stringResource(
                                    R.string.send_sms_remaining,
                                    state.segment.remainingUnits,
                                ),
                            )
                        }
                        Text(stringResource(R.string.send_sms_max_segments, state.maxSegments))
                        if (state.segment.segments > state.maxSegments) {
                            Text(
                                text = stringResource(R.string.sms_error_too_many_segments),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(Spacing.lg))
            SectionCard(title = stringResource(R.string.send_sms_sim)) {
                when {
                    state.simIssue == SendSimIssue.READ_PERMISSION -> Text(
                        text = stringResource(R.string.send_sms_sim_read_permission),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )

                    state.sims.isEmpty() -> Text(
                        text = stringResource(R.string.send_sms_no_sim),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )

                    else -> {
                        if (state.simIssue == SendSimIssue.MISSING) {
                            Text(
                                text = stringResource(R.string.send_sms_sim_missing),
                                style = MaterialTheme.typography.bodySmall,
                                color = toneColor(StatusTone.WARNING),
                            )
                            Spacer(Modifier.height(Spacing.sm))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            state.sims.forEach { sim ->
                                FilterChip(
                                    selected = sim.subscriptionId == state.selectedSimId,
                                    onClick = { viewModel.selectSim(sim.subscriptionId) },
                                    label = {
                                        Text(
                                            if (sim.isDefaultForSms) {
                                                "${simLabel(sim)} · " +
                                                    stringResource(R.string.settings_sim_default)
                                            } else {
                                                simLabel(sim)
                                            },
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            val error = state.error
            if (error != null) {
                Spacer(Modifier.height(Spacing.md))
                NoticeCard(text = smsErrorText(error), tone = StatusTone.ERROR)
            }

            val outcome = state.outcome
            if (outcome != null) {
                Spacer(Modifier.height(Spacing.md))
                val (text, tone, messageId) = when (outcome) {
                    is SendSmsOutcomeUi.Queued -> Triple(
                        stringResource(R.string.send_sms_outcome_queued, outcome.segments),
                        StatusTone.SUCCESS,
                        outcome.messageId,
                    )

                    is SendSmsOutcomeUi.Duplicate -> Triple(
                        stringResource(R.string.send_sms_duplicate, maskIdentifier(outcome.messageId)),
                        StatusTone.WARNING,
                        outcome.messageId,
                    )

                    is SendSmsOutcomeUi.Failed -> Triple(
                        stringResource(
                            R.string.send_sms_outcome_failed,
                            smsErrorText(outcome.code),
                        ),
                        StatusTone.ERROR,
                        outcome.messageId,
                    )
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = toneColor(tone).copy(alpha = 0.12f),
                ) {
                    Column(modifier = Modifier.padding(Spacing.md)) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = toneColor(tone),
                        )
                        if (messageId != null) {
                            TextButton(
                                onClick = { onOpenDetail(messageId) },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    horizontal = 0.dp,
                                    vertical = Spacing.xs,
                                ),
                            ) {
                                Text(stringResource(R.string.send_sms_view_detail))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(Spacing.xl))
            PrimaryActionButton(
                text = if (state.sending) {
                    stringResource(R.string.send_sms_sending)
                } else {
                    stringResource(R.string.send_sms_send)
                },
                onClick = viewModel::requestSend,
                enabled = !state.environmentLoading &&
                    state.engineEnabled &&
                    permission?.canSendSms == true &&
                    permission.canReadSims &&
                    state.sims.isNotEmpty(),
                loading = state.sending,
            )
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

@Composable
private fun CountrySelector(
    selectedLabel: String,
    onSelect: (com.jaquisoft.jaquisms.core.utils.PhoneCountry) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.send_sms_country, selectedLabel),
                modifier = Modifier.weight(1f),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            PhoneCountries.supported.forEach { country ->
                DropdownMenuItem(
                    text = { Text("${country.label} (+${country.dialCode})") },
                    onClick = {
                        expanded = false
                        onSelect(country)
                    },
                )
            }
        }
    }
}

@Composable
private fun NoticeCard(text: String, tone: StatusTone) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = toneColor(tone).copy(alpha = 0.12f),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = toneColor(tone),
            modifier = Modifier.padding(Spacing.md),
        )
    }
}

@Composable
private fun ConfirmSendDialog(
    preview: String,
    number: String,
    simLabel: String,
    segments: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val trimmed = if (preview.length > 120) preview.take(120) + "…" else preview
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.send_sms_confirm_title)) },
        text = {
            Column {
                Text(trimmed, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    stringResource(R.string.send_sms_confirm_recipient, number),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    stringResource(R.string.send_sms_confirm_sim, simLabel),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    stringResource(R.string.send_sms_confirm_segments, segments),
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    stringResource(R.string.send_sms_confirm_cost, segments),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.send_sms_confirm_send))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.send_sms_cancel))
            }
        },
    )
}

private fun simLabel(sim: SimSubscription): String {
    val carrier = sim.carrierName?.takeIf { it != sim.displayName }
    return if (carrier != null) "${sim.displayName} · $carrier" else sim.displayName
}

private fun maskIdentifier(id: String): String =
    if (id.length <= 8) id else id.take(8) + "…"