package com.burn140614.latch.core

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class ShellResult(val code: Int, val out: String, val err: String) {
    val combined: String get() = listOf(out, err).filter { it.isNotBlank() }.joinToString("\n")
    val ok: Boolean get() = code == 0
    fun failed(): Boolean = !ok || combined.contains("Error:", true) || combined.contains("Exception", true) ||
        combined.contains("Permission Denial", true) || combined.contains("Unknown command", true)
}

fun shQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

interface PrivilegeBackend {
    val kind: Backend
    fun exec(command: String, timeoutMs: Long = 4000): ShellResult
}

class ShizukuBackend : PrivilegeBackend {
    override val kind = Backend.SHIZUKU

    override fun exec(command: String, timeoutMs: Long): ShellResult {
        return try {
            // Shizuku 13.1.5 keeps newProcess private; call the bundled API method reflectively.
            val method = newProcessMethod ?: Shizuku::class.java.getDeclaredMethod(
                "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
            ).apply {
                isAccessible = true
                newProcessMethod = this
            }
            val process = method.invoke(null, arrayOf("/system/bin/sh", "-c", command), null, null) as Process
            collect(process, timeoutMs)
        } catch (t: Throwable) {
            ShellResult(127, "", t.cause?.message ?: t.message ?: t.javaClass.simpleName)
        }
    }

    companion object {
        @Volatile
        private var newProcessMethod: java.lang.reflect.Method? = null
    }
}

class RootBackend(val mode: String) : PrivilegeBackend {
    override val kind = Backend.ROOT

    override fun exec(command: String, timeoutMs: Long): ShellResult {
        return try {
            val process = when (mode) {
                "c" -> ProcessBuilder("su", "-c", command)
                "0" -> ProcessBuilder("su", "0", "sh", "-c", command)
                else -> ProcessBuilder("su", "root", "sh", "-c", command)
            }.redirectErrorStream(false).start()
            collect(process, timeoutMs)
        } catch (t: Throwable) {
            ShellResult(127, "", t.message ?: t.javaClass.simpleName)
        }
    }
}

private fun collect(process: Process, timeoutMs: Long): ShellResult {
    val out = ByteArrayOutputStream()
    val err = ByteArrayOutputStream()
    val tOut = Thread {
        runCatching { process.inputStream.use { input -> input.copyTo(out) } }
    }.apply { isDaemon = true; start() }
    val tErr = Thread {
        runCatching { process.errorStream.use { input -> input.copyTo(err) } }
    }.apply { isDaemon = true; start() }
    // ShizukuRemoteProcess throws "process hasn't exited" from exitValue()/waitFor() instead of the
    // standard IllegalThreadStateException, so poll exitValue() ourselves and treat any throwable as "still running".
    val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
    var exit: Int? = null
    while (System.nanoTime() < deadline) {
        val value = runCatching { process.exitValue() }.getOrNull()
        if (value != null) {
            exit = value
            break
        }
        try {
            Thread.sleep(20)
        } catch (_: InterruptedException) {
            break
        }
    }
    if (exit == null) {
        runCatching { process.destroyForcibly() }
    }
    runCatching { tOut.join(400) }
    runCatching { tErr.join(400) }
    val code = exit ?: 124
    return ShellResult(code, out.toString(Charsets.UTF_8.name()).trim(), err.toString(Charsets.UTF_8.name()).trim())
}

object Privilege {
    private const val TAG = "LatchPrivilege"

    @Volatile var shizukuBinderAlive: Boolean = false
        private set

    @Volatile var shizukuGranted: Boolean = false
        private set

    @Volatile var rootAvailable: Boolean = false
        private set

    @Volatile var rootMode: String? = null
        private set

    @Volatile var lastError: String? = null
        private set

    private val rootProbing = AtomicBoolean(false)

