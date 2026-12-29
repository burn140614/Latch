package com.burn140614.latch.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.burn140614.latch.LatchApp
import com.burn140614.latch.R
import com.burn140614.latch.core.EndReason
import com.burn140614.latch.core.LatchStore
import com.burn140614.latch.core.SessionController
import com.burn140614.latch.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LatchSessionService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loopJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val label = SessionController.activeLabel ?: LatchStore(this).config().target?.label ?: "the locked app"
        val notification = buildNotification(label)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)

        if (!SessionController.isActive && !SessionController.isStarting) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (loopJob?.isActive != true) {
            loopJob = scope.launch {
                while (isActive) {
                    if (!SessionController.isActive && !SessionController.isStarting) break
                    SessionController.onServiceTick()
                    delay(650L)
                }
                if (!SessionController.isActive) stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        loopJob?.cancel()
        scope.cancel()
        if (instance === this) instance = null
        if (SessionController.isActive) {
            SessionController.onGuardLost("Session watchdog stopped")
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(label: String): Notification {
        val intent = Intent(this, MainActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        )
        val pending = PendingIntent.getActivity(
            this, 2001, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(this, LatchApp.CHANNEL_SESSION)
            .setSmallIcon(R.drawable.ic_stat_latch)
            .setContentTitle("Latch is guarding ${label}")
            .setContentText("Hold Vol Up + Vol Down together to exit.")
            .setContentIntent(pending)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        return builder.build()
    }

    companion object {
        private const val NOTIFICATION_ID = 2001

        @Volatile
        var instance: LatchSessionService? = null
            private set

        fun updateNotification(context: Context, label: String) {
            val service = instance ?: return
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            runCatching { nm.notify(NOTIFICATION_ID, service.buildNotification(label)) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, LatchSessionService::class.java)) }
        }
    }
}
