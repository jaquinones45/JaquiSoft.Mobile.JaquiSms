package com.jaquisoft.jaquisms.data.engine

import android.content.Context
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsJobDao
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsJobStatus
import com.jaquisoft.jaquisms.core.utils.AppClock
import com.jaquisoft.jaquisms.data.repository.RemoteSmsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles the two WebSocket hints. They are treated as cache invalidation only:
 * availability wakes the sync worker and a cancellation stops a job that has not
 * been started locally. Neither hint can authorize or trigger a send.
 */
@Singleton
class RemoteSmsHintHandler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: RemoteSmsRepository,
    private val jobDao: RemoteSmsJobDao,
    private val clock: AppClock,
) {
    suspend fun onJobsAvailable(pendingCount: Int?) {
        repository.recordHint(clock.now(), pendingCount)
        RemoteSmsSyncScheduler.enqueueNow(context)
    }

    suspend fun onJobCancelled(messageId: String?) {
        val now = clock.now()
        repository.recordHint(now, null)
        if (!messageId.isNullOrBlank()) {
            val job = jobDao.find(messageId)
            if (job != null &&
                (job.status == RemoteSmsJobStatus.CLAIMED || job.status == RemoteSmsJobStatus.ACCEPTED)
            ) {
                jobDao.markCompleted(
                    messageId,
                    RemoteSmsJobStatus.CANCELLED,
                    now,
                    "CANCELLED_BY_SENDER",
                    null,
                    null,
                )
            }
        }
        RemoteSmsSyncScheduler.enqueueNow(context)
    }
}
