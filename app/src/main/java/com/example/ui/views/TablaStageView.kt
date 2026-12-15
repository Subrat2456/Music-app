package com.example.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
import kotlin.math.min

/**
 * Interactive Dual-Head Tabla / Odissi Mardala Stage View.
 * Left Drum (Bayan): GE, GHE, KA, KE. Right Drum (Dayan): NA, TIN, TUN, TE.
 * Multi-touch simultaneous strokes supported with dynamic hit ripples.
 */
class TablaStageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    interface Listener {
        fun onBolHit(bolName: String, midi: Int, velocity: Float)
    }

    var listener: Listener? = null
    var accentColor: Int = 0xFFF59E0B.toInt()
        set(value) { field = value; invalidate() }

    private data class Zone(val label: String, val midi: Int, var cx: Float = 0f, var cy: Float = 0f, var r: Float = 0f, var hitTime: Long = 0L)

    private val bayanZones = listOf(
        Zone("GE", 36), Zone("GHE", 38), Zone("KA", 41), Zone("KE", 43)
    )
    private val dayanZones = listOf(
        Zone("NA", 60), Zone("TIN", 62), Zone("TUN", 64), Zone("TE", 65)
    )

    private val density = resources.displayMetrics.density
    private val headPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f * density
    }
    private val zonePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val zoneStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        color = 0x66FFFFFF
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFBBF24.toInt()
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        textSize = 13f * density
    }
    private val bolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        textSize = 13f * density
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        canvas.drawColor(0xFF0E0D0C.toInt())

        val isLandscape = w >= h
        val bayanCx: Float; val bayanCy: Float; val dayanCx: Float; val dayanCy: Float
        val maxR: Float
        if (isLandscape) {
            maxR = min(w * 0.22f, h * 0.43f)
            bayanCx = w * 0.28f; bayanCy = h * 0.52f
            dayanCx = w * 0.72f; dayanCy = h * 0.52f
        } else {
            maxR = min(w * 0.36f, h * 0.21f)
            bayanCx = w * 0.5f; bayanCy = h * 0.27f
            dayanCx = w * 0.5f; dayanCy = h * 0.74f
        }

        val bayanR = maxR
        val dayanR = maxR * 0.90f
        val now = System.currentTimeMillis()
        var needsAnim = false

        needsAnim = drawDrum(canvas, "BAYAN (Left)", bayanCx, bayanCy, bayanR, 0xFFCA8A04.toInt(), bayanZones, now) || needsAnim
        needsAnim = drawDrum(canvas, "DAYAN (Right)", dayanCx, dayanCy, dayanR, 0xFF92400E.toInt(), dayanZones, now) || needsAnim

        if (needsAnim) postInvalidateDelayed(25)
    }

    private fun drawDrum(
        canvas: Canvas,
        title: String,
        cx: Float,
        cy: Float,
        r: Float,
        rimColor: Int,
        zones: List<Zone>,
        now: Long
    ): Boolean {
        var anim = false
        headPaint.shader = RadialGradient(
            cx, cy, r,
            intArrayOf(0xFF18181B.toInt(), 0xFF18181B.toInt(), 0xFFF5F5F4.toInt(), 0xFFD6D3D1.toInt(), 0xFF78350F.toInt()),
            floatArrayOf(0f, 0.32f, 0.35f, 0.80f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r, headPaint)
        rimPaint.color = rimColor
        canvas.drawCircle(cx, cy, r, rimPaint)

        canvas.drawText(title, cx, cy - r - 8f * density, titlePaint)

        val zOffset = r * 0.42f
        val zr = r * 0.30f
        val offsets = arrayOf(
            -zOffset to -zOffset * 0.75f,
            zOffset to -zOffset * 0.75f,
            -zOffset to zOffset * 0.75f,
            zOffset to zOffset * 0.75f
        )

        zones.forEachIndexed { idx, z ->
            z.cx = cx + offsets[idx].first
            z.cy = cy + offsets[idx].second
            z.r = zr
            val age = now - z.hitTime
            val active = age in 0..160L
            if (active) anim = true

            zonePaint.color = if (active) accentColor else 0x88090B10.toInt()
            canvas.drawCircle(z.cx, z.cy, z.r, zonePaint)
            canvas.drawCircle(z.cx, z.cy, z.r, zoneStroke)

            bolPaint.color = if (active) Color.BLACK else Color.WHITE
            canvas.drawText(z.label, z.cx, z.cy + 4.5f * density, bolPaint)
        }
        return anim
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
            val idx = event.actionIndex
            val x = event.getX(idx)
            val y = event.getY(idx)
            val all = bayanZones + dayanZones
            val hit = all.minByOrNull { hypot(x - it.cx, y - it.cy) }
            if (hit != null && hypot(x - hit.cx, y - hit.cy) <= hit.r * 1.45f) {
                hit.hitTime = System.currentTimeMillis()
                listener?.onBolHit(hit.label, hit.midi, 0.94f)
                invalidate()
            }
        }
        return true
    }
}
