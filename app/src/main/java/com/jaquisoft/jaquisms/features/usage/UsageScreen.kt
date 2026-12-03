package com.jaquisoft.jaquisms.features.usage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaquisoft.jaquisms.BuildConfig
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.InlineError
import com.jaquisoft.jaquisms.core.designsystem.MetricTile
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.domain.model.UsageBreakdownEntry
import com.jaquisoft.jaquisms.domain.model.UsageLimits
import com.jaquisoft.jaquisms.domain.model.UsageSeries
import com.jaquisoft.jaquisms.domain.model.UsageSummary
import java.text.NumberFormat
import java.util.Locale

@Composable
fun UsageScreen(
    onBack: () -> Unit,
    viewModel: UsageViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    DetailScaffold(title = stringResource(R.string.usage_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        ) {
            Text(
                text = stringResource(R.string.usage_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.md))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                UsagePeriod.entries.forEach { period ->
                    FilterChip(
                        selected = state.period == period,
                        onClick = { viewModel.selectPeriod(period) },
                        label = {
                            Text(
                                when (period) {
                                    UsagePeriod.DAY -> stringResource(R.string.usage_period_day)
                                    UsagePeriod.MONTH -> stringResource(R.string.usage_period_month)
                                    UsagePeriod.RANGE -> stringResource(R.string.usage_period_range)
                                },
                            )
                        },
                    )
                }
            }

            if (state.error != null) {
                Spacer(Modifier.height(Spacing.sm))
                InlineError(
                    text = state.error ?: "",
                    retryLabel = stringResource(R.string.common_retry),
                    onRetry = viewModel::refresh,
                )
            }

            state.summary?.let { summary ->
                Spacer(Modifier.height(Spacing.md))
                SectionCard(title = stringResource(R.string.usage_totals_title)) {
                    TotalsGrid(summary)
                    Spacer(Modifier.height(Spacing.sm))
                    InfoRow(
                        label = stringResource(R.string.usage_segments),
                        value = (summary.totals.segmentsSent.takeIf { it > 0 }
                            ?: summary.totals.segmentsAccepted).toString(),
                    )
                    summary.month?.let { month ->
                        InfoRow(
                            label = stringResource(R.string.usage_period_month),
                            value = "${month.messagesAccepted} · ${month.segmentsAccepted} seg",
                        )
                    }
                }
                Spacer(Modifier.height(Spacing.md))
                CostCard(summary)
                Spacer(Modifier.height(Spacing.md))
                SectionCard(title = stringResource(R.string.usage_limits_title)) {
                    LimitsRows(summary.limits)
                }
            }

            state.series?.let { series ->
                Spacer(Modifier.height(Spacing.md))
                SectionCard(title = stringResource(R.string.usage_chart_title)) {
                    if (series.items.isEmpty() || series.items.all { it.totals.messagesAccepted == 0 }) {
                        Text(
                            text = stringResource(R.string.usage_chart_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        UsageChart(series)
                        Spacer(Modifier.height(Spacing.sm))
                        Legend()
                        Spacer(Modifier.height(Spacing.xs))
                        Text(
                            text = stringResource(R.string.usage_refresh_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(Spacing.md))
            SectionCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    UsageDimension.entries.forEach { dimension ->
                        FilterChip(
                            selected = state.dimension == dimension,
                            onClick = { viewModel.selectDimension(dimension) },
                            label = {
                                Text(
                                    when (dimension) {
                                        UsageDimension.DEVICE -> stringResource(R.string.usage_breakdown_device)
                                        UsageDimension.SIM -> stringResource(R.string.usage_breakdown_sim)
                                        UsageDimension.API_KEY -> stringResource(R.string.usage_breakdown_apikey)
                                    },
                                )
                            },
                        )
                    }
                }
                Spacer(Modifier.height(Spacing.sm))
                if (state.breakdownItems.isEmpty()) {
                    Text(
                        text = stringResource(R.string.usage_chart_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.breakdownItems.forEach { item ->
                        BreakdownRow(item)
                    }
                }
            }

            Spacer(Modifier.height(Spacing.md))
            OutlinedButton(
                onClick = viewModel::refresh,
                enabled = !state.loading && !state.refreshing,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (state.refreshing) {
                        stringResource(R.string.status_checking)
                    } else {
                        stringResource(R.string.common_refresh)
                    },
                )
            }
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}

@Composable
private fun TotalsGrid(summary: UsageSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            MetricTile(
                label = stringResource(R.string.usage_requests),
                value = summary.totals.messagesAccepted.toString(),
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                label = stringResource(R.string.usage_delivered),
                value = summary.totals.messagesDelivered.toString(),
                modifier = Modifier.weight(1f),
                tone = StatusTone.SUCCESS,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            MetricTile(
                label = stringResource(R.string.usage_failed),
                value = summary.totals.messagesFailed.toString(),
                modifier = Modifier.weight(1f),
                tone = if (summary.totals.messagesFailed > 0) StatusTone.ERROR else null,
            )
            MetricTile(
                label = stringResource(R.string.usage_unknown),
                value = summary.totals.messagesUnknown.toString(),
                modifier = Modifier.weight(1f),
                tone = StatusTone.WARNING,
            )
        }
    }
}

@Composable
private fun CostCard(summary: UsageSummary) {
    val segments = summary.totals.segmentsSent.takeIf { it > 0 } ?: summary.totals.segmentsAccepted
    val rate = BuildConfig.SEGMENT_COST_COP
    val total = segments.toLong() * rate.toLong()
    val formatter = NumberFormat.getIntegerInstance(Locale("es", "CO"))
    SectionCard(title = stringResource(R.string.usage_cost_title)) {
        Text(
            text = stringResource(
                R.string.usage_cost_value,
                formatter.format(total),
                "COP",
            ),
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = stringResource(
                R.string.usage_cost_basis,
                segments,
                formatter.format(rate),
                "COP",
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = stringResource(R.string.usage_cost_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LimitsRows(limits: UsageLimits) {
    val unlimited = stringResource(R.string.usage_limit_none)
    InfoRow(
        label = stringResource(R.string.usage_limit_daily),
        value = limits.dailySegmentLimit?.toString() ?: unlimited,
    )
    InfoRow(
        label = stringResource(R.string.usage_limit_monthly),
        value = limits.monthlySegmentLimit?.toString() ?: unlimited,
    )
    InfoRow(
        label = stringResource(R.string.usage_limit_per_message),
        value = limits.maxSegmentsPerMessage?.toString() ?: unlimited,
    )
    InfoRow(
        label = stringResource(R.string.usage_limit_month),
        value = limits.apiKeyMonthlyLimit?.toString() ?: unlimited,
    )
    if (limits.sendWindowEnabled) {
        InfoRow(
            label = stringResource(R.string.usage_limit_window),
            value = stringResource(
                R.string.usage_limit_window_value,
                limits.sendWindowStartHour,
                limits.sendWindowEndHour,
            ),
        )
    }
    InfoRow(
        label = stringResource(R.string.usage_limit_international),
        value = if (limits.allowInternationalSms) {
            stringResource(R.string.usage_limit_enabled)
        } else {
            stringResource(R.string.usage_limit_disabled)
        },
    )
    limits.note?.takeIf { it.isNotBlank() }?.let { note ->
        Spacer(Modifier.height(Spacing.xs))
        Text(
            text = note,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UsageChart(series: UsageSeries) {
    val success = MaterialTheme.colorScheme.primary
    val failure = MaterialTheme.colorScheme.error
    val track = MaterialTheme.colorScheme.surfaceVariant
    val items = series.items
    val maxValue = items.maxOfOrNull {
        maxOf(it.totals.messagesDelivered + it.totals.messagesFailed, 1)
    } ?: 1

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .padding(vertical = Spacing.xs),
    ) {
        if (items.isEmpty()) return@Canvas
        val gap = size.width / (items.size * 4f)
        val barWidth = (size.width / items.size) - gap
        items.forEachIndexed { index, bucket ->
            val x = index * (size.width / items.size) + gap / 2f
            val deliveredRatio = bucket.totals.messagesDelivered.toFloat() / maxValue
            val failedRatio = bucket.totals.messagesFailed.toFloat() / maxValue
            val totalHeight = size.height - 4.dp.toPx()
            val deliveredHeight = totalHeight * deliveredRatio
            val failedHeight = totalHeight * failedRatio
            drawRoundRect(
                color = track,
                topLeft = Offset(x, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
            val failureTop = size.height - deliveredHeight - failedHeight
            if (failedHeight > 0f) {
                drawRoundRect(
                    color = failure,
                    topLeft = Offset(x, failureTop),
                    size = Size(barWidth, failedHeight),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                )
            }
            if (deliveredHeight > 0f) {
                drawRoundRect(
                    color = success,
                    topLeft = Offset(x, size.height - deliveredHeight),
                    size = Size(barWidth, deliveredHeight),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                )
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = items.firstOrNull()?.bucket?.take(10) ?: "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = items.lastOrNull()?.bucket?.take(10) ?: "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Legend() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        LegendDot(MaterialTheme.colorScheme.primary)
        Text(
            text = stringResource(R.string.usage_chart_legend_delivered),
            style = MaterialTheme.typography.labelSmall,
        )
        LegendDot(MaterialTheme.colorScheme.error)
        Text(
            text = stringResource(R.string.usage_chart_legend_failed),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun LegendDot(color: Color) {
    Canvas(modifier = Modifier.size(10.dp)) {
        drawCircle(color = color, radius = size.minDimension / 2f)
    }
}

@Composable
private fun BreakdownRow(item: UsageBreakdownEntry) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
        Text(
            text = item.name ?: stringResource(R.string.usage_unassigned),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = "${item.requests} · ${item.segments} seg · " +
                "${stringResource(R.string.usage_delivered)} ${item.delivered} · " +
                "${stringResource(R.string.usage_failed)} ${item.failed}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}