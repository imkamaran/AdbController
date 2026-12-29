package com.adbcontroller

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableSharedFlow

/** Keeps the existing activity-scoped session alive while the task is backgrounded. */
class ConnectionService : Service() {
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == DISCONNECT) {
            disconnects.tryEmit(Unit)
            stopSelf()
            return START_NOT_STICKY
        }
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(
                CHANNEL, "Device connection", NotificationManager.IMPORTANCE_LOW
            ))
        }
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1,
            Intent(this, ConnectionService::class.java).setAction(DISCONNECT), PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_connection)
            .setContentTitle("ADB Controller")
            .setContentText(intent?.getStringExtra(STATUS))
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .addAction(0, "Disconnect", stop)
            .build()
        startForeground(42, notification)
        return START_NOT_STICKY
    }

    companion object {
        private const val CHANNEL = "connection"
        private const val DISCONNECT = "com.adbcontroller.DISCONNECT"
        const val STATUS = "status"
        internal val disconnects = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    }
}
