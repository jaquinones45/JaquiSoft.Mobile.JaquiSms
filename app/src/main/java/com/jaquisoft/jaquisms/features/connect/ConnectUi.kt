package com.jaquisoft.jaquisms.features.connect

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.InlineError
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.domain.model.ConnectApplication
import com.jaquisoft.jaquisms.domain.model.ConnectConnectionInfo
import com.jaquisoft.jaquisms.domain.model.ConnectConnectionStatus
import com.jaquisoft.jaquisms.domain.model.ConnectDeviceRef
import com.jaquisoft.jaquisms.domain.model.ConnectRequestStatus
import com.jaquisoft.jaquisms.domain.model.ConnectSimRef
import com.jaquisoft.jaquisms.features.auth.message

const val CONNECT_PERMISSION = "connect:manage"
const val DEVICES_MANAGE_PERMISSION = "devices:manage"

@Composable
fun ConnectConnectionStatus.label(): String = when (this) {
    ConnectConnectionStatus.PROVISIONING -> stringResource(R.string.connect_status_provisioning)
    ConnectConnectionStatus.VERIFYING -> stringResource(R.string.connect_status_verifying)
    ConnectConnectionStatus.ACTIVE -> stringResource(R.string.connect_status_active)
    ConnectConnectionStatus.DEGRADED -> stringResource(R.string.connect_status_degraded)
    ConnectConnectionStatus.PAUSED -> stringResource(R.string.connect_status_paused)
    ConnectConnectionStatus.SUSPENDED -> stringResource(R.string.connect_status_suspended)
    ConnectConnectionStatus.REVOKING -> stringResource(R.string.connect_status_revoking)
    ConnectConnectionStatus.REVOKED -> stringResource(R.string.connect_status_revoked)
    ConnectConnectionStatus.FAILED -> stringResource(R.string.connect_status_failed)
    ConnectConnectionStatus.UNKNOWN -> stringResource(R.string.connect_status_unknown)
}

fun ConnectConnectionStatus.tone(): StatusTone = when (this) {
    ConnectConnectionStatus.ACTIVE -> StatusTone.SUCCESS
    ConnectConnectionStatus.DEGRADED -> StatusTone.WARNING
    ConnectConnectionStatus.PAUSED -> StatusTone.WARNING
    ConnectConnectionStatus.PROVISIONING,
    ConnectConnectionStatus.VERIFYING,
    ConnectConnectionStatus.REVOKING,
    -> StatusTone.NEUTRAL
    ConnectConnectionStatus.SUSPENDED,
    ConnectConnectionStatus.REVOKED,
    ConnectConnectionStatus.FAILED,
    -> StatusTone.ERROR
    ConnectConnectionStatus.UNKNOWN -> StatusTone.NEUTRAL
}

@Composable
fun ConnectRequestStatus.label(): String = when (this) {
    ConnectRequestStatus.CREATED -> stringResource(R.string.connect_request_status_created)
    ConnectRequestStatus.PENDING_DEVICE -> stringResource(R.string.connect_request_status_pending_device)
    ConnectRequestStatus.PENDING_APPROVAL -> stringResource(R.string.connect_request_status_pending_approval)
    ConnectRequestStatus.APPROVED -> stringResource(R.string.connect_request_status_approved)
    ConnectRequestStatus.PROVISIONING -> stringResource(R.string.connect_request_status_provisioning)
    ConnectRequestStatus.VERIFYING -> stringResource(R.string.connect_request_status_verifying)
    ConnectRequestStatus.CONNECTED -> stringResource(R.string.connect_request_status_connected)
    ConnectRequestStatus.REJECTED -> stringResource(R.string.connect_request_status_rejected)
    ConnectRequestStatus.CANCELLED -> stringResource(R.string.connect_request_status_cancelled)
    ConnectRequestStatus.EXPIRED -> stringResource(R.string.connect_request_status_expired)
    ConnectRequestStatus.FAILED -> stringResource(R.string.connect_request_status_failed)
    ConnectRequestStatus.UNKNOWN -> stringResource(R.string.connect_request_status_unknown)
}

