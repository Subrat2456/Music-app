package com.example.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View

/**
 * Live 60fps Oscilloscope Waveform + 32-Band Frequency Spectrum Analyzer View.
 */
class SpectrumVisualizerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var waveform: FloatArray = FloatArray(128)
    var spectrum: FloatArray = FloatArray(32)
    var accentColor: Int = 0xFFF59E0B.toInt()

    private val bgPaint = Paint().apply { color = 0xFF07090D.toInt() }
    private val gridPaint = Paint().apply { color = 0xFF1A2233.toInt(); strokeWidth = 1.5f }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f
        color = 0xFF38BDF8.toInt()
    }
    private val wavePath = Path()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        canvas.drawRect(0f, 0f, w, h, bgPaint)
        canvas.drawLine(0f, h * 0.5f, w, h * 0.5f, gridPaint)

        // Spectrum Bars
        val bins = spectrum
        if (bins.isNotEmpty()) {
            val bw = w / bins.size
            for (i in bins.indices) {
                val bh = (bins[i].coerceIn(0f, 1f) * h * 0.92f)
                val hue = (35f + i * 3.5f) % 360f
                barPaint.color = Color.HSVToColor(195, floatArrayOf(hue, 0.88f, 0.92f))
                canvas.drawRect(i * bw + 2f, h - bh, (i + 1) * bw - 2f, h, barPaint)
            }
        }

        // Oscilloscope Wave Overlay
        val wf = waveform
        if (wf.isNotEmpty()) {
            wavePath.reset()
            val stepX = w / (wf.size - 1).coerceAtLeast(1)
            for (i in wf.indices) {
                val x = i * stepX
                val y = h * 0.5f - wf[i].coerceIn(-1f, 1f) * (h * 0.42f)
                if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }
            wavePaint.color = accentColor
            canvas.drawPath(wavePath, wavePaint)
        }
    }
}
