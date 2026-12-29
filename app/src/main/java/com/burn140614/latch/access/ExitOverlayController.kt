package com.burn140614.latch.access

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.InputFilter
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.burn140614.latch.core.PinUtil

/**
 * The exit sheet. It is drawn as an accessibility overlay so it can sit above a pinned app,
 * which Android normally does not allow other activities to cover.
 */
class ExitOverlayController(
    private val service: LatchAccessibilityService,
    private val pinHash: String?,
    private val targetLabel: String,
    private val touchLocked: Boolean,
    private val onDismiss: () -> Unit,
    private val onEnd: () -> Unit,
    private val onUnlockTouch: () -> Unit
) {
    private val density = service.resources.displayMetrics.density
    private val wm = service.getSystemService(WindowManager::class.java)
    private val main = Handler(Looper.getMainLooper())

    private var root: View? = null
    private var closed = false
    private val entered = StringBuilder()
    private var dotViews: List<TextView> = emptyList()
    private var hintView: TextView? = null
    private var card: LinearLayout? = null
    private var errorState = false

    private val ink = Color.parseColor("#0C1514")
    private val cream = Color.parseColor("#F6EFE3")
    private val amber = Color.parseColor("#FF7A3D")
    private val amberDeep = Color.parseColor("#B6411C")
    private val subtleInk = Color.parseColor("#5E6A64")
    private val emptyDot = Color.parseColor("#BDB3A3")

    fun show() {
        if (closed || root != null) return
        val ctx = service
        val rootView = OverlayRootView(ctx) { dismiss() }
        rootView.setBackgroundColor(Color.parseColor("#EA0C1514"))
        rootView.isClickable = true

        val scroll = ScrollView(ctx).apply {
            isFillViewport = true
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            setPadding(dp(18), dp(10), dp(18), dp(18))
        }
        val center = FrameLayout(ctx).apply {
            minimumHeight = ctx.resources.displayMetrics.heightPixels
        }
        val cardView = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(20), dp(24), dp(22))
            background = rounded(cream, 30f)
            elevation = dp(14).toFloat()
        }
        card = cardView
        center.addView(
            cardView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
        scroll.addView(center, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        rootView.addView(scroll, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // Header: brand + close.
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(ctx).apply {
            text = "LATCH  ·  GUIDED ACCESS"
            setTextColor(amberDeep)
            textSize = 10.5f
            typeface = OverlayType.sansBold
            letterSpacing = 0.14f
        }
        header.addView(brand, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val close = TextView(ctx).apply {
            text = "×"
            setTextColor(ink)
            textSize = 30f
            typeface = OverlayType.sans
            gravity = Gravity.CENTER
            contentDescription = "Back to app"
            setPadding(dp(10), dp(0), dp(4), dp(2))
            setOnClickListener { dismiss() }
        }
        header.addView(close, LinearLayout.LayoutParams(dp(44), dp(40)))
        cardView.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // Amber accent bar.
        cardView.addView(View(ctx).apply { background = rounded(amber, 4f) }, LinearLayout.LayoutParams(dp(44), dp(4)).apply {
            gravity = Gravity.START
            topMargin = dp(4)
        })

        val title = TextView(ctx).apply {
            text = "End this session?"
            setTextColor(ink)
            textSize = 27f
            typeface = OverlayType.serifBold
            gravity = Gravity.START
            setPadding(0, dp(8), 0, 0)
        }
        cardView.addView(title, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val subtitle = TextView(ctx).apply {
            text = "Locked to $targetLabel. Pressing the exit combo brought you here."
            setTextColor(subtleInk)
            textSize = 14f
            typeface = OverlayType.sans
            gravity = Gravity.START
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(0, dp(4), 0, 0)
        }
        cardView.addView(subtitle, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        if (!pinHash.isNullOrBlank()) {
            buildPinSheet(cardView)
        } else {
            buildQuickSheet(cardView)
        }

        if (touchLocked) {
            val unlock = TextView(ctx).apply {
                text = "Release touch lock"
                setTextColor(ink)
                textSize = 13.5f
                typeface = OverlayType.sansBold
                gravity = Gravity.CENTER
                background = roundedStroke(Color.TRANSPARENT, 18f, Color.parseColor("#4D0C1514"), 1.2f)
                isClickable = true
                setOnClickListener { onUnlockTouch() }
            }
            cardView.addView(unlock, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply {
                topMargin = dp(10)
            })
        }

        val back = TextView(ctx).apply {
            text = "Back to app"
            setTextColor(ink)
            textSize = 14.5f
            typeface = OverlayType.sansBold
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(10))
            isClickable = true
            setOnClickListener { dismiss() }
        }
        cardView.addView(back, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
            topMargin = dp(4)
        })

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            setTitle("Latch exit")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        }
        wm.addView(rootView, params)
        root = rootView
        rootView.post { rootView.requestFocus() }
    }

    private fun buildQuickSheet(cardView: LinearLayout) {
        val ctx = service
        val end = TextView(ctx).apply {
            text = "End session"
            setTextColor(ink)
            textSize = 17f
            typeface = OverlayType.sansBold
            gravity = Gravity.CENTER
            background = rounded(amber, 20f)
            isClickable = true
            setOnClickListener { finishEnd() }
        }
        cardView.addView(end, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(58)).apply {
            topMargin = dp(20)
        })
    }

    private fun buildPinSheet(cardView: LinearLayout) {
        val ctx = service
        hintView = TextView(ctx).apply {
            text = "Enter your 4-digit passcode."
            setTextColor(subtleInk)
            textSize = 13f
            typeface = OverlayType.sansMedium
            gravity = Gravity.START
            setPadding(0, dp(14), 0, 0)
        }
        cardView.addView(hintView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val dotsRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        dotViews = (0 until 4).map { index ->
            TextView(ctx).apply {
                contentDescription = "Passcode dot ${index + 1}"
            }
        }
        dotViews.forEach { dot ->
            dotsRow.addView(dot, LinearLayout.LayoutParams(dp(15), dp(15)).apply {
                setMargins(dp(8), 0, dp(8), 0)
            })
        }
        cardView.addView(dotsRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36)).apply {
            topMargin = dp(8)
        })

        val keypad = GridLayout(ctx).apply {
            columnCount = 3
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
        keys.forEachIndexed { index, label ->
            val row = index / 3
            val col = index % 3
            val cell = TextView(ctx).apply {
                if (label.isNotEmpty()) {
                    text = label
                    setTextColor(ink)
                    textSize = if (label == "⌫") 22f else 23f
                    typeface = if (label == "⌫") OverlayType.sans else OverlayType.serif
                    gravity = Gravity.CENTER
                    isClickable = true
                    contentDescription = if (label == "⌫") "Backspace" else "Digit $label"
                    setOnClickListener {
                        if (label == "⌫") onBackspace() else onDigit(label)
                    }
                }
            }
            val lp = GridLayout.LayoutParams(
                GridLayout.spec(row, 1f),
                GridLayout.spec(col, 1f)
            ).apply {
                width = 0
                height = dp(54)
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }
            keypad.addView(cell, lp)
        }
        cardView.addView(keypad, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(4)
        })
        updateDots()
    }

    private fun onDigit(digit: String) {
        if (closed) return
        if (errorState) {
            errorState = false
            entered.clear()
            hintView?.text = "Enter your 4-digit passcode."
            hintView?.setTextColor(subtleInk)
        }
        if (entered.length >= 4) return
        entered.append(digit)
        updateDots()
        if (entered.length == 4) {
            main.postDelayed({
                if (!closed && entered.length == 4) submitPin()
            }, 110L)
        }
    }

    private fun onBackspace() {
        if (closed) return
        if (entered.isNotEmpty()) entered.deleteCharAt(entered.length - 1)
        errorState = false
        hintView?.text = "Enter your 4-digit passcode."
        hintView?.setTextColor(subtleInk)
        updateDots()
    }

    private fun updateDots() {
        dotViews.forEachIndexed { index, dot ->
            val filled = index < entered.length
            val color = when {
                errorState -> Color.parseColor("#D24E2B")
                filled -> ink
                else -> Color.TRANSPARENT
            }
            val outline = if (errorState || filled) color else emptyDot
            dot.background = roundedStroke(color, 30f, outline, 1.4f)
        }
    }

    private fun submitPin() {
        val pin = entered.toString()
        if (PinUtil.verify(pin, pinHash)) {
            finishEnd()
            return
        }
        errorState = true
        entered.clear()
        hintView?.text = "That passcode is not right. Try again."
        hintView?.setTextColor(amberDeep)
        updateDots()
        card?.animate()?.translationX(dp(9).toFloat())?.setDuration(55)?.withEndAction {
            card?.animate()?.translationX(dp(-6).toFloat())?.setDuration(70)?.withEndAction {
                card?.animate()?.translationX(0f)?.setDuration(70)?.start()
            }?.start()
        }?.start()
        main.postDelayed({
            if (!closed) {
                errorState = false
                updateDots()
            }
        }, 900L)
    }

    fun dismiss() {
        if (closed) return
        closed = true
        removeRoot()
        onDismiss()
    }

    /** Removes the window without firing dismiss / end callbacks. */
    fun closeSilently() {
        closed = true
        removeRoot()
    }

    private fun finishEnd() {
        if (closed) return
        closed = true
        removeRoot()
        onEnd()
    }

    private fun removeRoot() {
        val view = root ?: return
        root = null
        runCatching { wm.removeViewImmediate(view) }
    }

    private fun dp(value: Int): Int = (value * density + 0.5f).toInt()

    private fun rounded(color: Int, radiusDp: Float): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = radiusDp * density
        }
    }

    private fun roundedStroke(fill: Int, radiusDp: Float, strokeColor: Int, strokeDp: Float): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fill)
            cornerRadius = radiusDp * density
            setStroke((strokeDp * density + 0.5f).toInt(), strokeColor)
        }
    }

    private class OverlayRootView(context: Context, private val onBack: () -> Unit) : FrameLayout(context) {
        init {
            isFocusableInTouchMode = true
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP) onBack()
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }
}
