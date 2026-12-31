package com.haydaybot.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.haydaybot.ui.MainActivity

/**
 * Foreground service that keeps the process alive while the bot runs.
 * Shows a persistent notification with Stop action.
 */
class BotForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "bot_channel"
        const val NOTIF_ID   = 1
        const val ACTION_STOP = "com.haydaybot.STOP"
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            BotAccessibilityService.instance?.stopBot()
            stopService(Intent(this, ScreenshotService::class.java))
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIF_ID, buildNotification())
        return START_STICKY
    }

    override fun onDestroy() {
        BotAccessibilityService.instance?.stopBot()
        stopService(Intent(this, ScreenshotService::class.java))
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ── Notification ──────────────────────────────────────────────────────────

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 0,
            Intent(this, BotForegroundService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(com.haydaybot.R.string.notif_running_title))
            .setContentText(getString(com.haydaybot.R.string.notif_running_text))
            .setSmallIcon(android.R.drawable.ic_menu_crop)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_delete, getString(com.haydaybot.R.string.notif_stop), stopIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID, getString(com.haydaybot.R.string.notif_channel_bot), NotificationManager.IMPORTANCE_LOW
        ).apply { description = getString(com.haydaybot.R.string.notif_description_bot) }
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }
}
