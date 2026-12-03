package com.jaquisoft.jaquisms.features.onboarding

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.ScreenTitle
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing

private enum class OnboardingStep(val titleRes: Int) {
    WELCOME(R.string.onboarding_welcome_title),
    ACCOUNT(R.string.onboarding_account_title),
    DEVICE(R.string.onboarding_device_title),
    PERMISSIONS(R.string.onboarding_permission_title),
    SIM(R.string.onboarding_sim_step_title),
    LIMITS(R.string.onboarding_limits_title),
    FINISH(R.string.onboarding_finish_title),
}

@Composable
fun OnboardingScreen(onContinue: () -> Unit) {
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    var accepted by rememberSaveable { mutableStateOf(false) }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    val steps = OnboardingStep.entries
    val step = steps[stepIndex]

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissionRequested = true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xl),
    ) {
        Spacer(Modifier.height(Spacing.lg))
        Text(
            text = stringResource(R.string.onboarding_step_counter, stepIndex + 1),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(Spacing.sm))
        StepBar(total = steps.size, current = stepIndex)
        Spacer(Modifier.height(Spacing.xl))
        ScreenTitle(
            title = stringResource(step.titleRes),
            subtitle = if (step == OnboardingStep.WELCOME) {
                stringResource(R.string.onboarding_subtitle)
            } else {
                null
            },
        )
        Spacer(Modifier.height(Spacing.lg))

        when (step) {
            OnboardingStep.WELCOME -> SectionCard {
                Text(
                    text = stringResource(R.string.onboarding_welcome_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            OnboardingStep.ACCOUNT -> SectionCard {
                Text(
                    text = stringResource(R.string.onboarding_account_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            OnboardingStep.DEVICE -> SectionCard {
                Text(
                    text = stringResource(R.string.onboarding_device_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.onboarding_register_later),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OnboardingStep.PERMISSIONS -> SectionCard {
                Text(
                    text = stringResource(R.string.onboarding_permission_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.md))
                OutlinedButton(
                    onClick = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.SEND_SMS,
                                Manifest.permission.READ_PHONE_STATE,
                            ),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (permissionRequested) {
                            stringResource(R.string.common_refresh)
                        } else {
                            stringResource(R.string.onboarding_grant_permission)
                        },
                    )
                }
            }

            OnboardingStep.SIM -> SectionCard {
                Text(
                    text = stringResource(R.string.onboarding_sim_step_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.onboarding_sim_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OnboardingStep.LIMITS -> {
                SectionCard(title = stringResource(R.string.onboarding_sim_title)) {
                    Text(
                        text = stringResource(R.string.onboarding_sim_body),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(Spacing.md))
                SectionCard(title = stringResource(R.string.onboarding_limits_title)) {
                    Text(
                        text = stringResource(R.string.onboarding_limits_body),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(Spacing.md))
                SectionCard(title = stringResource(R.string.onboarding_costs_title)) {
                    Text(
                        text = stringResource(R.string.onboarding_costs_body),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(Spacing.lg))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Checkbox(checked = accepted, onCheckedChange = { accepted = it })
                    Spacer(Modifier.width(Spacing.sm))
                    Text(
                        text = stringResource(R.string.onboarding_acceptance),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = Spacing.md),
                    )
                }
                Text(
                    text = stringResource(R.string.onboarding_completed_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = Spacing.xl, top = Spacing.xs),
                )
            }

            OnboardingStep.FINISH -> SectionCard {
                Text(
                    text = stringResource(R.string.onboarding_finish_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Spacer(Modifier.height(Spacing.xl))
        if (step == OnboardingStep.FINISH) {
            PrimaryActionButton(
                text = stringResource(R.string.onboarding_finish_action),
                onClick = onContinue,
                enabled = accepted,
            )
        } else {
            PrimaryActionButton(
                text = stringResource(R.string.onboarding_next),
                onClick = { stepIndex = (stepIndex + 1).coerceAtMost(steps.lastIndex) },
                enabled = step != OnboardingStep.LIMITS || accepted,
            )
        }
        if (stepIndex > 0) {
            Spacer(Modifier.height(Spacing.sm))
            OutlinedButton(
                onClick = { stepIndex -= 1 },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.onboarding_back))
            }
        }
        Spacer(Modifier.height(Spacing.xl))
    }
}

@Composable
private fun StepBar(total: Int, current: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        repeat(total) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .background(
                        color = if (index <= current) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(2.dp),
                    ),
            )
        }
    }
}