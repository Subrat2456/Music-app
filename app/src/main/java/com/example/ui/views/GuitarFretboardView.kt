package com.example.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/**
 * Interactive 6-string x 13-fret Guitar / Sitar / Tanpura Fretboard View.
 * Supports multi-touch plucking, vertical strumming across strings, custom tunings, and Capo.
 */
class GuitarFretboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    interface Listener {
        fun onStringPlucked(stringIndex: Int, midi: Int, velocity: Float)
    }

    var listener: Listener? = null
    var openStringMidis: IntArray = intArrayOf(64, 59, 55, 50, 45, 40)
        set(value) { field = value; invalidate() }
    var capo: Int = 0
        set(value) { field = value.coerceIn(0, 11); invalidate() }
    var accentColor: Int = 0xFFF59E0B.toInt()
        set(value) { field = value; invalidate() }

    private val density = resources.displayMetrics.density
    private val fretCount = 13 // 0 (Open) .. 12
    private val lastCellPerPointer = mutableMapOf<Int, Pair<Int, Int>>()
    private val flashCells = mutableMapOf<Pair<Int, Int>, Long>()

    private val bgPaint = Paint()
    private val openColPaint = Paint().apply { color = 0x44000000 }
    private val nutPaint = Paint().apply { color = 0xFFF5F5F4.toInt(); strokeWidth = 3.5f * density }
    private val fretPaint = Paint().apply { color = 0xFF78716C.toInt(); strokeWidth = 1.8f * density }
    private val stringPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val inlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44FDE68A }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x99FFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        textSize = 10f * density
        isFakeBoldText = true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        bgPaint.shader = LinearGradient(0f, 0f, 0f, h, 0xFF2D180C.toInt(), 0xFF1A0D06.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        val colW = w / fretCount
        val rowH = h / 6f

        canvas.drawRect(0f, 0f, colW, h, openColPaint)

        // Fretboard position dots (frets 3, 5, 7, 9, 12)
        val dotFrets = intArrayOf(3, 5, 7, 9, 12)
        for (f in dotFrets) {
            val cx = (f + 0.5f) * colW
            if (f == 12) {
                canvas.drawCircle(cx, h * 0.33f, 5f * density, inlayPaint)
                canvas.drawCircle(cx, h * 0.67f, 5f * density, inlayPaint)
            } else {
                canvas.drawCircle(cx, h * 0.5f, 5f * density, inlayPaint)
            }
        }

        // Draw frets
        for (f in 1 until fretCount) {
            val fx = f * colW
            canvas.drawLine(fx, 0f, fx, h, if (f == 1) nutPaint else fretPaint)
        }

        // Active flashes
        val now = System.currentTimeMillis()
        var needsAnim = false
        val iter = flashCells.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            val age = now - entry.value
            if (age > 220L) {
                iter.remove()
            } else {
                needsAnim = true
                val alpha = ((1f - age / 220f) * 145).toInt().coerceIn(0, 255)
                flashPaint.color = (accentColor and 0x00FFFFFF) or (alpha shl 24)
                val (sIdx, fIdx) = entry.key
                canvas.drawRect(fIdx * colW, sIdx * rowH, (fIdx + 1) * colW, (sIdx + 1) * rowH, flashPaint)
            }
        }

        // Draw 6 strings + fret numbers
        for (s in 0 until 6) {
            val sy = (s + 0.5f) * rowH
            stringPaint.strokeWidth = (1.2f + s * 0.5f) * density
            stringPaint.color = 0xFFE7E5E4.toInt()
            canvas.drawLine(0f, sy, w, sy, stringPaint)

            if (s == 0) {
                for (f in 0 until fretCount) {
                    val label = if (f == 0) "OPEN" else f.toString()
                    canvas.drawText(label, (f + 0.5f) * colW, 13f * density, textPaint)
                }
            }
        }

        if (needsAnim) postInvalidateDelayed(25)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = event.actionIndex
                triggerAt(event.getPointerId(idx), event.getX(idx), event.getY(idx))
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    triggerAt(event.getPointerId(i), event.getX(i), event.getY(i))
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                lastCellPerPointer.remove(event.getPointerId(event.actionIndex))
            }
            MotionEvent.ACTION_CANCEL -> {
                lastCellPerPointer.clear()
            }
        }
        return true
    }

    private fun triggerAt(pid: Int, x: Float, y: Float) {
        if (width <= 0 || height <= 0) return
        val f = ((x / width) * fretCount).toInt().coerceIn(0, fretCount - 1)
        val s = ((y / height) * 6).toInt().coerceIn(0, 5)
        val cell = s to f
        if (lastCellPerPointer[pid] == cell) return
        lastCellPerPointer[pid] = cell
        flashCells[cell] = System.currentTimeMillis()
        val midi = openStringMidis[s] + f + capo
        listener?.onStringPlucked(s, midi, 0.88f)
        invalidate()
    }
}
