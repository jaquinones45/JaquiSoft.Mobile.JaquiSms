package com.jaquisoft.jaquisms.features.consent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.data.repository.DashboardRepository
import com.jaquisoft.jaquisms.domain.model.RecipientConsent
import com.jaquisoft.jaquisms.domain.model.RecipientSuppression
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConsentUiState(
    val loading: Boolean = false,
    val saving: Boolean = false,
    val consents: List<RecipientConsent> = emptyList(),
    val suppressions: List<RecipientSuppression> = emptyList(),
    val error: String? = null,
    val notice: String? = null,
    val noticeIsError: Boolean = false,
)

@HiltViewModel
class ConsentViewModel @Inject constructor(
    private val dashboard: DashboardRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ConsentUiState())
    val state: StateFlow<ConsentUiState> = _state.asStateFlow()

    private val phoneRegex = Regex("^\\+[1-9]\\d{7,14}$")

    init {
        load()
    }

    fun load() {
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val consentsDeferred = async { dashboard.consents() }
            val suppressionsDeferred = async { dashboard.suppressions() }
            val consents = consentsDeferred.await()
            val suppressions = suppressionsDeferred.await()
            _state.update {
                it.copy(
                    loading = false,
                    consents = (consents as? ApiResult.Success)?.value ?: it.consents,
                    suppressions = (suppressions as? ApiResult.Success)?.value ?: it.suppressions,
                    error = (consents as? ApiResult.Failure)?.error?.message,
                )
            }
        }
    }

    fun registerConsent(phone: String, source: String, purpose: String) {
        if (!phoneRegex.matches(phone.trim())) {
            notice("invalid_phone", isError = true)
            return
        }
        if (_state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            val result = dashboard.registerConsent(
                phoneNumber = phone.trim(),
                source = source.trim().ifBlank { "dashboard" },
                purpose = purpose.trim().ifBlank { "transactional" },
            )
            _state.update { it.copy(saving = false) }
            when (result) {
                is ApiResult.Success -> {
                    notice("consent_saved", isError = false)
                    load()
                }

                is ApiResult.Failure -> notice(result.error.message ?: "error", isError = true)
            }
        }
    }

    fun revokeConsent(phoneMasked: String) {
        revokeOrRemove(phoneMasked) { dashboard.revokeConsent(it) }
    }

    fun suppress(phone: String, reason: String) {
        if (!phoneRegex.matches(phone.trim())) {
            notice("invalid_phone", isError = true)
            return
        }
        if (_state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            val result = dashboard.suppress(
                phoneNumber = phone.trim(),
                reason = reason.trim().ifBlank { "manual" },
            )
            _state.update { it.copy(saving = false) }
            when (result) {
                is ApiResult.Success -> {
                    notice("suppression_added", isError = false)
                    load()
                }

                is ApiResult.Failure -> notice(result.error.message ?: "error", isError = true)
            }
        }
    }

    fun unsuppress(phoneMasked: String) {
        revokeOrRemove(phoneMasked) { dashboard.unsuppress(it) }
    }

    private fun revokeOrRemove(
        phone: String,
        call: suspend (String) -> ApiResult<Unit>,
    ) {
        if (_state.value.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            when (val result = call(phone)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(saving = false) }
                    load()
                }

                is ApiResult.Failure -> {
                    _state.update { it.copy(saving = false) }
                    notice(result.error.message ?: "error", isError = true)
                }
            }
        }
    }

    fun clearNotice() {
        _state.update { it.copy(notice = null) }
    }

    private fun notice(code: String, isError: Boolean) {
        _state.update { it.copy(notice = code, noticeIsError = isError) }
    }
}