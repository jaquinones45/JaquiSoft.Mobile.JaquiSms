package com.jaquisoft.jaquisms.core.gateway

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GatewayBackoffTest {

    @Test
    fun `first attempt waits near the base delay`() {
        repeat(20) {
            assertInRange(GatewayBackoff.delayMillis(0), 1_000L, 1_749L)
        }
    }

    @Test
    fun `delay doubles on every attempt`() {
        repeat(20) {
            assertInRange(GatewayBackoff.delayMillis(1), 2_000L, 2_749L)
            assertInRange(GatewayBackoff.delayMillis(2), 4_000L, 4_749L)
            assertInRange(GatewayBackoff.delayMillis(3), 8_000L, 8_749L)
            assertInRange(GatewayBackoff.delayMillis(4), 16_000L, 16_749L)
            assertInRange(GatewayBackoff.delayMillis(5), 32_000L, 32_749L)
        }
    }

    @Test
    fun `delay is capped at the maximum`() {
        repeat(50) {
            assertInRange(GatewayBackoff.delayMillis(6), 60_000L, 60_749L)
            assertInRange(GatewayBackoff.delayMillis(10), 60_000L, 60_749L)
            assertInRange(GatewayBackoff.delayMillis(64), 60_000L, 60_749L)
        }
    }

    @Test
    fun `negative attempts are treated as the first attempt`() {
        repeat(20) {
            assertInRange(GatewayBackoff.delayMillis(-3), 1_000L, 1_749L)
        }
    }

    @Test
    fun `huge attempts never overflow the cap`() {
        repeat(20) {
            val delay = GatewayBackoff.delayMillis(Int.MAX_VALUE)
            assertInRange(delay, 60_000L, 60_749L)
        }
    }

    private fun assertInRange(value: Long, min: Long, max: Long) {
        assertTrue("$value should be >= $min", value >= min)
        assertTrue("$value should be <= $max", value <= max)
    }

    @Test
    fun `base and max constants match the documented policy`() {
        assertEquals(1_000L, GatewayBackoff.BASE_DELAY_MS)
        assertEquals(60_000L, GatewayBackoff.MAX_DELAY_MS)
    }
}
