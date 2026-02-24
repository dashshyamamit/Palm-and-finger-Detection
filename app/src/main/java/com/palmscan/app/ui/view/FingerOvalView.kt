package com.palmscan.app.ui.view

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

/**
 * Draws a semi-transparent ellipse "target" overlay for finger placement,
 * matching the web `.finger-oval`.
 */
class FingerOvalView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private var fingerName = "Thumb"

    private val dimPaint = Paint().apply {
        color = Color.argb(140, 0, 0, 0)
        style = Paint.Style.FILL
    }
    private val ovalStroke = Paint().apply {
        color       = Color.parseColor("#00D4FF")
        style       = Paint.Style.STROKE
        strokeWidth = 4f
        isAntiAlias = true
    }
    private val textPaint = Paint().apply {
        color       = Color.WHITE
        textSize    = 36f
        isAntiAlias = true
        textAlign   = Paint.Align.CENTER
    }

    private val ovalRect = RectF()
    private val clipPath = Path()

    init { setWillNotDraw(false) }

    fun setFingerName(name: String) { fingerName = name; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        val w = width.toFloat(); val h = height.toFloat()
        val ow = w * 0.28f; val oh = h * 0.45f
        val cx = w / 2f; val cy = h / 2f - 40f
        ovalRect.set(cx - ow, cy - oh, cx + ow, cy + oh)

        // Dim surround
        clipPath.reset()
        clipPath.addRect(0f, 0f, w, h, Path.Direction.CW)
        clipPath.addOval(ovalRect, Path.Direction.CCW)
        canvas.drawPath(clipPath, dimPaint)

        // Oval border
        canvas.drawOval(ovalRect, ovalStroke)

        // Label below oval
        canvas.drawText(fingerName, cx, ovalRect.bottom + 48f, textPaint)
    }
}
