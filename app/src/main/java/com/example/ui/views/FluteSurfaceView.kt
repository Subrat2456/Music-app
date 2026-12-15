package com.example.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
import kotlin.math.min

/**
 * Interactive Bamboo Bansuri / Classical Flute View with 6 finger holes.
 * Tap holes to close/open and compute authentic Sargam pitch.
 */
class FluteSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    interface Listener {
        fun onFingeringChanged(midi: Int, closedCount: Int)
    }

    var listener: Listener? = null
    var accentColor: Int = 0xFFF59E0B.toInt()
        set(value) { field = value; invalidate() }

    val holesClosed = booleanArrayOf(true, true, true, false, false, false)

    private val density = resources.displayMetrics.density
    private val holeCenters = Array(6) { FloatArray(2) }
    private var holeRadius = 24f * density

    private val tubeRect = RectF()
    private val tubePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tubeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        color = 0xFFFBBF24.toInt()
    }
    private val holePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val holeRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        color = 0xFFFDE68A.toInt()
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        textSize = 12f * density
    }
    private val swaraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        textSize = 15f * density
    }

    fun currentMidi(): Int {
        val closed = holesClosed.count { it }
        val map = intArrayOf(72, 71, 69, 67, 65, 64, 62)
        return map[closed.coerceIn(0, 6)]
    }

    private fun currentSwaraName(): String {
        val closed = holesClosed.count { it }
        val names = arrayOf("Sa' (High)", "Ni", "Dha", "Pa", "Ma", "Ga", "Re")
        return names[closed.coerceIn(0, 6)]
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val tubeW = (w * 0.92f).coerceAtMost(760f * density)
        val tubeH = min(h * 0.44f, 96f * density).coerceAtLeast(64f * density)
        val left = (w - tubeW) / 2f
        val top = (h - tubeH) / 2f
        tubeRect.set(left, top, left + tubeW, top + tubeH)

        tubePaint.shader = LinearGradient(
            left, top, left, top + tubeH,
            intArrayOf(0xFFD97706.toInt(), 0xFF92400E.toInt(), 0xFF451A03.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(tubeRect, tubeH / 2f, tubeH / 2f, tubePaint)
        canvas.drawRoundRect(tubeRect, tubeH / 2f, tubeH / 2f, tubeBorder)

        // Blow hole on left
        val blowX = left + tubeW * 0.09f
        val cy = tubeRect.centerY()
        holePaint.color = 0xFF090A0F.toInt()
        canvas.drawCircle(blowX, cy, tubeH * 0.16f, holePaint)
        canvas.drawCircle(blowX, cy, tubeH * 0.16f, holeRimPaint)

        // 6 Finger holes
        holeRadius = min(tubeH * 0.30f, (tubeW * 0.72f) / 14f).coerceAtLeast(18f * density)
        val startX = left + tubeW * 0.23f
        val endX = left + tubeW * 0.90f
        val step = (endX - startX) / 5f

        for (i in 0 until 6) {
            val hx = startX + i * step
            holeCenters[i][0] = hx
            holeCenters[i][1] = cy
            holePaint.color = if (holesClosed[i]) accentColor else 0xFF090A0F.toInt()
            canvas.drawCircle(hx, cy, holeRadius, holePaint)
            canvas.drawCircle(hx, cy, holeRadius, holeRimPaint)

            textPaint.color = if (holesClosed[i]) Color.BLACK else 0xFFFDE68A.toInt()
            canvas.drawText("H${i + 1}", hx, cy + 4f * density, textPaint)
        }

        swaraPaint.color = accentColor
        canvas.drawText("Active Swara: ${currentSwaraName()}  (MIDI ${currentMidi()})", w / 2f, top - 16f * density, swaraPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
            val idx = event.actionIndex
            val x = event.getX(idx)
            val y = event.getY(idx)
            val hitR = holeRadius * 1.45f
            for (i in 0 until 6) {
                if (hypot(x - holeCenters[i][0], y - holeCenters[i][1]) <= hitR) {
                    holesClosed[i] = !holesClosed[i]
                    listener?.onFingeringChanged(currentMidi(), holesClosed.count { it })
                    invalidate()
                    return true
                }
            }
        }
        return true
    }
}
