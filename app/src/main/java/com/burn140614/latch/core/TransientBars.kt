package com.burn140614.latch.core

import android.os.IBinder
import android.util.Log
import com.burn140614.latch.LatchApp
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

/**
 * Clears the transient status and navigation bars that Android reveals when a finger swipes in
 * from the top or bottom edge.
 *
 * Hiding the bars for the locked app does not stop that reveal. The revealed bars sit above the
 * app and swallow touches while they are visible. An overlay that blocks the edge would stop the
 * bars, but it also stops real edge gestures (for example an emulator's swipe up from the bottom).
 *
 * Instead this keeps asking the window manager to hide transient bars for as long as the session
 * lasts. Edge touches reach the locked app, and any bar the system reveals is cleared within about
 * one poll interval. The call needs the shell identity that Shizuku or root provides.
 */
object TransientBars {
    private const val TAG = "LatchTransientBars"
    private const val POLL_MS = 1L
    private const val RETRY_MS = 35L
    private const val MAX_FAILURES = 25

    private val lock = Any()
    private var worker: Worker? = null

    fun start(kind: Backend) {
        synchronized(lock) {
            worker?.stop()
            worker = Worker(kind).also { it.start() }
        }
    }

    fun stop() {
        synchronized(lock) {
            worker?.stop()
            worker = null
        }
    }

    private class Worker(private val kind: Backend) {
        @Volatile private var running = true
        private var thread: Thread? = null
        private var process: Process? = null

        fun start() {
            thread = Thread({
                runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DISPLAY) }
                run()
            }, "latch-transient-bars").apply {
                isDaemon = true
                start()
            }
        }

        fun stop() {
            running = false
            runCatching { process?.outputStream?.close() }
            runCatching { process?.destroy() }
            thread?.interrupt()
        }

        private fun run() {
            when (kind) {
                Backend.SHIZUKU -> runShizuku()
                Backend.ROOT -> runRoot()
            }
        }

        private fun runShizuku() {
            val hide: java.lang.reflect.Method
            val windowManager: Any
            try {
                val binder = SystemServiceHelper.getSystemService("window")
                val stub = Class.forName("android.view.IWindowManager\$Stub")
                windowManager = stub.getMethod("asInterface", IBinder::class.java)
                    .invoke(null, ShizukuBinderWrapper(binder))
                    ?: throw IllegalStateException("No window manager service")
                hide = Class.forName("android.view.IWindowManager")
                    .getMethod("hideTransientBars", Int::class.javaPrimitiveType)
            } catch (t: Throwable) {
                Log.w(TAG, "Transient bar hiding is not available through Shizuku: ${t.message}")
                return
            }
            loop("Shizuku") { hide.invoke(windowManager, 0) }
        }

        private fun runRoot() {
            try {
                val mode = Privilege.rootMode ?: return
                val apk = LatchApp.instance.applicationInfo.sourceDir
                val command = "CLASSPATH=${shQuote(apk)} app_process /system/bin ${TransientBarPoller::class.java.name}"
                val builder = when (mode) {
                    "c" -> ProcessBuilder("su", "-c", command)
                    "0" -> ProcessBuilder("su", "0", "sh", "-c", command)
                    else -> ProcessBuilder("su", "root", "sh", "-c", command)
                }
                val helper = builder.redirectErrorStream(true).start()
                process = helper
                if (!running) {
                    runCatching { helper.destroy() }
                    return
                }
                val drain = Thread {
                    runCatching {
                        helper.inputStream.bufferedReader().forEachLine { line -> Log.d(TAG, "helper: $line") }
                    }
                }.apply {
                    isDaemon = true
                    start()
                }
                try {
                    // The helper polls on its own. It exits when Latch closes its input pipe (session
                    // ended or Latch stopped) or when this process is destroyed.
                    helper.waitFor()
                } catch (_: InterruptedException) {
                }
                drain.interrupt()
                Log.i(TAG, "Root bar helper stopped")
            } catch (t: Throwable) {
                Log.w(TAG, "Could not start the root bar helper: ${t.message}")
            }
        }

        private fun loop(label: String, call: () -> Unit) {
            var failures = 0
            while (running) {
                try {
                    call()
                    if (failures > 0) Log.i(TAG, "Transient bar hiding recovered ($label)")
                    failures = 0
                } catch (t: Throwable) {
                    failures++
                    if (failures >= MAX_FAILURES || !running) {
                        Log.w(TAG, "Transient bar hiding stopped ($label): ${t.cause?.message ?: t.message}")
                        return
                    }
                }
                try {
                    Thread.sleep(if (failures > 0) RETRY_MS else POLL_MS)
                } catch (_: InterruptedException) {
                    return
                }
            }
        }
    }
}

/**
 * Main class for the root helper. Latch runs it with app_process, which gives it the shell/root
 * binder identity, and it asks the window manager to hide transient bars until Latch closes its
 * input pipe or kills it.
 */
object TransientBarPoller {
    private const val POLL_MS = 1L

    @JvmStatic
    fun main(args: Array<String>) {
        runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DISPLAY) }
        val hide: java.lang.reflect.Method
        val windowManager: Any
        try {
            val serviceManager = Class.forName("android.os.ServiceManager")
            val binder = serviceManager.getMethod("getService", String::class.java)
                .invoke(null, "window") as? IBinder ?: return
            val stub = Class.forName("android.view.IWindowManager\$Stub")
            windowManager = stub.getMethod("asInterface", IBinder::class.java)
                .invoke(null, binder) ?: return
            hide = Class.forName("android.view.IWindowManager")
                .getMethod("hideTransientBars", Int::class.javaPrimitiveType)
        } catch (t: Throwable) {
            return
        }
        Thread {
            runCatching {
                while (System.`in`.read() != -1) {
                    // Wait for Latch to close the pipe.
                }
            }
            Runtime.getRuntime().halt(0)
        }.apply {
            isDaemon = true
            start()
        }
        while (true) {
            runCatching { hide.invoke(windowManager, 0) }
            try {
                Thread.sleep(POLL_MS)
            } catch (_: InterruptedException) {
                return
            }
        }
    }
}
