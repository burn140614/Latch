package com.burn140614.latch.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.burn140614.latch.LatchApp
import com.burn140614.latch.R
import com.burn140614.latch.access.LatchAccessibilityService
import com.burn140614.latch.service.LatchSessionService
import com.burn140614.latch.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

object SessionController {
    private const val TAG = "LatchSession"
    private const val UPDATE_NOTIFICATION_ID = 2002
    private val PINNED_STATES = setOf("PINNED", "LOCKED")

    data class ActiveSession(
        val target: TargetApp,
        val options: SessionOptions,
        val priorityApps: Set<String>,
        val startedAt: Long,
        val endAt: Long,
        val pinHash: String?,
        val backendKind: Backend,
        val backend: PrivilegeBackend,
        val rotationChanged: Boolean,
        val rotationOriginal: String,
        val lockSettingChanged: Boolean,
        val lockSettingOriginal: String
    )

    @Volatile private var running = false
    @Volatile private var starting = false
    @Volatile private var sessionRef: ActiveSession? = null
    @Volatile private var touchLocked = false
    @Volatile private var overlayShowing = false
    @Volatile private var graceUntilElapsed = 0L

    @Volatile var mainVisible: Boolean = false
    @Volatile var pendingNotice: String? = null

    private val lock = Any()
    private val enforceBusy = AtomicBoolean(false)
    private val tickCounter = AtomicInteger(0)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val appContext: Context get() = LatchApp.instance

    val isActive: Boolean get() = running
    val isStarting: Boolean get() = starting
    val isTouchLocked: Boolean get() = touchLocked
    val isOverlayShowing: Boolean get() = overlayShowing
    val isBlockingVolumeKeys: Boolean get() = running && sessionRef?.options?.blockVolumeKeys == true
    val activePinHash: String? get() = sessionRef?.pinHash
    val activeLabel: String? get() = sessionRef?.target?.label
    fun currentForNotifications(): ActiveSession? = sessionRef

    fun missingPrerequisites(context: Context): List<String> {
        val missing = mutableListOf<String>()
        val cfg = LatchStore(context).config()
        if (cfg.target == null) missing += "Choose an app to lock"
        if (Privilege.backend(context) == null) missing += "Connect Shizuku or root"
        if (!LatchAccessibilityService.isRunning) missing += "Turn on Latch Guard"
        if (!AppSetup.isNotificationAccessGranted(context)) missing += "Allow notification access"
        if (!AppSetup.hasPhonePermission(context) || !AppSetup.hasNotificationPermission(context)) {
            missing += "Allow phone and notification permissions"
        }
        return missing
    }

    fun start(): Boolean {
        synchronized(lock) {
            if (running || starting) return false
            starting = true
        }
        scope.launch { doStart() }
        return true
    }

