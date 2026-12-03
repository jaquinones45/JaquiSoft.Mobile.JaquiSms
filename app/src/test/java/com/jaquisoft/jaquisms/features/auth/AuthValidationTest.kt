package com.jaquisoft.jaquisms.features.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidationTest {

    @Test
    fun `accepts well formed emails`() {
        assertTrue(isValidEmail("ana@example.com"))
        assertTrue(isValidEmail("  ana.perez@sub.example.co  "))
    }

    @Test
    fun `rejects malformed emails`() {
        assertFalse(isValidEmail(""))
        assertFalse(isValidEmail("ana"))
        assertFalse(isValidEmail("ana@"))
        assertFalse(isValidEmail("ana@example"))
        assertFalse(isValidEmail("ana @example.com"))
        assertFalse(isValidEmail("a@b@c.com"))
    }
}