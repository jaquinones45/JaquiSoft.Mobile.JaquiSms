package com.jaquisoft.jaquisms.features.playground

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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing

@Composable
fun PlaygroundScreen(
    onBack: () -> Unit,
    viewModel: PlaygroundViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val baseUrl by viewModel.baseUrl.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var menuOpen by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }

    val curl = PlaygroundPolicy.toCurl(
        endpoint = state.endpoint,
        baseUrl = baseUrl,
        deviceId = state.deviceId,
        messageId = state.messageId,
        body = state.body,
    )

    DetailScaffold(title = stringResource(R.string.playground_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                text = stringResource(R.string.playground_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.playground_warning),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )

            OutlinedTextField(
                value = state.apiKey,
                onValueChange = viewModel::setApiKey,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.playground_api_key)) },
                visualTransformation = PasswordVisualTransformation(),
            )

            Box {
                OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("${state.endpoint.method}  ${state.endpoint.pathTemplate}")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    PlaygroundEndpoint.entries.forEach { endpoint ->
                        DropdownMenuItem(
                            text = { Text(endpoint.label()) },
                            onClick = {
                                menuOpen = false
                                viewModel.selectEndpoint(endpoint)
                            },
                        )
                    }
                }
            }

            if (state.endpoint.needsDeviceId) {
                OutlinedTextField(
                    value = state.deviceId,
                    onValueChange = viewModel::setDeviceId,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.playground_device_id)) },
                )
            }
            if (state.endpoint.needsMessageId) {
                OutlinedTextField(
                    value = state.messageId,
                    onValueChange = viewModel::setMessageId,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.playground_message_id)) },
                )
            }
            if (state.endpoint.hasJsonBody) {
                OutlinedTextField(
                    value = state.body,
                    onValueChange = viewModel::setBody,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.playground_body)) },
                    minLines = 6,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            }

            state.validationError?.let { error ->
                Text(
                    text = error.message(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            PrimaryActionButton(
                text = stringResource(R.string.playground_execute),
                onClick = viewModel::execute,
                loading = state.running,
            )

            state.result?.let { result ->
                SectionCard(title = stringResource(R.string.playground_result)) {
                    if (result.error != null) {
                        Text(
                            text = stringResource(R.string.playground_network_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text(
                            text = stringResource(
                                R.string.playground_status,
                                result.statusCode ?: 0,
                                result.durationMs,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(Spacing.sm))
                        SelectionContainer {
                            Text(
                                text = result.body.ifBlank { "—" },
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }

            SectionCard(title = stringResource(R.string.playground_curl)) {
                SelectionContainer {
                    Text(
                        text = curl,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Spacer(Modifier.height(Spacing.sm))
                Row {
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(curl))
                            copied = true
                        },
                    ) {
                        Text(
                            stringResource(
                                if (copied) R.string.playground_copied else R.string.playground_copy,
                            ),
                        )
                    }
                }
            }
        }
    }

    if (state.confirmLiveSend) {
        AlertDialog(
            onDismissRequest = viewModel::dismissLiveSend,
            title = { Text(stringResource(R.string.playground_confirm_title)) },
            text = { Text(stringResource(R.string.playground_confirm_body)) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmLiveSend) {
                    Text(stringResource(R.string.playground_confirm_send))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissLiveSend) {
                    Text(stringResource(R.string.playground_cancel))
                }
            },
        )
    }
}

@Composable
private fun PlaygroundEndpoint.label(): String = stringResource(
    when (this) {
        PlaygroundEndpoint.VALIDATE -> R.string.playground_endpoint_validate
        PlaygroundEndpoint.DEVICES -> R.string.playground_endpoint_devices
        PlaygroundEndpoint.DEVICE_STATUS -> R.string.playground_endpoint_device_status
        PlaygroundEndpoint.ESTIMATE -> R.string.playground_endpoint_estimate
        PlaygroundEndpoint.SEND -> R.string.playground_endpoint_send
        PlaygroundEndpoint.MESSAGE -> R.string.playground_endpoint_message
        PlaygroundEndpoint.MESSAGE_EVENTS -> R.string.playground_endpoint_message_events
        PlaygroundEndpoint.USAGE -> R.string.playground_endpoint_usage
    },
)

@Composable
private fun PlaygroundValidationError.message(): String = stringResource(
    when (this) {
        PlaygroundValidationError.INVALID_KEY -> R.string.playground_error_key
        PlaygroundValidationError.MISSING_DEVICE -> R.string.playground_error_device
        PlaygroundValidationError.MISSING_MESSAGE -> R.string.playground_error_message
        PlaygroundValidationError.EMPTY_BODY -> R.string.playground_error_body
        PlaygroundValidationError.BODY_TOO_LARGE -> R.string.playground_error_body_size
        PlaygroundValidationError.INVALID_JSON -> R.string.playground_error_json
    },
)
