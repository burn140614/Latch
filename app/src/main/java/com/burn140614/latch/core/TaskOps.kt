package com.burn140614.latch.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import com.burn140614.latch.ui.MainActivity

data class GuardSnapshot(val foreground: String?, val lockState: String)

object TaskOps {
    private const val TAG = "LatchTaskOps"
    private val PKG_SLASH = Regex("""\b([a-zA-Z][a-zA-Z0-9_]*(?:\.[a-zA-Z0-9_]+)*)/""")
    private val TASK_ID = Regex("""#(\d+)""")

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
        val result = backend.exec(
            "dumpsys activity activities 2>/dev/null | grep 'Task{' | grep -F ${shQuote(packageName)} | head -n 1",
            3500
        )
        return TASK_ID.find(result.out)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: -1
    }

    fun lockState(backend: PrivilegeBackend): String {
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
        val result = backend.exec("am task lock $taskId", 4000)
        if (result.failed()) Log.w(TAG, "pin failed: ${result.combined}")
        val deadline = SystemClock.elapsedRealtime() + 2500
        while (SystemClock.elapsedRealtime() < deadline) {
            if (isPinned(backend)) return true
            Thread.sleep(140)
        }
        return isPinned(backend)
    }

    fun unpin(backend: PrivilegeBackend): Boolean {
        if (lockState(backend) == "NONE") return true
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
