package com.jaquisoft.jaquisms.features.connect

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.designsystem.DetailScaffold
import com.jaquisoft.jaquisms.core.designsystem.InfoRow
import com.jaquisoft.jaquisms.core.designsystem.InlineError
import com.jaquisoft.jaquisms.core.designsystem.LoadingState
import com.jaquisoft.jaquisms.core.designsystem.PrimaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SecondaryActionButton
import com.jaquisoft.jaquisms.core.designsystem.SectionCard
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.deviceauth.DeviceContextManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.data.repository.ConnectRepository
import com.jaquisoft.jaquisms.data.repository.DeviceRepository
import com.jaquisoft.jaquisms.domain.model.ConnectResolvedRequest
import com.jaquisoft.jaquisms.domain.model.DeviceSim
import com.jaquisoft.jaquisms.domain.model.DeviceStatus
import com.jaquisoft.jaquisms.domain.model.DeviceSummary
import com.jaquisoft.jaquisms.features.auth.message
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConnectAuthorizeUiState(
    val loading: Boolean = true,
    val error: AppErrorCode? = null,
    val invalidFlow: Boolean = false,
    val request: ConnectResolvedRequest? = null,
    val devices: List<DeviceSummary> = emptyList(),
    val devicesLoading: Boolean = false,
    val devicesError: AppErrorCode? = null,
    val selectedDeviceId: String? = null,
    val selectedSimId: String? = null,
    val linkedDeviceId: String? = null,
    val canManage: Boolean = false,
    val canManageDevices: Boolean = false,
    val authorizing: Boolean = false,
    val authorizeError: AppErrorCode? = null,
    val resumingDeviceId: String? = null,
    val resumeDeviceError: AppErrorCode? = null,
    val pendingRequestId: String? = null,
) {
    val activeDevices: List<DeviceSummary>
        get() = ConnectDeviceSelection.activeDevices(devices)

    val selectedDevice: DeviceSummary?
        get() = activeDevices.firstOrNull { it.id == selectedDeviceId }

    val pausedDevice: DeviceSummary?
        get() = devices.firstOrNull { it.status == DeviceStatus.PAUSED && it.id == linkedDeviceId }
            ?: devices.firstOrNull { it.status == DeviceStatus.PAUSED }

    val blockedDevice: DeviceSummary?
        get() = devices.firstOrNull {
            (it.status == DeviceStatus.REVOKED || it.status == DeviceStatus.DISABLED) && it.id == linkedDeviceId
        } ?: devices.firstOrNull { it.status == DeviceStatus.REVOKED || it.status == DeviceStatus.DISABLED }

    val availableSims: List<DeviceSim>
        get() = selectedDevice?.sims?.filter { it.isAvailable && it.isEnabled }.orEmpty()

    val selectedSim: DeviceSim?
        get() = availableSims.firstOrNull { it.id == selectedSimId }
}

