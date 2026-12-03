package com.jaquisoft.jaquisms.core.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumberValidatorTest {

    @Test
    fun `accepts valid E164 numbers`() {
        assertTrue(PhoneNumberValidator.isValidNumber("+573001234567"))
        assertTrue(PhoneNumberValidator.isValidNumber("+14155552671"))
    }

    @Test
    fun `rejects invalid E164 numbers`() {
        assertFalse(PhoneNumberValidator.isValidNumber("573001234567"))
        assertFalse(PhoneNumberValidator.isValidNumber("+0123456789"))
        assertFalse(PhoneNumberValidator.isValidNumber("+123"))
        assertFalse(PhoneNumberValidator.isValidNumber(""))
    }

    @Test
    fun `normalizes country code and national number`() {
        assertEquals("+573001234567", PhoneNumberValidator.normalize("57", "3001234567"))
        assertEquals("+573001234567", PhoneNumberValidator.normalize("+57", "300 123 4567"))
        assertEquals("+14155552671", PhoneNumberValidator.normalize("1", "(415) 555-2671"))
    }

    @Test
    fun `normalization rejects empty or zero-prefixed input`() {
        assertNull(PhoneNumberValidator.normalize("", "3001234567"))
        assertNull(PhoneNumberValidator.normalize("57", ""))
        assertNull(PhoneNumberValidator.normalize("057", "3001234567"))
    }

    @Test
    fun `masks recipient keeping prefix and suffix`() {
        val masked = PhoneNumberValidator.mask("+573001234567")
        assertTrue(masked.startsWith("+57"))
        assertTrue(masked.endsWith("67"))
        assertFalse(masked.contains("3001234"))
    }
}