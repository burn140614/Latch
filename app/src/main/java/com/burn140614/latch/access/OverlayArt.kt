package com.burn140614.latch.access

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

/** Colors for the accessibility overlays, matched to the One UI light and dark themes. */
data class OverlayPalette(
    val background: Int,
    val surface: Int,
    val text: Int,
    val textSecondary: Int,
    val primary: Int,
    val onPrimary: Int,
    val primarySoft: Int,
    val onPrimarySoft: Int,
    val outline: Int,
    val error: Int,
    val scrim: Int
)

fun overlayPalette(context: Context): OverlayPalette {
    val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    return if (night) {
        OverlayPalette(
            background = Color.parseColor("#000000"),
            surface = Color.parseColor("#1C1C1E"),
            text = Color.parseColor("#F4F4F5"),
            textSecondary = Color.parseColor("#AEAEB2"),
            primary = Color.parseColor("#3B8CFF"),
            onPrimary = Color.parseColor("#FFFFFF"),
            primarySoft = Color.parseColor("#17335A"),
            onPrimarySoft = Color.parseColor("#D6E6FF"),
            outline = Color.parseColor("#48484A"),
            error = Color.parseColor("#FF6B6E"),
            scrim = Color.parseColor("#B3000000")
        )
    } else {
        OverlayPalette(
            background = Color.parseColor("#F2F4F7"),
            surface = Color.parseColor("#FFFFFF"),
            text = Color.parseColor("#111214"),
            textSecondary = Color.parseColor("#5F6570"),
            primary = Color.parseColor("#0670E8"),
            onPrimary = Color.parseColor("#FFFFFF"),
            primarySoft = Color.parseColor("#DCEBFF"),
            onPrimarySoft = Color.parseColor("#00315F"),
            outline = Color.parseColor("#C9CED6"),
            error = Color.parseColor("#D93036"),
            scrim = Color.parseColor("#99000000")
        )
    }
}

/** One UI-style app badge: blue squircle with a white lock. */
class LatchBadgeView(
    context: Context,
    private val badgeSizeDp: Int = 64,
    private val palette: OverlayPalette = overlayPalette(context)
) : View(context) {
    private val density = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val px = (badgeSizeDp * density).toInt()
        setMeasuredDimension(px, px)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val s = minOf(width, height).toFloat()
        fill.color = palette.primary
        canvas.drawRoundRect(0f, 0f, w, s, s * 0.3f, s * 0.3f, fill)

        val body = RectF(s * 0.24f, s * 0.44f, s * 0.76f, s * 0.82f)
        fill.color = palette.onPrimary
        canvas.drawRoundRect(body, s * 0.09f, s * 0.09f, fill)

        stroke.color = palette.onPrimary
        stroke.strokeWidth = s * 0.1f
        val shackle = RectF(s * 0.31f, s * 0.22f, s * 0.69f, s * 0.70f)
        canvas.drawArc(shackle, 180f, 180f, false, stroke)

        fill.color = palette.primary
        canvas.drawCircle(s * 0.5f, s * 0.60f, s * 0.055f, fill)
        val stem = RectF(s * 0.475f, s * 0.63f, s * 0.525f, s * 0.73f)
        canvas.drawRoundRect(stem, s * 0.025f, s * 0.025f, fill)
    }
}

/** Simple hand-built text styling helper shared by the overlay views. */
object OverlayType {
    val sans: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    val sansBold: Typeface = Typeface.create("sans-serif", Typeface.BOLD)
    val sansMedium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
}
