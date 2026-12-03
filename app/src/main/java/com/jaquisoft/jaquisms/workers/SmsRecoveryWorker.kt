package com.jaquisoft.jaquisms.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jaquisoft.jaquisms.data.repository.SmsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Reconciles messages left in flight by a process death. It never resends a
 * message that may have reached the radio; those are marked UNKNOWN instead.
 */
@HiltWorker
class SmsRecoveryWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val smsRepository: SmsRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = runCatching {
        smsRepository.recover()
        Result.success()
    }.getOrElse {
        Result.retry()
    }
}