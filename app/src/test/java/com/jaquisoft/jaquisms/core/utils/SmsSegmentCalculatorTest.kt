package com.jaquisoft.jaquisms.core.utils

import com.jaquisoft.jaquisms.domain.model.SmsEncoding
import org.junit.Assert.assertEquals
import org.junit.Test

class SmsSegmentCalculatorTest {

    @Test
    fun `empty message has no segments`() {
        val info = SmsSegmentCalculator.calculate("")
        assertEquals(0, info.segments)
        assertEquals(0, info.characters)
    }

    @Test
    fun `gsm7 single part up to 160 characters`() {
        val info = SmsSegmentCalculator.calculate("a".repeat(160))
        assertEquals(SmsEncoding.GSM7, info.encoding)
        assertEquals(1, info.segments)
        assertEquals(160, info.characters)
    }

    @Test
    fun `gsm7 multipart uses 153 chars per segment`() {
        assertEquals(2, SmsSegmentCalculator.calculate("a".repeat(161)).segments)
        assertEquals(2, SmsSegmentCalculator.calculate("a".repeat(306)).segments)
        assertEquals(3, SmsSegmentCalculator.calculate("a".repeat(307)).segments)
    }

    @Test
    fun `ucs2 single part up to 70 characters`() {
        val info = SmsSegmentCalculator.calculate("中".repeat(70))
        assertEquals(SmsEncoding.UCS2, info.encoding)
        assertEquals(1, info.segments)
    }

    @Test
    fun `ucs2 multipart uses 67 chars per segment`() {
        assertEquals(2, SmsSegmentCalculator.calculate("中".repeat(71)).segments)
        assertEquals(2, SmsSegmentCalculator.calculate("中".repeat(134)).segments)
        assertEquals(3, SmsSegmentCalculator.calculate("中".repeat(135)).segments)
    }

    @Test
    fun `gsm7 extension characters consume two septets`() {
        assertEquals(1, SmsSegmentCalculator.calculate("€".repeat(80)).segments)
        val info = SmsSegmentCalculator.calculate("€".repeat(81))
        assertEquals(SmsEncoding.GSM7, info.encoding)
        assertEquals(2, info.segments)
    }
}