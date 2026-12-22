/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.fakhrads.zeroengine.tuning

import android.util.Log
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * A value held through a perfd perf lock. perfd owns the nodes behind its resources: it writes them
 * for its own hints (launch, scroll) and puts its own default back when they end, so a value written
 * to such a node does not last past the next touch. A perf lock is weighed against those hints
 * instead.
 *
 * A perf lock ends after its duration, so a held value is renewed; if ZeroEngine dies it ends by
 * itself within [LOCK_MS]. [acquire] takes the value and the duration, [release] drops the lock.
 */
internal class PerfHold(
    private val name: String,
    private val acquire: (Int, Int) -> Boolean,
    private val release: () -> Boolean,
) {
    private var held: Int? = null
    private var renewal: ScheduledFuture<*>? = null

    /** Holds [value], or nothing when it is null; @return false when perfd refused. */
    @Synchronized
    fun set(value: Int?): Boolean {
        if (value == held) return true
        renewal?.cancel(false)
        renewal = null
        held = null
        if (value == null) return release()
        if (!acquire(value, LOCK_MS)) return false
        held = value
        renewal = RENEWER.scheduleWithFixedDelay(::renew, RENEW_MS, RENEW_MS, TimeUnit.MILLISECONDS)
        return true
    }

    // A renewal that runs after set(null) must not take the lock again
    @Synchronized
    private fun renew() {
        val value = held ?: return
        if (!acquire(value, LOCK_MS)) Log.w(TAG, "Could not renew the $name perf lock")
    }

    private companion object {
        const val TAG = "ZeroEnginePerfHold"
        const val LOCK_MS = 30_000
        const val RENEW_MS = 20_000L

        val RENEWER =
            Executors.newSingleThreadScheduledExecutor { r ->
                Thread(r, "ZeroEnginePerfHold").apply { isDaemon = true }
            }
    }
}
