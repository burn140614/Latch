package com.burn140614.latch

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.util.Log
import com.burn140614.latch.core.LatchStore
import com.burn140614.latch.core.Privilege
import com.burn140614.latch.core.SessionController
import com.burn140614.latch.core.TaskOps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.Shizuku

class LatchApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this

        runCatching { HiddenApiBypass.addHiddenApiExemptions("") }
        createChannels()

        val store = LatchStore(this)
        store.ensurePriorityDefaults()

        registerShizukuListeners()

        appScope.launch {
            Privilege.refreshShizuku()
            delay(350)
            if (store.isSessionActive() && !SessionController.isActive) {
                SessionController.recoverStaleSession()
            } else {
                TaskOps.restorePendingToastMute()
            }
        }
    }

    private fun registerShizukuListeners() {
        runCatching {
            Shizuku.addBinderReceivedListenerSticky {
                Privilege.refreshShizuku()
                Log.i("LatchApp", "Shizuku binder received")
                appScope.launch { TaskOps.restorePendingToastMute() }
            }
            Shizuku.addBinderDeadListener {
                Privilege.refreshShizuku()
                Log.i("LatchApp", "Shizuku binder died")
            }
            Shizuku.addRequestPermissionResultListener { _, _ ->
                Privilege.refreshShizuku()
            }
        }.onFailure { Log.d("LatchApp", "Shizuku listeners not registered yet: ${it.message}") }
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val sessionChannel = NotificationChannel(
            CHANNEL_SESSION,
            getString(R.string.channel_session_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_session_description)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        val updatesChannel = NotificationChannel(
            CHANNEL_UPDATES,
            getString(R.string.channel_status_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.channel_status_description)
        }
        nm.createNotificationChannels(listOf(sessionChannel, updatesChannel))
    }

    companion object {
        const val CHANNEL_SESSION = "latch_session"
        const val CHANNEL_UPDATES = "latch_updates"

        lateinit var instance: LatchApp
            private set

        private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
