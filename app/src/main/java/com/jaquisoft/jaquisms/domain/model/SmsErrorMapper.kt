package com.jaquisoft.jaquisms.domain.model

/**
 * Maps the integer result codes returned by SmsManager broadcasts to the
 * domain error catalogue. Values mirror android.telephony.SmsManager.
 */
object SmsErrorMapper {

    private const val RESULT_OK = -1
    private const val RESULT_ERROR_GENERIC_FAILURE = 1
    private const val RESULT_ERROR_RADIO_OFF = 2
    private const val RESULT_ERROR_NULL_PDU = 3
    private const val RESULT_ERROR_NO_SERVICE = 4
    private const val RESULT_ERROR_LIMIT_EXCEEDED = 5
    private const val RESULT_ERROR_FDN_CHECK_FAILURE = 6
    private const val RESULT_ERROR_SHORT_CODE_NOT_ALLOWED = 7
    private const val RESULT_ERROR_SHORT_CODE_NEVER_ALLOWED = 8

    fun isSuccess(resultCode: Int): Boolean = resultCode == RESULT_OK

    fun fromSentResult(resultCode: Int): SmsErrorCode = when (resultCode) {
        RESULT_ERROR_RADIO_OFF -> SmsErrorCode.RADIO_OFF
        RESULT_ERROR_NO_SERVICE -> SmsErrorCode.NO_SERVICE
        RESULT_ERROR_LIMIT_EXCEEDED -> SmsErrorCode.LIMIT_REACHED
        RESULT_ERROR_SHORT_CODE_NOT_ALLOWED,
        RESULT_ERROR_SHORT_CODE_NEVER_ALLOWED,
        -> SmsErrorCode.SPECIAL_DESTINATION_BLOCKED
        RESULT_ERROR_FDN_CHECK_FAILURE -> SmsErrorCode.OPERATOR_REJECTED
        RESULT_ERROR_NULL_PDU -> SmsErrorCode.INTERNAL_ERROR
        RESULT_ERROR_GENERIC_FAILURE -> SmsErrorCode.OPERATOR_REJECTED
        else -> SmsErrorCode.OPERATOR_REJECTED
    }

    fun fromDeliveryResult(resultCode: Int): SmsErrorCode = when (resultCode) {
        RESULT_ERROR_RADIO_OFF -> SmsErrorCode.RADIO_OFF
        RESULT_ERROR_NO_SERVICE -> SmsErrorCode.NO_SERVICE
        RESULT_ERROR_LIMIT_EXCEEDED -> SmsErrorCode.LIMIT_REACHED
        RESULT_ERROR_GENERIC_FAILURE,
        RESULT_ERROR_NULL_PDU,
        -> SmsErrorCode.DELIVERY_TIMEOUT
        else -> SmsErrorCode.UNKNOWN_RESULT
    }
}