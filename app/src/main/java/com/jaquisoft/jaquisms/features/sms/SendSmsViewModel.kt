package com.jaquisoft.jaquisms.features.sms

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.permissions.SimProvider
import com.jaquisoft.jaquisms.core.permissions.SimSelection
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionManager
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionStatus
import com.jaquisoft.jaquisms.core.utils.PhoneCountries
import com.jaquisoft.jaquisms.core.utils.PhoneCountry
import com.jaquisoft.jaquisms.core.utils.PhoneNumberValidator
import com.jaquisoft.jaquisms.core.utils.PhoneValidationError
import com.jaquisoft.jaquisms.core.utils.SmsSegmentCalculator
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.data.repository.SmsRepository
import com.jaquisoft.jaquisms.data.repository.SmsSendOutcome
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import com.jaquisoft.jaquisms.domain.model.SmsErrorCode
import com.jaquisoft.jaquisms.domain.model.SmsRequest
import com.jaquisoft.jaquisms.domain.model.SmsSegmentInfo
import com.jaquisoft.jaquisms.domain.model.SmsSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

enum class SendSimIssue { NONE, READ_PERMISSION, NO_SIMS, NOT_SELECTED, MISSING }

sealed interface SendSmsOutcomeUi {
    data class Queued(val messageId: String, val segments: Int) : SendSmsOutcomeUi
    data class Failed(val messageId: String?, val code: SmsErrorCode) : SendSmsOutcomeUi
    data class Duplicate(val messageId: String) : SendSmsOutcomeUi
}

data class SendSmsUiState(
    val country: PhoneCountry = PhoneCountries.default,
    val nationalNumber: String = "",
    val message: String = "",
    val segment: SmsSegmentInfo = SmsSegmentInfo.Empty,
    val normalizedNumber: String? = null,
    val numberError: PhoneValidationError? = null,
    val sims: List<SimSubscription> = emptyList(),
    val selectedSimId: Int? = null,
    val simIssue: SendSimIssue = SendSimIssue.NONE,
    val permission: SmsPermissionStatus? = null,
    val engineEnabled: Boolean = true,
    val maxSegments: Int = 5,
    val confirmManualSend: Boolean = true,
    val environmentLoading: Boolean = true,
    val sending: Boolean = false,
    val showConfirm: Boolean = false,
    val error: SmsErrorCode? = null,
    val outcome: SendSmsOutcomeUi? = null,
    val canSend: Boolean = true,
)

