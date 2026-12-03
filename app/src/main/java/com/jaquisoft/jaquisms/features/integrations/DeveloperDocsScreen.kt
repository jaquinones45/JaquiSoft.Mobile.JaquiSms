package com.jaquisoft.jaquisms.features.integrations

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.PendingNotice
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class DeveloperDocsViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    deviceContext: com.jaquisoft.jaquisms.core.deviceauth.DeviceContextManager,
) : ViewModel() {

    val apiBaseUrl: StateFlow<String> = settingsRepository.settings
        .map { AuthApiProvider.resolveBaseUrl(it.apiBaseUrl).trimEnd('/') }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val deviceId: StateFlow<String?> = deviceContext.link
        .map { it?.deviceId }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

/** Public Swagger UI is served outside the versioned prefix: {origin}/api/docs. */
internal fun swaggerUrl(baseUrl: String): String {
    val origin = baseUrl.trimEnd('/').removeSuffix("/api/v1").trimEnd('/')
    return "$origin/api/docs"
}

@Composable
fun DeveloperDocsScreen(
    onBack: () -> Unit,
    viewModel: DeveloperDocsViewModel = hiltViewModel(),
) {
    val baseUrl by viewModel.apiBaseUrl.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var openFailed by remember { mutableStateOf(false) }
    val swagger = swaggerUrl(baseUrl)

    DetailScaffold(title = stringResource(R.string.docs_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            Text(
                text = stringResource(R.string.docs_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.lg))

            SectionCard(title = stringResource(R.string.docs_base_url)) {
                InfoRow(label = stringResource(R.string.integrations_api_url), value = baseUrl)
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    text = stringResource(R.string.docs_base_url_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.docs_auth_title)) {
                Text(
                    text = stringResource(R.string.docs_auth_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    text = stringResource(R.string.docs_auth_admin),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = stringResource(R.string.docs_auth_api_key),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = stringResource(R.string.docs_auth_device),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.docs_endpoints_title)) {
                Text(
                    text = stringResource(R.string.docs_endpoints_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.sm))
                CodeBlock(
                    """
                    POST   /api/v1/sms/send
                    GET    /api/v1/sms
                    GET    /api/v1/sms/{messageId}
                    GET    /api/v1/sms/{messageId}/events
                    POST   /api/v1/sms/{messageId}/cancel
                    GET    /api/v1/devices
                    GET    /api/v1/devices/{deviceId}
                    GET    /api/v1/devices/{deviceId}/status
                    GET    /api/v1/devices/{deviceId}/sims
                    GET    /api/v1/usage/summary
                    GET    /api/v1/usage/timeseries
                    GET    /api/v1/integrations/verify
                    """.trimIndent(),
                )
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.docs_errors_title)) {
                Text(
                    text = stringResource(R.string.docs_errors_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Spacing.sm))
                CodeBlock(
                    """
                    {
                      "type": "https://jaquisms.dev/errors/INVALID_PHONE_NUMBER",
                      "title": "INVALID_PHONE_NUMBER",
                      "status": 422,
                      "code": "INVALID_PHONE_NUMBER",
                      "detail": "El número debe estar en formato E.164.",
                      "requestId": "req_..."
                    }
                    """.trimIndent(),
                )
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.docs_rate_title)) {
                Text(
                    text = stringResource(R.string.docs_rate_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.docs_idem_title)) {
                Text(
                    text = stringResource(R.string.docs_idem_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard(title = stringResource(R.string.docs_webhooks_title)) {
                Text(
                    text = stringResource(R.string.docs_webhooks_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Spacer(Modifier.height(Spacing.md))
            OutlinedButton(
                onClick = {
                    openFailed = false
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(swagger)))
                    } catch (_: ActivityNotFoundException) {
                        openFailed = true
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.docs_swagger))
            }
            if (openFailed) {
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    text = stringResource(R.string.docs_open_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(Spacing.md))
            PendingNotice(text = stringResource(R.string.docs_sandbox_note))
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

@Composable
internal fun CodeBlock(code: String) {
    SelectionContainer {
        Text(
            text = code,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
        )
    }
}