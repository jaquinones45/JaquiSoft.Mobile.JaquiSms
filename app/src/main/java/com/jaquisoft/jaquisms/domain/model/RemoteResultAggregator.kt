package com.jaquisoft.jaquisms.domain.model

/** Aggregates persisted remote segment states into the local job status. */
object RemoteResultAggregator {

    private val terminal = setOf("SENT", "DELIVERED", "FAILED", "UNKNOWN")

    /**
     * Returns the next job status or null while the outcome is still open.
     * A failure dominates even when other parts were accepted; a fully reported
     * set without any accepted part can only be UNKNOWN.
     */
    fun nextStatus(segmentStatuses: List<String>): String? {
        if (segmentStatuses.isEmpty()) return null
        if (segmentStatuses.any { it !in terminal }) {
            // Waiting for the remaining callbacks; a part already accepted is
            // shown as SENT only once every part reached a terminal state.
            return null
        }
        if (segmentStatuses.all { it == "DELIVERED" }) return "DELIVERED"
        if (segmentStatuses.any { it == "FAILED" }) return "FAILED"
        val anySentish = segmentStatuses.any { it == "SENT" || it == "DELIVERED" }
        return if (anySentish) "SENT" else "UNKNOWN"
    }
}
