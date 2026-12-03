package com.jaquisoft.jaquisms.features.integrations

import com.jaquisoft.jaquisms.domain.model.IssuedApiKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory hand-off for the one-time API Key value between the creation/rotation
 * flow and the "key ready" screen. Never written to disk, logs or saved state;
 * cleared as soon as the secret screen is left.
 */
@Singleton
class ApiKeySecretStore @Inject constructor() {
    private val _issued = MutableStateFlow<IssuedApiKey?>(null)
    val issued: StateFlow<IssuedApiKey?> = _issued.asStateFlow()

    fun put(value: IssuedApiKey) {
        _issued.value = value
    }

    fun clear() {
        _issued.value = null
    }
}
