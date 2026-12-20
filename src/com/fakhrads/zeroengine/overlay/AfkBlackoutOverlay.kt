/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.fakhrads.zeroengine.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.fakhrads.zeroengine.R
import java.util.Date
import kotlin.math.roundToInt

/**
 * Pure-black OLED blackout & touch lock overlay for AFK auto-farming or large in-game downloads.
 *
 * Keeps the game running in the foreground while dimming backlight brightness to minimum,
 * blocking accidental pocket touches, and gently shifting the minimal telemetry readout every
 * 60 seconds to prevent OLED burn-in.
 */
class AfkBlackoutOverlay(
    private val context: Context,
    private val onUnlocked: () -> Unit = {},
) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private val main = Handler(Looper.getMainLooper())

    private var root: FrameLayout? = null
    private var infoContainer: LinearLayout? = null
    private var clockText: TextView? = null
    private var statsText: TextView? = null
    private var shiftStep = 0
    private var lastFps = 0f

    val isShowing: Boolean get() = root != null

    private val clockTick = object : Runnable {
        override fun run() {
            if (root == null) return
            updateClockAndBattery()
            // Subtle OLED burn-in shift every 30s
            shiftStep = (shiftStep + 1) % 6
            val dx = ((shiftStep % 3) - 1) * dp(12f)
            val dy = ((shiftStep / 3) - 0.5f) * dp(16f)
            infoContainer?.translationX = dx
            infoContainer?.translationY = dy
            main.postDelayed(this, 30_000L)
        }
    }

    fun updateFps(fps: Float) {
        lastFps = fps
        if (root != null) {
            updateClockAndBattery()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (root != null) return

        val container = FrameLayout(context).apply {
            setBackgroundColor(0xFF000000.toInt())
            isClickable = true
            isFocusable = true
        }

        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val clock = TextView(context).apply {
            setTextColor(0x55FFFFFF)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 44f)
            letterSpacing = 0.04f
        }
        val subtitle = TextView(context).apply {
            text = context.getString(R.string.overlay_afk_active)
            setTextColor(0x44FFFFFF)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, dp(4), 0, dp(10))
        }
        val stats = TextView(context).apply {
            setTextColor(0x665AC8C0)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        info.addView(clock, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        info.addView(subtitle, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        info.addView(stats, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))

        container.addView(
            info,
            FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER),
        )

        // Slide-to-unlock pill at bottom (prevents accidental single taps in pocket)
        val trackWidth = dp(248)
        val trackHeight = dp(52)
        val thumbSize = dp(44)
        val trackPad = dp(4)
        val maxTravel = (trackWidth - thumbSize - trackPad * 2).toFloat()

        val track = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                setColor(0x1EFFFFFF)
                cornerRadius = trackHeight / 2f
                setStroke(dp(1), 0x33FFFFFF)
            }
        }
        val hint = TextView(context).apply {
            text = context.getString(R.string.overlay_afk_slide_unlock)
            setTextColor(0x77FFFFFF)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            gravity = Gravity.CENTER
        }
        track.addView(hint, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        val thumb = TextView(context).apply {
            text = "››"
            setTextColor(0xFF0B1016.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0xCC5AC8C0.toInt())
                cornerRadius = thumbSize / 2f
            }
        }
        val thumbLp = FrameLayout.LayoutParams(thumbSize, thumbSize, Gravity.START or Gravity.CENTER_VERTICAL).apply {
            marginStart = trackPad
        }
        track.addView(thumb, thumbLp)

        var downRawX = 0f
        var dragging = false
        thumb.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = ev.rawX
                    dragging = true
                    v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!dragging) return@setOnTouchListener false
                    val dx = (ev.rawX - downRawX).coerceIn(0f, maxTravel)
                    v.translationX = dx
                    hint.alpha = (1f - (dx / maxTravel) * 0.9f).coerceIn(0.1f, 1f)
                    if (dx >= maxTravel * 0.88f) {
                        dragging = false
                        v.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        hide()
                        onUnlocked()
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        dragging = false
                        v.animate().translationX(0f).setDuration(180).start()
                        hint.animate().alpha(1f).setDuration(180).start()
                    }
                    true
                }
                else -> false
            }
        }

        val trackLp = FrameLayout.LayoutParams(trackWidth, trackHeight, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = dp(42)
        }
        container.addView(track, trackLp)

        val lp = WindowManager.LayoutParams(
            MATCH_PARENT,
            MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_FULLSCREEN,
            PixelFormat.OPAQUE,
        ).apply {
            screenBrightness = 0.01f
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }

        if (runCatching { wm?.addView(container, lp); true }.getOrDefault(false)) {
            root = container
            infoContainer = info
            clockText = clock
            statsText = stats
            updateClockAndBattery()
            main.removeCallbacks(clockTick)
            main.postDelayed(clockTick, 30_000L)
        }
    }

    fun hide() {
        main.removeCallbacks(clockTick)
        val v = root ?: return
        runCatching { wm?.removeViewImmediate(v) }
        root = null
        infoContainer = null
        clockText = null
        statsText = null
    }

    private fun updateClockAndBattery() {
        clockText?.text = DateFormat.getTimeFormat(context).format(Date())
        val batt = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batt?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batt?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val pct = if (level >= 0) (level * 100 / scale) else -1
        val tempC = (batt?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f

        val parts = ArrayList<String>(3)
        if (lastFps > 0f) parts.add("${lastFps.roundToInt()} FPS")
        if (pct >= 0) parts.add("$pct%")
        if (tempC > 0f) parts.add(String.format("%.1f°C", tempC))
        statsText?.text = parts.joinToString("  ·  ")
    }

    private fun dp(v: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, context.resources.displayMetrics)

    private fun dp(v: Int): Int = dp(v.toFloat()).toInt()
}
