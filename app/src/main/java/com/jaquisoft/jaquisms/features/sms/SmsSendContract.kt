package com.jaquisoft.jaquisms.features.sms

object SmsSendContract {
    const val ACTION_SENT = "com.jaquisoft.jaquisms.SMS_SENT"
    const val ACTION_DELIVERED = "com.jaquisoft.jaquisms.SMS_DELIVERED"

    const val EXTRA_MESSAGE_ID = "message_id"
    const val EXTRA_PART_ID = "part_id"
}