package com.jaquisoft.jaquisms.core.gateway

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.jaquisoft.jaquisms.MainActivity
import com.jaquisoft.jaquisms.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service that keeps the gateway transport alive only while the user
 * has explicitly enabled it. It is a `dataSync` service: it synchronizes the
 * real-time configuration/state channel with the backend, not a push channel.
 */
@AndroidEntryPoint
class GatewayService : Service() {

    @Inject
    lateinit var manager: GatewayManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watcher: Job? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, notification(GatewayState.CONNECTING))
        watcher = scope.launch {
            manager.state.collect { runtime ->
                val managerCompat = getSystemService(NotificationManager::class.java)
                managerCompat?.notify(NOTIFICATION_ID, notification(runtime.state))
            }
        }
        scope.launch { manager.initialize() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            scope.launch {
                manager.setManualEnabled(false)
                stopSelf()
            }
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    /** Android 14+ dataSync FGS time limit: stop explicitly instead of crashing. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        scope.launch {
            manager.setManualEnabled(false)
            stopSelf(startId)
        }
    }

    override fun onDestroy() {
        watcher?.cancel()
        scope.cancel()
        manager.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun notification(state: GatewayState): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_gateway)
            .setContentTitle(getString(R.string.gateway_notification_channel_name))
            .setContentText(getString(statusText(state)))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun statusText(state: GatewayState): Int = when (state) {
        GatewayState.READY -> R.string.gateway_status_ready
        GatewayState.CONNECTING,
        GatewayState.AUTHENTICATING,
        GatewayState.HANDSHAKING,
        GatewayState.CONNECTED,
        -> R.string.gateway_status_connecting

        GatewayState.RECONNECTING -> R.string.gateway_status_reconnecting
        GatewayState.NETWORK_UNAVAILABLE -> R.string.gateway_status_offline
        GatewayState.PERMISSION_REQUIRED -> R.string.gateway_status_permission
        GatewayState.WAITING_LINK -> R.string.gateway_status_unlinked
        GatewayState.REVOKED -> R.string.gateway_status_revoked
        GatewayState.ERROR -> R.string.gateway_status_error
        GatewayState.DEGRADED -> R.string.gateway_status_degraded
        GatewayState.STOPPING,
        GatewayState.STOPPED,
        GatewayState.IDLE,
        -> R.string.gateway_status_stopped
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.gateway_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.gateway_notification_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "jaquisms_gateway"
        const val NOTIFICATION_ID = 5105
        const val ACTION_STOP = "com.jaquisoft.jaquisms.GATEWAY_STOP"

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, GatewayService::class.java),
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, GatewayService::class.java))
        }
    }
}