@HiltViewModel
class ConnectAuthorizeViewModel @Inject constructor(
    private val repository: ConnectRepository,
    private val devices: DeviceRepository,
    private val deviceContext: DeviceContextManager,
    private val flowStore: ConnectFlowStore,
    private val deepLinks: ConnectDeepLinkHolder,
    session: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(ConnectAuthorizeUiState())
    val state: StateFlow<ConnectAuthorizeUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            session.state.collect { auth ->
                val permissions = (auth as? AuthState.Authenticated)
                    ?.activeAccount?.role?.permissions().orEmpty()
                _state.update {
                    it.copy(
                        canManage = CONNECT_PERMISSION in permissions,
                        canManageDevices = DEVICES_MANAGE_PERMISSION in permissions,
                    )
                }
            }
        }
        load(force = false)
    }

    /** Resolves the code/token (consumes a deep-link token once) unless already loaded. */
    fun load(force: Boolean = false) {
        if (loadJob?.isActive == true) return
        if (!force && _state.value.request != null) return
        val identifier = currentIdentifier()
        if (identifier == null) {
            _state.update { it.copy(loading = false, invalidFlow = true) }
            return
        }
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, invalidFlow = false) }
            launch { loadDevices() }
            val result = when (identifier) {
                is ConnectIdentifier.Code -> repository.resolve(code = identifier.value)
                is ConnectIdentifier.Token -> repository.resolve(token = identifier.value)
            }
            when (result) {
                is ApiResult.Success -> {
                    val resolved = result.value
                    if (resolved.isPendingDevice) {
                        _state.update { it.copy(loading = false, request = resolved) }
                    } else {
                        // Already authorized (retry/reopen): jump to its progress/result.
                        flowStore.clear()
                        _state.update {
                            it.copy(loading = false, request = resolved, pendingRequestId = resolved.requestId)
                        }
                    }
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.code)
                }
            }
        }
    }

    fun refreshDevices() {
        if (_state.value.devicesLoading) return
        viewModelScope.launch { loadDevices() }
    }

    private suspend fun loadDevices() {
        _state.update { it.copy(devicesLoading = true, devicesError = null) }
        when (val result = devices.list()) {
            is ApiResult.Success -> {
                val list = result.value
                _state.update { current ->
                    val linkedId = deviceContext.link.value?.deviceId
                    val preferredId = ConnectDeviceSelection.preferredDeviceId(
                        devices = list,
                        currentSelectedId = current.selectedDeviceId,
                        linkedDeviceId = linkedId,
                    )
                    val preferred = list.firstOrNull { it.id == preferredId }
                    current.copy(
                        devicesLoading = false,
                        devices = list,
                        linkedDeviceId = linkedId,
                        selectedDeviceId = preferredId,
                        selectedSimId = preferredSimId(preferred, current.selectedSimId),
                        authorizeError = null,
                        resumeDeviceError = null,
                    )
                }
            }

            is ApiResult.Failure -> _state.update {
                it.copy(devicesLoading = false, devicesError = result.error.code)
            }
        }
    }

    fun selectDevice(deviceId: String) {
        _state.update { current ->
            val device = current.activeDevices.firstOrNull { it.id == deviceId } ?: return@update current
            current.copy(
                selectedDeviceId = deviceId,
                selectedSimId = preferredSimId(device),
                authorizeError = null,
            )
        }
    }

    fun selectSim(simId: String?) {
        _state.update { it.copy(selectedSimId = simId, authorizeError = null) }
    }

    fun authorize() {
        val current = _state.value
        if (current.authorizing || !current.canManage) return
        val identifier = flowStore.peek()
        if (identifier == null) {
            _state.update { it.copy(invalidFlow = true) }
            return
        }
        val selected = current.selectedDevice
        if (selected == null) {
            val error = if (current.blockedDevice != null) {
                AppErrorCode.CONNECT_DEVICE_REVOKED
            } else {
                AppErrorCode.CONNECT_DEVICE_NOT_AUTHORIZED
            }
            _state.update { it.copy(authorizeError = error) }
            return
        }
        val deviceId = selected.id
        val simId = current.selectedSimId
        viewModelScope.launch {
            _state.update { it.copy(authorizing = true, authorizeError = null) }
            val result = when (identifier) {
                is ConnectIdentifier.Code -> repository.authorize(
                    code = identifier.value,
                    deviceId = deviceId,
                    simId = simId,
                )

                is ConnectIdentifier.Token -> repository.authorize(
                    token = identifier.value,
                    deviceId = deviceId,
                    simId = simId,
                )
            }
            when (result) {
                is ApiResult.Success -> {
                    flowStore.clear()
                    _state.update {
                        it.copy(authorizing = false, pendingRequestId = result.value.requestId)
                    }
                }

                is ApiResult.Failure -> {
                    _state.update {
                        it.copy(authorizing = false, authorizeError = result.error.code)
                    }
                    if (result.error.code in DEVICE_STATE_ERRORS) {
                        loadDevices()
                    }
                }
            }
        }
    }

    fun resumeDevice(deviceId: String) {
        val current = _state.value
        if (current.resumingDeviceId != null || !current.canManageDevices) return
        viewModelScope.launch {
            _state.update { it.copy(resumingDeviceId = deviceId, resumeDeviceError = null) }
            when (val result = devices.resume(deviceId)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(resumingDeviceId = null, resumeDeviceError = null) }
                    loadDevices()
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(resumingDeviceId = null, resumeDeviceError = result.error.code)
                }
            }
        }
    }

    fun consumePendingNavigation() = _state.update { it.copy(pendingRequestId = null) }

    fun restart() {
        flowStore.clear()
    }

    private fun currentIdentifier(): ConnectIdentifier? {
        flowStore.peek()?.let { return it }
        val deepToken = deepLinks.consume() ?: return null
        return ConnectIdentifier.Token(deepToken).also { flowStore.put(it) }
    }

    private fun preferredSimId(device: DeviceSummary?, keep: String? = null): String? {
        val sims = device?.sims?.filter { it.isAvailable && it.isEnabled }.orEmpty()
        if (sims.isEmpty()) return null
        keep?.takeIf { id -> sims.any { it.id == id } }?.let { return it }
        val preferred = device?.defaultSimId
        return sims.firstOrNull { it.id == preferred }?.id
            ?: sims.firstOrNull { it.isDefault }?.id
            ?: sims.first().id
    }

    private companion object {
        val DEVICE_STATE_ERRORS = setOf(
            AppErrorCode.CONNECT_DEVICE_NOT_AUTHORIZED,
            AppErrorCode.CONNECT_DEVICE_REVOKED,
        )
    }
}

