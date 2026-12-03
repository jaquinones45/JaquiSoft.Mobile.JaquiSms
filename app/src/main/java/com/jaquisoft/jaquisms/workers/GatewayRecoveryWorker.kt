package com.jaquisoft.jaquisms.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jaquisoft.jaquisms.core.gateway.GatewayService
import com.jaquisoft.jaquisms.core.utils.NetworkMonitor
import com.jaquisoft.jaquisms.data.repository.GatewayRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Complementary recovery only. WorkManager NEVER keeps the WebSocket alive:
 * it checks the persisted user intent once and, if the gateway should be
 * running, asks the platform to start the foreground service. If the platform
 * forbids a background start, the worker simply finishes and waits for the
 * next window or for the user to open the app.
 */
@HiltWorker
class GatewayRecoveryWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: GatewayRepository,
    private val networkMonitor: NetworkMonitor,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val state = runCatching { repository.state() }.getOrNull() ?: return Result.success()
        if (!state.manualEnabled || state.adminPaused) return Result.success()
        if (!networkMonitor.isOnline()) return Result.success()
        return runCatching {
            GatewayService.start(applicationContext)
            Result.success()
        }.getOrElse {
            // START_NOT_ALLOWED / ForegroundServiceStartNotAllowedException:
            // documented platform behavior, not a retryable failure.
            Result.success()
        }
    }

    companion object {
        const val UNIQUE_NAME = "jaquisms-gateway-recovery"
    }
}
