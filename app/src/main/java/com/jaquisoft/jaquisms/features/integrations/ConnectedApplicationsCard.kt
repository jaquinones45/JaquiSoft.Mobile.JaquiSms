package com.jaquisoft.jaquisms.features.integrations

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.InlineError
import com.jaquisoft.jaquisms.core.designsystem.LoadingState
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusChip
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.utils.TimeFormat
import com.jaquisoft.jaquisms.domain.model.ApiKeyEnvironment
import com.jaquisoft.jaquisms.domain.model.ApiKeyStatus
import com.jaquisoft.jaquisms.domain.model.IntegrationApplication
import com.jaquisoft.jaquisms.features.auth.message
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit

private val jaquiLeadName = Regex("\\bjaqui[ -]*lead\\b", RegexOption.IGNORE_CASE)

@Composable
internal fun ConnectedApplicationsCard(
    applications: List<IntegrationApplication>,
    loading: Boolean,
    error: AppErrorCode?,
    onOpenKey: ((String) -> Unit)?,
    onRetry: () -> Unit,
) {
    SectionCard(title = stringResource(R.string.connection_apps_title)) {
        when {
            loading && applications.isEmpty() -> LoadingState(stringResource(R.string.detail_loading))
            error != null -> InlineError(
                text = error.message(),
                retryLabel = stringResource(R.string.common_retry),
                onRetry = onRetry,
            )
        }
        if ((!loading && error == null) || applications.isNotEmpty()) {
            val listed = applications.sortedByDescending { it.isJaquiLead() }
            if (listed.none { it.isJaquiLead() && it.environment == ApiKeyEnvironment.LIVE }) {
                ApplicationHeader(
                    name = "JaquiLead",
                    jaquiLead = true,
                    status = stringResource(R.string.connection_app_not_connected),
                    tone = StatusTone.NEUTRAL,
                )
                if (listed.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = Spacing.sm))
            }
            listed.forEachIndexed { index, app ->
                if (index > 0) HorizontalDivider(Modifier.padding(vertical = Spacing.sm))
                ApplicationRow(app, onOpenKey?.let { open -> { open(app.id) } })
            }
        }
    }
}

@Composable
private fun ApplicationRow(app: IntegrationApplication, onOpen: (() -> Unit)?) {
    val jaquiLead = app.isJaquiLead()
    val status = if (app.expiresAt.toInstantOrNull()?.isAfter(Instant.now()) == false &&
        app.status == ApiKeyStatus.ACTIVE
    ) ApiKeyStatus.EXPIRED else app.status
    val (label, tone) = when {
        status != ApiKeyStatus.ACTIVE -> status.label() to status.tone()
        jaquiLead && app.jaquiLeadDetectedAt == null ->
            stringResource(R.string.connection_app_unconfirmed) to StatusTone.WARNING
        app.lastUsedAt == null -> stringResource(R.string.connection_app_waiting) to StatusTone.WARNING
        else -> stringResource(R.string.connection_app_connected) to StatusTone.SUCCESS
    }
    val connectedAt = if (jaquiLead) app.jaquiLeadDetectedAt else app.integrationConnectedAt
    val latestActivity = listOfNotNull(app.updatedAt, app.integrationLastUsedAt, app.lastUsedAt)
        .maxByOrNull { it.toInstantOrNull() ?: Instant.MIN }
    val rowModifier = Modifier.fillMaxWidth()
    Column(
        modifier = if (onOpen != null) rowModifier.clickable(onClick = onOpen) else rowModifier,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        ApplicationHeader(
            name = if (jaquiLead) "JaquiLead" else app.name,
            jaquiLead = jaquiLead,
            status = label,
            tone = tone,
            logoUrl = app.logoUrl,
        )
        if (jaquiLead && !app.name.equals("JaquiLead", ignoreCase = true)) {
            Text(app.name, style = MaterialTheme.typography.bodySmall)
        }
        if (app.environment == ApiKeyEnvironment.TEST) {
            StatusChip(text = app.environment.label(), tone = StatusTone.NEUTRAL)
        }
        InfoRow(stringResource(R.string.connection_app_connected_at), displayDate(connectedAt))
        InfoRow(stringResource(R.string.connection_app_last_activity), displayDate(latestActivity))
    }
}

@Composable
private fun ApplicationHeader(
    name: String,
    jaquiLead: Boolean,
    status: String,
    tone: StatusTone,
    logoUrl: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ApplicationLogo(name, jaquiLead, logoUrl)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(name, style = MaterialTheme.typography.titleSmall)
            StatusChip(text = status, tone = tone)
        }
    }
}

@Composable
private fun ApplicationLogo(name: String, jaquiLead: Boolean, url: String?) {
    val size = Modifier.size(Spacing.xxl)
    if (jaquiLead) {
        Image(painterResource(R.drawable.logo_jaquilead), null, size)
        return
    }
    var logo by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        logo = url?.let { withContext(Dispatchers.IO) { loadApplicationLogo(it) } }
    }
    val image = logo
    if (image != null) {
        Image(image, null, size, contentScale = ContentScale.Fit)
    } else {
        Box(
            modifier = size.background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(Spacing.sm)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name.trim().take(1).uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

private val logoClient = OkHttpClient.Builder()
    .followRedirects(false)
    .callTimeout(5, TimeUnit.SECONDS)
    .build()

internal fun isApplicationLogoUrl(value: String): Boolean = value.length <= 500 &&
    value.toHttpUrlOrNull()?.let { it.isHttps && it.username.isEmpty() && it.password.isEmpty() } == true

private fun loadApplicationLogo(url: String): ImageBitmap? {
    if (!isApplicationLogoUrl(url)) return null
    return try {
        logoClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
            val body = response.body ?: return null
            if (!response.isSuccessful || body.contentType()?.type != "image") return null
            val source = body.source()
            if (source.request(256 * 1024L + 1)) return null
            val bytes = source.readByteArray()
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            val dimension = maxOf(options.outWidth, options.outHeight)
            if (dimension !in 1..4096) return null
            options.inJustDecodeBounds = false
            options.inSampleSize = 1
            while (dimension / options.inSampleSize > 128) {
                options.inSampleSize *= 2
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
        }
    } catch (_: IOException) {
        null
    }
}

private fun IntegrationApplication.isJaquiLead() =
    jaquiLeadDetectedAt != null || jaquiLeadName.containsMatchIn(name)

private fun String?.toInstantOrNull(): Instant? = this?.let { runCatching { Instant.parse(it) }.getOrNull() }

@Composable
private fun displayDate(value: String?): String = TimeFormat.isoDateTime(value).ifBlank {
    stringResource(R.string.connection_app_date_unavailable)
}
