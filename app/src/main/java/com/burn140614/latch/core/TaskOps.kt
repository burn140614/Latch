package com.burn140614.latch.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import com.burn140614.latch.LatchApp
import com.burn140614.latch.ui.MainActivity
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ThreadFactory
import java.util.concurrent.TimeUnit

data class GuardSnapshot(val foreground: String?, val lockState: String, val taskId: Int = -1)

object TaskOps {
    private const val TAG = "LatchTaskOps"
    private val PKG_SLASH = Regex("""\b([a-zA-Z][a-zA-Z0-9_]*(?:\.[a-zA-Z0-9_]+)*)/""")
    private val TASK_ID = Regex("""#(\d+)""")

    // Android's SystemUI shows "App pinned" and "App unpinned" toasts on lock-task changes.
    // Muting SystemUI's toast app op around the change hides them. The toast stays queued for
    // about 2-3 seconds while muted, so the app op is restored only after a short hold.
    private const val TOAST_APPOP_PACKAGE = "com.android.systemui"
    private const val TOAST_APPOP_OP = "TOAST_WINDOW"
    private const val TOAST_MUTE_HOLD_MS = 4000L
    private const val TOAST_MUTE_RETRY_MS = 3000L
    private const val TOAST_MUTE_MAX_RETRIES = 8
    private const val TOAST_MUTE_PREFS = "latch_system_toast_mute"
    private const val KEY_TOAST_MUTE_ORIGINAL = "original_mode"
    private val TOAST_APPOP_MODES = setOf("allow", "ignore", "deny", "default", "foreground")
    private val TOAST_APPOP_MODE = Regex("""TOAST_WINDOW:\s*([a-z]+)""")

    private val toastMuteLock = Any()
    private var toastMuteOriginal: String? = null
    private var toastMuteGeneration = 0L
    private var toastMuteRetries = 0
    private var toastRestoreFuture: ScheduledFuture<*>? = null
    private val toastScheduler: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor(
        ThreadFactory { runnable -> Thread(runnable, "latch-toast-mute").apply { isDaemon = true } }
    )

    val transientPackages = setOf(
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.samsung.android.permissioncontroller"
    )

    fun parseForeground(text: String): String? {
        val keys = listOf("topResumedActivity=", "mResumedActivity=", "mFocusedApp=", "mCurrentFocus=")
        for (line in text.lineSequence()) {
            if (keys.any { line.contains(it) }) {
                PKG_SLASH.find(line)?.groupValues?.getOrNull(1)?.let { return it }
            }
        }
        return null
    }

    private fun parseLockState(text: String): String {
        val marker = "mLockTaskModeState="
        val index = text.indexOf(marker)
        if (index < 0) return "UNKNOWN"
        return text.substring(index + marker.length).lineSequence().first().trim().substringBefore(' ')
    }

    fun snapshot(backend: PrivilegeBackend): GuardSnapshot {
        if (backend.kind == Backend.SHIZUKU) {
            TaskBridge.snapshot()?.let { return it }
        }
        val result = backend.exec(
            "dumpsys activity activities 2>/dev/null | grep -E 'topResumedActivity|mResumedActivity' | head -n 2; " +
                "dumpsys window 2>/dev/null | grep -E 'mCurrentFocus|mFocusedApp' | head -n 2; " +
                "echo LATCH_LOCK; dumpsys activity 2>/dev/null | grep -m1 -E 'mLockTaskModeState='",
            3500
        )
        val parts = result.out.split("LATCH_LOCK", limit = 2)
        return GuardSnapshot(
            foreground = parseForeground(parts.getOrElse(0) { "" }),
            lockState = parseLockState(parts.getOrElse(1) { "" })
        )
    }

    fun foreground(backend: PrivilegeBackend): String? = snapshot(backend).foreground

    fun launch(backend: PrivilegeBackend, component: String): Boolean {
        val result = backend.exec("am start -W -n ${shQuote(component)}", 7000)
        val text = result.combined
        Log.d(TAG, "launch $component -> ${result.code} ${text.take(200)}")
        return !text.contains("Error:") && !text.contains("Exception") &&
            !text.contains("does not exist", true) && !text.contains("Permission Denial", true)
    }

    fun bringOwnUiToFront(context: Context, backend: PrivilegeBackend): Boolean {
        val component = ComponentName(context, MainActivity::class.java).flattenToString()
        val result = backend.exec("am start -n ${shQuote(component)} -f 0x24000000", 5000)
        return !result.failed()
    }

