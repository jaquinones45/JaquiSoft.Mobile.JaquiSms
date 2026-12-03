package com.jaquisoft.jaquisms.data.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

object RemoteSmsSendContract {
    const val ACTION_SENT = "com.jaquisoft.jaquisms.REMOTE_SMS_SENT"
    const val ACTION_DELIVERED = "com.jaquisoft.jaquisms.REMOTE_SMS_DELIVERED"

    const val EXTRA_JOB_ID = "remote_job_id"
    const val EXTRA_ATTEMPT_ID = "remote_attempt_id"
    const val EXTRA_SEGMENT_KEY = "remote_segment_key"
}

/**
 * Non-exported receiver for our own explicit PendingIntents. Results are only
 * accepted for segments that were persisted before submission, so a forged or
 * stale broadcast cannot invent evidence for another job.
 */
@AndroidEntryPoint
class RemoteSmsSendReceiver : BroadcastReceiver() {

    @Inject
    lateinit var manager: RemoteSmsJobManager

    override fun onReceive(context: Context, intent: Intent) {
        val jobId = intent.getStringExtra(RemoteSmsSendContract.EXTRA_JOB_ID)
        val attemptId = intent.getStringExtra(RemoteSmsSendContract.EXTRA_ATTEMPT_ID)
        val segmentKey = intent.getStringExtra(RemoteSmsSendContract.EXTRA_SEGMENT_KEY)
        val action = intent.action
        if (jobId.isNullOrBlank() || attemptId.isNullOrBlank() || segmentKey.isNullOrBlank() ||
            (action != RemoteSmsSendContract.ACTION_SENT &&
                action != RemoteSmsSendContract.ACTION_DELIVERED)
        ) {
            return
        }

        val delivered = action == RemoteSmsSendContract.ACTION_DELIVERED
        val code = resultCode
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                manager.onSegmentCallback(jobId, attemptId, segmentKey, delivered, code)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
