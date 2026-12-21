/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.fakhrads.zeroengine.daemon;

/**
 * zeroengined: ZeroEngine's kernel writes and its game skin loop, in a process of their own. Only
 * the system uid (ZeroEngine) may call it. Every call that can fail tells so, and ZeroEngine then
 * does the work itself, as it did before the daemon existed.
 */
interface IZeroEngineDaemon {
    const int VERSION = 1;

    int getVersion();

    /**
     * ZeroEngine's own binder: when its process dies, the daemon lets go of the game's caps and
     * writes the death fallback at once.
     */
    void registerClient(IBinder token);

    /**
     * Writes value to path. Only the nodes ZeroEngine writes (thermal scenario, KProfiles, the
     * touch driver's game nodes, Expert mode's CPU, GPU and storage knobs) are taken. False when
     * the path is not one of them, the value is not one short line, or the kernel refused it.
     */
    boolean writeNode(String path, String value);

    /**
     * Holds pkg, a Balanced or Battery game, at the device's skin target. False when the device
     * has no loop or the daemon cannot read the skin or write a cap: ZeroEngine runs its own.
     */
    boolean startSkinLoop(String pkg);

    /** Ends the loop and lifts its limits; Expert mode's own are ZeroEngine's to write again. */
    void stopSkinLoop();

    /** What to write when ZeroEngine dies (what its onDestroy would put back). Same lengths. */
    void setDeathFallback(in String[] paths, in String[] values);

    /** One line for logs and bug reports. */
    String getStatus();
}
