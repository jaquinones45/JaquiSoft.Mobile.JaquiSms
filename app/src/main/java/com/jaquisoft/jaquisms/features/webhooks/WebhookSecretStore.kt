package com.jaquisoft.jaquisms.features.webhooks

import com.jaquisoft.jaquisms.domain.model.IssuedWebhookSecret
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory hand-off of the one-time signing secret between create/rotate and
 * the reveal screen. Never written to disk, logs or saved state.
 */
@Singleton
class WebhookSecretStore @Inject constructor() {
    private val _issued = MutableStateFlow<IssuedWebhookSecret?>(null)
    val issued: StateFlow<IssuedWebhookSecret?> = _issued.asStateFlow()

    private val _scopeFailed = MutableStateFlow(false)
    val scopeFailed: StateFlow<Boolean> = _scopeFailed.asStateFlow()

    fun put(value: IssuedWebhookSecret) {
        _issued.value = value
    }

    /** Marks that the linked keys could not receive `sms:read` on creation. */
    fun markScopeFailed() {
        _scopeFailed.value = true
    }

    fun clear() {
        _issued.value = null
        _scopeFailed.value = false
    }
}