package com.shutdown.timer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        // Only mute media playback. Calls, alarms and notification volume are unchanged.
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)

        val prefs = context.getSharedPreferences("timer", Context.MODE_PRIVATE)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "timer_finished"
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Таймер", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val notification = if (Build.VERSION.SDK_INT >= 26) {
            android.app.Notification.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Таймер выключения")
                .setContentText("Время таймера истекло. Звук музыки и видео отключён.")
                .setAutoCancel(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            android.app.Notification.Builder(context)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Таймер выключения")
                .setContentText("Время таймера истекло. Звук музыки и видео отключён.")
                .setAutoCancel(true)
                .build()
        }
        manager.notify(4108, notification)

        if (prefs.getBoolean("daily", false)) {
            TimerScheduler.scheduleDaily(
                context,
                prefs.getInt("daily_hour", 23),
                prefs.getInt("daily_minute", 0)
            )
        } else {
            prefs.edit().putBoolean("scheduled", false).apply()
        }
    }
}
