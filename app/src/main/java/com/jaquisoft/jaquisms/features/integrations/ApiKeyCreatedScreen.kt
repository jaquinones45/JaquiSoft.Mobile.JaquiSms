package com.jaquisoft.jaquisms.features.integrations

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.PendingNotice
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.ScreenTitle
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.security.SecureClipboard
import com.jaquisoft.jaquisms.core.security.SecureWindowEffect

@Composable
fun ApiKeyCreatedScreen(
    onDone: () -> Unit,
    viewModel: ApiKeyCreatedViewModel = hiltViewModel(),
) {
    SecureWindowEffect()
    val issued by viewModel.issued.collectAsStateWithLifecycle()
    val apiBaseUrl by viewModel.apiBaseUrl.collectAsStateWithLifecycle()
    val current = issued
    var copied by remember { mutableStateOf<String?>(null) }
    var lastSensitive by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    DisposableEffect(Unit) {
        onDispose { lastSensitive?.let { SecureClipboard.clearIfMatches(context, it) } }
    }

    fun copy(tag: String, value: String, sensitive: Boolean) {
        SecureClipboard.copy(
            context = context,
            label = context.getString(R.string.apikey_created_clip_label),
            value = value,
            sensitive = sensitive,
        )
        if (sensitive) lastSensitive = value
        copied = tag
    }

    BackHandler {
        viewModel.discard()
        onDone()
    }

    if (current == null) {
        Column(modifier = Modifier.fillMaxSize().padding(Spacing.xl)) {
            ScreenTitle(title = stringResource(R.string.apikey_created_title))
            Spacer(Modifier.height(Spacing.lg))
            PendingNotice(text = stringResource(R.string.apikey_created_unavailable))
            Spacer(Modifier.height(Spacing.lg))
            PrimaryActionButton(
                text = stringResource(R.string.common_close),
                onClick = onDone,
            )
        }
        return
    }

    val key = current
    val config = remember(key, apiBaseUrl) { viewModel.jsonConfig(key, apiBaseUrl) }
    val deviceId = key.apiKey.allowedDeviceIds.firstOrNull()
    val simId = key.apiKey.allowedSimIds.firstOrNull()
    var confirmed by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xl),
    ) {
        ScreenTitle(
            title = stringResource(R.string.apikey_created_title),
            subtitle = stringResource(R.string.apikey_created_subtitle),
        )
        Spacer(Modifier.height(Spacing.lg))

        Text(
            text = stringResource(R.string.apikey_created_warning),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.height(Spacing.lg))

        SectionCard(title = stringResource(R.string.apikey_created_details)) {
            InfoRow(label = stringResource(R.string.apikey_field_name), value = key.apiKey.name)
            InfoRow(
                label = stringResource(R.string.apikey_created_environment),
                value = key.apiKey.environment.labelValue(),
            )
            InfoRow(
                label = stringResource(R.string.integrations_api_url),
                value = apiBaseUrl,
            )
            if (deviceId != null) {
                InfoRow(label = stringResource(R.string.device_id_label), value = deviceId)
            }
            if (simId != null) {
                InfoRow(label = stringResource(R.string.integrations_sim_id), value = simId)
            }
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = stringResource(R.string.apikey_created_key),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.xs))
            SelectionContainer {
                Text(
                    text = key.value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Spacer(Modifier.height(Spacing.sm))
            TextButton(onClick = { copy("key", key.value, sensitive = true) }) {
                Text(
                    if (copied == "key") {
                        stringResource(R.string.apikey_created_copied)
                    } else {
                        stringResource(R.string.apikey_created_copy_key)
                    },
                )
            }
            TextButton(onClick = { copy("json", config, sensitive = true) }) {
                Text(
                    if (copied == "json") {
                        stringResource(R.string.apikey_created_copied)
                    } else {
                        stringResource(R.string.apikey_created_copy_json)
                    },
                )
            }
        }

        Spacer(Modifier.height(Spacing.md))
        Row(modifier = Modifier.fillMaxWidth()) {
            TextButton(
                onClick = { copy("url", apiBaseUrl, sensitive = false) },
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    if (copied == "url") {
                        stringResource(R.string.apikey_created_copied)
                    } else {
                        stringResource(R.string.apikey_created_copy_url)
                    },
                )
            }
            if (deviceId != null) {
                TextButton(
                    onClick = { copy("device", deviceId, sensitive = false) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        if (copied == "device") {
                            stringResource(R.string.apikey_created_copied)
                        } else {
                            stringResource(R.string.apikey_created_copy_device)
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.apikey_created_json)) {
            SelectionContainer {
                Text(
                    text = config,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = stringResource(R.string.apikey_created_json_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(Spacing.md))
        SectionCard(title = stringResource(R.string.apikey_created_instructions_title)) {
            Text(
                text = stringResource(R.string.apikey_created_step_1),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = stringResource(R.string.apikey_created_step_2),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = stringResource(R.string.apikey_created_step_3),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(Spacing.sm))
            val curl = buildString {
                append("curl -X POST \"")
                append(apiBaseUrl)
                append("/integrations/validate\" \\\n")
                append("  -H \"X-API-Key: <TU_API_KEY>\" \\\n")
                append("  -H \"Content-Type: application/json\" \\\n")
                append("  -d '{\"deviceId\": \"")
                append(deviceId ?: "<DEVICE_ID>")
                append("\"}'")
            }
            SelectionContainer {
                Text(
                    text = curl,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        Spacer(Modifier.height(Spacing.md))
        PendingNotice(text = stringResource(R.string.apikey_created_sms_note))

        Spacer(Modifier.height(Spacing.lg))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(selected = confirmed, onClick = { confirmed = !confirmed }),
        ) {
            Checkbox(
                checked = confirmed,
                onCheckedChange = { confirmed = it },
            )
            Text(
                text = stringResource(R.string.apikey_created_confirm),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = Spacing.sm),
            )
        }
        Spacer(Modifier.height(Spacing.md))
        PrimaryActionButton(
            text = stringResource(R.string.apikey_created_continue),
            onClick = {
                viewModel.discard()
                onDone()
            },
            enabled = confirmed,
        )
        Spacer(Modifier.height(Spacing.xl))
    }
}
