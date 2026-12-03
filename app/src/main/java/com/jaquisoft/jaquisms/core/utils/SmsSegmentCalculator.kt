package com.jaquisoft.jaquisms.core.utils

import com.jaquisoft.jaquisms.domain.model.SmsEncoding
import com.jaquisoft.jaquisms.domain.model.SmsSegmentInfo
import kotlin.math.ceil

/**
 * SMS segmentation following GSM 03.38 / 3GPP TS 23.038 rules:
 * - GSM-7: 160 septets single part, 153 per part when concatenated.
 * - UCS-2: 70 UTF-16 units single part, 67 per part when concatenated.
 * - Extension characters in GSM-7 consume two septets.
 *
 * AndroidSmsGateway uses SmsManager.divideMessage() for the actual payload;
 * this calculator only informs the UI and the persisted segment count.
 */
object SmsSegmentCalculator {

    private const val GSM7_SINGLE_LIMIT = 160
    private const val GSM7_MULTI_LIMIT = 153
    private const val UCS2_SINGLE_LIMIT = 70
    private const val UCS2_MULTI_LIMIT = 67

    private val GSM7_BASIC: Set<Char> = buildSet {
        add('@'); add('£'); add('$'); add('¥'); add('è'); add('é'); add('ù'); add('ì'); add('ò')
        add('Ç'); add('\n'); add('Ø'); add('ø'); add('\r'); add('Å'); add('å'); add('Δ'); add('_')
        add('Φ'); add('Γ'); add('Λ'); add('Ω'); add('Π'); add('Ψ'); add('Σ'); add('Θ'); add('Ξ')
        add('Æ'); add('æ'); add('ß'); add('É'); add(' '); add('!'); add('"'); add('#'); add('¤')
        add('%'); add('&'); add('\''); add('('); add(')'); add('*'); add('+'); add(','); add('-')
        add('.'); add('/'); add(':'); add(';'); add('<'); add('='); add('>'); add('?'); add('¡')
        add('A'); add('B'); add('C'); add('D'); add('E'); add('F'); add('G'); add('H'); add('I')
        add('J'); add('K'); add('L'); add('M'); add('N'); add('O'); add('P'); add('Q'); add('R')
        add('S'); add('T'); add('U'); add('V'); add('W'); add('X'); add('Y'); add('Z'); add('Ä')
        add('Ö'); add('Ñ'); add('Ü'); add('§'); add('¿'); add('a'); add('b'); add('c'); add('d')
        add('e'); add('f'); add('g'); add('h'); add('i'); add('j'); add('k'); add('l'); add('m')
        add('n'); add('o'); add('p'); add('q'); add('r'); add('s'); add('t'); add('u'); add('v')
        add('w'); add('x'); add('y'); add('z'); add('ä'); add('ö'); add('ñ'); add('ü'); add('à')
        add('`'); add('^'); add('{'); add('}'); add('\\'); add('['); add('~'); add(']'); add('|')
        add('€')
    }

    private val GSM7_EXTENSION: Set<Char> = setOf('^', '{', '}', '\\', '[', '~', ']', '|', '€')

    fun calculate(message: String): SmsSegmentInfo {
        if (message.isEmpty()) return SmsSegmentInfo.Empty

        val isGsm7 = message.all { it in GSM7_BASIC }
        return if (isGsm7) {
            val units: Int = message.fold(0) { acc, c -> acc + if (c in GSM7_EXTENSION) 2 else 1 }
            val segments = if (units <= GSM7_SINGLE_LIMIT) {
                1
            } else {
                ceil(units.toDouble() / GSM7_MULTI_LIMIT).toInt()
            }
            SmsSegmentInfo(
                characters = message.length,
                segments = segments,
                encoding = SmsEncoding.GSM7,
                remainingUnits = if (segments == 1) {
                    GSM7_SINGLE_LIMIT - units
                } else {
                    remainingInCurrentSegment(units, GSM7_MULTI_LIMIT)
                },
            )
        } else {
            val units = message.length
            val segments = if (units <= UCS2_SINGLE_LIMIT) {
                1
            } else {
                ceil(units.toDouble() / UCS2_MULTI_LIMIT).toInt()
            }
            SmsSegmentInfo(
                characters = message.length,
                segments = segments,
                encoding = SmsEncoding.UCS2,
                remainingUnits = if (segments == 1) {
                    UCS2_SINGLE_LIMIT - units
                } else {
                    remainingInCurrentSegment(units, UCS2_MULTI_LIMIT)
                },
            )
        }
    }

    private fun remainingInCurrentSegment(units: Int, limit: Int): Int {
        val remainder = units % limit
        return if (remainder == 0) 0 else limit - remainder
    }
}