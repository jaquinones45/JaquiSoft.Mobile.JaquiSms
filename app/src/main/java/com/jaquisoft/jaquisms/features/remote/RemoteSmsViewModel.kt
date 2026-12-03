package com.jaquisoft.jaquisms.features.remote

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsEventEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsJobEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSegmentEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSettingsEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSyncStateEntity
import com.jaquisoft.jaquisms.core.deviceauth.DeviceSessionManager
import com.jaquisoft.jaquisms.core.network.auth.ApiResult
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode
import com.jaquisoft.jaquisms.core.utils.AppClock
import com.jaquisoft.jaquisms.data.engine.ExecutionDecision
import com.jaquisoft.jaquisms.data.engine.RemoteSmsExecutionGuard
import com.jaquisoft.jaquisms.data.engine.RemoteSmsJobManager
import com.jaquisoft.jaquisms.data.repository.RemoteSmsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RemoteSmsUiState(
    val jobs: List<RemoteSmsJobEntity> = emptyList(),
    val settings: RemoteSmsSettingsEntity = RemoteSmsSettingsEntity(),
    val syncState: RemoteSmsSyncStateEntity = RemoteSmsSyncStateEntity(),
    val pendingEvents: Int = 0,
    val decision: ExecutionDecision? = null,
    val deviceLinked: Boolean = false,
    val busy: Boolean = false,
    val notice: Int? = null,
    val errorCode: AppErrorCode? = null,
)

@HiltViewModel
class RemoteSmsViewModel @Inject constructor(
    private val repository: RemoteSmsRepository,
    private val manager: RemoteSmsJobManager,
    private val guard: RemoteSmsExecutionGuard,
    private val deviceSession: DeviceSessionManager,
    private val clock: AppClock,
) : ViewModel() {

    private val _state = MutableStateFlow(RemoteSmsUiState())
    val state: StateFlow<RemoteSmsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeJobs(50).collect { jobs -> _state.update { it.copy(jobs = jobs) } }
        }
        viewModelScope.launch {
            repository.observeSettings().collect { settings ->
                _state.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            repository.observeSyncState().collect { sync ->
                _state.update { it.copy(syncState = sync) }
            }
        }
        viewModelScope.launch {
            repository.observePendingEvents().collect { pending ->
                _state.update { it.copy(pendingEvents = pending) }
            }
        }
        refreshDecision()
    }

    fun refreshDecision() {
        viewModelScope.launch {
            val decision = guard.evaluate()
            _state.update {
                it.copy(
                    decision = decision,
                    deviceLinked = deviceSession.link.value != null,
                )
            }
        }
    }

    fun setExecutionAuthorized(authorized: Boolean) {
        viewModelScope.launch {
            repository.updateSettings(clock.now()) { it.copy(executionAuthorized = authorized) }
            refreshDecision()
        }
    }

    fun setSendWindow(enabled: Boolean, startHour: Int, endHour: Int) {
        viewModelScope.launch {
            repository.updateSettings(clock.now()) {
                it.copy(
                    sendWindowEnabled = enabled,
                    sendWindowStartHour = startHour.coerceIn(0, 23),
                    sendWindowEndHour = endHour.coerceIn(0, 23),
                )
            }
            refreshDecision()
        }
    }

    fun setMaxSegments(segments: Int) {
        viewModelScope.launch {
            repository.updateSettings(clock.now()) {
                it.copy(maxSegmentsPerMessage = segments.coerceIn(1, 20))
            }
        }
    }

    fun runNow() {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, notice = null, errorCode = null) }
            val summary = manager.processPending()
            val notice = when {
                summary.error != null -> R.string.remote_sms_sync_failed
                summary.blocked -> R.string.remote_sms_run_blocked
                summary.claimed == 0 -> R.string.remote_sms_run_empty
                else -> R.string.remote_sms_run_done
            }
            _state.update {
                it.copy(
                    busy = false,
                    notice = notice,
                    errorCode = summary.error?.let { code ->
                        runCatching { AppErrorCode.valueOf(code) }.getOrNull()
                    },
                )
            }
            refreshDecision()
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, notice = null) }
            val outcome = manager.syncResults()
            _state.update {
                it.copy(
                    busy = false,
                    notice = if (outcome.error == null) {
                        R.string.remote_sms_sync_done
                    } else {
                        R.string.remote_sms_sync_failed
                    },
                    errorCode = outcome.error,
                )
            }
        }
    }

    fun sendTest(phoneNumber: String, message: String) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, notice = null, errorCode = null) }
            val deviceId = deviceSession.link.value?.deviceId
            if (deviceId == null) {
                _state.update {
                    it.copy(busy = false, errorCode = AppErrorCode.DEVICE_NOT_FOUND)
                }
                return@launch
            }
            when (val result = repository.sendRemoteTest(deviceId, phoneNumber.trim(), message)) {
                is ApiResult.Success -> _state.update {
                    it.copy(busy = false, notice = R.string.remote_sms_test_queued)
                }

                is ApiResult.Failure -> _state.update {
                    it.copy(busy = false, errorCode = result.error.code)
                }
            }
            refreshDecision()
        }
    }

    fun clearNotice() {
        _state.update { it.copy(notice = null, errorCode = null) }
    }
}

data class RemoteSmsDetailUiState(
    val job: RemoteSmsJobEntity? = null,
    val events: List<RemoteSmsEventEntity> = emptyList(),
    val segments: List<RemoteSmsSegmentEntity> = emptyList(),
    val loading: Boolean = true,
)

@HiltViewModel
class RemoteSmsDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: RemoteSmsRepository,
) : ViewModel() {

    private val jobId: String = savedStateHandle.get<String>("jobId").orEmpty()

    private val _state = MutableStateFlow(RemoteSmsDetailUiState())
    val state: StateFlow<RemoteSmsDetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeJob(jobId).collect { job ->
                _state.update { it.copy(job = job) }
            }
        }
        viewModelScope.launch {
            repository.observeEvents(jobId).collect { events ->
                _state.update { it.copy(events = events) }
            }
        }
        viewModelScope.launch {
            val segments = runCatching { repository.segments(jobId) }.getOrDefault(emptyList())
            _state.update { it.copy(segments = segments, loading = false) }
        }
    }
}