@HiltViewModel
class SendSmsViewModel @Inject constructor(
    private val smsRepository: SmsRepository,
    private val permissions: SmsPermissionManager,
    private val simProvider: SimProvider,
    private val settingsRepository: SettingsRepository,
    private val session: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(SendSmsUiState(canSend = session.can("sms:send")))
    val state: StateFlow<SendSmsUiState> = _state.asStateFlow()

    private var countryInitialized = false

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _state.update { current ->
                    current.copy(
                        country = if (countryInitialized) {
                            current.country
                        } else {
                            PhoneCountries.byIso(settings.selectedCountryIso)
                        },
                        engineEnabled = settings.engineEnabled,
                        maxSegments = settings.maxSegmentsPerMessage,
                        confirmManualSend = settings.confirmManualSend,
                        selectedSimId = current.selectedSimId ?: settings.selectedSubscriptionId,
                    )
                }
                countryInitialized = true
            }
        }
        refreshEnvironment(null)
    }

    fun refreshEnvironment(activity: Activity?) {
        viewModelScope.launch {
            val status = permissions.status(activity)
            val settings = settingsRepository.current()
            val sims = if (status.telephonyAvailable && status.canReadSims) {
                simProvider.subscriptions()
            } else {
                emptyList()
            }

            var selected = _state.value.selectedSimId ?: settings.selectedSubscriptionId
            var issue = SendSimIssue.NONE
            when {
                !status.telephonyAvailable -> Unit
                !status.canReadSims -> issue = SendSimIssue.READ_PERMISSION
                else -> when (val selection = simProvider.select(selected)) {
                    is SimSelection.Selected -> selected = selection.subscription.subscriptionId
                    is SimSelection.Missing -> issue = SendSimIssue.MISSING
                    SimSelection.NoSims -> {
                        selected = null
                        issue = SendSimIssue.NO_SIMS
                    }
                    SimSelection.NotSelected -> {
                        if (sims.isEmpty()) {
                            issue = SendSimIssue.NO_SIMS
                        } else {
                            selected = sims.first().subscriptionId
                        }
                    }
                }
            }

            _state.update {
                it.copy(
                    sims = sims,
                    selectedSimId = selected,
                    simIssue = issue,
                    permission = status,
                    environmentLoading = false,
                )
            }
        }
    }

    fun onCountrySelected(country: PhoneCountry) {
        val validation = validateNumber(_state.value.nationalNumber, country)
        _state.update {
            it.copy(
                country = country,
                normalizedNumber = validation.first,
                numberError = validation.second,
                error = null,
                outcome = null,
            )
        }
        viewModelScope.launch { settingsRepository.setSelectedCountryIso(country.iso) }
    }

    fun onNumberChange(value: String) {
        val digits = value.filter(Char::isDigit).take(15)
        val validation = validateNumber(digits, _state.value.country)
        _state.update {
            it.copy(
                nationalNumber = digits,
                normalizedNumber = validation.first,
                numberError = validation.second,
                error = null,
                outcome = null,
            )
        }
    }

    fun onMessageChange(value: String) {
        _state.update {
            it.copy(
                message = value,
                segment = SmsSegmentCalculator.calculate(value),
                error = null,
                outcome = null,
            )
        }
    }

    fun selectSim(subscriptionId: Int) {
        _state.update { it.copy(selectedSimId = subscriptionId, simIssue = SendSimIssue.NONE) }
        viewModelScope.launch { settingsRepository.setSelectedSubscriptionId(subscriptionId) }
    }

    fun requestSend() {
        val current = _state.value
        if (current.sending || !current.canSend) return

        val error = validate(current)
        if (error != null) {
            _state.update { it.copy(error = error, showConfirm = false) }
            return
        }

        _state.update { it.copy(error = null) }
        if (current.confirmManualSend) {
            _state.update { it.copy(showConfirm = true) }
        } else {
            sendNow()
        }
    }

    fun dismissConfirm() {
        _state.update { it.copy(showConfirm = false) }
    }

    fun confirmSend() {
        if (!_state.value.showConfirm) return
        sendNow()
    }

    private fun validate(current: SendSmsUiState): SmsErrorCode? {
        val permission = current.permission
        return when {
            !current.engineEnabled -> SmsErrorCode.ENGINE_PAUSED
            permission == null || !permission.telephonyAvailable -> SmsErrorCode.SMS_NOT_SUPPORTED
            !permission.canSendSms || !permission.canReadSims -> SmsErrorCode.SMS_PERMISSION_DENIED
            current.simIssue == SendSimIssue.READ_PERMISSION -> SmsErrorCode.SMS_PERMISSION_DENIED
            current.sims.isEmpty() || current.simIssue == SendSimIssue.NO_SIMS ->
                SmsErrorCode.SIM_NOT_AVAILABLE
            current.selectedSimId == null || current.simIssue == SendSimIssue.NOT_SELECTED ->
                SmsErrorCode.SIM_NOT_SELECTED
            current.numberError != null || current.normalizedNumber == null ->
                SmsErrorCode.INVALID_PHONE_NUMBER
            current.message.isBlank() -> SmsErrorCode.EMPTY_MESSAGE
            current.segment.segments > current.maxSegments -> SmsErrorCode.TOO_MANY_SEGMENTS
            else -> null
        }
    }

    private fun sendNow() {
        val current = _state.value
        if (current.sending || !current.canSend) return
        val number = current.normalizedNumber ?: return

        val request = SmsRequest(
            messageId = UUID.randomUUID().toString(),
            idempotencyKey = "manual-${UUID.randomUUID()}",
            phoneNumber = number,
            message = current.message,
            subscriptionId = current.selectedSimId,
            segmentCount = current.segment.segments,
            source = SmsSource.LOCAL_MANUAL,
            encoding = current.segment.encoding,
        )

        _state.update { it.copy(sending = true, showConfirm = false, error = null) }

        viewModelScope.launch {
            val outcome = smsRepository.send(request)
            _state.update { state ->
                when (outcome) {
                    is SmsSendOutcome.Queued -> state.copy(
                        sending = false,
                        outcome = SendSmsOutcomeUi.Queued(outcome.messageId, outcome.segments),
                        message = "",
                        segment = SmsSegmentInfo.Empty,
                    )

                    is SmsSendOutcome.Failed -> state.copy(
                        sending = false,
                        outcome = SendSmsOutcomeUi.Failed(outcome.messageId, outcome.error.code),
                    )

                    is SmsSendOutcome.Duplicate -> state.copy(
                        sending = false,
                        outcome = SendSmsOutcomeUi.Duplicate(outcome.messageId),
                        message = "",
                        segment = SmsSegmentInfo.Empty,
                    )
                }
            }
        }
    }

    fun openAppSettings() = permissions.openAppSettings()

    fun requiredPermissions(): Array<String> = permissions.requiredPermissions()

    private fun validateNumber(
        nationalNumber: String,
        country: PhoneCountry,
    ): Pair<String?, PhoneValidationError?> {
        if (nationalNumber.isBlank()) return null to null
        val result = PhoneNumberValidator.validateNational(country.iso, nationalNumber)
        return result.e164 to result.error
    }
}