    fun refreshShizuku() {
        try {
            val alive = Shizuku.pingBinder()
            shizukuBinderAlive = alive
            shizukuGranted = alive && !Shizuku.isPreV11() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (t: Throwable) {
            shizukuBinderAlive = false
            shizukuGranted = false
            Log.d(TAG, "Shizuku not ready: ${t.message}")
        }
    }

    fun probeRoot(force: Boolean = false): Boolean {
        if (!force && rootMode != null) return rootAvailable
        if (!rootProbing.compareAndSet(false, true)) return rootAvailable
        try {
            for (mode in listOf("c", "0", "root")) {
                val result = RootBackend(mode).exec("id", 3500)
                if (result.ok && result.out.contains("uid=0")) {
                    rootMode = mode
                    rootAvailable = true
                    lastError = null
                    Log.i(TAG, "Root is available via su mode '$mode'")
                    return true
                }
            }
            rootAvailable = false
            rootMode = null
            lastError = "Root access was not granted by the superuser manager."
            return false
        } finally {
            rootProbing.set(false)
        }
    }

    suspend fun probeAll(forceRoot: Boolean = false) {
        withContext(Dispatchers.IO) {
            refreshShizuku()
            probeRoot(forceRoot)
        }
    }

    fun backend(context: Context): PrivilegeBackend? {
        return when (LatchStore(context).config().backend) {
            Backend.SHIZUKU -> if (shizukuGranted) ShizukuBackend() else null
            Backend.ROOT -> rootMode?.let { RootBackend(it) }
        }
    }

    fun detail(context: Context): String {
        return when (LatchStore(context).config().backend) {
            Backend.SHIZUKU -> when {
                !shizukuBinderAlive -> "Shizuku is not running"
                !shizukuGranted -> "Permission for Latch is not granted"
                else -> "Shizuku is connected"
            }
            Backend.ROOT -> when {
                rootAvailable -> "Root is connected"
                lastError != null -> lastError!!
                else -> "Root has not been checked yet"
            }
        }
    }
}

/**
 * Direct binder calls into Android's ActivityTaskManager through Shizuku. The session watchdog uses
 * this for its foreground, lock-state and pin checks instead of spawning a shell and running
 * `dumpsys` every 650 ms. When a device lacks these hidden methods or denies them, every call
 * returns null/false and the caller falls back to the shell path.
 */
internal object TaskBridge {
    private const val TAG = "LatchPrivilege"
    private var activity: Any? = null
    private var focusedInfo: java.lang.reflect.Method? = null
    private var lockState: java.lang.reflect.Method? = null
    private var startLock: java.lang.reflect.Method? = null
    private var stopLock: java.lang.reflect.Method? = null
    private var taskIdField: java.lang.reflect.Field? = null
    private var topActivityField: java.lang.reflect.Field? = null
    private var unavailable = false
    private val lock = Any()

    private fun service(): Any? {
        synchronized(lock) {
            activity?.let { return it }
            if (unavailable) return null
            try {
                val binder = SystemServiceHelper.getSystemService("activity_task")
                val stub = Class.forName("android.app.IActivityTaskManager\$Stub")
                val iface = stub.getMethod("asInterface", IBinder::class.java)
                    .invoke(null, ShizukuBinderWrapper(binder))
                    ?: throw IllegalStateException("No activity task service")
                val cls = Class.forName("android.app.IActivityTaskManager")
                focusedInfo = cls.getMethod("getFocusedRootTaskInfo")
                lockState = cls.getMethod("getLockTaskModeState")
                startLock = cls.getMethod("startSystemLockTaskMode", Int::class.javaPrimitiveType)
                stopLock = cls.getMethod("stopSystemLockTaskMode")
                activity = iface
                Log.i(TAG, "Direct task bridge is ready")
                return iface
            } catch (t: Throwable) {
                unavailable = true
                Log.i(TAG, "Direct task bridge is not available: ${t.cause?.message ?: t.message}")
                return null
            }
        }
    }

    /** Drops the cached proxy after a failed call so the next call connects again. */
    private fun failed(t: Throwable) {
        val cause = t.cause ?: t
        synchronized(lock) {
            if (cause is SecurityException) {
                unavailable = true
                Log.i(TAG, "Direct task bridge was denied: ${cause.message}")
            }
            activity = null
        }
    }

    fun snapshot(): GuardSnapshot? {
        val svc = service() ?: return null
        return try {
            val info = focusedInfo!!.invoke(svc)
            val state = lockStateName(invokeLockState(svc))
            if (info == null) {
                GuardSnapshot(null, state, -1)
            } else {
                var idField = taskIdField
                var topField = topActivityField
                if (idField == null || topField == null) {
                    val cls = info.javaClass
                    idField = cls.getField("taskId").also { taskIdField = it }
                    topField = cls.getField("topActivity").also { topActivityField = it }
                }
                val taskId = idField.getInt(info)
                val top = topField.get(info) as? ComponentName
                GuardSnapshot(top?.packageName, state, taskId)
            }
        } catch (t: Throwable) {
            failed(t)
            null
        }
    }

    fun lockStateName(): String? {
        val svc = service() ?: return null
        return try {
            lockStateName(invokeLockState(svc))
        } catch (t: Throwable) {
            failed(t)
            null
        }
    }

    fun start(taskId: Int): Boolean {
        val svc = service() ?: return false
        return try {
            startLock!!.invoke(svc, taskId)
            true
        } catch (t: Throwable) {
            failed(t)
            false
        }
    }

    fun stop(): Boolean {
        val svc = service() ?: return false
        return try {
            stopLock!!.invoke(svc)
            true
        } catch (t: Throwable) {
            failed(t)
            false
        }
    }

    private fun invokeLockState(svc: Any): Int = lockState!!.invoke(svc) as Int

    private fun lockStateName(value: Int): String = when (value) {
        1 -> "PINNED"
        2 -> "LOCKED"
        0 -> "NONE"
        else -> "UNKNOWN"
    }
}
