package com.jaquisoft.jaquisms.features.update

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.update.UpdateError
import com.jaquisoft.jaquisms.core.update.UpdateState
import kotlin.math.roundToInt

@Composable
fun UpdateDialog(
    state: UpdateState,
    language: String,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (state) {
        is UpdateState.Available -> AvailableDialog(state, language, onDownload, onDismiss)
        is UpdateState.Downloading -> DownloadingDialog(state)
        is UpdateState.Ready -> ReadyDialog(state, onInstall, onDismiss)
        is UpdateState.Failed -> FailedDialog(state.reason, onRetry, onDismiss)
        else -> Unit
    }
}

@Composable
private fun AvailableDialog(
    state: UpdateState.Available,
    language: String,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.update_available_title)) },
        text = {
            Column {
                Text(stringResource(R.string.update_version_available, state.version))
                state.sizeBytes?.let { bytes ->
                    Spacer(Modifier.height(Spacing.xs))
                    Text(
                        text = stringResource(
                            R.string.update_size,
                            Formatter.formatShortFileSize(LocalContext.current, bytes),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val notes = state.notesFor(language)
                if (notes.isNotEmpty()) {
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        text = stringResource(R.string.update_whats_new),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(Modifier.height(Spacing.xs))
                    Column(
                        Modifier
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        notes.forEach { note ->
                            Text(
                                text = "• $note",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDownload) {
                Text(stringResource(R.string.update_download_install))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.update_later))
            }
        },
    )
}

@Composable
private fun DownloadingDialog(state: UpdateState.Downloading) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.update_downloading_title, state.version)) },
        text = {
            Column {
                if (state.progress < 0f) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(Spacing.xs))
                    Text(
                        text = stringResource(
                            R.string.update_percent,
                            (state.progress * 100).roundToInt(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {},
    )
}

@Composable
private fun ReadyDialog(
    state: UpdateState.Ready,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.update_ready_title)) },
        text = {
            Column {
                Text(stringResource(R.string.update_version_available, state.version))
                if (state.needsPermission) {
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        text = stringResource(R.string.update_permission_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onInstall) {
                Text(stringResource(R.string.update_install))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.update_close))
            }
        },
    )
}

@Composable
private fun FailedDialog(reason: UpdateError, onRetry: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.update_error_title)) },
        text = {
            Text(
                text = stringResource(
                    when (reason) {
                        UpdateError.NETWORK -> R.string.update_error_network
                        UpdateError.DOWNLOAD -> R.string.update_error_download
                        UpdateError.CHECKSUM -> R.string.update_error_checksum
                        UpdateError.INSTALLER -> R.string.update_error_installer
                    },
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = onRetry) {
                Text(stringResource(R.string.update_retry))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.update_close))
            }
        },
    )
}
