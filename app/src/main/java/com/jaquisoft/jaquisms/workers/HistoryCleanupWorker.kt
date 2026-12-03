package com.jaquisoft.jaquisms.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jaquisoft.jaquisms.data.repository.GatewayRepository
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.data.repository.SmsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class HistoryCleanupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val settingsRepository: SettingsRepository,
    private val smsRepository: SmsRepository,
    private val gatewayRepository: GatewayRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = runCatching {
        val retentionDays = settingsRepository.current().historyRetentionDays
        smsRepository.deleteExpired(retentionDays)
        gatewayRepository.purgeHistory(
            System.currentTimeMillis() - GATEWAY_RETENTION_DAYS * DAY_MILLIS,
        )
        Result.success()
    }.getOrElse {
        Result.retry()
    }

    private companion object {
        const val GATEWAY_RETENTION_DAYS = 30L
        const val DAY_MILLIS = 86_400_000L
    }
}