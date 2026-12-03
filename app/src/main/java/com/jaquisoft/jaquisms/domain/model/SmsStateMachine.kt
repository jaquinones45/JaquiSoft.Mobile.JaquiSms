package com.jaquisoft.jaquisms.domain.model

/**
 * Validated state machine. Any transition not listed here is rejected.
 *
 * CREATED -> QUEUED -> PROCESSING -> SUBMITTED -> SENT -> DELIVERED
 * Alternative terminal states: FAILED, PARTIALLY_*, UNKNOWN, CANCELLED.
 */
object SmsStateMachine {

    private val transitions: Map<SmsStatus, Set<SmsStatus>> = mapOf(
        SmsStatus.CREATED to setOf(SmsStatus.QUEUED, SmsStatus.CANCELLED, SmsStatus.FAILED),
        SmsStatus.QUEUED to setOf(
            SmsStatus.PROCESSING,
            SmsStatus.CANCELLED,
            SmsStatus.FAILED,
            SmsStatus.UNKNOWN,
        ),
        SmsStatus.PROCESSING to setOf(
            SmsStatus.SUBMITTED,
            SmsStatus.QUEUED,
            SmsStatus.SENT,
            SmsStatus.PARTIALLY_SENT,
            SmsStatus.DELIVERED,
            SmsStatus.PARTIALLY_DELIVERED,
            SmsStatus.CANCELLED,
            SmsStatus.FAILED,
            SmsStatus.UNKNOWN,
        ),
        SmsStatus.SUBMITTED to setOf(
            SmsStatus.SENT,
            SmsStatus.PARTIALLY_SENT,
            SmsStatus.DELIVERED,
            SmsStatus.PARTIALLY_DELIVERED,
            SmsStatus.FAILED,
            SmsStatus.UNKNOWN,
        ),
        SmsStatus.SENT to setOf(
            SmsStatus.DELIVERED,
            SmsStatus.PARTIALLY_SENT,
            SmsStatus.PARTIALLY_DELIVERED,
            SmsStatus.UNKNOWN,
        ),
        SmsStatus.PARTIALLY_SENT to setOf(
            SmsStatus.SENT,
            SmsStatus.DELIVERED,
            SmsStatus.PARTIALLY_DELIVERED,
            SmsStatus.FAILED,
            SmsStatus.UNKNOWN,
        ),
        SmsStatus.PARTIALLY_DELIVERED to emptySet(),
        SmsStatus.DELIVERED to emptySet(),
        SmsStatus.FAILED to emptySet(),
        // UNKNOWN is terminal for automatic processing but late callbacks may
        // still reconcile the true state; no message is ever resent.
        SmsStatus.UNKNOWN to setOf(
            SmsStatus.SENT,
            SmsStatus.PARTIALLY_SENT,
            SmsStatus.DELIVERED,
            SmsStatus.PARTIALLY_DELIVERED,
            SmsStatus.FAILED,
        ),
        SmsStatus.CANCELLED to emptySet(),
    )

    fun canTransition(from: SmsStatus, to: SmsStatus): Boolean {
        if (from == to) return false
        return transitions[from].orEmpty().contains(to)
    }

    fun requireTransition(from: SmsStatus, to: SmsStatus) {
        check(canTransition(from, to)) { "Illegal SMS transition $from -> $to" }
    }

    fun isCancellable(status: SmsStatus): Boolean =
        status == SmsStatus.CREATED || status == SmsStatus.QUEUED ||
            status == SmsStatus.PROCESSING

    fun isRecoverable(status: SmsStatus): Boolean =
        status == SmsStatus.CREATED || status == SmsStatus.QUEUED
}