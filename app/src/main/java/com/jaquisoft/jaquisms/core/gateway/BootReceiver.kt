package com.jaquisoft.jaquisms.core.gateway

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Boot recovery is DISABLED in the manifest by default: the gateway is never
 * restarted implicitly after a reboot. Enabling this component is an explicit
 * user opt-in; even then the service start is attempted best-effort and honors
 * the platform's background-start restrictions.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_BOOT_RECOVERY, false)) return
        runCatching { GatewayService.start(context) }
    }

    companion object {
        const val PREFS_NAME = "jaquisms_gateway_boot"
        const val KEY_BOOT_RECOVERY = "boot_recovery_enabled"
    }
}
