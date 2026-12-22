/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.fakhrads.zeroengine.tuning

import com.fakhrads.zeroengine.platform.RomPlatform

/**
 * Expert mode's GPU minimum through perfd, not kgsl's min_clock_mhz: perfd raises that same node
 * for launches, scrolls and animations and puts its default back after each one, which took a
 * minimum written there away within a second of using the phone.
 */
internal object GpuFloor {

    private val hold = PerfHold("GPU floor", RomPlatform::perfGpuFloor, RomPlatform::perfGpuFloorRelease)

    fun isSupported(): Boolean = RomPlatform.perfLocksSupported()

    /** Holds the GPU at [mhz] or above, or lets go of it when null. */
    fun set(mhz: Int?): Boolean = hold.set(mhz)
}
