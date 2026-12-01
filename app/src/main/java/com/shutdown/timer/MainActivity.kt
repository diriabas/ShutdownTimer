package com.shutdown.timer

import android.app.Activity
import android.app.AlertDialog
import android.app.AlarmManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("timer", Context.MODE_PRIVATE) }
    private lateinit var hoursPicker: HorizontalWheelPicker
    private lateinit var minutesPicker: HorizontalWheelPicker
    private lateinit var status: TextView
    private lateinit var countdown: TextView
    private var themeIndex = 2
    private var permissionFlowActive = false

    private val handler = Handler(Looper.getMainLooper())
    private val countdownUpdater = object : Runnable {
        override fun run() {
            updateCountdown()
            handler.postDelayed(this, 1000L)
        }
    }

    private data class Palette(
        val background: Int, val surface: Int, val accent: Int,
        val text: Int, val muted: Int, val input: Int
    )

    private val palettes = arrayOf(
        Palette(0xFF252A32.toInt(), 0xFF343B46.toInt(), 0xFF5486C8.toInt(), Color.WHITE, 0xFFB8C0CC.toInt(), 0xFF424B58.toInt()),
        Palette(0xFF10243A.toInt(), 0xFF1B3552.toInt(), 0xFF4A9BE8.toInt(), Color.WHITE, 0xFFB8CDE2.toInt(), 0xFF274766.toInt()),
        Palette(0xFFEAF4FC.toInt(), Color.WHITE, 0xFF3184C6.toInt(), 0xFF17324A.toInt(), 0xFF617D94.toInt(), 0xFFDCEBF7.toInt()),
        Palette(0xFF10291F.toInt(), 0xFF1C4432.toInt(), 0xFF45B77A.toInt(), Color.WHITE, 0xFFB6D8C4.toInt(), 0xFF285A42.toInt()),
        Palette(0xFF101D2A.toInt(), 0x663B617A, 0xFF72C8E8.toInt(), Color.WHITE, 0xFFC0D8E5.toInt(), 0x665A7D91)
    )
    private val palette: Palette get() = palettes[themeIndex]

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        themeIndex = prefs.getInt("theme", 2).coerceIn(0, palettes.lastIndex)
        buildUi()
        window.decorView.post { maybeStartPermissionFlow() }
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(countdownUpdater)
        countdownUpdater.run()
        if (permissionFlowActive) continuePermissionFlow()
    }

    override fun onPause() {
        handler.removeCallbacks(countdownUpdater)
        super.onPause()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int = 20): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun text(value: String, size: Float, color: Int = palette.text, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun addGap(parent: LinearLayout, height: Int) {
        parent.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun makeButton(caption: String, color: Int, action: () -> Unit): TextView =
        TextView(this).apply {
            text = caption
            textSize = 15f
            setTextColor(palette.text)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    blend(palette.surface, Color.WHITE, 0.10f),
                    palette.surface,
                    blend(palette.surface, Color.BLACK, 0.12f)
                )
            ).apply {
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), blend(palette.accent, Color.WHITE, 0.28f))
            }
            elevation = dp(3).toFloat()
            setPadding(dp(12), dp(12), dp(12), dp(12))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }

    private fun blend(base: Int, overlay: Int, amount: Float): Int {
        val inverse = 1f - amount
        val a = Color.alpha(base)
        val r = (Color.red(base) * inverse + Color.red(overlay) * amount).toInt()
        val g = (Color.green(base) * inverse + Color.green(overlay) * amount).toInt()
        val b = (Color.blue(base) * inverse + Color.blue(overlay) * amount).toInt()
        return Color.argb(a, r, g, b)
    }

    private fun buildUi() {
        val p = palette
        // Match Android's bottom navigation bar to the selected app theme.
        window.navigationBarColor = p.background
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = if (Color.luminance(p.background) > 0.5f) {
            View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        } else {
            0
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(p.background)
            // Insets are added below so content stays clear of Android system bars.
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }

        val scrollView = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setBackgroundColor(p.background)
            addView(root, android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }

        root.setOnApplyWindowInsetsListener { view, insets ->
            @Suppress("DEPRECATION")
            val topInset = insets.systemWindowInsetTop
            @Suppress("DEPRECATION")
            val bottomInset = insets.systemWindowInsetBottom
            view.setPadding(dp(12), dp(8) + topInset, dp(12), dp(8) + bottomInset)
            insets
        }

        root.addView(text("ТАЙМЕР", 13f, p.accent, true))
        addGap(root, 4)
        root.addView(text("Выключения", 24f, p.text, true))
        addGap(root, 6)

        val timerCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = rounded(p.surface, 20)
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        timerCard.addView(text("ОСТАЛОСЬ ВРЕМЕНИ", 12f, p.muted, true))
        countdown = text("--:--:--", 30f, p.text, true).apply {
            setPadding(0, dp(3), 0, dp(3))
            letterSpacing = 0.04f
        }
        timerCard.addView(countdown)
        status = text(currentStatus(), 13f, p.accent, true)
        timerCard.addView(status)
        root.addView(timerCard, LinearLayout.LayoutParams(-1, -2))
        addGap(root, 6)

        val setupCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(p.surface, 20)
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        setupCard.addView(text("ВРЕМЯ ДО СИГНАЛА", 12f, p.muted, true))
        addGap(setupCard, 2)
        hoursPicker = HorizontalWheelPicker(this, 0, 99, 0, p.text, p.muted, p.accent)
        setupCard.addView(text("ЧАСЫ", 11f, p.muted, true))
        setupCard.addView(hoursPicker, LinearLayout.LayoutParams(-1, -2))
        addGap(setupCard, 4)
        setupCard.addView(text("МИНУТЫ", 11f, p.muted, true))
        minutesPicker = HorizontalWheelPicker(this, 0, 59, 30, p.text, p.muted, p.accent)
        setupCard.addView(minutesPicker, LinearLayout.LayoutParams(-1, -2))
        root.addView(setupCard, LinearLayout.LayoutParams(-1, -2))
        addGap(root, 5)

        val start = makeButton("ЗАПУСТИТЬ ТАЙМЕР", p.accent) { startTimer() }
        root.addView(start, LinearLayout.LayoutParams(-1, -2))
        addGap(root, 6)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val pause = makeButton("Пауза / Продолжить", p.input) { togglePause() }
        val cancel = makeButton("Отменить", p.surface) { cancelTimer() }
        controls.addView(pause, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(5) })
        controls.addView(cancel, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(5) })
        root.addView(controls, LinearLayout.LayoutParams(-1, -2))
        addGap(root, 4)

        val themeButton = makeButton("Сменить оформление", p.surface) {
            themeIndex = (themeIndex + 1) % palettes.size
            prefs.edit().putInt("theme", themeIndex).apply()
            buildUi()
        }
        root.addView(themeButton, LinearLayout.LayoutParams(-1, -2))
        addGap(root, 4)
        root.addView(text("Версия ${appVersionLabel()}", 11f, p.muted))
        setContentView(scrollView)
        scrollView.requestApplyInsets()
        updateCountdown()
    }

    private fun maybeStartPermissionFlow() {
        if (prefs.getBoolean("permission_intro_done", false)) return
        val notificationsOk = Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (notificationsOk && hasExactAlarmAccess() && MediaSessionStopper.hasAccess(this)) {
            prefs.edit().putBoolean("permission_intro_done", true).apply()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Разрешения таймера")
            .setMessage("Для работы таймера в фоне нужны разрешения на уведомления, точные будильники и управление воспроизведением музыки. Сейчас последовательно откроются необходимые системные настройки.")
            .setNegativeButton("Позже") { _, _ ->
                prefs.edit().putBoolean("permission_intro_done", true).apply()
            }
            .setPositiveButton("Продолжить") { _, _ ->
                prefs.edit().putBoolean("permission_intro_done", true).putInt("permission_step", 0).apply()
                permissionFlowActive = true
                continuePermissionFlow()
            }
            .show()
    }

    private fun continuePermissionFlow() {
        if (!permissionFlowActive) return
        val step = prefs.getInt("permission_step", 0)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED &&
            step <= 0) {
            prefs.edit().putInt("permission_step", 1).apply()
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 100)
            return
        }
        if (!hasExactAlarmAccess() && step <= 1) {
            prefs.edit().putInt("permission_step", 2).apply()
            openExactAlarmSettings()
            return
        }
        if (!MediaSessionStopper.hasAccess(this) && step <= 2) {
            prefs.edit().putInt("permission_step", 3).apply()
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "Включи доступ к управлению воспроизведением в системных настройках", Toast.LENGTH_LONG).show()
            }
            return
        }
        permissionFlowActive = false
        Toast.makeText(this, "Проверка разрешений завершена", Toast.LENGTH_SHORT).show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && permissionFlowActive) continuePermissionFlow()
    }

    private fun hasExactAlarmAccess(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarm = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarm.canScheduleExactAlarms()
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:$packageName")
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
    }

    @Suppress("DEPRECATION")
    private fun appVersionLabel(): String {
        val info = packageManager.getPackageInfo(packageName, 0)
        val versionName = info.versionName ?: "1.0"
        val buildNumber = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        return "$versionName • сборка $buildNumber"
    }

    private fun currentStatus(): String = when {
        prefs.getBoolean("paused", false) -> "НА ПАУЗЕ"
        prefs.getBoolean("scheduled", false) -> "ТАЙМЕР РАБОТАЕТ"
        else -> "ТАЙМЕР НЕ ЗАПУЩЕН"
    }

    private fun updateCountdown() {
        if (!::countdown.isInitialized) return
        val paused = prefs.getBoolean("paused", false)
        val scheduled = prefs.getBoolean("scheduled", false)
        val remaining = when {
            paused -> prefs.getLong("remaining", 0L)
            scheduled -> prefs.getLong("trigger_at", 0L) - System.currentTimeMillis()
            else -> 0L
        }
        countdown.text = if (!paused && !scheduled) "--:--:--" else {
            val totalSeconds = (remaining.coerceAtLeast(0L) + 999L) / 1000L
            val h = totalSeconds / 3600L
            val m = (totalSeconds % 3600L) / 60L
            val s = totalSeconds % 60L
            String.format(Locale.getDefault(), "%02d:%02d:%02d", h, m, s)
        }
        if (::status.isInitialized) status.text = currentStatus()
    }

    private fun togglePause() {
        if (prefs.getBoolean("scheduled", false)) {
            val remaining = prefs.getLong("trigger_at", 0L) - System.currentTimeMillis()
            TimerScheduler.cancel(this)
            prefs.edit().putBoolean("daily", false)
                .putBoolean("paused", true)
                .putLong("remaining", remaining.coerceAtLeast(1000L))
                .apply()
        } else if (prefs.getBoolean("paused", false)) {
            TimerScheduler.schedule(this, prefs.getLong("remaining", 60000L))
            prefs.edit().putBoolean("paused", false).apply()
        } else {
            Toast.makeText(this, "Сначала запусти таймер", Toast.LENGTH_SHORT).show()
        }
        updateCountdown()
    }

    private fun cancelTimer() {
        TimerScheduler.cancel(this)
        prefs.edit().putBoolean("paused", false).putLong("remaining", 0L).apply()
        updateCountdown()
    }

    private fun startTimer() {
        if (!MediaSessionStopper.hasAccess(this)) {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "Включи доступ к управлению воспроизведением в настройках уведомлений", Toast.LENGTH_LONG).show()
            }
            Toast.makeText(this, "Сначала разреши управление музыкой, затем запусти таймер", Toast.LENGTH_LONG).show()
            return
        }
        if (!hasExactAlarmAccess()) {
            openExactAlarmSettings()
            Toast.makeText(this, "Разреши точные будильники и затем снова запусти таймер", Toast.LENGTH_LONG).show()
            return
        }
        val h = hoursPicker.value.toLong()
        val m = minutesPicker.value.toLong()
        if (h < 0 || m < 0 || (h == 0L && m == 0L)) {
            Toast.makeText(this, "Укажи время больше нуля", Toast.LENGTH_SHORT).show()
            return
        }
        prefs.edit().putBoolean("paused", false).putLong("remaining", 0L).apply()
        prefs.edit().putBoolean("daily", false).apply()
        TimerScheduler.schedule(this, (h * 60L + m) * 60_000L)
        updateCountdown()
    }
}
