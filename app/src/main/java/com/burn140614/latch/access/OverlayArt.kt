package com.burn140614.latch.access

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

/** Decorative latch dial used by the touch shield and the exit sheet. */
class LatchGlyphView(context: Context, private val glyphSizeDp: Int = 104) : View(context) {
    private val density = resources.displayMetrics.density
    private val amber = Color.parseColor("#FF7A3D")
    private val ink = Color.parseColor("#0C1514")
    private val cream = Color.parseColor("#F4ECDF")

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val px = (glyphSizeDp * density).toInt()
        setMeasuredDimension(px, px)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val r = width * 0.31f

        // Outer tick ring.
        stroke.color = Color.parseColor("#66FF7A3D")
        stroke.strokeWidth = 1.6f * density
        for (i in 0 until 24) {
            val angle = Math.toRadians((i * 15).toDouble())
            val inner = r + 8f * density
            val outer = inner + (if (i % 6 == 0) 7f else 3f) * density
            canvas.drawLine(
                cx + cos(angle).toFloat() * inner,
                cy + sin(angle).toFloat() * inner,
                cx + cos(angle).toFloat() * outer,
                cy + sin(angle).toFloat() * outer,
                stroke
            )
        }

        // Dial face.
        fill.color = amber
        canvas.drawCircle(cx, cy, r, fill)
        stroke.color = ink
        stroke.strokeWidth = 1.4f * density
        canvas.drawCircle(cx, cy, r, stroke)

        // Open shackle.
        stroke.color = ink
        stroke.strokeWidth = r * 0.17f
        val shackle = RectF(cx - r * 0.33f, cy - r * 0.55f, cx + r * 0.33f, cy + r * 0.05f)
        canvas.drawArc(shackle, 180f, 245f, false, stroke)

        // Body.
        val body = RectF(cx - r * 0.52f, cy - r * 0.08f, cx + r * 0.52f, cy + r * 0.56f)
        fill.color = ink
        canvas.drawRoundRect(body, r * 0.16f, r * 0.16f, fill)

        // Keyhole.
        fill.color = amber
        canvas.drawCircle(cx, cy + r * 0.15f, r * 0.11f, fill)
        val stem = RectF(cx - r * 0.055f, cy + r * 0.19f, cx + r * 0.055f, cy + r * 0.41f)
        canvas.drawRoundRect(stem, r * 0.04f, r * 0.04f, fill)
    }
}

/** Simple hand-built text styling helper shared by the overlay views. */
object OverlayType {
    val serifBold: Typeface = Typeface.create("serif", Typeface.BOLD)
    val serif: Typeface = Typeface.create("serif", Typeface.NORMAL)
    val sans: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    val sansBold: Typeface = Typeface.create("sans-serif", Typeface.BOLD)
    val sansMedium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
}
