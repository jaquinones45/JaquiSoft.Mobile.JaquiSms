package com.jaquisoft.jaquisms.features.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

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

    @Test
    fun `normalizes device locale to the API format and omits unsupported regions`() {
        assertEquals("es-CO", appLocaleTag(Locale("es", "CO")))
        assertEquals("en-US", appLocaleTag(Locale("en", "US")))
        assertEquals("fil-PH", appLocaleTag(Locale("fil", "PH")))
        assertNull(appLocaleTag(Locale("es")))
        assertNull(appLocaleTag(Locale("es", "419")))
    }

    @Test
    fun `new passwords require the API minimum length`() {
        assertEquals(10, NEW_PASSWORD_MIN_LENGTH)
    }
}