@Composable
fun ConnectAuthorizeScreen(
    onBack: () -> Unit,
    onAuthorized: (String) -> Unit,
    onRestart: () -> Unit,
    onRegisterDevice: () -> Unit,
    onManageDevices: () -> Unit,
    viewModel: ConnectAuthorizeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showDevicePicker by remember { mutableStateOf(false) }
    var showSimPicker by remember { mutableStateOf(false) }

    LifecycleResumeEffect(viewModel) {
        viewModel.load(force = false)
        onPauseOrDispose { }
    }

    LaunchedEffect(state.pendingRequestId) {
        val requestId = state.pendingRequestId
        if (requestId != null) {
            viewModel.consumePendingNavigation()
            onAuthorized(requestId)
        }
    }

    DetailScaffold(
        title = stringResource(R.string.connect_authorize_title),
        onBack = onBack,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xl),
        ) {
            when {
                state.invalidFlow -> {
                    Text(
                        text = stringResource(R.string.connect_authorize_invalid_flow),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(Spacing.md))
                    PrimaryActionButton(
                        text = stringResource(R.string.connect_authorize_restart),
                        onClick = {
                            viewModel.restart()
                            onRestart()
                        },
                    )
                }

                state.loading && state.request == null -> LoadingState(
                    label = stringResource(R.string.connect_authorize_loading),
                )

                state.request == null -> {
                    state.error?.let { error ->
                        Text(
                            text = error.message(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.height(Spacing.sm))
                        PrimaryActionButton(
                            text = stringResource(R.string.common_retry),
                            onClick = { viewModel.load(force = true) },
                        )
                        Spacer(Modifier.height(Spacing.md))
                    }
                    SecondaryActionButton(
                        text = stringResource(R.string.connect_authorize_restart),
                        onClick = {
                            viewModel.restart()
                            onRestart()
                        },
                    )
                }

                else -> state.request?.let { request ->
                    if (request.isPendingDevice) {
                        AuthorizeContent(
                            request = request,
                            state = state,
                            onChangeDevice = { showDevicePicker = true },
                            onChangeSim = { showSimPicker = true },
                            onRetryDevices = viewModel::refreshDevices,
                            onRegisterDevice = onRegisterDevice,
                            onManageDevices = onManageDevices,
                            onResumeDevice = viewModel::resumeDevice,
                            onAuthorize = viewModel::authorize,
                            onRestart = {
                                viewModel.restart()
                                onRestart()
                            },
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.connect_authorize_pending_redirect),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(Spacing.md))
                        SecondaryActionButton(
                            text = stringResource(R.string.connect_authorize_restart),
                            onClick = {
                                viewModel.restart()
                                onRestart()
                            },
                        )
                    }
                }
            }
        }
    }

    if (showDevicePicker) {
        ConnectPickerDialog(
            title = stringResource(R.string.connect_authorize_device_pick),
            options = state.activeDevices.map { it.id to it.name },
            selectedId = state.selectedDeviceId,
            icon = true,
            onSelect = {
                viewModel.selectDevice(it)
                showDevicePicker = false
            },
            onDismiss = { showDevicePicker = false },
        )
    }

    if (showSimPicker) {
        val sims = state.availableSims
        ConnectPickerDialog(
            title = stringResource(R.string.connect_authorize_sim_pick),
            options = sims.map { sim ->
                sim.id to listOfNotNull(
                    sim.displayName.takeIf { it.isNotBlank() },
                    sim.maskedPhoneNumber,
                ).joinToString(" · ").ifBlank { sim.id }
            },
            selectedId = state.selectedSimId,
            onSelect = {
                viewModel.selectSim(it)
                showSimPicker = false
            },
            onDismiss = { showSimPicker = false },
        )
    }
}

