package com.jaquisoft.jaquisms.features.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.permissions.SimProvider
import com.jaquisoft.jaquisms.data.repository.SmsHistoryFilter
import com.jaquisoft.jaquisms.data.repository.SmsRepository
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import com.jaquisoft.jaquisms.domain.model.SmsMessage
import com.jaquisoft.jaquisms.domain.model.SmsStatus
import com.jaquisoft.jaquisms.features.history.HistoryViewModel.Companion.PAGE_SIZE
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HistoryUiState(
    val items: List<SmsMessage> = emptyList(),
    val totalCount: Int = 0,
    val query: String = "",
    val status: SmsStatus? = null,
    val simId: Int? = null,
    val rangeDays: Int? = null,
    val limit: Int = PAGE_SIZE,
    val sims: List<SimSubscription> = emptyList(),
) {
    val hasMore: Boolean get() = items.size < totalCount
    val filtered: Boolean
        get() = query.isNotBlank() || status != null || simId != null || rangeDays != null
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val smsRepository: SmsRepository,
    private val simProvider: SimProvider,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val status = MutableStateFlow<SmsStatus?>(null)
    private val simId = MutableStateFlow<Int?>(null)
    private val rangeDays = MutableStateFlow<Int?>(null)
    private val limit = MutableStateFlow(PAGE_SIZE)
    private val sims = MutableStateFlow<List<SimSubscription>>(emptyList())

    private val inputs = combine(query, status, simId, rangeDays, limit) { q, s, sim, days, lim ->
        FilterInputs(q, s, sim, days, lim)
    }

    private val page = inputs.flatMapLatest { input ->
        smsRepository.observeHistory(
            filter = SmsHistoryFilter(
                query = input.query,
                status = input.status,
                subscriptionId = input.simId,
                from = input.rangeDays?.let { days ->
                    System.currentTimeMillis() - days.toLong() * DAY_MS
                },
            ),
            limit = input.limit,
        )
    }

    val state: StateFlow<HistoryUiState> = combine(
        combine(page, smsRepository.observeTotalCount()) { items, total -> items to total },
        inputs,
        sims,
    ) { (items, total), input, simsList ->
        HistoryUiState(
            items = items,
            totalCount = total,
            query = input.query,
            status = input.status,
            simId = input.simId,
            rangeDays = input.rangeDays,
            limit = input.limit,
            sims = simsList,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    init {
        refreshSims()
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun setStatus(value: SmsStatus?) {
        status.value = value
    }

    fun setSim(value: Int?) {
        simId.value = value
    }

    fun setRangeDays(value: Int?) {
        rangeDays.value = value
    }

    fun loadMore() {
        limit.update { it + PAGE_SIZE }
    }

    fun refreshSims() {
        viewModelScope.launch { sims.value = simProvider.subscriptions() }
    }

    private data class FilterInputs(
        val query: String,
        val status: SmsStatus?,
        val simId: Int?,
        val rangeDays: Int?,
        val limit: Int,
    )

    companion object {
        const val PAGE_SIZE = 30
        private const val DAY_MS = 24L * 60 * 60 * 1000
    }
}