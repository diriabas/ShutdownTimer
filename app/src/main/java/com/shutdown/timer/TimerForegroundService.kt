package com.shutdown.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class TimerForegroundService : Service() {
    companion object {
        const val ACTION_START = "com.shutdown.timer.action.START"
        const val ACTION_STOP = "com.shutdown.timer.action.STOP"
        private const val CHANNEL_ID = "timer_running"
        private const val NOTIFICATION_ID = 4109
    }

    private val handler = Handler(Looper.getMainLooper())
    private var countdownEndAt = 0L

    private val countdownUpdater = object : Runnable {
        override fun run() {
            val endAt = getSharedPreferences("timer", MODE_PRIVATE)
                .getLong("trigger_at", countdownEndAt)
            countdownEndAt = endAt
            val notification = buildNotification(endAt)
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(NOTIFICATION_ID, notification)
            if (endAt > System.currentTimeMillis() &&
                getSharedPreferences("timer", MODE_PRIVATE).getBoolean("scheduled", false)) {
                handler.postDelayed(this, 1000L)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                handler.removeCallbacks(countdownUpdater)
                @Suppress("DEPRECATION")
                stopForeground(true)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                countdownEndAt = getSharedPreferences("timer", MODE_PRIVATE)
                    .getLong("trigger_at", 0L)
                startForeground(NOTIFICATION_ID, buildNotification(countdownEndAt))
                handler.removeCallbacks(countdownUpdater)
                handler.post(countdownUpdater)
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
        return builder
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Таймер выключения работает")
            .setContentText(content)
            .setOngoing(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build()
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

    override fun onDestroy() {
        handler.removeCallbacks(countdownUpdater)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
