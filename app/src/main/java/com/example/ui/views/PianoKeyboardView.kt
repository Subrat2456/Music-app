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
import com.example.model.NoteLabelMode
import com.example.model.SAMusicAssistant
import kotlin.math.max
import kotlin.math.min

/**
 * Hardware-accelerated multi-touch 88-key Piano Keyboard View.
 * Supports independent multi-finger polyphony, glissando sliding, vertical touch velocity,
 * customizable note labels (Western, Solfege, Sargam, Odia, MIDI), key width scaling,
 * scroll/lock mode, and scale/raga note highlighting.
 */
class PianoKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    interface Listener {
        fun onKeyDown(midi: Int, velocity: Float, pointerId: Int)
        fun onKeyUp(midi: Int, pointerId: Int)
    }

    var listener: Listener? = null

    var startMidi: Int = 21
        set(value) { field = value; rebuildKeys(); requestLayout(); invalidate() }
    var endMidi: Int = 108
        set(value) { field = value; rebuildKeys(); requestLayout(); invalidate() }
    var whiteKeyWidthDp: Float = 42f
        set(value) { field = value.coerceIn(26f, 74f); rebuildKeys(); requestLayout(); invalidate() }
    var labelMode: NoteLabelMode = NoteLabelMode.WESTERN
        set(value) { field = value; invalidate() }
    var accentColor: Int = 0xFFF59E0B.toInt()
        set(value) { field = value; invalidate() }
    var scrollLocked: Boolean = true
    var fitToWidth: Boolean = false
        set(value) { field = value; rebuildKeys(); requestLayout(); invalidate() }
    var highlightedNotes: Set<Int> = emptySet()
        set(value) { field = value; invalidate() }

    private data class KeyRect(val midi: Int, val isBlack: Boolean, val rect: RectF = RectF())

    private val whiteKeys = mutableListOf<KeyRect>()
    private val blackKeys = mutableListOf<KeyRect>()
    private val pointerToMidi = mutableMapOf<Int, Int>()
    private val activeMidiCounts = mutableMapOf<Int, Int>()

    private val density = resources.displayMetrics.density
    private val feltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF7F1D1D.toInt() }
    private val bedPaint = Paint().apply { color = 0xFF0E1016.toInt() }
    private val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val whiteBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = 0xFF94A3B8.toInt()
    }
    private val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val blackBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = 0xFF09090B.toInt()
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val whiteTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF334155.toInt()
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val blackTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFCBD5E1.toInt()
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    init {
        rebuildKeys()
        isClickable = true
        isFocusable = true
    }

    private fun isBlackMidi(midi: Int): Boolean {
        val m = ((midi % 12) + 12) % 12
        return m == 1 || m == 3 || m == 6 || m == 8 || m == 10
    }

    private fun rebuildKeys() {
        whiteKeys.clear()
        blackKeys.clear()
        for (m in startMidi..endMidi) {
            if (isBlackMidi(m)) blackKeys.add(KeyRect(m, true))
            else whiteKeys.add(KeyRect(m, false))
        }
    }

    private fun whiteKeyWidthPx(): Float {
        if (fitToWidth && width > 0 && whiteKeys.isNotEmpty()) {
            return width.toFloat() / whiteKeys.size.toFloat()
        }
        return whiteKeyWidthDp * density
    }

    fun getXForMidi(midi: Int): Int {
        val wk = whiteKeys.indexOfFirst { it.midi >= midi }.coerceAtLeast(0)
        return (wk * whiteKeyWidthPx()).toInt()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val minH = (160 * density).toInt()
        val desiredH = resolveSize(minH, heightMeasureSpec)
        val availW = MeasureSpec.getSize(widthMeasureSpec)
        val desiredW = if (fitToWidth && availW > 0) {
            availW
        } else {
            val totalW = (whiteKeys.size * whiteKeyWidthDp * density).toInt().coerceAtLeast(availW)
            totalW
        }
        setMeasuredDimension(desiredW, desiredH)
    }

    private fun layoutKeyRects() {
        val h = height.toFloat()
        if (h <= 0f || whiteKeys.isEmpty()) return
        val feltH = 6f * density
        val wkW = whiteKeyWidthPx()
        val bkW = wkW * 0.62f
        val bkH = (h - feltH) * 0.60f

        var wIdx = 0
        val whiteIndexByMidi = HashMap<Int, Int>(whiteKeys.size)
        for (k in whiteKeys) {
            val left = wIdx * wkW
            k.rect.set(left, feltH, left + wkW, h)
            whiteIndexByMidi[k.midi] = wIdx
            wIdx++
        }

        // Position each black key accurately between neighboring white keys
        var wCursor = 0
        var bCursor = 0
        for (m in startMidi..endMidi) {
            if (!isBlackMidi(m)) {
                wCursor++
            } else {
                val bk = blackKeys[bCursor++]
                val centerX = wCursor * wkW
                bk.rect.set(centerX - bkW / 2f, feltH, centerX + bkW / 2f, feltH + bkH)
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        layoutKeyRects()
        val w = width.toFloat()
        val h = height.toFloat()
        val feltH = 6f * density
        val radius = 5f * density

        canvas.drawRect(0f, 0f, w, h, bedPaint)
        canvas.drawRect(0f, 0f, w, feltH, feltPaint)

        val wkW = whiteKeyWidthPx()
        whiteTextPaint.textSize = (wkW * 0.27f).coerceIn(9f * density, 13f * density)
        blackTextPaint.textSize = (wkW * 0.21f).coerceIn(8f * density, 11f * density)

        // Draw White Keys
        for (k in whiteKeys) {
            val active = (activeMidiCounts[k.midi] ?: 0) > 0
            whitePaint.shader = if (active) {
                LinearGradient(0f, feltH, 0f, h, blendLight(accentColor), accentColor, Shader.TileMode.CLAMP)
            } else {
                LinearGradient(0f, feltH, 0f, h, 0xFFF8FAFC.toInt(), 0xFFCBD5E1.toInt(), Shader.TileMode.CLAMP)
            }
            canvas.drawRoundRect(k.rect, radius, radius, whitePaint)
            canvas.drawRoundRect(k.rect, radius, radius, whiteBorderPaint)

            if (highlightedNotes.contains(k.midi)) {
                highlightPaint.color = accentColor
                canvas.drawRect(k.rect.left + 2f, k.rect.bottom - 7f * density, k.rect.right - 2f, k.rect.bottom - 1f, highlightPaint)
            }

            val label = SAMusicAssistant.getNoteLabel(k.midi, labelMode)
            if (label.isNotEmpty()) {
                whiteTextPaint.color = if (active) Color.BLACK else 0xFF334155.toInt()
                canvas.drawText(label, k.rect.centerX(), k.rect.bottom - 10f * density, whiteTextPaint)
            }
        }

        // Draw Black Keys
        for (k in blackKeys) {
            val active = (activeMidiCounts[k.midi] ?: 0) > 0
            blackPaint.shader = if (active) {
                LinearGradient(0f, feltH, 0f, k.rect.bottom, accentColor, darken(accentColor), Shader.TileMode.CLAMP)
            } else {
                LinearGradient(0f, feltH, 0f, k.rect.bottom, 0xFF2B2B31.toInt(), 0xFF09090B.toInt(), Shader.TileMode.CLAMP)
            }
            canvas.drawRoundRect(k.rect, 4f * density, 4f * density, blackPaint)
            canvas.drawRoundRect(k.rect, 4f * density, 4f * density, blackBorderPaint)

            if (highlightedNotes.contains(k.midi)) {
                highlightPaint.color = accentColor
                canvas.drawRect(k.rect.left + 2f, k.rect.bottom - 5f * density, k.rect.right - 2f, k.rect.bottom - 1f, highlightPaint)
            }

            if (labelMode == NoteLabelMode.MIDI) {
                canvas.drawText(k.midi.toString(), k.rect.centerX(), k.rect.bottom - 6f * density, blackTextPaint)
            }
        }
    }

    private fun hitTestMidi(x: Float, y: Float): Int? {
        for (k in blackKeys) {
            if (k.rect.contains(x, y)) return k.midi
        }
        for (k in whiteKeys) {
            if (k.rect.contains(x, y)) return k.midi
        }
        return null
    }

    private fun pressPointer(pointerId: Int, x: Float, y: Float) {
        val midi = hitTestMidi(x, y)
        val prev = pointerToMidi[pointerId]
        if (prev == midi) return

        if (prev != null) {
            releaseMidi(prev, pointerId)
            pointerToMidi.remove(pointerId)
        }
        if (midi != null) {
            val vel = if (height > 0) (y / height.toFloat()).coerceIn(0.32f, 1.0f) else 0.85f
            pointerToMidi[pointerId] = midi
            activeMidiCounts[midi] = (activeMidiCounts[midi] ?: 0) + 1
            listener?.onKeyDown(midi, vel, pointerId)
        }
        invalidate()
    }

    private fun releasePointer(pointerId: Int) {
        val prev = pointerToMidi.remove(pointerId) ?: return
        releaseMidi(prev, pointerId)
        invalidate()
    }

    private fun releaseMidi(midi: Int, pointerId: Int) {
        val cur = (activeMidiCounts[midi] ?: 1) - 1
        if (cur <= 0) activeMidiCounts.remove(midi) else activeMidiCounts[midi] = cur
        listener?.onKeyUp(midi, pointerId)
    }

    fun releaseAllTouches() {
        val copy = pointerToMidi.toMap()
        pointerToMidi.clear()
        activeMidiCounts.clear()
        copy.forEach { (pid, midi) -> listener?.onKeyUp(midi, pid) }
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (scrollLocked) {
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = event.actionIndex
                pressPointer(event.getPointerId(idx), event.getX(idx), event.getY(idx))
            }
            MotionEvent.ACTION_MOVE -> {
                if (scrollLocked) {
                    for (i in 0 until event.pointerCount) {
                        pressPointer(event.getPointerId(i), event.getX(i), event.getY(i))
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val idx = event.actionIndex
                releasePointer(event.getPointerId(idx))
            }
            MotionEvent.ACTION_CANCEL -> {
                releaseAllTouches()
            }
        }
        return true
    }

    private fun blendLight(color: Int): Int {
        val r = min(255, Color.red(color) + 75)
        val g = min(255, Color.green(color) + 75)
        val b = min(255, Color.blue(color) + 75)
        return Color.rgb(r, g, b)
    }

    private fun darken(color: Int): Int {
        val r = max(0, (Color.red(color) * 0.55f).toInt())
        val g = max(0, (Color.green(color) * 0.55f).toInt())
        val b = max(0, (Color.blue(color) * 0.55f).toInt())
        return Color.rgb(r, g, b)
    }
}