    fun waitForForeground(backend: PrivilegeBackend, packageName: String, timeoutMs: Long): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (foreground(backend) == packageName) return true
            Thread.sleep(180)
        }
        return foreground(backend) == packageName
    }

    fun findTaskId(backend: PrivilegeBackend, packageName: String): Int {
        if (backend.kind == Backend.SHIZUKU) {
            TaskBridge.snapshot()?.takeIf { it.foreground == packageName && it.taskId > 0 }?.let { return it.taskId }
        }
        val result = backend.exec(
            "dumpsys activity activities 2>/dev/null | grep 'Task{' | grep -F ${shQuote(packageName)} | head -n 1",
            3500
        )
        return TASK_ID.find(result.out)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: -1
    }

    fun lockState(backend: PrivilegeBackend): String {
        if (backend.kind == Backend.SHIZUKU) {
            TaskBridge.lockStateName()?.let { return it }
        }
        val result = backend.exec("dumpsys activity 2>/dev/null | grep -m1 -E 'mLockTaskModeState='", 3000)
        return parseLockState(result.out)
    }

    fun isPinned(backend: PrivilegeBackend): Boolean = lockState(backend) in setOf("PINNED", "LOCKED")

    fun pinToTask(backend: PrivilegeBackend, packageName: String): Boolean {
        val taskId = findTaskId(backend, packageName)
        if (taskId < 0) {
            Log.w(TAG, "No task id for $packageName")
            return false
        }
        mutePinChangeToast(backend)
        try {
            if (backend.kind == Backend.SHIZUKU && TaskBridge.start(taskId)) {
                val directDeadline = SystemClock.elapsedRealtime() + 1500
                while (SystemClock.elapsedRealtime() < directDeadline) {
                    val state = TaskBridge.lockStateName() ?: break
                    if (state in setOf("PINNED", "LOCKED")) return true
                    Thread.sleep(60)
                }
            }
            val result = backend.exec("am task lock $taskId", 4000)
            if (result.failed()) Log.w(TAG, "pin failed: ${result.combined}")
            val deadline = SystemClock.elapsedRealtime() + 2500
            while (SystemClock.elapsedRealtime() < deadline) {
                if (isPinned(backend)) return true
                Thread.sleep(140)
            }
            return isPinned(backend)
        } finally {
            scheduleToastMuteRestore(backend)
        }
    }

    fun unpin(backend: PrivilegeBackend): Boolean {
        if (lockState(backend) == "NONE") return true
        mutePinChangeToast(backend)
        try {
            if (backend.kind == Backend.SHIZUKU && TaskBridge.stop()) {
                val directDeadline = SystemClock.elapsedRealtime() + 1200
                while (SystemClock.elapsedRealtime() < directDeadline) {
                    val state = TaskBridge.lockStateName() ?: break
                    if (state == "NONE") return true
                    Thread.sleep(60)
                }
            }
            repeat(2) {
                val result = backend.exec("am task lock stop", 4000)
                if (!result.failed()) {
                    val deadline = SystemClock.elapsedRealtime() + 2000
                    while (SystemClock.elapsedRealtime() < deadline) {
                        if (lockState(backend) == "NONE") return true
                        Thread.sleep(140)
                    }
                }
            }
            return lockState(backend) == "NONE"
        } finally {
            scheduleToastMuteRestore(backend)
        }
    }

    private fun toastMutePrefs() = LatchApp.instance.getSharedPreferences(TOAST_MUTE_PREFS, Context.MODE_PRIVATE)

    private fun readToastAppOp(backend: PrivilegeBackend): String? {
        val out = runCatching {
            backend.exec("cmd appops get $TOAST_APPOP_PACKAGE $TOAST_APPOP_OP", 1500).out
        }.getOrNull() ?: return null
        val mode = TOAST_APPOP_MODE.find(out)?.groupValues?.getOrNull(1) ?: return null
        return mode.takeIf { it in TOAST_APPOP_MODES }
    }

    private fun writeToastAppOp(backend: PrivilegeBackend, mode: String): Boolean {
        return runCatching {
            !backend.exec("cmd appops set $TOAST_APPOP_PACKAGE $TOAST_APPOP_OP $mode", 1500).failed()
        }.getOrDefault(false)
    }

    /** Mutes SystemUI toasts before a pin or unpin, saving the previous app op mode first. */
    private fun mutePinChangeToast(backend: PrivilegeBackend) {
        synchronized(toastMuteLock) {
            toastMuteGeneration++
            toastRestoreFuture?.cancel(false)
            toastRestoreFuture = null
            if (toastMuteOriginal != null) return
            val prefs = toastMutePrefs()
            val current = readToastAppOp(backend) ?: return
            val saved = prefs.getString(KEY_TOAST_MUTE_ORIGINAL, null)
            if (current == "ignore") {
                // Either a previous mute was never restored (process restarted) or the op is already ignored.
                if (saved != null && saved in TOAST_APPOP_MODES && saved != "ignore") {
                    toastMuteOriginal = saved
                    toastMuteRetries = 0
                }
                return
            }
            if (!writeToastAppOp(backend, "ignore")) return
            toastMuteOriginal = current
            toastMuteRetries = 0
            prefs.edit().putString(KEY_TOAST_MUTE_ORIGINAL, current).commit()
        }
    }

    /** Keeps the mute active for the toast's queue lifetime, then restores the saved app op mode. */
    private fun scheduleToastMuteRestore(backend: PrivilegeBackend) {
        synchronized(toastMuteLock) {
            if (toastMuteOriginal == null) return
            toastMuteRetries = 0
            val generation = ++toastMuteGeneration
            toastRestoreFuture?.cancel(false)
            toastRestoreFuture = toastScheduler.schedule(
                { restoreToastMute(backend, generation) }, TOAST_MUTE_HOLD_MS, TimeUnit.MILLISECONDS
            )
        }
    }

    private fun restoreToastMute(backend: PrivilegeBackend, generation: Long) {
        synchronized(toastMuteLock) {
            if (generation != toastMuteGeneration) return
            val original = toastMuteOriginal ?: return
            val restored = writeToastAppOp(backend, original) || restoreToastMuteWithFreshBackend(backend, original)
            if (restored) {
                toastMuteOriginal = null
                toastRestoreFuture = null
                toastMuteRetries = 0
                toastMutePrefs().edit().remove(KEY_TOAST_MUTE_ORIGINAL).commit()
            } else if (toastMuteRetries < TOAST_MUTE_MAX_RETRIES) {
                toastMuteRetries++
                toastRestoreFuture = toastScheduler.schedule(
                    { restoreToastMute(backend, generation) }, TOAST_MUTE_RETRY_MS, TimeUnit.MILLISECONDS
                )
            } else {
                toastRestoreFuture = null
                Log.w(TAG, "Could not restore SystemUI toast app op; will retry on next launch")
            }
        }
    }

    private fun restoreToastMuteWithFreshBackend(backend: PrivilegeBackend, mode: String): Boolean {
        val ctx = LatchApp.instance
        Privilege.refreshShizuku()
        if (LatchStore(ctx).config().backend == Backend.ROOT && Privilege.rootMode == null) Privilege.probeRoot(false)
        val fresh = Privilege.backend(ctx) ?: return false
        return fresh !== backend && writeToastAppOp(fresh, mode)
    }

    /** Restores a toast mute left behind if the process stopped during the hold window. */
    fun restorePendingToastMute() {
        val ctx = LatchApp.instance
        val saved = toastMutePrefs().getString(KEY_TOAST_MUTE_ORIGINAL, null) ?: return
        if (saved !in TOAST_APPOP_MODES || saved == "ignore") {
            toastMutePrefs().edit().remove(KEY_TOAST_MUTE_ORIGINAL).commit()
            return
        }
        Privilege.refreshShizuku()
        if (LatchStore(ctx).config().backend == Backend.ROOT && Privilege.rootMode == null) Privilege.probeRoot(false)
        val backend = Privilege.backend(ctx) ?: return
        synchronized(toastMuteLock) {
            if (toastMuteOriginal != null) return
            val current = readToastAppOp(backend) ?: return
            if (current != "ignore") {
                toastMutePrefs().edit().remove(KEY_TOAST_MUTE_ORIGINAL).commit()
                return
            }
            toastMuteOriginal = saved
            toastMuteRetries = 0
            val generation = ++toastMuteGeneration
            toastRestoreFuture?.cancel(false)
            toastRestoreFuture = toastScheduler.schedule(
                { restoreToastMute(backend, generation) }, 0L, TimeUnit.MILLISECONDS
            )
        }
    }

    fun readSetting(backend: PrivilegeBackend, namespace: String, key: String): String {
        return backend.exec("settings get $namespace $key", 2500).out.trim().ifEmpty { "null" }
    }

    fun writeSetting(backend: PrivilegeBackend, namespace: String, key: String, value: String): Boolean {
        val result = if (value == "null") {
            backend.exec("settings delete $namespace $key", 2500)
        } else {
            backend.exec("settings put $namespace $key ${shQuote(value)}", 2500)
        }
        return !result.failed()
    }

    fun restoreSettingIfChanged(backend: PrivilegeBackend, namespace: String, key: String, original: String, changed: Boolean): Boolean {
        if (!changed) return true
        return writeSetting(backend, namespace, key, original)
    }

    fun statusBarBlockFlags(): String =
        "statusbar-expansion home recents notification-peek search system-icons clock notification-icons"

    fun blockSystemBars(backend: PrivilegeBackend, block: Boolean): Boolean {
        val command = if (block) {
            "cmd statusbar send-disable-flag ${statusBarBlockFlags()}"
        } else {
            "cmd statusbar send-disable-flag none; cmd statusbar collapse"
        }
        val result = backend.exec(command, 3500)
        if (result.failed()) Log.w(TAG, "status bar command failed: ${result.combined}")
        return !result.failed()
    }
}
