package com.jaquisoft.jaquisms.data.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SendWindowPolicyTest {

    @Test
    fun `regular window includes start and excludes end`() {
        assertTrue(SendWindowPolicy.contains(8, 8, 20))
        assertTrue(SendWindowPolicy.contains(19, 8, 20))
        assertFalse(SendWindowPolicy.contains(20, 8, 20))
        assertFalse(SendWindowPolicy.contains(7, 8, 20))
    }

    @Test
    fun `window crossing midnight wraps around`() {
        assertTrue(SendWindowPolicy.contains(22, 22, 6))
        assertTrue(SendWindowPolicy.contains(5, 22, 6))
        assertFalse(SendWindowPolicy.contains(6, 22, 6))
        assertFalse(SendWindowPolicy.contains(12, 22, 6))
    }

    @Test
    fun `equal bounds produce an empty window`() {
        assertFalse(SendWindowPolicy.contains(10, 10, 10))
    }
}
