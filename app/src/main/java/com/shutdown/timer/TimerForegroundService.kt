package com.shutdown.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder

class TimerForegroundService : Service() {
    companion object {
        const val ACTION_START = "com.shutdown.timer.action.START"
        const val ACTION_STOP = "com.shutdown.timer.action.STOP"
        private const val CHANNEL_ID = "timer_running"
        private const val NOTIFICATION_ID = 4109
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                @Suppress("DEPRECATION")
                stopForeground(true)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val endAt = getSharedPreferences("timer", MODE_PRIVATE)
                    .getLong("trigger_at", 0L)
                val notification = buildNotification(endAt)
                startForeground(NOTIFICATION_ID, notification)
            }
        }
        return START_STICKY
    }

    private fun buildNotification(endAt: Long): Notification {
        val content = if (endAt > 0L) {
            "Осталось: " + remainingText(endAt)
        } else {
            "Ожидание завершения таймера"
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Таймер выключения работает")
            .setContentText(content)
            .setOngoing(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_SERVICE)

        // Android updates this countdown itself, without reopening the app.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && endAt > 0L) {
            builder.setWhen(endAt)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
        }
        return builder.build()
    }

    private fun remainingText(endAt: Long): String {
        val seconds = ((endAt - System.currentTimeMillis()).coerceAtLeast(0L) + 999L) / 1000L
        val hours = seconds / 3600L
        val minutes = (seconds % 3600L) / 60L
        val secs = seconds % 60L
        return String.format(java.util.Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, secs)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Работа таймера", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
