package com.jaquisoft.jaquisms.features.sms

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.designsystem.StatusTone
import com.jaquisoft.jaquisms.domain.model.SmsEncoding
import com.jaquisoft.jaquisms.domain.model.SmsErrorCode
import com.jaquisoft.jaquisms.domain.model.SmsEventType
import com.jaquisoft.jaquisms.domain.model.SmsSource
import com.jaquisoft.jaquisms.domain.model.SmsStatus

@Composable
fun smsStatusLabel(status: SmsStatus): String = stringResource(
    when (status) {
        SmsStatus.CREATED -> R.string.sms_status_created
        SmsStatus.QUEUED -> R.string.sms_status_queued
        SmsStatus.PROCESSING -> R.string.sms_status_processing
        SmsStatus.SUBMITTED -> R.string.sms_status_submitted
        SmsStatus.SENT -> R.string.sms_status_sent
        SmsStatus.PARTIALLY_SENT -> R.string.sms_status_partially_sent
        SmsStatus.DELIVERED -> R.string.sms_status_delivered
        SmsStatus.PARTIALLY_DELIVERED -> R.string.sms_status_partially_delivered
        SmsStatus.FAILED -> R.string.sms_status_failed
        SmsStatus.UNKNOWN -> R.string.sms_status_unknown
        SmsStatus.CANCELLED -> R.string.sms_status_cancelled
    },
)

fun smsStatusTone(status: SmsStatus): StatusTone = when (status) {
    SmsStatus.SENT, SmsStatus.DELIVERED -> StatusTone.SUCCESS
    SmsStatus.FAILED -> StatusTone.ERROR
    SmsStatus.CANCELLED -> StatusTone.NEUTRAL
    SmsStatus.PARTIALLY_SENT,
    SmsStatus.PARTIALLY_DELIVERED,
    SmsStatus.UNKNOWN,
    -> StatusTone.WARNING
    SmsStatus.CREATED,
    SmsStatus.QUEUED,
    SmsStatus.PROCESSING,
    SmsStatus.SUBMITTED,
    -> StatusTone.WARNING
}

@Composable
fun smsErrorText(code: SmsErrorCode?): String = stringResource(
    when (code) {
        null -> R.string.error_generic
        SmsErrorCode.SMS_PERMISSION_DENIED -> R.string.sms_error_permission_denied
        SmsErrorCode.SMS_NOT_SUPPORTED -> R.string.sms_error_not_supported
        SmsErrorCode.SIM_NOT_AVAILABLE -> R.string.sms_error_sim_unavailable
        SmsErrorCode.SIM_NOT_SELECTED -> R.string.sms_error_sim_not_selected
        SmsErrorCode.INVALID_PHONE_NUMBER -> R.string.sms_error_invalid_number
        SmsErrorCode.EMPTY_MESSAGE -> R.string.sms_error_empty_message
        SmsErrorCode.MESSAGE_TOO_LONG -> R.string.sms_error_message_too_long
        SmsErrorCode.TOO_MANY_SEGMENTS -> R.string.sms_error_too_many_segments
        SmsErrorCode.SPECIAL_DESTINATION_BLOCKED -> R.string.sms_error_special_destination
        SmsErrorCode.ENGINE_PAUSED -> R.string.sms_error_engine_paused
        SmsErrorCode.RADIO_OFF -> R.string.sms_error_radio_off
        SmsErrorCode.NO_SERVICE -> R.string.sms_error_no_service
        SmsErrorCode.NETWORK_ERROR -> R.string.sms_error_network
        SmsErrorCode.OPERATOR_REJECTED -> R.string.sms_error_operator_rejected
        SmsErrorCode.LIMIT_REACHED -> R.string.sms_error_limit_reached
        SmsErrorCode.PARTIAL_SEND_FAILURE -> R.string.sms_error_partial_send
        SmsErrorCode.DELIVERY_TIMEOUT -> R.string.sms_error_delivery_timeout
        SmsErrorCode.UNKNOWN_RESULT -> R.string.sms_error_unknown_result
        SmsErrorCode.DUPLICATE_MESSAGE -> R.string.sms_error_duplicate
        SmsErrorCode.INTERNAL_ERROR -> R.string.sms_error_internal
    },
)

@Composable
fun smsEncodingLabel(encoding: SmsEncoding): String = stringResource(
    when (encoding) {
        SmsEncoding.GSM7 -> R.string.sms_encoding_gsm7
        SmsEncoding.UCS2 -> R.string.sms_encoding_ucs2
    },
)

@Composable
fun smsSourceLabel(source: SmsSource): String = stringResource(
    when (source) {
        SmsSource.LOCAL_TEST -> R.string.sms_source_local_test
        SmsSource.LOCAL_MANUAL -> R.string.sms_source_local_manual
        SmsSource.REMOTE_API -> R.string.sms_source_remote_api
    },
)

@Composable
fun smsEventLabel(type: SmsEventType): String = stringResource(
    when (type) {
        SmsEventType.MESSAGE_CREATED -> R.string.sms_event_created
        SmsEventType.MESSAGE_QUEUED -> R.string.sms_event_queued
        SmsEventType.PROCESSING_STARTED -> R.string.sms_event_processing
        SmsEventType.SUBMITTED_TO_ANDROID -> R.string.sms_event_submitted
        SmsEventType.PART_SENT -> R.string.sms_event_part_sent
        SmsEventType.PART_FAILED -> R.string.sms_event_part_failed
        SmsEventType.PART_DELIVERED -> R.string.sms_event_part_delivered
        SmsEventType.PART_DELIVERY_UNKNOWN -> R.string.sms_event_part_unknown
        SmsEventType.MESSAGE_SENT -> R.string.sms_event_sent
        SmsEventType.MESSAGE_PARTIALLY_SENT -> R.string.sms_event_partially_sent
        SmsEventType.MESSAGE_DELIVERED -> R.string.sms_event_delivered
        SmsEventType.MESSAGE_PARTIALLY_DELIVERED -> R.string.sms_event_partially_delivered
        SmsEventType.MESSAGE_FAILED -> R.string.sms_event_failed
        SmsEventType.MESSAGE_UNKNOWN -> R.string.sms_event_unknown
        SmsEventType.MESSAGE_CANCELLED -> R.string.sms_event_cancelled
        SmsEventType.MESSAGE_IMPORTED -> R.string.sms_event_imported
    },
)