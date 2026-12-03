package com.jaquisoft.jaquisms.features.usage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.data.repository.DashboardRepository
import com.jaquisoft.jaquisms.domain.model.UsageBreakdown
import com.jaquisoft.jaquisms.domain.model.UsageBreakdownEntry
import com.jaquisoft.jaquisms.domain.model.UsageSeries
import com.jaquisoft.jaquisms.domain.model.UsageSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class UsagePeriod(val apiValue: String) {
    DAY("day"),
    MONTH("month"),
    RANGE("range"),
}

enum class UsageDimension(val apiValue: String) {
    DEVICE("device"),
    SIM("sim"),
    API_KEY("apiKey"),
}

data class UsageUiState(
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val period: UsagePeriod = UsagePeriod.DAY,
    val dimension: UsageDimension = UsageDimension.DEVICE,
    val summary: UsageSummary? = null,
    val series: UsageSeries? = null,
    val breakdown: UsageBreakdown? = null,
    val error: String? = null,
) {
    val breakdownItems: List<UsageBreakdownEntry>
        get() = breakdown?.items.orEmpty()
}

@HiltViewModel
class UsageViewModel @Inject constructor(
    private val dashboard: DashboardRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(UsageUiState())
    val state: StateFlow<UsageUiState> = _state.asStateFlow()

    init {
        load(initial = true)
    }

    fun selectPeriod(period: UsagePeriod) {
        if (_state.value.period == period) return
        _state.update { it.copy(period = period) }
        load(initial = false)
    }

    fun selectDimension(dimension: UsageDimension) {
        if (_state.value.dimension == dimension) return
        _state.update { it.copy(dimension = dimension) }
        load(initial = false)
    }

    fun refresh() = load(initial = false)

    private fun load(initial: Boolean) {
        val current = _state.value
        if (current.loading || current.refreshing) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    loading = initial && it.summary == null,
                    refreshing = true,
                    error = null,
                )
            }
            val summaryDeferred = async { dashboard.usageSummary(current.period.apiValue) }
            val seriesDeferred = async {
                dashboard.usageSeries(if (current.period == UsagePeriod.DAY) "day" else "week")
            }
            val breakdownDeferred = async {
                when (current.dimension) {
                    UsageDimension.DEVICE -> dashboard.usageByDevice()
                    UsageDimension.SIM -> dashboard.usageBySim()
                    UsageDimension.API_KEY -> dashboard.usageByApiKey()
                }
            }

            val summaryResult = summaryDeferred.await()
            val seriesResult = seriesDeferred.await()
            val breakdownResult = breakdownDeferred.await()

            val error = listOfNotNull(
                (summaryResult as? ApiResult.Failure)?.error?.message,
                (seriesResult as? ApiResult.Failure)?.error?.message,
                (breakdownResult as? ApiResult.Failure)?.error?.message,
            ).firstOrNull()

            _state.update {
                it.copy(
                    loading = false,
                    refreshing = false,
                    summary = (summaryResult as? ApiResult.Success)?.value ?: it.summary,
                    series = (seriesResult as? ApiResult.Success)?.value ?: it.series,
                    breakdown = (breakdownResult as? ApiResult.Success)?.value ?: it.breakdown,
                    error = error,
                )
            }
        }
    }
}