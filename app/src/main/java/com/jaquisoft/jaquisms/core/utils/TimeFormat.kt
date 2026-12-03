package com.jaquisoft.jaquisms.core.utils

import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale

object TimeFormat {
    fun dateTime(epochMs: Long): String =
        SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.getDefault()).format(Date(epochMs))

    /** Formats an ISO-8601 timestamp, falling back to the raw value when unparseable. */
    fun isoDateTime(value: String?): String {
        if (value.isNullOrBlank()) return ""
        return runCatching {
            dateTime(Instant.parse(value).toEpochMilli())
        }.getOrDefault(value)
    }
}