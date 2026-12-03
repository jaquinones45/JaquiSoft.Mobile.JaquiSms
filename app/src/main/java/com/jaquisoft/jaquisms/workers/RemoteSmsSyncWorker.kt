package com.jaquisoft.jaquisms.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jaquisoft.jaquisms.data.engine.RemoteSmsJobManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Uploads due results and, when the guard allows it, claims and executes remote
 * jobs. A hint from the server never bypasses [RemoteSmsJobManager] checks.
 */
@HiltWorker
class RemoteSmsSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val manager: RemoteSmsJobManager,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = runCatching {
        if (inputData.getBoolean(KEY_RECOVER, false)) {
            manager.recover()
        }
        manager.syncResults()
        manager.processPending()
        Result.success()
    }.getOrElse {
        // Transient failures are retried by the next periodic run, never by
        // resending a message whose outcome is unknown.
        Result.success()
    }

    companion object {
        const val KEY_RECOVER = "recover"
    }
}
