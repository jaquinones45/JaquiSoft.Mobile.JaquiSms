package com.jaquisoft.jaquisms.features.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jaquisoft.jaquisms.data.repository.SmsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Non-exported receiver for our own explicit PendingIntents. Unknown or forged
 * correlations are ignored by the repository because the part must already be
 * persisted and belong to the reported message.
 */
@AndroidEntryPoint
class SmsSendReceiver : BroadcastReceiver() {

    @Inject
    lateinit var repository: SmsRepository

    override fun onReceive(context: Context, intent: Intent) {
        val messageId = intent.getStringExtra(SmsSendContract.EXTRA_MESSAGE_ID)
        val partId = intent.getStringExtra(SmsSendContract.EXTRA_PART_ID)
        val action = intent.action
        if (messageId.isNullOrBlank() || partId.isNullOrBlank() ||
            (action != SmsSendContract.ACTION_SENT && action != SmsSendContract.ACTION_DELIVERED)
        ) {
            return
        }

        val result = resultCode
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    SmsSendContract.ACTION_SENT ->
                        repository.onPartSent(messageId, partId, result)

                    SmsSendContract.ACTION_DELIVERED ->
                        repository.onPartDelivered(messageId, partId, result)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}