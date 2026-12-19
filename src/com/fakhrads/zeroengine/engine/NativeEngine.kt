/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.fakhrads.zeroengine.engine

import android.os.Binder
import android.os.IBinder
import android.os.ServiceManager
import android.os.SystemClock
import android.util.Log
import com.fakhrads.zeroengine.daemon.IZeroEngineDaemon
import java.io.File

/**
 * zeroengined, the daemon that holds ZeroEngine's kernel writes and its game skin loop in a
 * process of its own (native/zeroengined). A crash anywhere in ZeroEngine (a screen, an overlay,
 * the AI summary) then no longer stops the loop halfway: the daemon sees ZeroEngine's binder die,
 * puts the game's caps back at once and writes the death fallback, what [EngineService.onDestroy]
 * would have put back.
 *
 * Everything here is optional. A build without the daemon (ZEROONE_RUST_NATIVE := false, another
 * device), a daemon that is restarting, or a daemon that refuses a write leaves the write to
 * ZeroEngine itself, exactly as before the daemon existed.
 */
object NativeEngine {
    private const val TAG = "ZeroEngineNative"
    private const val SERVICE = "zeroengined"
    // How long a missing daemon is taken as missing before servicemanager is asked again: every
    // switch between apps writes nodes, and a build without the daemon must not pay a lookup each time
    private const val RETRY_MS = 30_000L

    /** ZeroEngine's own binder: the daemon watches it to learn when this process dies. */
    private val token = Binder("ZeroEngine")

    @Volatile private var daemon: IZeroEngineDaemon? = null
    @Volatile private var fallback: Map<String, String> = emptyMap()
    @Volatile private var missingSince = 0L

    /** Run on a binder thread when a daemon this process used dies. */
    @Volatile var onDaemonDied: (() -> Unit)? = null

    private val deathRecipient =
        IBinder.DeathRecipient {
            Log.w(TAG, "zeroengined died, ZeroEngine does its own writes until it is back")
            daemon = null
            onDaemonDied?.invoke()
        }

    /** The daemon, or null when there is none. Never waits for one to start. */
    @Synchronized
    fun get(): IZeroEngineDaemon? {
        daemon?.let { if (it.asBinder().isBinderAlive) return it }
        daemon = null
        val now = SystemClock.elapsedRealtime()
        if (missingSince != 0L && now - missingSince < RETRY_MS) return null
        val binder = runCatching { ServiceManager.checkService(SERVICE) }.getOrNull()
        if (binder == null) {
            missingSince = now
            return null
        }
        missingSince = 0L
        return runCatching {
                val d = IZeroEngineDaemon.Stub.asInterface(Binder.allowBlocking(binder))
                if (d.version < IZeroEngineDaemon.VERSION) {
                    Log.w(TAG, "zeroengined is version ${d.version}, this ZeroEngine needs " +
                        IZeroEngineDaemon.VERSION)
                    return@runCatching null
                }
                binder.linkToDeath(deathRecipient, 0)
                d.registerClient(token)
                if (fallback.isNotEmpty()) {
                    d.setDeathFallback(fallback.keys.toTypedArray(), fallback.values.toTypedArray())
                }
                Log.i(TAG, "Using zeroengined: ${d.status}")
                d
            }
            .onFailure { e -> Log.e(TAG, "Cannot use zeroengined", e) }
            .getOrNull()
            .also { if (it == null) missingSince = now else daemon = it }
    }

    /** Has the daemon write [value] to [path]; false when ZeroEngine has to write it itself. */
    fun write(path: String, value: String): Boolean {
        val d = get() ?: return false
        return runCatching { d.writeNode(path, value) }
            .onFailure { e -> Log.w(TAG, "zeroengined could not write $path", e) }
            .getOrDefault(false)
    }

    /**
     * Writes [value] to the kernel node [path]: through the daemon when it takes it, else directly,
     * as ZeroEngine always did. Throws like [File.writeText] when neither can.
     */
    fun writeNode(path: String, value: String) {
        if (write(path, value)) return
        File(path).writeText(value)
    }

    /** Has the daemon hold [pkg] at the skin target; false when ZeroEngine has to run its own loop. */
    fun startSkinLoop(pkg: String): Boolean {
        val d = get() ?: return false
        return runCatching { d.startSkinLoop(pkg) }
            .onFailure { e -> Log.w(TAG, "zeroengined could not start the skin loop", e) }
            .getOrDefault(false)
    }

    fun stopSkinLoop() {
        val d = get() ?: return
        runCatching { d.stopSkinLoop() }.onFailure { e -> Log.w(TAG, "Cannot stop the skin loop", e) }
    }

    /**
     * What the daemon writes when ZeroEngine dies, node to value. Sent again to a daemon that
     * restarts; only sent when it changed.
     */
    fun setDeathFallback(entries: Map<String, String>) {
        if (entries == fallback) return
        fallback = entries
        val d = get() ?: return
        runCatching { d.setDeathFallback(entries.keys.toTypedArray(), entries.values.toTypedArray()) }
            .onFailure { e -> Log.w(TAG, "zeroengined refused the death fallback", e) }
    }
}
