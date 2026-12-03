package com.jaquisoft.jaquisms.features.devices

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.permissions.SimProvider
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionManager
import com.jaquisoft.jaquisms.data.repository.DeviceRegistrationRepository
import com.jaquisoft.jaquisms.data.repository.RegisteredDeviceResult
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RegistrationPreview(
    val accountName: String,
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val smsSupported: Boolean,
    val canSendSms: Boolean,
    val canReadSims: Boolean,
    val sims: List<SimSubscription> = emptyList(),
)

data class DeviceRegistrationUiState(
    val name: String = "",
    val preview: RegistrationPreview? = null,
    val registering: Boolean = false,
    val error: AppErrorCode? = null,
    val success: RegisteredDeviceResult? = null,
    val canManage: Boolean = false,
)

@HiltViewModel
class DeviceRegistrationViewModel @Inject constructor(
    private val registration: DeviceRegistrationRepository,
    private val session: SessionManager,
    private val permissions: SmsPermissionManager,
    private val simProvider: SimProvider,
) : ViewModel() {

    private val _state = MutableStateFlow(
        DeviceRegistrationUiState(name = Build.MODEL?.trim().orEmpty()),
    )
    val state: StateFlow<DeviceRegistrationUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            session.state.collect { auth ->
                _state.update {
                    it.copy(
                        canManage = auth is AuthState.Authenticated &&
                            auth.activeAccount.role.permissions().contains("devices:manage"),
                    )
                }
            }
        }
        loadPreview()
    }

    private fun loadPreview() {
        viewModelScope.launch {
            val status = permissions.status()
            val sims = if (status.canReadSims) {
                runCatching { simProvider.subscriptions() }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            _state.update {
                it.copy(
                    preview = RegistrationPreview(
                        accountName = session.activeAccount()?.name.orEmpty(),
                        manufacturer = Build.MANUFACTURER?.replaceFirstChar { c -> c.uppercase() }.orEmpty(),
                        model = Build.MODEL.orEmpty(),
                        androidVersion = "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
                        smsSupported = status.telephonyAvailable,
                        canSendSms = status.canSendSms,
                        canReadSims = status.canReadSims,
                        sims = sims,
                    ),
                )
            }
        }
    }

    fun setName(value: String) = _state.update { it.copy(name = value, error = null) }

    fun register() {
        if (_state.value.registering || _state.value.success != null) return
        viewModelScope.launch {
            _state.update { it.copy(registering = true, error = null) }
            when (val result = registration.register(_state.value.name)) {
                is ApiResult.Success -> _state.update {
                    it.copy(registering = false, success = result.value)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(registering = false, error = result.error.code)
                }
            }
        }
    }
}
