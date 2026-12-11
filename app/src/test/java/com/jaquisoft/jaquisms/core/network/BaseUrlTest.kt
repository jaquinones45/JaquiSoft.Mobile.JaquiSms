package com.jaquisoft.jaquisms.core.network

import org.junit.Assert.assertEquals
import org.junit.Test

class BaseUrlTest {

    @Test
    fun `strips a pasted api v1 suffix`() {
        assertEquals("https://api.example.com", hostRoot("https://api.example.com/api/v1/"))
        assertEquals("https://api.example.com", hostRoot("https://api.example.com/api/v1"))
    }

    @Test
    fun `strips a bare api suffix`() {
        assertEquals("https://api.example.com", hostRoot("https://api.example.com/api/"))
    }

    @Test
    fun `keeps a plain host root`() {
        assertEquals("https://api.example.com", hostRoot("https://api.example.com/"))
        assertEquals("http://10.0.2.2:3100", hostRoot("http://10.0.2.2:3100"))
    }

    @Test
    fun `trims whitespace and duplicate trailing slashes`() {
        assertEquals("https://api.example.com", hostRoot("  https://api.example.com//  "))
    }

    @Test
    fun `suffix match is case insensitive`() {
        assertEquals("https://api.example.com", hostRoot("https://api.example.com/API/V1/"))
    }

    @Test
    fun `subpath deployments keep their prefix`() {
        assertEquals(
            "https://api.example.com/tenant",
            hostRoot("https://api.example.com/tenant/api/v1/"),
        )
    }
}
