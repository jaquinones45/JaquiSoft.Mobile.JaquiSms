package com.jaquisoft.jaquisms.core.permissions

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class SmsPermissionState {
    GRANTED,
    DENIED,
    PERMANENTLY_DENIED,
    NOT_REQUIRED,
    UNAVAILABLE,
}

data class SmsPermissionStatus(
    val sendSms: SmsPermissionState,
    val phoneState: SmsPermissionState,
    val telephonyAvailable: Boolean,
) {
    val canSendSms: Boolean get() = sendSms == SmsPermissionState.GRANTED
    val canReadSims: Boolean get() = phoneState == SmsPermissionState.GRANTED
    val isPermanentlyDenied: Boolean
        get() = sendSms == SmsPermissionState.PERMANENTLY_DENIED ||
            phoneState == SmsPermissionState.PERMANENTLY_DENIED
}

interface SmsPermissionChecker {
    fun canSendSms(): Boolean
    fun canReadPhoneState(): Boolean
    fun isTelephonyAvailable(): Boolean
}

@Singleton
class SmsPermissionManager @Inject constructor(
    @ApplicationContext private val context: Context,
) : SmsPermissionChecker {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun status(activity: Activity? = null): SmsPermissionStatus {
        val telephony = isTelephonyAvailable()
        return SmsPermissionStatus(
            sendSms = stateFor(
                Manifest.permission.SEND_SMS,
                activity,
                KEY_REQUESTED_SEND_SMS,
                telephony,
            ),
            phoneState = stateFor(
                Manifest.permission.READ_PHONE_STATE,
                activity,
                KEY_REQUESTED_PHONE_STATE,
                telephony,
            ),
            telephonyAvailable = telephony,
        )
    }

    fun requiredPermissions(): Array<String> = arrayOf(
        Manifest.permission.SEND_SMS,
        Manifest.permission.READ_PHONE_STATE,
    )

    fun shouldShowRationale(activity: Activity, permission: String): Boolean =
        ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)

    fun markRequested() {
        prefs.edit()
            .putBoolean(KEY_REQUESTED_SEND_SMS, true)
            .putBoolean(KEY_REQUESTED_PHONE_STATE, true)
            .apply()
    }

    fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    override fun canSendSms(): Boolean = isGranted(Manifest.permission.SEND_SMS)

    override fun canReadPhoneState(): Boolean = isGranted(Manifest.permission.READ_PHONE_STATE)

    override fun isTelephonyAvailable(): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)

    private fun stateFor(
        permission: String,
        activity: Activity?,
        requestedKey: String,
        telephonyAvailable: Boolean,
    ): SmsPermissionState {
        if (!telephonyAvailable) return SmsPermissionState.UNAVAILABLE
        if (isGranted(permission)) return SmsPermissionState.GRANTED
        val requested = prefs.getBoolean(requestedKey, false)
        if (activity != null && requested &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
        ) {
            return SmsPermissionState.PERMANENTLY_DENIED
        }
        return SmsPermissionState.DENIED
    }

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val PREFS_NAME = "jaquisms_permissions"
        const val KEY_REQUESTED_SEND_SMS = "requested_send_sms"
        const val KEY_REQUESTED_PHONE_STATE = "requested_phone_state"
    }
}