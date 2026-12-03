package com.jaquisoft.jaquisms.domain.gateway

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SmsManager
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionChecker
import com.jaquisoft.jaquisms.data.engine.RemoteSmsSendContract
import com.jaquisoft.jaquisms.data.engine.RemoteSmsSendReceiver
import com.jaquisoft.jaquisms.domain.model.RemoteSmsSubmissionRequest
import com.jaquisoft.jaquisms.domain.model.SmsError
import com.jaquisoft.jaquisms.domain.model.SmsErrorCode
import com.jaquisoft.jaquisms.domain.model.SmsSubmissionRequest
import com.jaquisoft.jaquisms.domain.model.SmsSubmissionResult
import com.jaquisoft.jaquisms.features.sms.SmsSendContract
import com.jaquisoft.jaquisms.features.sms.SmsSendReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidSmsGateway @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissions: SmsPermissionChecker,
) : SmsGateway {

    override fun divideMessage(message: String): List<String> {
        if (message.isEmpty()) return emptyList()
        val parts = smsManager(null).divideMessage(message)
        return if (parts.isNullOrEmpty()) listOf(message) else parts
    }

    override suspend fun submit(request: SmsSubmissionRequest): SmsSubmissionResult =
        withContext(Dispatchers.IO) {
            if (request.parts.isEmpty() || request.parts.size != request.partIds.size ||
                request.parts.size != request.callbackCodes.size
            ) {
                return@withContext SmsSubmissionResult.Rejected(
                    SmsError(SmsErrorCode.INTERNAL_ERROR, "Invalid part set"),
                )
            }
            send(
                phoneNumber = request.phoneNumber,
                parts = request.parts,
                subscriptionId = request.subscriptionId,
                intentFor = { index ->
                    buildPendingIntent(
                        request.messageId,
                        request.partIds[index],
                        request.callbackCodes[index],
                        SmsSendContract.ACTION_SENT,
                    )
                },
                deliveryIntentFor = { index ->
                    buildPendingIntent(
                        request.messageId,
                        request.partIds[index],
                        request.callbackCodes[index],
                        SmsSendContract.ACTION_DELIVERED,
                    )
                },
            )
        }

    override suspend fun submitRemote(request: RemoteSmsSubmissionRequest): SmsSubmissionResult =
        withContext(Dispatchers.IO) {
            if (request.parts.isEmpty() || request.parts.size != request.segmentKeys.size ||
                request.parts.size != request.callbackCodes.size
            ) {
                return@withContext SmsSubmissionResult.Rejected(
                    SmsError(SmsErrorCode.INTERNAL_ERROR, "Invalid segment set"),
                )
            }
            send(
                phoneNumber = request.phoneNumber,
                parts = request.parts,
                subscriptionId = request.subscriptionId,
                intentFor = { index ->
                    buildRemotePendingIntent(
                        request.jobId,
                        request.attemptId,
                        request.segmentKeys[index],
                        request.callbackCodes[index],
                        RemoteSmsSendContract.ACTION_SENT,
                    )
                },
                deliveryIntentFor = { index ->
                    buildRemotePendingIntent(
                        request.jobId,
                        request.attemptId,
                        request.segmentKeys[index],
                        request.callbackCodes[index],
                        RemoteSmsSendContract.ACTION_DELIVERED,
                    )
                },
            )
        }

    private fun send(
        phoneNumber: String,
        parts: List<String>,
        subscriptionId: Int?,
        intentFor: (Int) -> PendingIntent,
        deliveryIntentFor: (Int) -> PendingIntent,
    ): SmsSubmissionResult {
        if (!permissions.isTelephonyAvailable()) {
            return SmsSubmissionResult.Rejected(
                SmsError(SmsErrorCode.SMS_NOT_SUPPORTED, "Telephony is not available"),
            )
        }
        if (!permissions.canSendSms()) {
            return SmsSubmissionResult.Rejected(
                SmsError(SmsErrorCode.SMS_PERMISSION_DENIED, "SEND_SMS permission not granted"),
            )
        }

        return try {
            val manager = smsManager(subscriptionId)
            val sentIntents = ArrayList<PendingIntent>(parts.size)
            val deliveryIntents = ArrayList<PendingIntent>(parts.size)
            parts.indices.forEach { index ->
                sentIntents += intentFor(index)
                deliveryIntents += deliveryIntentFor(index)
            }

            if (parts.size == 1) {
                manager.sendTextMessage(
                    phoneNumber,
                    null,
                    parts.first(),
                    sentIntents.first(),
                    deliveryIntents.first(),
                )
            } else {
                manager.sendMultipartTextMessage(
                    phoneNumber,
                    null,
                    parts as java.util.ArrayList<String?>?,
                    sentIntents,
                    deliveryIntents,
                )
            }

            SmsSubmissionResult.Accepted(parts = parts.size, subscriptionId = subscriptionId)
        } catch (error: SecurityException) {
            SmsSubmissionResult.Rejected(
                SmsError(
                    SmsErrorCode.SMS_PERMISSION_DENIED,
                    error.message ?: "Permission denied",
                ),
            )
        } catch (error: IllegalArgumentException) {
            SmsSubmissionResult.Rejected(
                SmsError(SmsErrorCode.INVALID_PHONE_NUMBER, error.message ?: "Invalid phone number"),
            )
        } catch (error: Exception) {
            SmsSubmissionResult.Rejected(
                SmsError(SmsErrorCode.INTERNAL_ERROR, error.message ?: "Unknown SMS error"),
            )
        }
    }

    private fun buildRemotePendingIntent(
        jobId: String,
        attemptId: String,
        segmentKey: String,
        callbackCode: Int,
        action: String,
    ): PendingIntent {
        val intent = Intent(context, RemoteSmsSendReceiver::class.java)
            .setAction(action)
            .setPackage(context.packageName)
            .putExtra(RemoteSmsSendContract.EXTRA_JOB_ID, jobId)
            .putExtra(RemoteSmsSendContract.EXTRA_ATTEMPT_ID, attemptId)
            .putExtra(RemoteSmsSendContract.EXTRA_SEGMENT_KEY, segmentKey)

        return PendingIntent.getBroadcast(
            context,
            callbackCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    @Suppress("DEPRECATION")
    private fun smsManager(subscriptionId: Int?): SmsManager {
        val base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            SmsManager.getDefault()
        } ?: SmsManager.getDefault()

        return subscriptionId?.let { id ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                base.createForSubscriptionId(id)
            } else {
                SmsManager.getSmsManagerForSubscriptionId(id)
            }
        } ?: base
    }

    private fun buildPendingIntent(
        messageId: String,
        partId: String,
        callbackCode: Int,
        action: String,
    ): PendingIntent {
        val intent = Intent(context, SmsSendReceiver::class.java)
            .setAction(action)
            .setPackage(context.packageName)
            .putExtra(SmsSendContract.EXTRA_MESSAGE_ID, messageId)
            .putExtra(SmsSendContract.EXTRA_PART_ID, partId)

        return PendingIntent.getBroadcast(
            context,
            callbackCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}