package com.palmscan.app.ui.view

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

/**
 * Small HUD chip showing a label + sub-label (e.g. "☀ 128 / normal").
 */
class MetricChip @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private var mainText = "—"
    private var subText  = ""

    private val bgPaint = Paint().apply {
        color = Color.argb(160, 0, 0, 0)
        style = Paint.Style.FILL
    }
    private val mainPaint = Paint().apply {
        color       = Color.WHITE
        textSize    = 28f
        isAntiAlias = true
        textAlign   = Paint.Align.CENTER
    }
    private val subPaint = Paint().apply {
        color       = Color.parseColor("#AAAACC")
        textSize    = 20f
        isAntiAlias = true
        textAlign   = Paint.Align.CENTER
    }

    init {
        minimumHeight = 80
        minimumWidth  = 100
        setWillNotDraw(false)
    }

    fun setMetric(main: String, sub: String) {
        mainText = main; subText = sub; invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        canvas.drawRoundRect(4f, 4f, w - 4f, h - 4f, 12f, 12f, bgPaint)
        canvas.drawText(mainText, w / 2f, h / 2f - 4f, mainPaint)
        if (subText.isNotEmpty()) canvas.drawText(subText, w / 2f, h / 2f + 22f, subPaint)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            resolveSize(120, widthMeasureSpec),
            resolveSize(72, heightMeasureSpec)
        )
    }
}
