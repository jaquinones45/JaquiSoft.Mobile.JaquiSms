package com.jaquisoft.jaquisms.core.network

private const val API_V1_SUFFIX = "/api/v1"
private const val API_SUFFIX = "/api"

/**
 * Health checks and gateways append their own `/api/v1` or socket paths, so a
 * stored base that already carries the API prefix is reduced back to the host
 * root. Otherwise a URL pasted from the integration guide turns `/health` into
 * `/api/v1/api/v1/health` and the backend looks unavailable.
 */
internal fun hostRoot(raw: String): String {
    val trimmed = raw.trim().trimEnd('/')
    val withoutPrefix = when {
        trimmed.endsWith(API_V1_SUFFIX, ignoreCase = true) ->
            trimmed.dropLast(API_V1_SUFFIX.length)
        trimmed.endsWith(API_SUFFIX, ignoreCase = true) ->
            trimmed.dropLast(API_SUFFIX.length)
        else -> trimmed
    }
    return withoutPrefix.trimEnd('/')
}
