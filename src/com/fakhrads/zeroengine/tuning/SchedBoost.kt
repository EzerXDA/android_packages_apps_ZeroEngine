/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.fakhrads.zeroengine.tuning

import com.fakhrads.zeroengine.platform.RomPlatform

/**
 * The Expert-mode sched_boost: WALT full throttle while the user holds it. Games do not get it by
 * themselves (Heavy held it until 2026-12): any sched_boost turns off WALT's auto pipeline
 * (pipeline.c, find_heaviest_topapp), the one QAPE's game profiles turn on, so it took the game's
 * main thread off its own prime core and put every task in the system on the big cores instead.
 * The same goes for /proc/sys/walt/input_boost/sched_boost_on_input, 0 on onyx: above 0, every
 * touch under KProfiles 4 or 5 (Performance, Heavy) would take a sched_boost (input-boost.c).
 *
 * WALT sched_boost through perfd, not the sysctl: perfd writes sched_boost for its own hints
 * (launch, scroll) and puts 0 back when they end, and 0 clears every boost in WALT, so a value
 * written next to it would not last past the next touch. A perf lock on sched_boost
 * (BoostFramework, RomPlatform) is weighed against perfd's own boosts instead, see [PerfHold].
 *
 * Only full throttle (1) is offered: WALT counts boosts per type and only 0 resets them, so a
 * lower boost held under perfd's launch boost (1) would leave full throttle on after the launch.
 */
object SchedBoost {

    private val hold =
        PerfHold("sched_boost", { _, ms -> RomPlatform.perfSchedBoost(true, ms) }) {
            RomPlatform.perfSchedBoost(false, 0)
        }

    fun isSupported(): Boolean = RomPlatform.perfLocksSupported()

    /** Manual Expert-mode toggle (KernelTweaks). */
    fun set(enabled: Boolean): Boolean = hold.set(if (enabled) 1 else null)
}
