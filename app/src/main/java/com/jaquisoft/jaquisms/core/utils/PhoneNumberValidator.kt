package com.jaquisoft.jaquisms.core.utils

import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.Phonenumber

enum class PhoneValidationError {
    EMPTY,
    INVALID,
    TOO_SHORT,
    SPECIAL_DESTINATION,
}

data class PhoneValidation(
    val e164: String?,
    val error: PhoneValidationError?,
) {
    val isValid: Boolean get() = e164 != null
}

/**
 * E.164 validation backed by libphonenumber. Validation is syntactic: a valid
 * number is not guaranteed to exist, be reachable or accept messages.
 */
object PhoneNumberValidator {

    private val util: PhoneNumberUtil = PhoneNumberUtil.getInstance()
    private val E164 = Regex("^\\+[1-9]\\d{6,14}$")

    fun validateNational(
        regionIso: String,
        nationalNumber: String,
        allowSpecialDestinations: Boolean = false,
    ): PhoneValidation {
        val input = nationalNumber.filter { it.isDigit() }
        if (input.isEmpty()) return PhoneValidation(null, PhoneValidationError.EMPTY)
        if (input.length < 7) return PhoneValidation(null, PhoneValidationError.TOO_SHORT)
        if (!allowSpecialDestinations && isSpecialDestination(input)) {
            return PhoneValidation(null, PhoneValidationError.SPECIAL_DESTINATION)
        }

        val parsed = parse(input, regionIso.uppercase())
            ?: return PhoneValidation(null, PhoneValidationError.INVALID)
        if (!util.isValidNumber(parsed)) {
            return PhoneValidation(null, PhoneValidationError.INVALID)
        }
        val e164 = util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.E164)
        if (!E164.matches(e164)) return PhoneValidation(null, PhoneValidationError.INVALID)
        return PhoneValidation(e164, null)
    }

    fun validateInternational(
        value: String,
        allowSpecialDestinations: Boolean = false,
    ): PhoneValidation {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return PhoneValidation(null, PhoneValidationError.EMPTY)
        if (!trimmed.startsWith("+")) return PhoneValidation(null, PhoneValidationError.INVALID)
        val digits = trimmed.drop(1).filter(Char::isDigit)
        if (digits.length < 7) return PhoneValidation(null, PhoneValidationError.TOO_SHORT)
        if (!allowSpecialDestinations && isSpecialDestination(digits)) {
            return PhoneValidation(null, PhoneValidationError.SPECIAL_DESTINATION)
        }
        val parsed = parse(trimmed, "ZZ")
            ?: return PhoneValidation(null, PhoneValidationError.INVALID)
        if (!util.isValidNumber(parsed)) {
            return PhoneValidation(null, PhoneValidationError.INVALID)
        }
        val e164 = util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.E164)
        return if (E164.matches(e164)) {
            PhoneValidation(e164, null)
        } else {
            PhoneValidation(null, PhoneValidationError.INVALID)
        }
    }

    /** Legacy helper retained for callers that already split the dial code. */
    fun normalize(countryCode: String, nationalNumber: String): String? {
        val code = countryCode.filter(Char::isDigit)
        val national = nationalNumber.filter(Char::isDigit)
        if (code.isEmpty() || national.isEmpty() || code.startsWith("0")) return null
        return validateInternational("+$code$national").e164
    }

    fun isValidNumber(value: String): Boolean = validateInternational(value).isValid

    fun mask(value: String): String {
        if (value.length <= 6) return value
        val visiblePrefix = value.take(3)
        val visibleSuffix = value.takeLast(2)
        val masked = "•".repeat((value.length - 5).coerceAtLeast(1))
        return "$visiblePrefix$masked$visibleSuffix"
    }

    private fun parse(value: String, region: String): Phonenumber.PhoneNumber? = try {
        util.parse(value, region)
    } catch (_: NumberParseException) {
        null
    }

    private fun isSpecialDestination(digits: String): Boolean =
        digits.startsWith("0") || digits.startsWith("09") || digits.startsWith("90")
}