    private suspend fun doStart() {
        val ctx = appContext
        val store = LatchStore(ctx)
        val cfg = store.config()
        val target = cfg.target
        if (target == null) {
            failStart("Pick an app to lock first.")
            return
        }
        Privilege.refreshShizuku()
        if (cfg.backend == Backend.ROOT && Privilege.rootMode == null) {
            withContext(Dispatchers.IO) { Privilege.probeRoot(false) }
        }
        val backend = Privilege.backend(ctx)
        if (backend == null) {
            failStart("Privilege is not ready. Open setup and connect Shizuku or root.")
            return
        }
        if (!LatchAccessibilityService.isRunning) {
            failStart("Latch Guard is not running. Open setup and turn it on.")
            return
        }
        if (!AppSetup.isNotificationAccessGranted(ctx)) {
            failStart("Notification access is off. Open setup and turn it on.")
            return
        }
        if (!AppSetup.hasPhonePermission(ctx) || !AppSetup.hasNotificationPermission(ctx)) {
            failStart("Phone or notification permission is missing. Open setup.")
            return
        }

        val startedAt = System.currentTimeMillis()
        val endAt = if (cfg.minutes > 0) startedAt + cfg.minutes * 60_000L else 0L
        val rotationOriginal = TaskOps.readSetting(backend, "system", "accelerometer_rotation")
        val lockSettingOriginal = TaskOps.readSetting(backend, "secure", "lock_to_app_enabled")
        val rotationChanged = cfg.rotationLock && rotationOriginal != "0"
        val lockSettingChanged = lockSettingOriginal != "1"
        val newSession = ActiveSession(
            target = target,
            options = cfg.options(),
            priorityApps = cfg.priorityApps,
            startedAt = startedAt,
            endAt = endAt,
            pinHash = store.pinHash(),
            backendKind = cfg.backend,
            backend = backend,
            rotationChanged = rotationChanged,
            rotationOriginal = rotationOriginal,
            lockSettingChanged = lockSettingChanged,
            lockSettingOriginal = lockSettingOriginal
        )

        try {
            store.markSessionActive(
                target, startedAt, endAt, rotationChanged, rotationOriginal,
                lockSettingChanged, lockSettingOriginal, cfg.backend
            )
            graceUntilElapsed = SystemClock.elapsedRealtime() + 15_000L
            if (lockSettingChanged) TaskOps.writeSetting(backend, "secure", "lock_to_app_enabled", "1")
            if (rotationChanged) TaskOps.writeSetting(backend, "system", "accelerometer_rotation", "0")

            // Start the foreground service while Latch is still in front.
            ContextCompat.startForegroundService(ctx, Intent(ctx, LatchSessionService::class.java))
            synchronized(lock) {
                sessionRef = newSession
                touchLocked = cfg.touchLock
                overlayShowing = false
                running = true
            }
            LatchSessionService.updateNotification(ctx, target.label)
            TaskOps.blockSystemBars(backend, true)
            TransientBars.start(newSession.backendKind)

            if (!isCurrent(newSession)) throw SessionAborted()
            if (!TaskOps.launch(backend, target.component)) {
                throw IllegalStateException("Android could not launch ${target.label}.")
            }
            if (!isCurrent(newSession)) throw SessionAborted()
            if (!TaskOps.waitForForeground(backend, target.packageName, 7000)) {
                throw IllegalStateException("${target.label} did not come to the front.")
            }
            if (!isCurrent(newSession)) throw SessionAborted()
            if (!TaskOps.pinToTask(backend, target.packageName)) {
                throw IllegalStateException("Android refused screen pinning for ${target.label}.")
            }
            TaskOps.blockSystemBars(backend, true)
            if (!isCurrent(newSession)) throw SessionAborted()

            graceUntilElapsed = SystemClock.elapsedRealtime() + 1100L
            synchronized(lock) { starting = false }
            LatchAccessibilityService.instance?.onSessionStarted()
            tickCounter.set(0)
            Log.i(TAG, "Session active for ${target.label}")
        } catch (t: Throwable) {
            val aborted = t is SessionAborted || !isCurrent(newSession) && !starting
            if (!aborted) Log.e(TAG, "Could not start session", t)
            synchronized(lock) {
                if (sessionRef === newSession) {
                    running = false
                    sessionRef = null
                    touchLocked = false
                    overlayShowing = false
                }
                starting = false
            }
            TransientBars.stop()
            LatchAccessibilityService.instance?.removeAllOverlays()
            runCatching { TaskOps.unpin(backend) }
            runCatching { TaskOps.blockSystemBars(backend, false) }
            runCatching {
                TaskOps.restoreSettingIfChanged(
                    backend, "system", "accelerometer_rotation", rotationOriginal, rotationChanged
                )
            }
            runCatching {
                TaskOps.restoreSettingIfChanged(
                    backend, "secure", "lock_to_app_enabled", lockSettingOriginal, lockSettingChanged
                )
            }
            store.clearActiveSession()
            LatchSessionService.stop(ctx)
            if (!aborted) {
                runCatching { TaskOps.bringOwnUiToFront(ctx, backend) }
                pendingNotice = t.message ?: "Could not start the session."
            }
        }
    }

    private class SessionAborted : RuntimeException()

    private fun isCurrent(s: ActiveSession): Boolean = synchronized(lock) {
        running && sessionRef === s
    }

    private fun failStart(message: String) {
        synchronized(lock) { starting = false }
        pendingNotice = message
    }

    fun popNotice(): String? {
        val notice = pendingNotice
        pendingNotice = null
        return notice
    }

    /** Called on the main thread when the hardware combo fires while a session is active. */
    fun onComboFromGuard() {
        Log.i(TAG, "Exit combo fired from guard (active=$isActive overlay=$overlayShowing)")
        if (!isActive || isOverlayShowing) return
        val service = LatchAccessibilityService.instance
        if (service == null) {
            requestEnd(EndReason.GUARD_LOST, "Exit sheet is not available", auto = true)
        } else {
            service.showExitOverlay()
        }
    }

    fun setOverlayShowing(showing: Boolean) {
        overlayShowing = showing
    }

    fun unlockTouch() {
        if (!running || !touchLocked) return
        touchLocked = false
        LatchAccessibilityService.instance?.syncShield()
    }

    fun onGuardLost(reason: String = "Latch Guard stopped") {
        if (running) requestEnd(EndReason.GUARD_LOST, reason, auto = true)
    }

