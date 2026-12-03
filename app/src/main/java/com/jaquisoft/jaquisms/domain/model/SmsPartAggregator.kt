package com.jaquisoft.jaquisms.domain.model

/**
 * Aggregates part states into the main message status. Parts are the source of
 * truth: a multipart message is only SENT/DELIVERED when every part confirms it.
 */
object SmsPartAggregator {

    fun aggregate(parts: List<SmsMessagePart>): SmsAggregate {
        if (parts.isEmpty()) {
            return SmsAggregate(
                status = SmsStatus.SUBMITTED,
                sentParts = 0,
                deliveredParts = 0,
                failedParts = 0,
                pendingParts = 0,
            )
        }

        val delivered = parts.count { it.status == SmsPartStatus.DELIVERED }
        val sent = parts.count { it.status == SmsPartStatus.SENT }
        val failed = parts.count { it.status == SmsPartStatus.FAILED }
        val unknown = parts.count { it.status == SmsPartStatus.UNKNOWN }
        val pending = parts.count {
            it.status == SmsPartStatus.PENDING || it.status == SmsPartStatus.SUBMITTED
        }
        val total = parts.size

        val errorCode = parts.firstOrNull { it.status == SmsPartStatus.FAILED }
            ?.errorCode
            ?.let(SmsErrorCode::fromStorage)

        val status = when {
            delivered == total -> SmsStatus.DELIVERED
            delivered > 0 && (failed > 0 || unknown > 0) && pending == 0 ->
                SmsStatus.PARTIALLY_DELIVERED
            failed > 0 && failed == total -> SmsStatus.FAILED
            failed > 0 && delivered == 0 -> {
                if (sent + delivered > 0) SmsStatus.PARTIALLY_SENT else SmsStatus.FAILED
            }
            failed > 0 -> SmsStatus.PARTIALLY_DELIVERED
            unknown > 0 && pending == 0 -> SmsStatus.UNKNOWN
            sent == total -> SmsStatus.SENT
            sent + delivered == total -> SmsStatus.DELIVERED
            sent + delivered > 0 -> SmsStatus.PARTIALLY_SENT
            else -> SmsStatus.SUBMITTED
        }

        return SmsAggregate(
            status = status,
            sentParts = sent,
            deliveredParts = delivered,
            failedParts = failed,
            pendingParts = pending,
            errorCode = errorCode,
        )
    }
}