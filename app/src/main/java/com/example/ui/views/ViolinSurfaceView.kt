package com.example.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.roundToInt

/**
 * Interactive 4-string Violin Fingerboard + Dedicated Vertical Bow Pad.
 * Supports simultaneous left-hand finger pitch selection and right-hand bowing,
 * Auto-Bow mode, and Pizzicato plucking.
 */
class ViolinSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    interface Listener {
        fun onBowStart(midi: Int, velocity: Float)
        fun onBowPitchChange(midi: Int, velocity: Float)
        fun onBowStop()
    }

    var listener: Listener? = null
    var autoBow: Boolean = false
    var accentColor: Int = 0xFFF59E0B.toInt()
        set(value) { field = value; invalidate() }

    private val stringNames = arrayOf("E5", "A4", "D4", "G3")
    private val stringBaseMidi = intArrayOf(76, 69, 62, 55)

    var selectedStringIdx = 1
        private set
    var fingerSemitoneOffset = 0
        private set
    private var fingerXNorm = 0.08f
    private var bowActive = false
    private var bowYNorm = 0.5f
    private var bowPointerId = -1
    private var fingerPointerId = -1

    private val density = resources.displayMetrics.density
    private val fbRect = RectF()
    private val bowRect = RectF()

    private val bgPaint = Paint()
    private val boardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF141212.toInt() }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = 0xFF57534E.toInt()
    }
    private val stringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFBBF24.toInt()
        isFakeBoldText = true
        textSize = 12f * density
    }
    private val bowBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF231F1E.toInt() }
    private val bowBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    }

    fun currentMidi(): Int = stringBaseMidi[selectedStringIdx] + fingerSemitoneOffset

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        bgPaint.shader = LinearGradient(0f, 0f, w, h, 0xFF451A03.toInt(), 0xFF170902.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        val pad = 10f * density
        val bowW = (w * 0.28f).coerceIn(110f * density, 180f * density)
        fbRect.set(pad, pad, w - bowW - pad * 1.5f, h - pad)
        bowRect.set(w - bowW - pad * 0.5f, pad, w - pad, h - pad)

        // Fingerboard
        canvas.drawRoundRect(fbRect, 10f * density, 10f * density, boardPaint)
        canvas.drawRoundRect(fbRect, 10f * density, 10f * density, borderPaint)

        // Position fret guides subtly
        val guidePaint = Paint().apply { color = 0x22FFFFFF; strokeWidth = 1f * density }
        for (i in 1..12) {
            val gx = fbRect.left + (fbRect.width() * i / 13f)
            canvas.drawLine(gx, fbRect.top + 8f, gx, fbRect.bottom - 8f, guidePaint)
        }

        val spacing = fbRect.height() / 5f
        for (i in 0 until 4) {
            val sy = fbRect.top + spacing * (i + 1)
            stringPaint.strokeWidth = (1.6f + i * 0.7f) * density
            stringPaint.color = if (i == selectedStringIdx) accentColor else 0xFFD6D3D1.toInt()
            canvas.drawLine(fbRect.left + 8f, sy, fbRect.right - 8f, sy, stringPaint)
            textPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(stringNames[i], fbRect.left + 12f * density, sy - 6f * density, textPaint)
        }

        // Active finger indicator
        val activeY = fbRect.top + spacing * (selectedStringIdx + 1)
        val activeX = fbRect.left + fbRect.width() * fingerXNorm.coerceIn(0.04f, 0.96f)
        markerPaint.color = accentColor
        canvas.drawCircle(activeX, activeY, 10f * density, markerPaint)

        // Bow Pad
        bowBgPaint.color = if (bowActive) 0xFF3A2812.toInt() else 0xFF231F1E.toInt()
        canvas.drawRoundRect(bowRect, 10f * density, 10f * density, bowBgPaint)
        bowBorderPaint.color = accentColor
        canvas.drawRoundRect(bowRect, 10f * density, 10f * density, bowBorderPaint)

        if (bowActive) {
            val by = bowRect.top + bowRect.height() * bowYNorm.coerceIn(0.05f, 0.95f)
            markerPaint.color = accentColor
            canvas.drawLine(bowRect.left + 10f, by, bowRect.right - 10f, by, Paint().apply {
                color = accentColor
                strokeWidth = 4f * density
                strokeCap = Paint.Cap.ROUND
            })
        }

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.color = accentColor
        canvas.drawText("BOW PAD", bowRect.centerX(), bowRect.centerY() - 8f * density, textPaint)
        textPaint.color = 0xFF9AA7C2.toInt()
        textPaint.textSize = 10.5f * density
        canvas.drawText("Drag Up / Down", bowRect.centerX(), bowRect.centerY() + 10f * density, textPaint)
        textPaint.textSize = 12f * density
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = event.actionIndex
                val pid = event.getPointerId(idx)
                val x = event.getX(idx)
                val y = event.getY(idx)
                if (bowRect.contains(x, y)) {
                    bowPointerId = pid
                    bowActive = true
                    bowYNorm = ((y - bowRect.top) / bowRect.height()).coerceIn(0f, 1f)
                    listener?.onBowStart(currentMidi(), 0.9f)
                } else if (fbRect.contains(x, y)) {
                    fingerPointerId = pid
                    updateFinger(x, y)
                    if (autoBow || bowActive) {
                        listener?.onBowPitchChange(currentMidi(), 0.88f)
                    }
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    val pid = event.getPointerId(i)
                    val x = event.getX(i)
                    val y = event.getY(i)
                    if (pid == fingerPointerId) {
                        val oldMidi = currentMidi()
                        updateFinger(x, y)
                        if ((autoBow || bowActive) && currentMidi() != oldMidi) {
                            listener?.onBowPitchChange(currentMidi(), 0.88f)
                        }
                    } else if (pid == bowPointerId) {
                        bowYNorm = ((y - bowRect.top) / bowRect.height()).coerceIn(0f, 1f)
                    }
                }
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val pid = event.getPointerId(event.actionIndex)
                if (pid == bowPointerId) {
                    bowPointerId = -1
                    bowActive = false
                    if (!autoBow) listener?.onBowStop()
                }
                if (pid == fingerPointerId) {
                    fingerPointerId = -1
                }
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                bowPointerId = -1
                fingerPointerId = -1
                bowActive = false
                if (!autoBow) listener?.onBowStop()
                invalidate()
            }
        }
        return true
    }

    private fun updateFinger(x: Float, y: Float) {
        val relY = ((y - fbRect.top) / fbRect.height()).coerceIn(0f, 0.99f)
        selectedStringIdx = (relY * 4f).toInt().coerceIn(0, 3)
        fingerXNorm = ((x - fbRect.left) / fbRect.width()).coerceIn(0f, 1f)
        fingerSemitoneOffset = (fingerXNorm * 14f).roundToInt().coerceIn(0, 14)
    }
}