fun ConnectRequestStatus.tone(): StatusTone = when (this) {
    ConnectRequestStatus.CONNECTED -> StatusTone.SUCCESS
    ConnectRequestStatus.REJECTED,
    ConnectRequestStatus.EXPIRED,
    ConnectRequestStatus.FAILED,
    -> StatusTone.ERROR
    ConnectRequestStatus.CANCELLED -> StatusTone.WARNING
    else -> StatusTone.NEUTRAL
}

@Composable
fun connectApplicationName(application: ConnectApplication): String =
    application.name.ifBlank { "JaquiLead" }

@Composable
fun connectDeviceName(device: ConnectDeviceRef?): String =
    device?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.common_unknown)

@Composable
fun connectSimName(sim: ConnectSimRef?): String =
    sim?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.connect_authorize_no_sim)

@Composable
fun ConnectAppHeader(
    application: ConnectApplication,
    status: ConnectConnectionStatus? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (application.code.equals("JAQUILEAD", ignoreCase = true)) {
            Image(
                painter = painterResource(R.drawable.logo_jaquilead),
                contentDescription = null,
                modifier = Modifier.size(Spacing.xxl),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = connectApplicationName(application),
                style = MaterialTheme.typography.titleSmall,
            )
            if (status != null) {
                StatusChip(text = status.label(), tone = status.tone())
            }
        }
    }
}

/**
 * JaquiLead section shown on the Connection screen: links to the Connect flow
 * and summarizes the managed accounts without removing the manual setup UI.
 */
@Composable
fun JaquiLeadConnectSection(
    connections: List<ConnectConnectionInfo>,
    loading: Boolean,
    error: AppErrorCode?,
    canConnect: Boolean,
    onLink: () -> Unit,
    onViewAll: () -> Unit,
    onOpenConnection: (String) -> Unit,
    onRetry: () -> Unit,
) {
    SectionCard(title = stringResource(R.string.connection_jaquilead_title)) {
        Text(
            text = stringResource(R.string.connection_jaquilead_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.sm))
        if (canConnect) {
            PrimaryActionButton(
                text = stringResource(R.string.connection_jaquilead_cta),
                onClick = onLink,
            )
        } else {
            Text(
                text = stringResource(R.string.connection_jaquilead_readonly),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Spacer(Modifier.height(Spacing.md))

    SectionCard(title = stringResource(R.string.connection_jaquilead_managed_title)) {
        if (!canConnect) {
            Text(
                text = stringResource(R.string.connection_jaquilead_readonly),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            when {
                loading && connections.isEmpty() -> Text(
                    text = stringResource(R.string.connection_jaquilead_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                error != null && connections.isEmpty() -> InlineError(
                    text = error.message(),
                    retryLabel = stringResource(R.string.common_retry),
                    onRetry = onRetry,
                )

                connections.isEmpty() -> Text(
                    text = stringResource(R.string.connection_jaquilead_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                else -> {
                    connections.forEach { connection ->
                        ManagedConnectionRow(
                            connection = connection,
                            onClick = { onOpenConnection(connection.id) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(Spacing.xs))
            TextButton(onClick = onViewAll, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.connection_jaquilead_manage_cta))
            }
        }
    }
}

@Composable
private fun ManagedConnectionRow(
    connection: ConnectConnectionInfo,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = connectApplicationName(connection.application),
                style = MaterialTheme.typography.titleSmall,
            )
            val detail = listOfNotNull(
                connection.device?.name?.takeIf { it.isNotBlank() },
                connection.sim?.name?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (detail.isNotBlank()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        StatusChip(text = connection.status.label(), tone = connection.status.tone())
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(Spacing.lg),
        )
    }
}
