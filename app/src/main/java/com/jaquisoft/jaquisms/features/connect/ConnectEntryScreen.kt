package com.jaquisoft.jaquisms.features.connect

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SecondaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ConnectEntryViewModel @Inject constructor(
    private val flowStore: ConnectFlowStore,
) : ViewModel() {
    fun prepareScan() = flowStore.clear()

    fun prepareManual() = flowStore.clear()

    /** Stores a pasted link or raw `jqc_` token transiently; returns false if invalid. */
    fun acceptLink(raw: String): Boolean {
        val token = ConnectLinkParser.extractIdentifier(raw) ?: return false
        flowStore.put(ConnectIdentifier.Token(token))
        return true
    }
}

@Composable
fun ConnectEntryScreen(
    onBack: () -> Unit,
    onScanQr: () -> Unit,
    onManualCode: () -> Unit,
    onLinkAccepted: () -> Unit,
    onOpenConnections: () -> Unit,
    viewModel: ConnectEntryViewModel = hiltViewModel(),
) {
    var linkInput by remember { mutableStateOf("") }
    var linkError by remember { mutableStateOf(false) }

    DetailScaffold(
        title = stringResource(R.string.connect_entry_title),
        onBack = onBack,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            Text(
                text = stringResource(R.string.connect_entry_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.lg))

            SectionCard(title = stringResource(R.string.connect_entry_scan_title)) {
                Text(
                    text = stringResource(R.string.connect_entry_scan_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.md))
                PrimaryActionButton(
                    text = stringResource(R.string.connect_entry_scan_cta),
                    onClick = {
                        viewModel.prepareScan()
                        onScanQr()
                    },
                )
            }
            Spacer(Modifier.height(Spacing.md))

            SectionCard(title = stringResource(R.string.connect_entry_manual_title)) {
                Text(
                    text = stringResource(R.string.connect_entry_manual_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.md))
                SecondaryActionButton(
                    text = stringResource(R.string.connect_entry_manual_cta),
                    onClick = {
                        viewModel.prepareManual()
                        onManualCode()
                    },
                )
            }
            Spacer(Modifier.height(Spacing.md))

            SectionCard(title = stringResource(R.string.connect_entry_link_title)) {
                Text(
                    text = stringResource(R.string.connect_entry_link_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.sm))
                OutlinedTextField(
                    value = linkInput,
                    onValueChange = {
                        linkInput = it
                        linkError = false
                    },
                    label = { Text(stringResource(R.string.connect_entry_link_label)) },
                    singleLine = true,
                    isError = linkError,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (linkError) {
                    Spacer(Modifier.height(Spacing.xs))
                    Text(
                        text = stringResource(R.string.connect_entry_invalid_link),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(Spacing.sm))
                PrimaryActionButton(
                    text = stringResource(R.string.connect_entry_link_cta),
                    enabled = linkInput.isNotBlank(),
                    onClick = {
                        if (viewModel.acceptLink(linkInput)) {
                            linkInput = ""
                            linkError = false
                            onLinkAccepted()
                        } else {
                            linkError = true
                        }
                    },
                )
            }
            Spacer(Modifier.height(Spacing.md))

            Text(
                text = stringResource(R.string.connect_entry_expiry_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.lg))
            OutlinedButton(
                onClick = onOpenConnections,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.connect_entry_connections_cta))
            }
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}
