package com.jaquisoft.jaquisms.data.engine

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.jaquisoft.jaquisms.workers.RemoteSmsSyncWorker
import java.util.concurrent.TimeUnit

/**
 * Remote SMS maintenance. The WebSocket hint only wakes a worker; all claims
 * still require the HTTPS job API, so a lost or forged hint changes nothing.
 */
object RemoteSmsSyncScheduler {
    const val PERIODIC_WORK = "jaquisms-remote-sms-periodic"
    const val START_WORK = "jaquisms-remote-sms-start"
    const val NOW_WORK = "jaquisms-remote-sms-now"

    fun schedule(context: Context) {
        val workManager = WorkManager.getInstance(context)
        workManager.enqueueUniqueWork(
            START_WORK,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<RemoteSmsSyncWorker>()
                .setInputData(workDataOf(RemoteSmsSyncWorker.KEY_RECOVER to true))
                .build(),
        )
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RemoteSmsSyncWorker>(15, TimeUnit.MINUTES).build(),
        )
    }

    /** Coalesces bursts of hints into a single pending run. */
    fun enqueueNow(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            NOW_WORK,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<RemoteSmsSyncWorker>().build(),
        )
    }
}
