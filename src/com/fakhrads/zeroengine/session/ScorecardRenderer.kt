/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.fakhrads.zeroengine.session

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.SystemProperties
import android.text.format.DateFormat
import java.io.File
import java.io.FileOutputStream
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Renders a shareable 1080x1350 flagship dark-glass PNG benchmark scorecard for any recorded
 * ZeroEngine gaming session (Avg FPS, 1% Low FPS, stability %, peak temp, drain/hr, and FPS graph).
 */
object ScorecardRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 1350

    fun renderToFile(
        context: Context,
        gameTitle: String,
        session: SessionStore.Summary,
        fpsCurve: FloatArray,
    ): File? = runCatching {
        val dir = File(context.cacheDir, "scorecards").apply { mkdirs() }
        // Clean up previous exports so cache stays small
        dir.listFiles()?.forEach { runCatching { it.delete() } }

        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        drawCard(context, c, gameTitle, session, fpsCurve)

        val safeName = gameTitle.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifEmpty { "session" }
        val out = File(dir, "zeroengine-$safeName-${session.id}.png")
        FileOutputStream(out).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
            fos.flush()
        }
        bmp.recycle()
        out
    }.getOrNull()

    private fun drawCard(
        context: Context,
        c: Canvas,
        gameTitle: String,
        session: SessionStore.Summary,
        fpsCurve: FloatArray,
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(),
                intArrayOf(0xFF080D14.toInt(), 0xFF0E1722.toInt(), 0xFF091018.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

        // Subtle ambient glow top-right
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                WIDTH * 0.4f, 0f, WIDTH.toFloat(), HEIGHT * 0.35f,
                0x2A5AC8C0, 0x00000000, Shader.TileMode.CLAMP,
            )
        }
        c.drawCircle(WIDTH * 0.85f, 160f, 360f, glowPaint)

        val pad = 64f
        val accent = 0xFF5AC8C0.toInt()
        val plate = 0xFF141E28.toInt()
        val strokeCol = 0x26FFFFFF
        val textPrimary = 0xFFF4F7FA.toInt()
        val textMuted = 0x99F4F7FA.toInt()

        val platePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = plate }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = strokeCol
        }

        // Top Badge Pill
        val pillRect = RectF(pad, 64f, pad + 390f, 118f)
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x225AC8C0 }
        c.drawRoundRect(pillRect, 27f, 27f, pillBg)
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        c.drawText("ZEROENGINE BENCHMARK", pad + 26f, 100f, badgeText)

        // Date top-right
        val dateStr = DateFormat.getMediumDateFormat(context).format(Date(session.startedAt))
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 26f
            textAlign = Paint.Align.RIGHT
        }
        c.drawText(dateStr, WIDTH - pad, 100f, datePaint)

        // Game title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 60f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val clippedTitle = if (gameTitle.length > 22) gameTitle.take(21) + "…" else gameTitle
        c.drawText(clippedTitle, pad, 206f, titlePaint)

        // Device & Session metadata subtitle
        val zoVer = SystemProperties.get("ro.zeroone.version").ifBlank { Build.VERSION.RELEASE }
        val mins = max(1, (session.seconds / 60))
        val prof = session.profile ?: "AUTO"
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 28f
        }
        c.drawText("${Build.MODEL}  ·  ZeroOne $zoVer  ·  ${mins} min  ·  $prof", pad, 254f, subPaint)

        // 2x2 Big Metric Cards
        val stabilityPct = if (session.average > 0f) {
            ((session.low1 / session.average) * 100f).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
        val gap = 24f
        val tileW = (WIDTH - pad * 2 - gap) / 2f
        val tileH = 190f
        val gridTop = 304f

        val peakTemp = session.maxSkinTemp ?: session.maxCpuTemp ?: session.maxBoardTemp
        val tempStr = peakTemp?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—"
        val drainStr = session.drainPerHour?.let { String.format(Locale.US, "%.1f%%/h", it) } ?: "—"

        drawMetricTile(
            c, RectF(pad, gridTop, pad + tileW, gridTop + tileH),
            "AVG FPS", String.format(Locale.US, "%.1f", session.average),
            "Min ${session.minimum.roundToInt()} fps", accent, platePaint, strokePaint,
        )
        drawMetricTile(
            c, RectF(pad + tileW + gap, gridTop, WIDTH - pad, gridTop + tileH),
            "1% LOW FPS", String.format(Locale.US, "%.1f", session.low1),
            "Stability $stabilityPct%", 0xFF7BD88F.toInt(), platePaint, strokePaint,
        )
        drawMetricTile(
            c, RectF(pad, gridTop + tileH + gap, pad + tileW, gridTop + tileH * 2 + gap),
            "PEAK TEMP", tempStr,
            "Throttles: ${session.throttles}", 0xFFFFB74D.toInt(), platePaint, strokePaint,
        )
        drawMetricTile(
            c, RectF(pad + tileW + gap, gridTop + tileH + gap, WIDTH - pad, gridTop + tileH * 2 + gap),
            "BATTERY DRAIN", drainStr,
            "Frame drops: ${session.drops}", 0xFF90CAF9.toInt(), platePaint, strokePaint,
        )

        // FPS Curve Graph Container
        val graphCardTop = gridTop + tileH * 2 + gap * 2 + 12f
        val graphCardBottom = 1210f
        val graphCard = RectF(pad, graphCardTop, WIDTH - pad, graphCardBottom)
        c.drawRoundRect(graphCard, 32f, 32f, platePaint)
        c.drawRoundRect(graphCard, 32f, 32f, strokePaint)

        val graphLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        c.drawText("FRAME RATE TIMELINE", pad + 32f, graphCardTop + 52f, graphLabel)

        val plotLeft = pad + 36f
        val plotRight = WIDTH - pad - 36f
        val plotTop = graphCardTop + 90f
        val plotBottom = graphCardBottom - 54f
        val plotW = plotRight - plotLeft
        val plotH = plotBottom - plotTop

        val maxFps = max(60f, (fpsCurve.maxOrNull() ?: session.average).coerceAtLeast(session.average))
        val scaleCeiling = when {
            maxFps > 95f -> 120f
            maxFps > 65f -> 90f
            else -> 60f
        }

        // Grid reference lines (0, 50%, 100%)
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x1EFFFFFF
            strokeWidth = 2f
        }
        val axisText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x66FFFFFF
            textSize = 22f
        }
        listOf(1f, 0.5f, 0f).forEach { frac ->
            val y = plotBottom - plotH * frac
            c.drawLine(plotLeft, y, plotRight, y, gridPaint)
            c.drawText("${(scaleCeiling * frac).roundToInt()}", plotLeft + 4f, y - 8f, axisText)
        }

        if (fpsCurve.size >= 2) {
            val linePath = Path()
            val fillPath = Path()
            for (i in fpsCurve.indices) {
                val x = plotLeft + plotW * i / (fpsCurve.size - 1).toFloat()
                val y = plotBottom - plotH * (fpsCurve[i] / scaleCeiling).coerceIn(0f, 1f)
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, plotBottom)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(plotRight, plotBottom)
            fillPath.close()

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, plotTop, 0f, plotBottom,
                    0x555AC8C0, 0x055AC8C0, Shader.TileMode.CLAMP,
                )
            }
            c.drawPath(fillPath, fillPaint)

            val curvePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 5f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = accent
            }
            c.drawPath(linePath, curvePaint)
        }

        // Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 24f
        }
        c.drawText("ZeroOne OS  ·  ZeroEngine Performance Telemetry", pad, HEIGHT - 56f, footerPaint)
    }

    private fun drawMetricTile(
        c: Canvas,
        rect: RectF,
        label: String,
        value: String,
        foot: String,
        accent: Int,
        platePaint: Paint,
        strokePaint: Paint,
    ) {
        c.drawRoundRect(rect, 28f, 28f, platePaint)
        c.drawRoundRect(rect, 28f, 28f, strokePaint)

        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x99F4F7FA.toInt()
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 58f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCF4F7FA.toInt()
            textSize = 24f
        }

        c.drawText(label, rect.left + 28f, rect.top + 48f, lblPaint)
        c.drawText(value, rect.left + 28f, rect.top + 118f, valPaint)
        c.drawText(foot, rect.left + 28f, rect.top + 160f, footPaint)
    }
}
