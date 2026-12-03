package com.jaquisoft.jaquisms.features.integrations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.domain.model.IssuedApiKey
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject

@HiltViewModel
class ApiKeyCreatedViewModel @Inject constructor(
    private val secretStore: ApiKeySecretStore,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    val issued: StateFlow<IssuedApiKey?> = secretStore.issued

    val apiBaseUrl: StateFlow<String> = settingsRepository.settings
        .map { AuthApiProvider.resolveBaseUrl(it.apiBaseUrl).trimEnd('/') }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    fun jsonConfig(issued: IssuedApiKey, baseUrl: String): String = apiKeyJsonConfig(issued, baseUrl)

    fun discard() {
        secretStore.clear()
    }
}

internal fun apiKeyJsonConfig(issued: IssuedApiKey, baseUrl: String): String {
    val deviceId = issued.apiKey.allowedDeviceIds.firstOrNull()
    val simId = issued.apiKey.allowedSimIds.firstOrNull()
    return buildJsonObject {
        put("provider", "jaquisms")
        put("baseUrl", baseUrl)
        put("apiKey", issued.value)
        if (deviceId != null) put("deviceId", deviceId)
        if (simId != null) put("simId", simId)
    }.toString()
}
