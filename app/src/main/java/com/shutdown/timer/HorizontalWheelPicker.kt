package com.shutdown.timer

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.SoundEffectConstants
import android.view.VelocityTracker
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.roundToInt

class HorizontalWheelPicker(
    context: Context,
    private val minValue: Int,
    private val maxValue: Int,
    initialValue: Int,
    private val mainColor: Int,
    private val sideColor: Int,
    private val accentColor: Int
) : LinearLayout(context) {
    var value: Int = initialValue.coerceIn(minValue, maxValue)
        private set

    private val left = TextView(context)
    private val center = TextView(context)
    private val right = TextView(context)
    private var downX = 0f
    private var tracker: VelocityTracker? = null
    private var animator: ValueAnimator? = null

    private val touchListener = OnTouchListener { view, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                animator?.cancel()
                tracker?.recycle()
                tracker = VelocityTracker.obtain().also { it.addMovement(event) }
                downX = event.x
                true
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(event)
                true
            }
            MotionEvent.ACTION_UP -> {
                tracker?.addMovement(event)
                tracker?.computeCurrentVelocity(1000)
                val dx = event.x - downX
                val velocity = tracker?.xVelocity ?: 0f
                tracker?.recycle()
                tracker = null
                if (abs(dx) > dp(12)) {
                    val steps = if (abs(velocity) > 250f) {
                        (abs(velocity) / 850f).roundToInt().coerceIn(2, 18)
                    } else {
                        (abs(dx) / dp(34)).roundToInt().coerceAtLeast(1)
                    }
                    fling(if (dx < 0) 1 else -1, steps)
                } else if (view === left) {
                    fling(-1, 1)
                } else if (view === right) {
                    fling(1, 1)
                }
                true
            }
            MotionEvent.ACTION_CANCEL -> {
                tracker?.recycle()
                tracker = null
                true
            }
            else -> true
        }
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(4), dp(8), dp(4))
        background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFF667789.toInt(), 0xFF25384B.toInt(), 0xFF172636.toInt(), 0xFF40566B.toInt())
        ).apply {
            cornerRadius = dp(20).toFloat()
            setStroke(dp(1), accentColor)
        }
        elevation = dp(5).toFloat()
        left.apply {
            textSize = 22f
            setTextColor(0xFF91A4B7.toInt())
            gravity = Gravity.CENTER
            setShadowLayer(dp(2).toFloat(), 0f, dp(1).toFloat(), 0xAA000000.toInt())
            setOnTouchListener(touchListener)
        }
        center.apply {
            textSize = 38f
            setTextColor(0xFFFFF1C9.toInt())
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            gravity = Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF344C61.toInt(), 0xFF172B3E.toInt(), 0xFF344C61.toInt())
            ).apply {
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), 0xFF9AB4C9.toInt())
            }
            setShadowLayer(dp(4).toFloat(), 0f, dp(2).toFloat(), 0xCC000000.toInt())
            setOnTouchListener(touchListener)
        }
        right.apply {
            textSize = 22f
            setTextColor(0xFF91A4B7.toInt())
            gravity = Gravity.CENTER
            setShadowLayer(dp(2).toFloat(), 0f, dp(1).toFloat(), 0xAA000000.toInt())
            setOnTouchListener(touchListener)
        }
        addView(left, LayoutParams(0, dp(76), 1f))
        addView(center, LayoutParams(0, dp(76), 1.5f))
        addView(right, LayoutParams(0, dp(76), 1f))
        refresh()
    }

    fun setValue(v: Int) {
        animator?.cancel()
        value = v.coerceIn(minValue, maxValue)
        refresh()
    }

    private fun fling(direction: Int, steps: Int) {
        animator?.cancel()
        var completed = 0
        animator = ValueAnimator.ofInt(0, steps).apply {
            duration = (180L + steps * 28L).coerceAtMost(650L)
            interpolator = DecelerateInterpolator(1.7f)
            addUpdateListener { animation ->
                val target = animation.animatedValue as Int
                while (completed < target) {
                    step(direction)
                    completed++
                }
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    center.playSoundEffect(SoundEffectConstants.CLICK)
                }
            })
            start()
        }
    }

    private fun step(amount: Int) {
        val size = maxValue - minValue + 1
        value = minValue + ((value - minValue + amount) % size + size) % size
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        refresh()
    }

    private fun refresh() {
        left.text = String.format("%02d", if (value == minValue) maxValue else value - 1)
        center.text = String.format("%02d", value)
        right.text = String.format("%02d", if (value == maxValue) minValue else value + 1)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
