package com.shutdown.timer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val result = MediaSessionStopper.stopActivePlayback(context)

        val prefs = context.getSharedPreferences("timer", Context.MODE_PRIVATE)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "timer_finished"
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Таймер", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }

        val message = when {
            !result.accessGranted ->
                "Таймер завершён, но нет доступа к управлению музыкой. Разреши его в приложении."
            result.commandsSent > 0 ->
                "Таймер завершён. Плееру отправлена команда остановки воспроизведения."
            result.activeSessions == 0 ->
                "Таймер завершён. Активное воспроизведение не обнаружено."
            else ->
                "Таймер завершён, но плеер не поддержал команду остановки."
        }

        val notification = if (Build.VERSION.SDK_INT >= 26) {
            android.app.Notification.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Таймер выключения")
                .setContentText(message)
                .setStyle(android.app.Notification.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            android.app.Notification.Builder(context)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Таймер выключения")
                .setContentText(message)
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
            context.stopService(Intent(context, TimerForegroundService::class.java))
        }
    }
}
