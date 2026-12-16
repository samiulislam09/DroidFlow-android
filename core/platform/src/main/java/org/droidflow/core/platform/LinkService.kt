package org.droidflow.core.platform

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class LinkService : Service() {
    @Inject lateinit var manager: ConnectionManager

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            manager.disconnect()
            stopSelf(startId)
            return START_NOT_STICKY
        }
        val notifications = requireNotNull(getSystemService(NotificationManager::class.java))
        notifications.createNotificationChannel(NotificationChannel(CHANNEL, "Mac connection", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 1, Intent(this, LinkService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, CHANNEL)
            .setContentTitle("DroidFlow sharing is on")
            .setContentText("Open DroidFlow for Mac connection status.")
            .setContentIntent(PendingIntent.getActivity(this, 0, requireNotNull(packageManager.getLaunchIntentForPackage(packageName)), PendingIntent.FLAG_IMMUTABLE))
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Disconnect", stop).build())
            .build()
        startForeground(1, notification)
        manager.started { stopSelf(startId) }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (manager.link.value.running) manager.disconnect()
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL = "connection"
        const val STOP = "org.droidflow.DISCONNECT"
    }
}
