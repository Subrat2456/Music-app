package com.example.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/**
 * Compact Stereo LED Peak VU Meter for the Top Transport Bar.
 */
class StereoMeterView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var leftLevel: Float = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }
    var rightLevel: Float = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }

    private val bgPaint = Paint().apply { color = 0xFF050608.toInt() }
    private val slotPaint = Paint().apply { color = 0xFF1E293B.toInt() }
    private val barPaint = Paint()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        canvas.drawRect(0f, 0f, w, h, bgPaint)
        val pad = 3f
        val barW = (w - pad * 3f) / 2f
        val innerH = h - pad * 2f

        canvas.drawRect(pad, pad, pad + barW, h - pad, slotPaint)
        canvas.drawRect(pad * 2f + barW, pad, w - pad, h - pad, slotPaint)

        barPaint.shader = LinearGradient(
            0f, h - pad, 0f, pad,
            intArrayOf(0xFF10B981.toInt(), 0xFFEAB308.toInt(), 0xFFEF4444.toInt()),
            floatArrayOf(0f, 0.75f, 0.96f),
            Shader.TileMode.CLAMP
        )

        val lH = innerH * leftLevel
        val rH = innerH * rightLevel
        canvas.drawRect(pad, h - pad - lH, pad + barW, h - pad, barPaint)
        canvas.drawRect(pad * 2f + barW, h - pad - rH, w - pad, h - pad, barPaint)
    }
}
