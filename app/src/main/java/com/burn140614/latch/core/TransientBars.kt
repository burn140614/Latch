package com.burn140614.latch.core

import android.os.IBinder
import android.os.SystemClock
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
 * Latch Guard receives a window-changed event when the system reveals the bars and calls [poke].
 * The worker then sends `hideTransientBars(0)` about every millisecond for a short burst, so the
 * bars are cleared at once without polling the window manager for the whole session. A single
 * safety call runs twice per second in case an event is missed.
 *
 * The call needs the shell identity that Shizuku or root provides.
 */
object TransientBars {
    private const val TAG = "LatchTransientBars"
    private const val POLL_MS = 1L
    private const val BURST_MS = 300L
    private const val HEARTBEAT_MS = 500L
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

    /** Asks the worker to clear the bars now. Safe to call from the main thread. */
    fun poke() {
        worker?.poke()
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
        private val signal = Object()
        private var pending = 0

        fun start() {
            thread = Thread({
                runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DISPLAY) }
                run()
            }, "latch-transient-bars").apply {
                isDaemon = true
                start()
            }
        }

        fun poke() {
            synchronized(signal) {
                pending++
                signal.notifyAll()
            }
        }

        fun stop() {
            running = false
            synchronized(signal) { signal.notifyAll() }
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
            poke()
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
                val out = helper.outputStream
                poke()
                loop("root helper") { burst ->
                    out.write(if (burst) 'b'.code else 'h'.code)
                    out.flush()
                }
                runCatching { out.close() }
                runCatching { helper.waitFor(1, java.util.concurrent.TimeUnit.SECONDS) }
                runCatching { helper.destroy() }
                drain.interrupt()
                Log.i(TAG, "Root bar helper stopped")
            } catch (t: Throwable) {
                Log.w(TAG, "Could not start the root bar helper: ${t.message}")
            }
        }

        /**
         * Runs [call] once, or about every millisecond for [BURST_MS] after a poke. Without a poke
         * it wakes once per [HEARTBEAT_MS] for a single safety call. A failed call retries every
         * [RETRY_MS] and gives up after [MAX_FAILURES].
         */
        private fun loop(label: String, call: (burst: Boolean) -> Unit) {
            var failures = 0
            var burstEnd = 0L
            var nextHeartbeat = SystemClock.elapsedRealtime() + HEARTBEAT_MS
            while (running) {
                var triggered = false
                synchronized(signal) {
                    while (running && pending == 0 && failures == 0) {
                        val now = SystemClock.elapsedRealtime()
                        if (now < burstEnd) break
                        val waitMs = nextHeartbeat - now
                        if (waitMs <= 0) break
                        try {
                            signal.wait(waitMs)
                        } catch (_: InterruptedException) {
                            return
                        }
                    }
                    if (pending > 0) {
                        triggered = true
                        pending = 0
                    }
                }
                if (!running) return
                val now = SystemClock.elapsedRealtime()
                if (triggered) burstEnd = now + BURST_MS
                val inBurst = now < burstEnd
                try {
                    call(inBurst)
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
                    when {
                        failures > 0 -> Thread.sleep(RETRY_MS)
                        inBurst -> Thread.sleep(POLL_MS)
                        else -> nextHeartbeat = SystemClock.elapsedRealtime() + HEARTBEAT_MS
                    }
                } catch (_: InterruptedException) {
                    return
                }
            }
        }
    }
}

/**
 * Main class for the root helper. Latch runs it with app_process, which gives it the shell/root
 * binder identity. Latch writes one byte per request on the helper's input pipe: `b` runs a short
 * burst of hide calls (about every millisecond), `h` runs one call. The helper exits when Latch
 * closes the pipe or kills it.
 */
object TransientBarPoller {
    private const val POLL_MS = 1L
    private const val BURST_MS = 300L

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
        val signal = Object()
        var burstEnd = 0L
        var single = false
        Thread {
            runCatching {
                while (true) {
                    val b = System.`in`.read()
                    if (b < 0) break
                    synchronized(signal) {
                        when (b.toChar()) {
                            'b' -> burstEnd = maxOf(burstEnd, SystemClock.elapsedRealtime() + BURST_MS)
                            else -> single = true
                        }
                        signal.notifyAll()
                    }
                }
            }
            Runtime.getRuntime().halt(0)
        }.apply {
            isDaemon = true
            start()
        }
        while (true) {
            synchronized(signal) {
                while (burstEnd <= SystemClock.elapsedRealtime() && !single) {
                    try {
                        signal.wait()
                    } catch (_: InterruptedException) {
                        return
                    }
                }
                single = false
            }
            while (true) {
                runCatching { hide.invoke(windowManager, 0) }
                val now = SystemClock.elapsedRealtime()
                val end = synchronized(signal) { burstEnd }
                if (now >= end) break
                try {
                    Thread.sleep(POLL_MS)
                } catch (_: InterruptedException) {
                    return
                }
            }
        }
    }
}
