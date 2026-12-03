package com.jaquisoft.jaquisms.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteResultAggregatorTest {

    @Test
    fun `no segments keeps the outcome open`() {
        assertNull(RemoteResultAggregator.nextStatus(emptyList()))
    }

    @Test
    fun `pending parts keep the outcome open`() {
        assertNull(RemoteResultAggregator.nextStatus(listOf("SUBMITTED", "SENT")))
    }

    @Test
    fun `all delivered means delivered`() {
        assertEquals(
            "DELIVERED",
            RemoteResultAggregator.nextStatus(listOf("DELIVERED", "DELIVERED")),
        )
    }

    @Test
    fun `any failed part means failed`() {
        assertEquals("FAILED", RemoteResultAggregator.nextStatus(listOf("SENT", "FAILED")))
    }

    @Test
    fun `reported without accepted part is unknown`() {
        assertEquals(
            "UNKNOWN",
            RemoteResultAggregator.nextStatus(listOf("UNKNOWN", "UNKNOWN")),
        )
        assertEquals(
            "UNKNOWN",
            RemoteResultAggregator.nextStatus(listOf("UNKNOWN", "SENT").dropLast(1)),
        )
    }

    @Test
    fun `some accepted part means sent once every part is reported`() {
        assertNull(RemoteResultAggregator.nextStatus(listOf("SENT", "SUBMITTED")))
        assertEquals("SENT", RemoteResultAggregator.nextStatus(listOf("SENT", "UNKNOWN")))
    }
}
