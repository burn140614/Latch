package com.burn140614.latch.access

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.burn140614.latch.core.EndReason
import com.burn140614.latch.core.SessionController
import com.burn140614.latch.core.VolumeComboTracker

class LatchAccessibilityService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private val density get() = resources.displayMetrics.density
    private val wm get() = getSystemService(WindowManager::class.java)

    private var combo: VolumeComboTracker? = null
    private var shieldView: View? = null
    private var topGuard: View? = null
    private var bottomGuard: View? = null
    private var exitOverlay: ExitOverlayController? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.i(TAG, "Guard service connected pid=${android.os.Process.myPid()}")
        val info = serviceInfo
        if (info != null) {
            info.flags = info.flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
            runCatching { serviceInfo = info }
        }
        combo = VolumeComboTracker(
            holdMs = 900L,
            consumeSingles = { SessionController.isActive && SessionController.isBlockingVolumeKeys },
            onTrigger = { SessionController.onComboFromGuard() }
        )
        syncShield()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN ||
            code == KeyEvent.KEYCODE_HOME || code == KeyEvent.KEYCODE_APP_SWITCH
        ) {
            Log.d(TAG, "onKeyEvent code=$code action=${event.action} active=${SessionController.isActive} overlay=${SessionController.isOverlayShowing}")
        }
        if (!SessionController.isActive) return false

        if (SessionController.isOverlayShowing) {
            // Keep volume keys from leaking to the app while the exit sheet is open, but still feed
            // the tracker so key releases reset it. Otherwise the next combo would be ignored.
            if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) {
                combo?.onKeyEvent(event)
                return true
            }
            return false
        }

        // Fallback for hardware Home / Recents / Assistant keys while pinned.
        when (code) {
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_APP_SWITCH,
            KeyEvent.KEYCODE_ASSIST,
            KeyEvent.KEYCODE_VOICE_ASSIST,
            KeyEvent.KEYCODE_SEARCH -> return true
        }

        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return false
        return combo?.onKeyEvent(event) ?: false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        runOnMain {
            if (SessionController.isActive) {
                // Fold, rotate or resize: guard strips depend on the current insets.
                removeGuardsNow()
                syncLayersNow()
            }
        }
    }

    override fun onDestroy() {
        val wasUs = instance === this
        Log.i(TAG, "Guard service destroyed wasUs=$wasUs active=${SessionController.isActive}")
        instance = null
        combo = null
        exitOverlay?.closeSilently()
        exitOverlay = null
        removeShieldNow()
        removeGuardsNow()
        SessionController.setOverlayShowing(false)
        super.onDestroy()
        if (wasUs && SessionController.isActive) {
            SessionController.onGuardLost("Latch Guard stopped")
        }
    }

    fun onSessionStarted() {
        runOnMain {
            combo?.reset()
            exitOverlay?.closeSilently()
            exitOverlay = null
            SessionController.setOverlayShowing(false)
            syncLayersNow()
        }
    }

    fun syncShield() {
        runOnMain { syncLayersNow() }
    }

    /** Keeps the touch shield, gesture guards and exit sheet mutually exclusive. */
    private fun syncLayersNow() {
        val active = SessionController.isActive
        val overlay = SessionController.isOverlayShowing
        val locked = SessionController.isTouchLocked
        if (!active || overlay) {
            removeShieldNow()
            removeGuardsNow()
            return
        }
        if (locked) {
            removeGuardsNow()
            ensureShieldNow()
        } else {
            removeShieldNow()
            ensureGuardsNow()
        }
    }

    private fun ensureShieldNow() {
        if (shieldView != null) return
        val view = buildShieldView()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "Latch touch shield"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        runCatching {
            wm.addView(view, params)
            shieldView = view
        }.onFailure { Log.w(TAG, "Could not add touch shield: ${it.message}") }
    }

    /**
     * Transparent, touchable strips over the status bar and gesture/navigation bar areas. They are
     * trusted accessibility overlays, so touches that start on them are delivered to Latch instead
     * of the system bars or the gesture monitor. This stops edge swipes from pulling in the blank
     * status and navigation bars while the session is active.
     */
    private fun ensureGuardsNow() {
        if (topGuard != null && bottomGuard != null) return
        removeGuardsNow()
        val top = buildGuardView()
        val topParams = guardParams(Gravity.TOP or Gravity.START, topGuardHeight(), "Latch top gesture guard")
        runCatching {
            wm.addView(top, topParams)
            topGuard = top
        }.onFailure { Log.w(TAG, "Could not add top gesture guard: ${it.message}") }
        val bottom = buildGuardView()
        val bottomParams = guardParams(Gravity.BOTTOM or Gravity.START, bottomGuardHeight(), "Latch bottom gesture guard")
        runCatching {
            wm.addView(bottom, bottomParams)
            bottomGuard = bottom
        }.onFailure { Log.w(TAG, "Could not add bottom gesture guard: ${it.message}") }
    }

    private fun guardParams(gravityValue: Int, height: Int, label: String): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = gravityValue
            title = label
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun buildGuardView(): View {
        val view = object : View(this) {
            override fun performClick(): Boolean {
                super.performClick()
                return true
            }
        }
        view.setBackgroundColor(Color.TRANSPARENT)
        view.isClickable = true
        view.isFocusable = false
        view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        view.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                Log.d(TAG, "Gesture guard consumed touch at y=${event.rawY.toInt()}")
            }
            true
        }
        return view
    }

    private fun topGuardHeight(): Int {
        val base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val insets = wm.currentWindowMetrics.windowInsets
            maxOf(
                insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top,
                insets.getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout()).top,
                insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemGestures()).top
            )
        } else {
            val res = resources
            val id = res.getIdentifier("status_bar_height", "dimen", "android")
            if (id > 0) res.getDimensionPixelSize(id) else dp(28)
        }
        return base.coerceAtLeast(dp(24)) + dp(4)
    }

    private fun bottomGuardHeight(): Int {
        val base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val insets = wm.currentWindowMetrics.windowInsets
            maxOf(
                insets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom,
                insets.getInsetsIgnoringVisibility(WindowInsets.Type.mandatorySystemGestures()).bottom,
                insets.getInsetsIgnoringVisibility(WindowInsets.Type.systemGestures()).bottom
            )
        } else {
            val res = resources
            val id = res.getIdentifier("navigation_bar_height", "dimen", "android")
            if (id > 0) res.getDimensionPixelSize(id) else dp(40)
        }
        return base.coerceAtLeast(dp(24)) + dp(4)
    }

    private fun removeGuardsNow() {
        val top = topGuard
        val bottom = bottomGuard
        topGuard = null
        bottomGuard = null
        if (top != null) runCatching { wm.removeViewImmediate(top) }
        if (bottom != null) runCatching { wm.removeViewImmediate(bottom) }
    }

    private fun buildShieldView(): View {
        val ctx = this
        val root = object : FrameLayout(ctx) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) return true
                return super.dispatchKeyEvent(event)
            }
        }
        root.setBackgroundColor(Color.parseColor("#F30C1514"))
        root.isClickable = true
        root.setOnTouchListener { _, _ -> true }

        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(30), dp(30), dp(30), dp(30))
        }
        column.addView(LatchGlyphView(ctx, 120))
        column.addView(TextView(ctx).apply {
            text = "Touch is resting"
            setTextColor(Color.parseColor("#F4ECDF"))
            textSize = 28f
            typeface = OverlayType.serifBold
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        })
        column.addView(TextView(ctx).apply {
            text = "Every touch stays ignored until you release it. Your session keeps running underneath."
            setTextColor(Color.parseColor("#B9C4BE"))
            textSize = 14.5f
            typeface = OverlayType.sans
            gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(dp(10), dp(8), dp(10), 0)
        })
        val pill = TextView(ctx).apply {
            text = "VOL ↑  +  VOL ↓"
            setTextColor(Color.parseColor("#FF9A68"))
            textSize = 13f
            typeface = OverlayType.sansBold
            letterSpacing = 0.12f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.TRANSPARENT)
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1.2f).coerceAtLeast(1), Color.parseColor("#66FF7A3D"))
            }
        }
        column.addView(pill, LinearLayout.LayoutParams(dp(190), dp(46)).apply {
            topMargin = dp(22)
        })
        column.addView(TextView(ctx).apply {
            text = "Hold both keys for a moment to open the exit sheet."
            setTextColor(Color.parseColor("#7F8F88"))
            textSize = 12.5f
            typeface = OverlayType.sansMedium
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        })
        root.addView(column, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        ))
        return root
    }

    fun showExitOverlay() {
        runOnMain {
            if (!SessionController.isActive || exitOverlay != null) return@runOnMain
            removeShieldNow()
            removeGuardsNow()
            SessionController.setOverlayShowing(true)
            val controller = ExitOverlayController(
                service = this,
                pinHash = SessionController.activePinHash,
                targetLabel = SessionController.activeLabel ?: "this app",
                touchLocked = SessionController.isTouchLocked,
                onDismiss = {
                    combo?.reset()
                    exitOverlay = null
                    SessionController.setOverlayShowing(false)
                    syncLayersNow()
                },
                onEnd = {
                    combo?.reset()
                    exitOverlay = null
                    SessionController.setOverlayShowing(false)
                    SessionController.requestEnd(EndReason.COMBO, "", auto = false)
                },
                onUnlockTouch = {
                    SessionController.unlockTouch()
                    exitOverlay?.dismiss()
                }
            )
            exitOverlay = controller
            runCatching { controller.show() }.onFailure { t ->
                Log.e(TAG, "Exit overlay failed", t)
                exitOverlay = null
                SessionController.setOverlayShowing(false)
                SessionController.requestEnd(EndReason.GUARD_LOST, "Exit sheet could not open", auto = true)
            }
        }
    }

    fun removeAllOverlays() {
        runOnMain { removeAllOverlaysNow() }
    }

    private fun removeAllOverlaysNow() {
        combo?.reset()
        exitOverlay?.closeSilently()
        exitOverlay = null
        removeShieldNow()
        removeGuardsNow()
        SessionController.setOverlayShowing(false)
    }

    private fun removeShieldNow() {
        val view = shieldView ?: return
        shieldView = null
        runCatching { wm.removeViewImmediate(view) }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }

    private fun dp(value: Int): Int = (value * density + 0.5f).toInt()
    private fun dp(value: Float): Int = (value * density + 0.5f).toInt()

    companion object {
        private const val TAG = "LatchGuard"

        @Volatile
        var instance: LatchAccessibilityService? = null
            private set

        val isRunning: Boolean get() = instance != null
    }
}
