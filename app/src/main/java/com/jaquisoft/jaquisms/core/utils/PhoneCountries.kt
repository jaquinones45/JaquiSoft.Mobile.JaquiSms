package com.jaquisoft.jaquisms.core.utils

/** Countries offered by the test-send screen. Easy to extend in later phases. */
data class PhoneCountry(
    val iso: String,
    val dialCode: String,
    val label: String,
)

object PhoneCountries {

    val supported: List<PhoneCountry> = listOf(
        PhoneCountry("CO", "57", "Colombia"),
        PhoneCountry("US", "1", "United States"),
        PhoneCountry("MX", "52", "México"),
        PhoneCountry("ES", "34", "España"),
        PhoneCountry("AR", "54", "Argentina"),
        PhoneCountry("CL", "56", "Chile"),
        PhoneCountry("PE", "51", "Perú"),
        PhoneCountry("EC", "593", "Ecuador"),
        PhoneCountry("BR", "55", "Brasil"),
        PhoneCountry("PA", "507", "Panamá"),
    )

    val default: PhoneCountry = supported.first { it.iso == "CO" }

    fun byIso(iso: String?): PhoneCountry =
        supported.firstOrNull { it.iso.equals(iso, ignoreCase = true) } ?: default

    fun byDialCode(code: String?): PhoneCountry? =
        supported.firstOrNull { it.dialCode == code?.filter(Char::isDigit) }
}