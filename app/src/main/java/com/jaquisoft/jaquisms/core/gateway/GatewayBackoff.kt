package com.jaquisoft.jaquisms.core.gateway

import kotlin.math.min
import kotlin.random.Random

/**
 * Exponential backoff with jitter: 1 s, 2 s, 4 s ... capped at 60 s. Jitter is
 * additive so a fleet of devices never reconnects in a synchronized wave.
 */
object GatewayBackoff {
    const val BASE_DELAY_MS = 1_000L
    const val MAX_DELAY_MS = 60_000L
    const val MAX_JITTER_MS = 750L

    fun delayMillis(attempt: Int, random: Random = Random.Default): Long {
        val exponent = min(attempt.coerceAtLeast(0), 10)
        val exponential = BASE_DELAY_MS shl exponent
        val capped = min(exponential, MAX_DELAY_MS)
        return capped + random.nextLong(0, MAX_JITTER_MS)
    }
}
