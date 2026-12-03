package com.jaquisoft.jaquisms.features.integrations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.deviceauth.DeviceContextManager
import com.jaquisoft.jaquisms.core.network.auth.AuthApiProvider
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class IntegrationGuideViewModel @Inject constructor(
    deviceContext: DeviceContextManager,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    val deviceId: StateFlow<String?> = deviceContext.link
        .map { it?.deviceId }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val apiBaseUrl: StateFlow<String> = settingsRepository.settings
        .map { AuthApiProvider.resolveBaseUrl(it.apiBaseUrl).trimEnd('/') }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")
}
