package com.jaquisoft.jaquisms.features.webhooks

import androidx.lifecycle.ViewModel
import com.jaquisoft.jaquisms.domain.model.IssuedWebhookSecret
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel

@HiltViewModel
class WebhookSecretViewModel @Inject constructor(
    private val secretStore: WebhookSecretStore,
) : ViewModel() {

    val issued: StateFlow<IssuedWebhookSecret?> = secretStore.issued

    val scopeFailed: StateFlow<Boolean> = secretStore.scopeFailed

    fun discard() {
        secretStore.clear()
    }
}