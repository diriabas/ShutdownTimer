package com.shutdown.timer

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.MotionEvent
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

class HorizontalWheelPicker(
    context: Context,
    private val minValue: Int,
    private val maxValue: Int,
    initialValue: Int,
    mainColor: Int,
    sideColor: Int
) : LinearLayout(context) {
    var value: Int = initialValue.coerceIn(minValue, maxValue)
        private set
    private val left = TextView(context)
    private val center = TextView(context)
    private val right = TextView(context)
    private var downX = 0f
    private val wheelTouchListener = OnTouchListener { view, event ->
        when (event.action) {
            MotionEvent.ACTION_DOWN -> { downX = event.x; true }
            MotionEvent.ACTION_UP -> {
                val dx = event.x - downX
                if (abs(dx) > dp(18)) {
                    step(if (dx < 0) 1 else -1)
                } else if (view === left) {
                    step(-1)
                } else if (view === right) {
                    step(1)
                }
                true
            }
            else -> true
        }
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(dp(4), dp(3), dp(4), dp(3))
        left.apply { textSize = 19f; setTextColor(sideColor); gravity = Gravity.CENTER; setOnTouchListener(wheelTouchListener) }
        center.apply { textSize = 29f; setTextColor(mainColor); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setOnTouchListener(wheelTouchListener) }
        right.apply { textSize = 19f; setTextColor(sideColor); gravity = Gravity.CENTER; setOnTouchListener(wheelTouchListener) }
        addView(left, LayoutParams(0, dp(54), 1f))
        addView(center, LayoutParams(0, dp(54), 1.35f))
        addView(right, LayoutParams(0, dp(54), 1f))
        refresh()
    }

    fun setValue(v: Int) { value = v.coerceIn(minValue, maxValue); refresh() }
    private fun step(n: Int) {
        val size = maxValue - minValue + 1
        value = minValue + ((value - minValue + n) % size + size) % size
        refresh()
    }
    private fun refresh() {
        left.text = String.format("%02d", if (value == minValue) maxValue else value - 1)
        center.text = String.format("%02d", value)
        right.text = String.format("%02d", if (value == maxValue) minValue else value + 1)
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
