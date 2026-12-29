package com.burn140614.latch.core

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony

class LatchStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun config(): SessionConfig {
        ensurePriorityDefaults()
        val pkg = prefs.getString(KEY_TARGET_PKG, null)
        val component = prefs.getString(KEY_TARGET_COMPONENT, null)
        val label = prefs.getString(KEY_TARGET_LABEL, pkg)
        val target = if (!pkg.isNullOrBlank() && !component.isNullOrBlank()) {
            TargetApp(pkg, label ?: pkg, component)
        } else null
        val backend = runCatching {
            Backend.valueOf(prefs.getString(KEY_BACKEND, Backend.SHIZUKU.name) ?: Backend.SHIZUKU.name)
        }.getOrDefault(Backend.SHIZUKU)
        return SessionConfig(
            target = target,
            minutes = prefs.getInt(KEY_MINUTES, 0),
            touchLock = prefs.getBoolean(KEY_TOUCH_LOCK, false),
            rotationLock = prefs.getBoolean(KEY_ROTATION_LOCK, false),
            blockVolumeKeys = prefs.getBoolean(KEY_BLOCK_VOLUME, false),
            autoDeactivate = prefs.getBoolean(KEY_AUTO_DEACTIVATE, true),
            priorityApps = prefs.getStringSet(KEY_PRIORITY_APPS, emptySet()).orEmpty().toSet(),
            hasPin = !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank(),
            backend = backend
        )
    }

    fun ensurePriorityDefaults() {
        if (prefs.getBoolean(KEY_PRIORITY_INIT, false)) return
        val defaults = PriorityDefaults.compute(app)
        prefs.edit()
            .putStringSet(KEY_PRIORITY_APPS, defaults)
            .putBoolean(KEY_PRIORITY_INIT, true)
            .apply()
    }

    fun setBackend(backend: Backend) = prefs.edit().putString(KEY_BACKEND, backend.name).apply()

    /**
     * True only on a fresh install that has never finished or skipped the guide.
     * Upgrades from versions without the guide skip it and are marked done.
     */
    fun shouldShowOnboarding(): Boolean {
        if (prefs.getBoolean(KEY_ONBOARDING_DONE, false)) return false
        val usedBefore = prefs.contains(KEY_BACKEND) || prefs.contains(KEY_TARGET_PKG) ||
            prefs.contains(KEY_LAST_AT) || prefs.contains(KEY_PIN_HASH) || isSessionActive()
        if (usedBefore) {
            prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply()
            return false
        }
        return true
    }

    fun setOnboardingDone(done: Boolean) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()

    fun autoCheckUpdates(): Boolean = prefs.getBoolean(KEY_AUTO_CHECK_UPDATES, true)
    fun setAutoCheckUpdates(value: Boolean) = prefs.edit().putBoolean(KEY_AUTO_CHECK_UPDATES, value).apply()

    fun setTarget(target: TargetApp?) {
        prefs.edit().apply {
            if (target == null) {
                remove(KEY_TARGET_PKG)
                remove(KEY_TARGET_LABEL)
                remove(KEY_TARGET_COMPONENT)
            } else {
                putString(KEY_TARGET_PKG, target.packageName)
                putString(KEY_TARGET_LABEL, target.label)
                putString(KEY_TARGET_COMPONENT, target.component)
            }
        }.apply()
    }

    fun setMinutes(value: Int) = prefs.edit().putInt(KEY_MINUTES, value).apply()
    fun setTouchLock(value: Boolean) = prefs.edit().putBoolean(KEY_TOUCH_LOCK, value).apply()
    fun setRotationLock(value: Boolean) = prefs.edit().putBoolean(KEY_ROTATION_LOCK, value).apply()
    fun setBlockVolumeKeys(value: Boolean) = prefs.edit().putBoolean(KEY_BLOCK_VOLUME, value).apply()
    fun setAutoDeactivate(value: Boolean) = prefs.edit().putBoolean(KEY_AUTO_DEACTIVATE, value).apply()
    fun setPriorityApps(apps: Set<String>) {
        prefs.edit().putStringSet(KEY_PRIORITY_APPS, apps.toSet()).putBoolean(KEY_PRIORITY_INIT, true).apply()
    }

    fun pinHash(): String? = prefs.getString(KEY_PIN_HASH, null)
    fun setPin(pin: String) = prefs.edit().putString(KEY_PIN_HASH, PinUtil.hash(pin)).apply()
    fun clearPin() = prefs.edit().remove(KEY_PIN_HASH).apply()

    fun lastEnd(): SessionEndInfo? {
        val at = prefs.getLong(KEY_LAST_AT, 0L)
        if (at <= 0L) return null
        val reason = runCatching {
            EndReason.valueOf(prefs.getString(KEY_LAST_REASON, EndReason.COMBO.name) ?: EndReason.COMBO.name)
        }.getOrDefault(EndReason.COMBO)
        return SessionEndInfo(
            reason = reason,
            detail = prefs.getString(KEY_LAST_DETAIL, "") ?: "",
            at = at,
            durationMs = prefs.getLong(KEY_LAST_DURATION, 0L),
            targetLabel = prefs.getString(KEY_LAST_TARGET, "") ?: ""
        )
    }

    fun saveLastEnd(info: SessionEndInfo) {
        prefs.edit()
            .putString(KEY_LAST_REASON, info.reason.name)
            .putString(KEY_LAST_DETAIL, info.detail)
            .putLong(KEY_LAST_AT, info.at)
            .putLong(KEY_LAST_DURATION, info.durationMs)
            .putString(KEY_LAST_TARGET, info.targetLabel)
            .apply()
    }

    fun clearLastEnd() {
        prefs.edit()
            .remove(KEY_LAST_REASON)
            .remove(KEY_LAST_DETAIL)
            .remove(KEY_LAST_AT)
            .remove(KEY_LAST_DURATION)
            .remove(KEY_LAST_TARGET)
            .apply()
    }

    fun markSessionActive(
        target: TargetApp,
        startedAt: Long,
        endAt: Long,
        rotationChanged: Boolean,
        rotationOriginal: String,
        lockSettingChanged: Boolean,
        lockSettingOriginal: String,
        backend: Backend
    ) {
        prefs.edit()
            .putBoolean(KEY_SESSION_ACTIVE, true)
            .putString(KEY_SESSION_PKG, target.packageName)
            .putString(KEY_SESSION_LABEL, target.label)
            .putString(KEY_SESSION_COMPONENT, target.component)
            .putLong(KEY_SESSION_STARTED, startedAt)
            .putLong(KEY_SESSION_END_AT, endAt)
            .putBoolean(KEY_SESSION_ROTATION_CHANGED, rotationChanged)
            .putString(KEY_SESSION_ROTATION_ORIG, rotationOriginal)
            .putBoolean(KEY_SESSION_LOCK_CHANGED, lockSettingChanged)
            .putString(KEY_SESSION_LOCK_ORIG, lockSettingOriginal)
            .putString(KEY_SESSION_BACKEND, backend.name)
            .commit()
    }

    fun isSessionActive(): Boolean = prefs.getBoolean(KEY_SESSION_ACTIVE, false)

    fun activeRecord(): ActiveRecord? {
        if (!isSessionActive()) return null
        return ActiveRecord(
            targetPackage = prefs.getString(KEY_SESSION_PKG, "") ?: "",
            targetLabel = prefs.getString(KEY_SESSION_LABEL, "") ?: "",
            targetComponent = prefs.getString(KEY_SESSION_COMPONENT, "") ?: "",
            startedAt = prefs.getLong(KEY_SESSION_STARTED, 0L),
            endAt = prefs.getLong(KEY_SESSION_END_AT, 0L),
            rotationChanged = prefs.getBoolean(KEY_SESSION_ROTATION_CHANGED, false),
            rotationOriginal = prefs.getString(KEY_SESSION_ROTATION_ORIG, "0") ?: "0",
            lockSettingChanged = prefs.getBoolean(KEY_SESSION_LOCK_CHANGED, false),
            lockSettingOriginal = prefs.getString(KEY_SESSION_LOCK_ORIG, "null") ?: "null",
            backend = prefs.getString(KEY_SESSION_BACKEND, Backend.SHIZUKU.name) ?: Backend.SHIZUKU.name
        )
    }

    fun clearActiveSession() {
        prefs.edit()
            .putBoolean(KEY_SESSION_ACTIVE, false)
            .remove(KEY_SESSION_PKG)
            .remove(KEY_SESSION_LABEL)
            .remove(KEY_SESSION_COMPONENT)
            .remove(KEY_SESSION_STARTED)
            .remove(KEY_SESSION_END_AT)
            .remove(KEY_SESSION_ROTATION_CHANGED)
            .remove(KEY_SESSION_ROTATION_ORIG)
            .remove(KEY_SESSION_LOCK_CHANGED)
            .remove(KEY_SESSION_LOCK_ORIG)
            .remove(KEY_SESSION_BACKEND)
            .commit()
    }

    private companion object {
        const val PREFS = "latch_prefs"
        const val KEY_ONBOARDING_DONE = "onboarding_done"
        const val KEY_AUTO_CHECK_UPDATES = "auto_check_updates"
        const val KEY_BACKEND = "backend"
        const val KEY_TARGET_PKG = "target_pkg"
        const val KEY_TARGET_LABEL = "target_label"
        const val KEY_TARGET_COMPONENT = "target_component"
        const val KEY_MINUTES = "minutes"
        const val KEY_TOUCH_LOCK = "touch_lock"
        const val KEY_ROTATION_LOCK = "rotation_lock"
        const val KEY_BLOCK_VOLUME = "block_volume_keys"
        const val KEY_AUTO_DEACTIVATE = "auto_deactivate"
        const val KEY_PRIORITY_APPS = "priority_apps"
        const val KEY_PRIORITY_INIT = "priority_initialized"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_LAST_REASON = "last_reason"
        const val KEY_LAST_DETAIL = "last_detail"
        const val KEY_LAST_AT = "last_at"
        const val KEY_LAST_DURATION = "last_duration"
        const val KEY_LAST_TARGET = "last_target"
        const val KEY_SESSION_ACTIVE = "session_active"
        const val KEY_SESSION_PKG = "session_pkg"
        const val KEY_SESSION_LABEL = "session_label"
        const val KEY_SESSION_COMPONENT = "session_component"
        const val KEY_SESSION_STARTED = "session_started"
        const val KEY_SESSION_END_AT = "session_end_at"
        const val KEY_SESSION_ROTATION_CHANGED = "session_rotation_changed"
        const val KEY_SESSION_ROTATION_ORIG = "session_rotation_orig"
        const val KEY_SESSION_LOCK_CHANGED = "session_lock_changed"
        const val KEY_SESSION_LOCK_ORIG = "session_lock_orig"
        const val KEY_SESSION_BACKEND = "session_backend"
    }
}

object PriorityDefaults {
    fun compute(context: Context): Set<String> {
        val out = mutableSetOf<String>()
        val pm = context.packageManager
        runCatching {
            pm.resolveActivity(Intent(Intent.ACTION_DIAL), 0)?.activityInfo?.packageName
        }.getOrNull()?.let { out.add(it) }
        runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()?.let { out.add(it) }
        if (out.isEmpty()) {
            out.addAll(
                listOf(
                    "com.samsung.android.dialer", "com.android.dialer",
                    "com.samsung.android.messaging", "com.google.android.apps.messaging",
                    "com.android.messaging"
                )
            )
        }
        return out
    }
}
