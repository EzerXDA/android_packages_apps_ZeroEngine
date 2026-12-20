/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.fakhrads.zeroengine.overlay

import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.abs

/**
 * Lightweight non-root TCP RTT + jitter probe for the live in-game HUD monitor.
 * Only runs while explicitly started (when HUD or panel is visible) and stops immediately on hide.
 */
class PingMonitor {

    data class Reading(val rttMs: Int, val jitterMs: Int)

    @Volatile var latest: Reading? = null
        private set

    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var running = false
    private var prevRtt = -1
    private var smoothedJitter = 0f

    private val probe = object : Runnable {
        override fun run() {
            if (!running) return
            val rtt = measureRttMs()
            if (rtt >= 0) {
                if (prevRtt >= 0) {
                    val delta = abs(rtt - prevRtt).toFloat()
                    smoothedJitter = smoothedJitter * 0.7f + delta * 0.3f
                }
                prevRtt = rtt
                latest = Reading(rtt, smoothedJitter.toInt())
            } else {
                latest = null
            }
            if (running) {
                handler?.postDelayed(this, PROBE_INTERVAL_MS)
            }
        }
    }

    fun start() {
        if (running) return
        running = true
        prevRtt = -1
        smoothedJitter = 0f
        val t = HandlerThread("ZeroEnginePing").apply { start() }
        thread = t
        val h = Handler(t.looper)
        handler = h
        h.post(probe)
    }

    fun stop() {
        running = false
        handler?.removeCallbacksAndMessages(null)
        thread?.quitSafely()
        handler = null
        thread = null
        latest = null
        prevRtt = -1
        smoothedJitter = 0f
    }

    private fun measureRttMs(): Int {
        for ((host, port) in PROBE_TARGETS) {
            val rtt = tcpConnectMs(host, port)
            if (rtt >= 0) return rtt
        }
        return -1
    }

    private fun tcpConnectMs(host: String, port: Int): Int {
        val sock = Socket()
        return try {
            val t0 = SystemClock.elapsedRealtime()
            sock.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
            (SystemClock.elapsedRealtime() - t0).toInt().coerceAtLeast(1)
        } catch (_: Throwable) {
            -1
        } finally {
            runCatching { sock.close() }
        }
    }

    private companion object {
        const val PROBE_INTERVAL_MS = 2500L
        const val CONNECT_TIMEOUT_MS = 1400
        val PROBE_TARGETS = listOf(
            "1.1.1.1" to 443,
            "8.8.8.8" to 443,
        )
    }
}
