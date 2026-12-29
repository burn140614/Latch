package com.burn140614.latch.core

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent

/**
 * Detects holding Volume Up + Volume Down together. Works from both an Activity
 * (to enter a session) and the accessibility guard (to leave one).
 */
class VolumeComboTracker(
    private val holdMs: Long = 900L,
    private val consumeSingles: () -> Boolean = { false },
    private val onTrigger: () -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private var upDown = false
    private var downDown = false
    private var fired = false
    private var scheduled = false

    private val fire = Runnable {
        if (upDown && downDown) {
            fired = true
            onTrigger()
        }
    }

    fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return false
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (code == KeyEvent.KEYCODE_VOLUME_UP) upDown = true else downDown = true
                if (upDown && downDown && !fired && !scheduled) {
                    scheduled = true
                    handler.postDelayed(fire, holdMs)
                }
            }
            KeyEvent.ACTION_UP -> {
                if (code == KeyEvent.KEYCODE_VOLUME_UP) upDown = false else downDown = false
                if (!(upDown && downDown)) cancel()
            }
        }
        return (upDown && downDown) || fired || consumeSingles()
    }

    fun reset() {
        upDown = false
        downDown = false
        cancel()
    }

    private fun cancel() {
        handler.removeCallbacks(fire)
        scheduled = false
        fired = false
    }
}