    /** Runs on a background watchdog tick. */
    fun onServiceTick() {
        val s = sessionRef ?: return
        if (!running) return
        val ctx = appContext

        if (s.endAt > 0L && System.currentTimeMillis() >= s.endAt) {
            requestEnd(EndReason.TIME_LIMIT, "Time limit reached", auto = true)
            return
        }

        if (s.options.autoDeactivate) {
            val callState = runCatching { ctx.getSystemService(TelephonyManager::class.java)?.callState }.getOrNull()
            if (callState == TelephonyManager.CALL_STATE_RINGING) {
                requestEnd(EndReason.CALL, "Incoming call", auto = true)
                return
            }
            if (callState == TelephonyManager.CALL_STATE_OFFHOOK) {
                requestEnd(EndReason.CALL, "Call in progress", auto = true)
                return
            }
        }

        if (SystemClock.elapsedRealtime() < graceUntilElapsed) return
        if (!enforceBusy.compareAndSet(false, true)) return
        scope.launch {
            try {
                enforceOnce(s)
            } catch (t: Throwable) {
                Log.w(TAG, "Watchdog check failed: ${t.message}")
            } finally {
                enforceBusy.set(false)
            }
        }
    }

    private fun enforceOnce(s: ActiveSession) {
        if (!isCurrent(s)) return
        val backend = s.backend
        val snapshot = TaskOps.snapshot(backend)
        val tick = tickCounter.incrementAndGet()
        val isTargetForeground = snapshot.foreground == s.target.packageName
        val isLocked = snapshot.lockState in PINNED_STATES

        if (tick % 3 == 0 || !isTargetForeground || !isLocked) {
            TaskOps.blockSystemBars(backend, true)
        }
        if (!isCurrent(s)) return

        // Do not fight system permission dialogs that belong to the locked app flow.
        if (snapshot.foreground in TaskOps.transientPackages) return
        if (isTargetForeground && isLocked) return

        if (isTargetForeground) {
            Log.i(TAG, "Re-pinning ${s.target.packageName} (state=${snapshot.lockState})")
            if (TaskOps.pinToTask(backend, s.target.packageName)) {
                TaskOps.blockSystemBars(backend, true)
                graceUntilElapsed = SystemClock.elapsedRealtime() + 700L
            }
            return
        }

        val fg = snapshot.foreground ?: return
        if (fg == LatchApp.instance.packageName) {
            // Latch's own UI should only be on screen after an intentional end.
            if (!isCurrent(s)) return
        }
        Log.i(TAG, "Escape attempt detected (foreground=$fg, lock=${snapshot.lockState}); returning to ${s.target.packageName}")
        TaskOps.blockSystemBars(backend, true)
        if (!isCurrent(s)) return
        TaskOps.launch(backend, s.target.component)
        if (TaskOps.waitForForeground(backend, s.target.packageName, 3200)) {
            if (!isCurrent(s)) return
            TaskOps.pinToTask(backend, s.target.packageName)
            TaskOps.blockSystemBars(backend, true)
            graceUntilElapsed = SystemClock.elapsedRealtime() + 700L
        }
    }