@Composable
private fun AuthorizeContent(
    request: ConnectResolvedRequest,
    state: ConnectAuthorizeUiState,
    onChangeDevice: () -> Unit,
    onChangeSim: () -> Unit,
    onRetryDevices: () -> Unit,
    onRegisterDevice: () -> Unit,
    onManageDevices: () -> Unit,
    onResumeDevice: (String) -> Unit,
    onAuthorize: () -> Unit,
    onRestart: () -> Unit,
) {
    SectionCard {
        ConnectAppHeader(application = request.application)
        Spacer(Modifier.height(Spacing.sm))
        InfoRow(
            label = stringResource(R.string.connect_authorize_app_label),
            value = connectApplicationName(request.application),
        )
        request.accountName?.takeIf { it.isNotBlank() }?.let { account ->
            InfoRow(
                label = stringResource(R.string.connect_authorize_account_label),
                value = account,
            )
        }
    }
    Spacer(Modifier.height(Spacing.md))

    SectionCard(title = stringResource(R.string.connect_authorize_device_label)) {
        when {
            state.devicesError != null -> InlineError(
                text = state.devicesError.message(),
                retryLabel = stringResource(R.string.common_retry),
                onRetry = onRetryDevices,
            )

            state.devicesLoading && state.devices.isEmpty() -> Text(
                text = stringResource(R.string.detail_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            state.selectedDevice == null -> {
                val paused = state.pausedDevice
                val blocked = state.blockedDevice
                when {
                    paused != null -> {
                        Text(
                            text = stringResource(R.string.connect_authorize_device_paused, paused.name),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(Spacing.sm))
                        if (state.canManageDevices) {
                            PrimaryActionButton(
                                text = stringResource(
                                    if (state.resumingDeviceId == paused.id) {
                                        R.string.connect_authorize_resuming_device
                                    } else {
                                        R.string.connect_authorize_resume_device
                                    },
                                ),
                                onClick = { onResumeDevice(paused.id) },
                                enabled = state.resumingDeviceId == null,
                                loading = state.resumingDeviceId == paused.id,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.connect_authorize_resume_permission_required),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        state.resumeDeviceError?.let { error ->
                            Spacer(Modifier.height(Spacing.sm))
                            InlineError(text = error.message())
                        }
                    }

                    blocked != null -> {
                        Text(
                            text = stringResource(R.string.connect_authorize_device_revoked, blocked.name),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(Spacing.xs))
                        Text(
                            text = stringResource(R.string.connect_authorize_device_revoked_help),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(Spacing.sm))
                        PrimaryActionButton(
                            text = stringResource(R.string.connect_authorize_register_device),
                            onClick = onRegisterDevice,
                        )
                    }

                    else -> {
                        Text(
                            text = stringResource(R.string.connect_authorize_device_required),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(Spacing.sm))
                        PrimaryActionButton(
                            text = stringResource(R.string.connect_authorize_register_device),
                            onClick = onRegisterDevice,
                        )
                    }
                }
                Spacer(Modifier.height(Spacing.sm))
                SecondaryActionButton(
                    text = stringResource(R.string.connect_authorize_manage_devices),
                    onClick = onManageDevices,
                )
            }

            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = state.selectedDevice?.name.orEmpty(),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.connect_authorize_active_device),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.activeDevices.size > 1) {
                        TextButton(onClick = onChangeDevice) {
                            Text(stringResource(R.string.connect_authorize_device_pick))
                        }
                    }
                }
                Spacer(Modifier.height(Spacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.connect_authorize_sim_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val sim = state.selectedSim
                        Text(
                            text = sim?.let { listOfNotNull(it.displayName, it.carrierName).filter(String::isNotBlank).joinToString(" · ").ifBlank { it.id } }
                                ?: stringResource(R.string.connect_authorize_no_sim),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (state.availableSims.size > 1) {
                        TextButton(onClick = onChangeSim) {
                            Text(stringResource(R.string.connect_authorize_sim_pick))
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(Spacing.md))

    SectionCard {
        Text(
            text = stringResource(R.string.connect_authorize_note),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(Spacing.sm))
        Text(
            text = stringResource(R.string.connect_authorize_expiry_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.authorizeError?.let { error ->
            Spacer(Modifier.height(Spacing.md))
            InlineError(text = error.message())
        }
        Spacer(Modifier.height(Spacing.md))
        PrimaryActionButton(
            text = stringResource(
                if (state.authorizing) R.string.connect_authorize_busy else R.string.connect_authorize_submit,
            ),
            onClick = onAuthorize,
            enabled = state.selectedDevice != null && state.canManage,
            loading = state.authorizing,
        )
        if (!state.canManage) {
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = stringResource(R.string.error_connect_permission_required),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        SecondaryActionButton(
            text = stringResource(R.string.connect_authorize_restart),
            onClick = onRestart,
        )
    }
}

@Composable
private fun ConnectPickerDialog(
    title: String,
    options: List<Pair<String, String>>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    icon: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (id, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(id) }
                            .padding(vertical = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (icon) {
                            Icon(Icons.Default.PhoneAndroid, contentDescription = null)
                            Spacer(Modifier.width(Spacing.sm))
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (id == selectedId) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close))
            }
        },
    )
}
