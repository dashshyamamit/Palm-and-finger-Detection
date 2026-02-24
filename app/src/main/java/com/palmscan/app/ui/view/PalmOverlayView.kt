package com.palmscan.app.ui.view

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

/**
 * Semi-transparent palm guide box with corner L-brackets, like the web `.palm-guide-box`.
 */
class PalmOverlayView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    enum class State { GUIDE, OK, WARN }

    private var state = State.GUIDE

    private val dimPaint = Paint().apply {
        color = Color.argb(120, 0, 0, 0)
        style = Paint.Style.FILL
    }
    private val cornerPaint = Paint().apply {
        style      = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap  = Paint.Cap.ROUND
        isAntiAlias = true
    }

    private val boxRect = RectF()
    private val cornerLen = 48f

    init { setWillNotDraw(false) }

    fun setState(s: State) {
        state = s
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()

        // Guide box: centred, ~70% of shorter side
        val bw = minOf(w, h) * 0.7f
        val bh = bw * 1.25f
        val l = (w - bw) / 2f; val t = (h - bh) / 2f
        boxRect.set(l, t, l + bw, t + bh)

        // Dim the four sides around the box
        dimPaint.color = Color.argb(120, 0, 0, 0)
        canvas.drawRect(0f, 0f, w, t, dimPaint)                     // top
        canvas.drawRect(0f, t + bh, w, h, dimPaint)                 // bottom
        canvas.drawRect(0f, t, l, t + bh, dimPaint)                 // left
        canvas.drawRect(l + bw, t, w, t + bh, dimPaint)             // right

        // Corner colour based on state
        cornerPaint.color = when (state) {
            State.OK   -> Color.parseColor("#00FF88")
            State.WARN -> Color.parseColor("#FFB800")
            State.GUIDE-> Color.parseColor("#00D4FF")
        }

        // Draw four L-corners
        drawCorner(canvas, l, t, cornerLen, 1f, 1f)
        drawCorner(canvas, l + bw, t, cornerLen, -1f, 1f)
        drawCorner(canvas, l, t + bh, cornerLen, 1f, -1f)
        drawCorner(canvas, l + bw, t + bh, cornerLen, -1f, -1f)
    }

    private fun drawCorner(canvas: Canvas, x: Float, y: Float, len: Float, dx: Float, dy: Float) {
        canvas.drawLine(x, y, x + dx * len, y, cornerPaint)
        canvas.drawLine(x, y, x, y + dy * len, cornerPaint)
    }
}
