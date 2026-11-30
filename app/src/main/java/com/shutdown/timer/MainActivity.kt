package com.shutdown.timer

import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import android.graphics.Color
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("timer", Context.MODE_PRIVATE) }
    private lateinit var hours: EditText
    private lateinit var minutes: EditText
    private lateinit var daily: Switch
    private lateinit var status: TextView
    private lateinit var countdown: TextView
    private var themeIndex = 0

    private val handler = Handler(Looper.getMainLooper())
    private val countdownUpdater = object : Runnable {
        override fun run() {
            updateCountdown()
            handler.postDelayed(this, 1000L)
        }
    }

    private val backgrounds = intArrayOf(
        0xFF30343B.toInt(), 0xFFECEFF1.toInt(),
        0xFF123B63.toInt(), 0xFFE3F2FD.toInt()
    )
    private val foregrounds = intArrayOf(Color.WHITE, Color.BLACK, Color.WHITE, Color.BLACK)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        themeIndex = prefs.getInt("theme", 0)
        buildUi()
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 100)
        }
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(countdownUpdater)
        countdownUpdater.run()
    }

    override fun onPause() {
        handler.removeCallbacks(countdownUpdater)
        super.onPause()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(22, 28, 22, 20)
            setBackgroundColor(backgrounds[themeIndex])
        }

        fun label(value: String, size: Float = 17f): TextView =
            TextView(this).apply {
                text = value
                textSize = size
                setTextColor(foregrounds[themeIndex])
                gravity = Gravity.CENTER
                setPadding(4, 10, 4, 10)
            }

        root.addView(label("ТАЙМЕР ВЫКЛЮЧЕНИЯ", 23f))
        root.addView(label("Укажи время до сигнала"))
        val timeRow = LinearLayout(this).apply { gravity = Gravity.CENTER }
        hours = EditText(this).apply {
            hint = "Часы"; inputType = 2; setText("0"); setEms(4); gravity = Gravity.CENTER
        }
        minutes = EditText(this).apply {
            hint = "Минуты"; inputType = 2; setText("30"); setEms(4); gravity = Gravity.CENTER
        }
        timeRow.addView(hours)
        timeRow.addView(label(" ч "))
        timeRow.addView(minutes)
        timeRow.addView(label(" мин"))
        root.addView(timeRow)

        daily = Switch(this).apply {
            text = "Ежедневное расписание"
            setTextColor(foregrounds[themeIndex])
            isChecked = prefs.getBoolean("daily", false)
        }
        root.addView(daily)

        root.addView(label("ОСТАЛОСЬ ВРЕМЕНИ", 14f))
        countdown = label("--:--:--", 38f).apply {
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        root.addView(countdown)

        status = label(if (prefs.getBoolean("paused", false)) "Таймер на паузе"
            else if (prefs.getBoolean("scheduled", false)) "Таймер запущен"
            else "Таймер не запущен")
        root.addView(status)

        fun addButton(caption: String, action: () -> Unit) {
            root.addView(Button(this).apply {
                text = caption
                setOnClickListener { action() }
            })
        }

        addButton("Запустить таймер") { startTimer() }
        addButton("Пауза") {
            if (prefs.getBoolean("scheduled", false)) {
                val remaining = prefs.getLong("trigger_at", 0L) - System.currentTimeMillis()
                TimerScheduler.cancel(this)
                prefs.edit().putBoolean("daily", false)
                    .putBoolean("paused", true)
                    .putLong("remaining", remaining.coerceAtLeast(1000L))
                    .apply()
                status.text = "Пауза"
                updateCountdown()
            } else if (prefs.getBoolean("paused", false)) {
                TimerScheduler.schedule(this, prefs.getLong("remaining", 60000L))
                prefs.edit().putBoolean("paused", false).apply()
                status.text = "Таймер продолжен"
                updateCountdown()
            }
        }
        addButton("Отменить таймер") {
            TimerScheduler.cancel(this)
            prefs.edit().putBoolean("paused", false).putLong("remaining", 0L).apply()
            status.text = "Таймер отменён"
            updateCountdown()
        }
        addButton("Сменить тему") {
            themeIndex = (themeIndex + 1) % backgrounds.size
            prefs.edit().putInt("theme", themeIndex).apply()
            buildUi()
            updateCountdown()
        }
        root.addView(label("При срабатывании приложение покажет уведомление. Android не разрешает обычным приложениям выключать телефон или мобильные данные.", 12f))
        setContentView(root)
        updateCountdown()
    }

    private fun updateCountdown() {
        if (!::countdown.isInitialized) return
        val remaining = when {
            prefs.getBoolean("paused", false) ->
                prefs.getLong("remaining", 0L)
            prefs.getBoolean("scheduled", false) ->
                prefs.getLong("trigger_at", 0L) - System.currentTimeMillis()
            else -> 0L
        }
        if (!prefs.getBoolean("scheduled", false) && !prefs.getBoolean("paused", false)) {
            countdown.text = "--:--:--"
            return
        }
        val totalSeconds = ((remaining.coerceAtLeast(0L) + 999L) / 1000L)
        val h = totalSeconds / 3600L
        val m = (totalSeconds % 3600L) / 60L
        val s = totalSeconds % 60L
        countdown.text = String.format(Locale.getDefault(), "%02d:%02d:%02d", h, m, s)
    }

    private fun startTimer() {
        val h = hours.text.toString().toLongOrNull() ?: 0L
        val m = minutes.text.toString().toLongOrNull() ?: 0L
        if (h < 0 || m < 0 || (h == 0L && m == 0L)) {
            Toast.makeText(this, "Укажи время больше нуля", Toast.LENGTH_SHORT).show()
            return
        }
        prefs.edit().putBoolean("paused", false).putLong("remaining", 0L).apply()
        if (daily.isChecked) {
            TimePickerDialog(this, { _, hour, minute ->
                TimerScheduler.scheduleDaily(this, hour, minute)
                status.text = String.format(Locale.getDefault(), "Ежедневно в %02d:%02d", hour, minute)
                updateCountdown()
            }, 23, 0, true).show()
        } else {
            TimerScheduler.schedule(this, (h * 60L + m) * 60_000L)
            status.text = "Таймер запущен"
            updateCountdown()
        }
    }
}
