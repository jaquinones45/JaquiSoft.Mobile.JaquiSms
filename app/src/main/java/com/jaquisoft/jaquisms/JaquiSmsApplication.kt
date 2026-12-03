package com.jaquisoft.jaquisms

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.jaquisoft.jaquisms.data.engine.RemoteSmsSyncScheduler
import com.jaquisoft.jaquisms.workers.GatewayRecoveryWorker
import com.jaquisoft.jaquisms.workers.HistoryCleanupWorker
import com.jaquisoft.jaquisms.workers.SmsRecoveryWorker
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class JaquiSmsApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        scheduleRecovery()
        scheduleHistoryCleanup()
        scheduleGatewayRecovery()
        RemoteSmsSyncScheduler.schedule(this)
    }

    private fun scheduleRecovery() {
        val workManager = WorkManager.getInstance(this)
        workManager.enqueueUniqueWork(
            RECOVERY_START_WORK,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<SmsRecoveryWorker>().build(),
        )
        workManager.enqueueUniquePeriodicWork(
            RECOVERY_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SmsRecoveryWorker>(15, TimeUnit.MINUTES).build(),
        )
    }

    private fun scheduleHistoryCleanup() {
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            HISTORY_CLEANUP_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<HistoryCleanupWorker>(1, TimeUnit.DAYS).build(),
        )
    }

    /**
     * Unique, inexact 15-minute maintenance work. It never holds a WebSocket;
     * it only checks the persisted intent and may ask to start the FGS.
     */
    private fun scheduleGatewayRecovery() {
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            GatewayRecoveryWorker.UNIQUE_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<GatewayRecoveryWorker>(15, TimeUnit.MINUTES).build(),
        )
    }

    companion object {
        const val HISTORY_CLEANUP_WORK = "jaquisms-history-cleanup"
        const val RECOVERY_START_WORK = "jaquisms-recovery-start"
        const val RECOVERY_PERIODIC_WORK = "jaquisms-recovery-periodic"
    }
}