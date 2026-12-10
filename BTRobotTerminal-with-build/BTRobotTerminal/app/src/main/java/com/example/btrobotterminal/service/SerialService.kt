package com.example.btrobotterminal.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.btrobotterminal.BtRobotApp
import com.example.btrobotterminal.MainActivity
import com.example.btrobotterminal.bluetooth.ConnState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Keeps the process alive while the RFCOMM link is up. The link itself is owned by
 * BluetoothSerialClient in AppContainer; this service only provides the foreground notification
 * and stops itself when the link goes down.
 */
class SerialService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watcher: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Bluetooth connection", NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val transport = (application as BtRobotApp).container.transport
        if (intent?.action == ACTION_DISCONNECT) transport.disconnect()

        // Must be called promptly after startForegroundService().
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification("Starting…"),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
        )

        if (watcher == null) {
            watcher = scope.launch {
                transport.state.collect { st ->
                    when (st) {
                        ConnState.Connecting -> update("Connecting…")
                        is ConnState.Connected -> update("Connected to ${st.name}")
                        ConnState.Disconnected, is ConnState.Error -> {
                            ServiceCompat.stopForeground(this@SerialService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                            stopSelf()
                        }
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun update(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(text: String) = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
        .setContentTitle("BT Robot Terminal")
        .setContentText(text)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setContentIntent(
            PendingIntent.getActivity(
                this, 0, Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        )
        .addAction(
            0, "Disconnect",
            PendingIntent.getService(
                this, 1,
                Intent(this, SerialService::class.java).setAction(ACTION_DISCONNECT),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        )
        .build()

    companion object {
        const val ACTION_DISCONNECT = "com.example.btrobotterminal.DISCONNECT"
        private const val CHANNEL_ID = "bt_connection"
        private const val NOTIFICATION_ID = 1
    }
}