    fun requestEnd(reason: EndReason, detail: String = "", auto: Boolean = false) {
        val s: ActiveSession
        synchronized(lock) {
            val current = sessionRef
            if (!running || current == null) return
            s = current
            running = false
            sessionRef = null
            touchLocked = false
            overlayShowing = false
            graceUntilElapsed = 0L
            starting = false
        }
        Log.i(TAG, "Session ending: $reason ($detail)")
        TransientBars.stop()
        LatchAccessibilityService.instance?.removeAllOverlays()
        scope.launch {
            val ctx = appContext
            val store = LatchStore(ctx)
            var backend = s.backend
            try {
                var cleaned = restoreState(
                    backend, s.rotationOriginal, s.rotationChanged, s.lockSettingOriginal, s.lockSettingChanged
                )
                if (!cleaned) {
                    // The helper (usually Shizuku) may have stopped mid-exit. Wait briefly for it to come back
                    // and retry with a fresh backend so the app is not left pinned.
                    Log.w(TAG, "Cleanup incomplete; retrying with a fresh privilege backend")
                    for (attempt in 1..8) {
                        delay(1200)
                        Privilege.refreshShizuku()
                        if (s.backendKind == Backend.ROOT) {
                            withContext(Dispatchers.IO) { Privilege.probeRoot(false) }
                        }
                        val fresh = Privilege.backend(ctx) ?: continue
                        backend = fresh
                        if (restoreState(
                                fresh, s.rotationOriginal, s.rotationChanged, s.lockSettingOriginal, s.lockSettingChanged
                            )
                        ) {
                            cleaned = true
                            break
                        }
                    }
                }
                if (cleaned) {
                    store.clearActiveSession()
                } else {
                    Log.w(TAG, "Cleanup still incomplete; keeping the active-session record for next launch")
                }
                val endedAt = System.currentTimeMillis()
                val info = SessionEndInfo(
                    reason = reason,
                    detail = detail,
                    at = endedAt,
                    durationMs = (endedAt - s.startedAt).coerceAtLeast(0L),
                    targetLabel = s.target.label
                )
                store.saveLastEnd(info)
                LatchSessionService.stop(ctx)

                val openSummary = reason == EndReason.COMBO || reason == EndReason.TIME_LIMIT
                if (openSummary) {
                    if (!TaskOps.bringOwnUiToFront(ctx, backend)) {
                        runCatching {
                            ctx.startActivity(
                                Intent(ctx, MainActivity::class.java).addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                                )
                            )
                        }
                    }
                } else {
                    when (reason) {
                        EndReason.CALL -> postUpdateNotification(ctx, "Session ended for a call", detail.ifBlank { "${s.target.label} is unlocked." })
                        EndReason.NOTIFICATION -> postUpdateNotification(ctx, "Session ended for a priority alert", detail.ifBlank { "${s.target.label} is unlocked." })
                        EndReason.GUARD_LOST -> postUpdateNotification(ctx, "Session ended", "Latch Guard stopped, so ${s.target.label} was unlocked.")
                        else -> Unit
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Cleanup failed", t)
            } finally {
                LatchSessionService.instance?.stopSelf()
            }
        }
    }

    /** Cleans up lock state left behind if Android restarts Latch's process mid-session. */
    fun recoverStaleSession() {
        if (running || starting) return
        val ctx = appContext
        val store = LatchStore(ctx)
        if (!store.isSessionActive()) return
        scope.launch {
            var backend: PrivilegeBackend? = null
            repeat(5) { attempt ->
                Privilege.refreshShizuku()
                withContext(Dispatchers.IO) { Privilege.probeRoot(false) }
                backend = Privilege.backend(ctx)
                if (backend != null) return@repeat
                if (attempt < 4) delay(900)
            }
            val readyBackend = backend ?: return@launch
            val rec = store.activeRecord() ?: return@launch
            Log.i(TAG, "Recovering stale session left by a previous process")
            val cleaned = restoreState(
                readyBackend, rec.rotationOriginal, rec.rotationChanged, rec.lockSettingOriginal, rec.lockSettingChanged
            )
            if (cleaned) {
                store.clearActiveSession()
            } else {
                Log.w(TAG, "Recovery cleanup incomplete; active-session record kept for a later attempt")
            }
            store.saveLastEnd(
                SessionEndInfo(
                    reason = EndReason.GUARD_LOST,
                    detail = "Latch restarted while a session was active",
                    at = System.currentTimeMillis(),
                    durationMs = (System.currentTimeMillis() - rec.startedAt).coerceAtLeast(0L),
                    targetLabel = rec.targetLabel
                )
            )
            LatchSessionService.stop(ctx)
            TransientBars.stop()
            LatchAccessibilityService.instance?.removeAllOverlays()
            TaskOps.restorePendingToastMute()
        }
    }

    /** Unpins, restores the bars and puts the changed settings back. Returns true only when every step worked. */
    private fun restoreState(
        backend: PrivilegeBackend,
        rotationOriginal: String,
        rotationChanged: Boolean,
        lockSettingOriginal: String,
        lockSettingChanged: Boolean
    ): Boolean {
        val unpinned = runCatching { TaskOps.unpin(backend) }.getOrDefault(false)
        val barsRestored = runCatching { TaskOps.blockSystemBars(backend, false) }.getOrDefault(false)
        val rotationRestored = runCatching {
            TaskOps.restoreSettingIfChanged(
                backend, "system", "accelerometer_rotation", rotationOriginal, rotationChanged
            )
        }.getOrDefault(false)
        val pinRestored = runCatching {
            TaskOps.restoreSettingIfChanged(
                backend, "secure", "lock_to_app_enabled", lockSettingOriginal, lockSettingChanged
            )
        }.getOrDefault(false)
        return unpinned && barsRestored && rotationRestored && pinRestored
    }

    private fun postUpdateNotification(context: Context, title: String, text: String) {
        if (!AppSetup.hasNotificationPermission(context)) return
        runCatching {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(LatchApp.CHANNEL_UPDATES) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        LatchApp.CHANNEL_UPDATES, "Session updates", NotificationManager.IMPORTANCE_HIGH
                    ).apply { description = "Tells you when a guided session ends on its own." }
                )
            }
            val intent = Intent(context, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            val pending = PendingIntent.getActivity(
                context, 2002, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, LatchApp.CHANNEL_UPDATES)
                .setSmallIcon(R.drawable.ic_stat_latch)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .build()
            nm.notify(UPDATE_NOTIFICATION_ID, notification)
        }
    }
}
