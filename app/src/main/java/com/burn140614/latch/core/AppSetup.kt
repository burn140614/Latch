package com.burn140614.latch.core

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.burn140614.latch.access.LatchAccessibilityService
import com.burn140614.latch.notify.LatchNotificationListenerService

object AppSetup {
    private const val TAG = "LatchSetup"

    fun accessibilityComponent(context: Context): ComponentName =
        ComponentName(context, LatchAccessibilityService::class.java)

    fun notificationListenerComponent(context: Context): ComponentName =
        ComponentName(context, LatchNotificationListenerService::class.java)

    fun isAccessibilitySettingOn(context: Context): Boolean {
        val enabled = Settings.Secure.getInt(
            context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0
        ) == 1
        if (!enabled) return false
        val list = Settings.Secure.getString(
            context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return list.split(':').any { flattenMatches(it, accessibilityComponent(context)) }
    }

    private fun flattenMatches(value: String, component: ComponentName): Boolean {
        val parsed = ComponentName.unflattenFromString(value.trim()) ?: return false
        return parsed.packageName == component.packageName && parsed.className == component.className
    }

    fun isAccessibilityReady(context: Context): Boolean =
        LatchAccessibilityService.isRunning

    fun isNotificationAccessGranted(context: Context): Boolean {
        return try {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.isNotificationListenerAccessGranted(notificationListenerComponent(context))
        } catch (t: Throwable) {
            false
        }
    }

    fun hasPhonePermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    fun hasNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /**
     * Uses the shell/root backend to switch on everything Latch needs:
     * its own accessibility guard, its notification watch and runtime permissions.
     */
    fun setupAll(context: Context, backend: PrivilegeBackend): String? {
        val pkg = context.packageName
        val accComp = accessibilityComponent(context).flattenToString()
        val listenerComp = notificationListenerComponent(context).flattenToString()

        // 1. Accessibility guard (append, never remove anyone else's service).
        val currentAcc = backend.exec("settings get secure enabled_accessibility_services").out.trim()
            .let { if (it == "null") "" else it }
        val accList = currentAcc.split(':').filter { it.isNotBlank() }.toMutableList()
        if (accList.none { flattenMatches(it, accessibilityComponent(context)) }) {
            accList.add(accComp)
            backend.exec("settings put secure enabled_accessibility_services ${shQuote(accList.joinToString(":"))}", 3500)
        }
        backend.exec("settings put secure accessibility_enabled 1", 2500)

        // 2. Notification listener.
        val allow = backend.exec("cmd notification allow_listener ${shQuote(listenerComp)}", 8000)
        if (allow.failed()) {
            Log.w(TAG, "allow_listener failed: ${allow.combined}")
            val currentListeners = backend.exec("settings get secure enabled_notification_listeners").out.trim()
                .let { if (it == "null") "" else it }
            val listenerList = currentListeners.split(':').filter { it.isNotBlank() }.toMutableList()
            if (listenerList.none { flattenMatches(it, notificationListenerComponent(context)) }) {
                listenerList.add(listenerComp)
                backend.exec(
                    "settings put secure enabled_notification_listeners ${shQuote(listenerList.joinToString(":"))}",
                    3500
                )
            }
        }

        // 3. Runtime permissions.
        var lastError: String? = null
        val phone = backend.exec("pm grant $pkg android.permission.READ_PHONE_STATE", 3500)
        if (phone.failed()) lastError = phone.combined
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notif = backend.exec("pm grant $pkg android.permission.POST_NOTIFICATIONS", 3500)
            if (notif.failed()) lastError = notif.combined
        }
        val enabledAcc = backend.exec("settings get secure enabled_accessibility_services").out
        if (!enabledAcc.contains("LatchAccessibilityService")) {
            return lastError ?: "Android did not keep the guard service setting."
        }
        return null
    }

    fun isShizukuInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        } catch (t: Throwable) {
            false
        }
    }

    fun openAccessibilitySettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openNotificationAccessSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openAppDetails(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openDeveloperOptions(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    fun openShizuku(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
        if (launch != null) {
            runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        } else {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }
}
