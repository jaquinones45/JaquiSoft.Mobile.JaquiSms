package com.jaquisoft.jaquisms.features.connect

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.ConnectRepository
import com.jaquisoft.jaquisms.features.auth.message
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConnectManualUiState(
    val code: String = "",
    val submitting: Boolean = false,
    val formatError: Boolean = false,
    val error: AppErrorCode? = null,
    val resolved: Boolean = false,
)

@HiltViewModel
class ConnectManualCodeViewModel @Inject constructor(
    private val repository: ConnectRepository,
    private val flowStore: ConnectFlowStore,
) : ViewModel() {

    private val _state = MutableStateFlow(ConnectManualUiState())
    val state: StateFlow<ConnectManualUiState> = _state.asStateFlow()

    fun onCodeChange(raw: String) {
        _state.update {
            it.copy(code = ConnectCode.formatInput(raw), formatError = false, error = null)
        }
    }

    fun submit() {
        val current = _state.value
        if (current.submitting || current.resolved) return
        val normalized = ConnectCode.normalize(current.code)
        if (normalized == null) {
            _state.update { it.copy(formatError = true) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(submitting = true, error = null, formatError = false) }
            when (val result = repository.resolve(code = normalized)) {
                is ApiResult.Success -> {
                    flowStore.put(ConnectIdentifier.Code(normalized))
                    _state.update { it.copy(submitting = false, code = normalized, resolved = true) }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(submitting = false, error = result.error.code)
                }
            }
        }
    }

    fun consumeResolved() = _state.update { it.copy(resolved = false) }
}

@Composable
fun ConnectManualCodeScreen(
    onBack: () -> Unit,
    onResolved: () -> Unit,
    viewModel: ConnectManualCodeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.resolved) {
        if (state.resolved) {
            viewModel.consumeResolved()
            onResolved()
        }
    }

    DetailScaffold(
        title = stringResource(R.string.connect_manual_title),
        onBack = onBack,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            SectionCard {
                Text(
                    text = stringResource(R.string.connect_manual_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.md))
                OutlinedTextField(
                    value = state.code,
                    onValueChange = viewModel::onCodeChange,
                    label = { Text(stringResource(R.string.connect_manual_label)) },
                    singleLine = true,
                    isError = state.formatError || state.error != null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        keyboardType = KeyboardType.Ascii,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.formatError) {
                    Spacer(Modifier.height(Spacing.xs))
                    Text(
                        text = stringResource(R.string.connect_manual_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                state.error?.let { error ->
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        text = error.message(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(Spacing.md))
                PrimaryActionButton(
                    text = stringResource(R.string.connect_manual_submit),
                    onClick = viewModel::submit,
                    enabled = state.code.isNotBlank(),
                    loading = state.submitting,
                )
            }
            Spacer(Modifier.height(Spacing.md))
            Text(
                text = stringResource(R.string.connect_entry_expiry_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
