package com.example.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import com.example.R
import com.example.StudioViewModel
import com.example.audio.SASequencer
import com.example.model.DockTab
import com.example.ui.views.SpectrumVisualizerView

/**
 * Renders the 5 collapsible bottom dock modules:
 * Beat Sequencer, Mixing Console, Chord Pads, Oscilloscope & Spectrum, and Recordings.
 */
class BottomDockRenderer(
    private val context: Context,
    private val vm: StudioViewModel,
    private val onToast: (String) -> Unit
) {

    private val dp get() = context.resources.displayMetrics.density
    private fun Int.dp(): Int = (this * dp).toInt()

    var activeSpectrumView: SpectrumVisualizerView? = null
        private set
    private val stepCellMap = mutableListOf<Pair<Int, View>>()

    fun render(tab: DockTab, container: ViewGroup) {
        container.removeAllViews()
        activeSpectrumView = null
        stepCellMap.clear()

        when (tab) {
            DockTab.SEQUENCER -> renderSequencer(container)
            DockTab.MIXER -> renderMixer(container)
            DockTab.CHORDS -> renderChordPads(container)
            DockTab.VISUALIZER -> renderVisualizer(container)
            DockTab.RECORDINGS -> renderRecordings(container)
        }
    }

    fun highlightSequencerStep(activeStep: Int) {
        for ((stepIdx, cell) in stepCellMap) {
            cell.alpha = if (stepIdx == activeStep) 1.0f else 0.85f
            cell.scaleY = if (stepIdx == activeStep) 1.18f else 1.0f
        }
    }

    private fun renderSequencer(container: ViewGroup) {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        val ctrlRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 32.dp()).apply { bottomMargin = 4.dp() }
        }

        val stepChoices = listOf(8, 16, 32)
        val spSteps = compactSpinner(stepChoices.map { "$it Steps" }, stepChoices.indexOf(vm.sequencer.stepCount).coerceAtLeast(0)) { pos ->
            if (stepChoices[pos] != vm.sequencer.stepCount) {
                vm.sequencer.setStepCount(stepChoices[pos])
                renderSequencer(container)
            }
        }
        ctrlRow.addView(spSteps.apply { layoutParams = LinearLayout.LayoutParams(94.dp(), 30.dp()) })

        val taalItems = listOf("-- Taal Preset --") + SASequencer.taalPresetNames
        val spTaal = compactSpinner(taalItems, 0) { pos ->
            if (pos > 0) {
                vm.sequencer.loadTaalPreset(taalItems[pos])
                renderSequencer(container)
                onToast("Loaded ${taalItems[pos]}")
            }
        }
        ctrlRow.addView(spTaal.apply { layoutParams = LinearLayout.LayoutParams(150.dp(), 30.dp()).apply { marginStart = 6.dp() } })

        ctrlRow.addView(smallBtn("Clear") {
            vm.sequencer.clearAll()
            renderSequencer(container)
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = 6.dp() })

        ctrlRow.addView(smallBtn("Random") {
            vm.sequencer.randomize()
            renderSequencer(container)
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = 4.dp() })

        root.addView(ctrlRow)

        val hscroll = HorizontalScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            isFillViewport = true
        }
        val grid = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        hscroll.addView(grid)

        vm.sequencer.tracks.forEachIndexed { rIdx, tr ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 24.dp()).apply { bottomMargin = 3.dp() }
            }
            val lbl = TextView(context).apply {
                text = tr.name
                setTextColor(vm.currentTheme.textSecondary)
                textSize = 10.5f
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(78.dp(), ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            row.addView(lbl)

            for (sIdx in 0 until vm.sequencer.stepCount) {
                val on = sIdx < tr.steps.size && tr.steps[sIdx] == 1
                val cell = View(context).apply {
                    setBackgroundColor(if (on) vm.currentTheme.accent else vm.currentTheme.bgInput)
                    layoutParams = LinearLayout.LayoutParams(24.dp(), 20.dp(), 1f).apply {
                        marginStart = if (sIdx % 4 == 0) 4.dp() else 2.dp()
                    }
                    setOnClickListener {
                        vm.sequencer.toggleStep(rIdx, sIdx)
                        val nowOn = tr.steps[sIdx] == 1
                        setBackgroundColor(if (nowOn) vm.currentTheme.accent else vm.currentTheme.bgInput)
                    }
                }
                stepCellMap.add(sIdx to cell)
                row.addView(cell)
            }
            grid.addView(row)
        }

        root.addView(hscroll)
        container.addView(root)
    }

    private fun renderMixer(container: ViewGroup) {
        val scroll = ScrollView(context).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(col)

        val channels = listOf(
            Triple("Main Master Volume", (vm.audio.masterVol * 100).toInt()) { v: Int -> vm.audio.masterVol = v / 100f },
            Triple("Reverb Send Mix", (vm.audio.reverbMix * 100).toInt()) { v: Int -> vm.audio.reverbMix = v / 100f },
            Triple("Stereo Delay Send", (vm.audio.delayMix * 100).toInt()) { v: Int -> vm.audio.delayMix = v / 100f },
            Triple("Warmth / Drive Saturation", (vm.audio.driveAmount * 100).toInt()) { v: Int -> vm.audio.driveAmount = v / 100f }
        )

        channels.forEach { (name, initial, onVal) ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 32.dp()).apply { bottomMargin = 4.dp() }
            }
            val tvName = TextView(context).apply {
                text = name
                setTextColor(vm.currentTheme.textPrimary)
                textSize = 11.5f
                layoutParams = LinearLayout.LayoutParams(150.dp(), ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val tvPct = TextView(context).apply {
                text = "$initial%"
                setTextColor(vm.currentTheme.accent)
                typeface = Typeface.MONOSPACE
                textSize = 11f
                gravity = Gravity.END
                layoutParams = LinearLayout.LayoutParams(42.dp(), ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val seek = SeekBar(context).apply {
                max = 100
                progress = initial.coerceIn(0, 100)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (fromUser) {
                            onVal(progress)
                            tvPct.text = "$progress%"
                        }
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            }
            row.addView(tvName)
            row.addView(seek)
            row.addView(tvPct)
            col.addView(row)
        }
        container.addView(scroll)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun renderChordPads(container: ViewGroup) {
        val chords = listOf(
            "C Maj" to intArrayOf(60, 64, 67),
            "D Min" to intArrayOf(62, 65, 69),
            "E Min" to intArrayOf(64, 67, 71),
            "F Maj" to intArrayOf(65, 69, 72),
            "G Maj" to intArrayOf(67, 71, 74),
            "A Min" to intArrayOf(69, 72, 76),
            "B Dim" to intArrayOf(71, 74, 77),
            "C Maj7" to intArrayOf(60, 64, 67, 71)
        )

        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val row1 = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply { bottomMargin = 6.dp() }
        }
        val row2 = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        chords.forEachIndexed { idx, (name, notes) ->
            val pad = Button(context).apply {
                text = name
                isAllCaps = false
                setBackgroundResource(R.drawable.bg_studio_button)
                setTextColor(vm.currentTheme.textPrimary)
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                    marginEnd = if (idx % 4 != 3) 6.dp() else 0
                }
                setOnTouchListener { v, ev ->
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            v.setBackgroundResource(R.drawable.bg_studio_button_accent)
                            (v as Button).setTextColor(Color.BLACK)
                            notes.forEach { vm.triggerNoteOn(it, 0.78f, "cpad_${idx}_$it") }
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            v.setBackgroundResource(R.drawable.bg_studio_button)
                            (v as Button).setTextColor(vm.currentTheme.textPrimary)
                            notes.forEach { vm.triggerNoteOff("cpad_${idx}_$it") }
                            true
                        }
                        else -> false
                    }
                }
            }
            if (idx < 4) row1.addView(pad) else row2.addView(pad)
        }
        col.addView(row1)
        col.addView(row2)
        container.addView(col)
    }

    private fun renderVisualizer(container: ViewGroup) {
        val viz = SpectrumVisualizerView(context).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            accentColor = vm.currentTheme.accent
        }
        activeSpectrumView = viz
        container.addView(viz)
    }

    private fun renderRecordings(container: ViewGroup) {
        val scroll = ScrollView(context).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)

        if (vm.recordings.isEmpty()) {
            list.addView(TextView(context).apply {
                text = "No recordings captured yet. Tap ● REC in the top toolbar to record stereo WAV + MIDI."
                setTextColor(vm.currentTheme.textSecondary)
                textSize = 12f
                setPadding(6.dp(), 12.dp(), 6.dp(), 12.dp())
            })
        } else {
            vm.recordings.forEach { rec ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setBackgroundResource(R.drawable.bg_studio_card)
                    setPadding(8.dp(), 6.dp(), 8.dp(), 6.dp())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 5.dp() }
                }
                row.addView(TextView(context).apply {
                    text = "${rec.name}  •  ${rec.date} (${rec.midiEvents.size} MIDI)"
                    setTextColor(vm.currentTheme.textPrimary)
                    textSize = 11.5f
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                row.addView(smallBtn("▶ Play") {
                    vm.playRecording(rec)
                    onToast("Playing ${rec.name}")
                })
                row.addView(smallBtn("Delete") {
                    vm.deleteRecording(rec)
                    renderRecordings(container)
                }.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = 4.dp() })
                list.addView(row)
            }
        }
        container.addView(scroll)
    }

    private fun smallBtn(text: String, onClick: () -> Unit) = Button(context).apply {
        this.text = text
        isAllCaps = false
        setBackgroundResource(R.drawable.bg_studio_button)
        setTextColor(vm.currentTheme.textPrimary)
        textSize = 10.5f
        setPadding(8.dp(), 2.dp(), 8.dp(), 2.dp())
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, 30.dp())
        setOnClickListener { onClick() }
    }

    private fun compactSpinner(items: List<String>, selected: Int, onPick: (Int) -> Unit) = Spinner(context).apply {
        setBackgroundResource(R.drawable.bg_studio_input)
        adapter = object : ArrayAdapter<String>(context, android.R.layout.simple_spinner_item, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                return (super.getView(position, convertView, parent) as TextView).apply {
                    setTextColor(vm.currentTheme.textPrimary)
                    textSize = 11f
                }
            }
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                return (super.getDropDownView(position, convertView, parent) as TextView).apply {
                    setBackgroundColor(vm.currentTheme.bgPanelAlt)
                    setTextColor(vm.currentTheme.textPrimary)
                    setPadding(20, 16, 20, 16)
                }
            }
        }
        setSelection(selected.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
        onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = onPick(position)
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }
}
