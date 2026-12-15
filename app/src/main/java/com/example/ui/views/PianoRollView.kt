package com.example.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.example.model.MidiNoteEvent

/**
 * Custom Canvas Piano Roll View displaying recorded MIDI note events on a studio time/pitch grid.
 */
class PianoRollView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var midiEvents: List<MidiNoteEvent> = emptyList()
        set(value) { field = value; invalidate() }
    var accentColor: Int = 0xFFF59E0B.toInt()
        set(value) { field = value; invalidate() }

    private val density = resources.displayMetrics.density
    private val bgPaint = Paint().apply { color = 0xFF090B10.toInt() }
    private val gridPaint = Paint().apply { color = 0xFF1E293B.toInt(); strokeWidth = 1f * density }
    private val notePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF64748B.toInt()
        textAlign = Paint.Align.CENTER
        textSize = 12f * density
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        canvas.drawRect(0f, 0f, w, h, bgPaint)

        val stepX = 36f * density
        var x = 0f
        while (x < w) {
            canvas.drawLine(x, 0f, x, h, gridPaint)
            x += stepX
        }
        val stepY = 16f * density
        var y = 0f
        while (y < h) {
            canvas.drawLine(0f, y, w, y, gridPaint)
            y += stepY
        }

        val noteOns = midiEvents.filter { it.isNoteOn }
        if (noteOns.isEmpty()) {
            canvas.drawText("Press ● REC and play notes to populate Piano Roll", w / 2f, h / 2f, hintPaint)
            return
        }

        val maxTime = (noteOns.maxOfOrNull { it.timeMs } ?: 4000L).coerceAtLeast(3000L).toFloat()
        notePaint.color = accentColor
        for (ev in noteOns) {
            val nx = ((ev.timeMs / maxTime) * (w - 36f * density)).coerceIn(4f, w - 30f * density)
            val ny = h - (((ev.midi - 36).coerceIn(0, 60) / 60f) * (h - 16f * density)) - 10f * density
            canvas.drawRoundRect(nx, ny, nx + 26f * density, ny + 8f * density, 3f * density, 3f * density, notePaint)
        }
    }
}
