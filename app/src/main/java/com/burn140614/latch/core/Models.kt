package com.burn140614.latch.core

import java.security.MessageDigest

enum class Backend(val title: String) {
    SHIZUKU("Shizuku"),
    ROOT("Root")
}

data class TargetApp(
    val packageName: String,
    val label: String,
    val component: String
)

data class AppEntry(
    val packageName: String,
    val label: String,
    val component: String
)

data class SessionOptions(
    val minutes: Int,
    val touchLock: Boolean,
    val rotationLock: Boolean,
    val blockVolumeKeys: Boolean,
    val autoDeactivate: Boolean
)

data class SessionConfig(
    val target: TargetApp?,
    val minutes: Int,
    val touchLock: Boolean,
    val rotationLock: Boolean,
    val blockVolumeKeys: Boolean,
    val autoDeactivate: Boolean,
    val priorityApps: Set<String>,
    val hasPin: Boolean,
    val backend: Backend
) {
    fun options() = SessionOptions(minutes, touchLock, rotationLock, blockVolumeKeys, autoDeactivate)
}

enum class EndReason(val label: String) {
    COMBO("Exit combo"),
    TIME_LIMIT("Time limit reached"),
    CALL("Incoming call"),
    NOTIFICATION("Priority notification"),
    GUARD_LOST("Guard service stopped")
}

data class SessionEndInfo(
    val reason: EndReason,
    val detail: String,
    val at: Long,
    val durationMs: Long,
    val targetLabel: String
)

data class ActiveRecord(
    val targetPackage: String,
    val targetLabel: String,
    val targetComponent: String,
    val startedAt: Long,
    val endAt: Long,
    val rotationChanged: Boolean,
    val rotationOriginal: String,
    val lockSettingChanged: Boolean,
    val lockSettingOriginal: String,
    val backend: String
)

object PinUtil {
    fun hash(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest("latch-v1:$pin".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verify(pin: String, hash: String?): Boolean {
        if (hash.isNullOrBlank()) return false
        return MessageDigest.isEqual(hash(pin).toByteArray(), hash.toByteArray())
    }
}
