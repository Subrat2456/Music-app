package com.example.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.StudioViewModel
import com.example.model.InstrumentDef
import com.example.model.InstrumentEngine
import com.example.model.InstrumentParams
import com.example.model.NoteLabelMode
import com.example.model.PianoRange
import com.example.ui.views.FluteSurfaceView
import com.example.ui.views.GuitarFretboardView
import com.example.ui.views.PianoKeyboardView
import com.example.ui.views.TablaStageView
import com.example.ui.views.ViolinSurfaceView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Inflates and binds the 6 dedicated XML playable instrument screens:
 * Piano (88-key), Harmonium, Violin, Guitar/Sitar, Bansuri/Flute, and Tabla/Mardala.
 */
class InstrumentScreenRenderer(
    private val context: Context,
    private val vm: StudioViewModel,
    private val onRefreshDock: () -> Unit,
    private val onToast: (String) -> Unit
) {

    fun renderPiano(container: ViewGroup) {
        val view = LayoutInflater.from(context).inflate(R.layout.screen_piano, container, false)
        container.removeAllViews()
        container.addView(view)

        val hscroll = view.findViewById<HorizontalScrollView>(R.id.piano_hscroll)
        val piano = view.findViewById<PianoKeyboardView>(R.id.piano_keyboard_view)
        val spRange = view.findViewById<Spinner>(R.id.spinner_piano_range)
        val spLabels = view.findViewById<Spinner>(R.id.spinner_piano_labels)
        val seekW = view.findViewById<SeekBar>(R.id.seek_key_width)
        val btnLock = view.findViewById<Button>(R.id.btn_piano_lock)
        val btnDual = view.findViewById<Button>(R.id.btn_piano_dual)
        val btnCenter = view.findViewById<Button>(R.id.btn_piano_center)

        fun applyPianoConfig() {
            piano.startMidi = vm.pianoRange.startMidi
            piano.endMidi = vm.pianoRange.endMidi
            piano.labelMode = vm.labelMode
            piano.whiteKeyWidthDp = vm.pianoKeyWidthDp
            piano.scrollLocked = vm.pianoScrollLocked
            piano.accentColor = vm.currentTheme.accent
            piano.highlightedNotes = vm.highlightedNotes
        }
        applyPianoConfig()

        piano.listener = object : PianoKeyboardView.Listener {
            override fun onKeyDown(midi: Int, velocity: Float, pointerId: Int) {
                vm.triggerNoteOn(midi, velocity, "p_${pointerId}_$midi")
            }
            override fun onKeyUp(midi: Int, pointerId: Int) {
                vm.triggerNoteOff("p_${pointerId}_$midi")
            }
        }

        fun centerOnC4() {
            hscroll.post {
                val targetX = (piano.getXForMidi(60) - (hscroll.width * 0.35f).toInt()).coerceAtLeast(0)
                hscroll.smoothScrollTo(targetX, 0)
            }
        }
        centerOnC4()

        spRange.adapter = styledSpinnerAdapter(PianoRange.entries.map { it.displayName })
        spRange.setSelection(PianoRange.entries.indexOf(vm.pianoRange))
        spRange.onItemSelectedListener = simpleItemSelected { pos ->
            val next = PianoRange.entries[pos]
            if (next != vm.pianoRange) {
                vm.pianoRange = next
                applyPianoConfig()
                centerOnC4()
            }
        }

        spLabels.adapter = styledSpinnerAdapter(NoteLabelMode.entries.map { it.displayName })
        spLabels.setSelection(NoteLabelMode.entries.indexOf(vm.labelMode))
        spLabels.onItemSelectedListener = simpleItemSelected { pos ->
            vm.labelMode = NoteLabelMode.entries[pos]
            applyPianoConfig()
        }

        seekW.progress = (vm.pianoKeyWidthDp - 26f).toInt().coerceIn(0, 42)
        seekW.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    vm.pianoKeyWidthDp = 26f + progress
                    piano.whiteKeyWidthDp = vm.pianoKeyWidthDp
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        fun updateLockUi() {
            btnLock.text = if (vm.pianoScrollLocked) "🔒 Play" else "🔓 Scroll"
            btnLock.setBackgroundResource(if (vm.pianoScrollLocked) R.drawable.bg_studio_button_accent else R.drawable.bg_studio_button)
            btnLock.setTextColor(if (vm.pianoScrollLocked) 0xFF090B10.toInt() else vm.currentTheme.textPrimary)
        }
        updateLockUi()
        btnLock.setOnClickListener {
            vm.pianoScrollLocked = !vm.pianoScrollLocked
            piano.scrollLocked = vm.pianoScrollLocked
            updateLockUi()
            onToast(if (vm.pianoScrollLocked) "Multi-touch Play & Glissando locked" else "Drag horizontally to scroll octaves")
        }

        fun updateDualUi() {
            btnDual.text = "Layer: ${vm.secondaryInstrument.name}"
            btnDual.setBackgroundResource(if (vm.dualLayerEnabled) R.drawable.bg_studio_button_accent else R.drawable.bg_studio_button)
            btnDual.setTextColor(if (vm.dualLayerEnabled) 0xFF090B10.toInt() else vm.currentTheme.textPrimary)
        }
        updateDualUi()
        btnDual.setOnClickListener {
            vm.dualLayerEnabled = !vm.dualLayerEnabled
            updateDualUi()
        }

        btnCenter.setOnClickListener { centerOnC4() }
    }

    fun renderHarmonium(container: ViewGroup) {
        val view = LayoutInflater.from(context).inflate(R.layout.screen_harmonium, container, false)
        container.removeAllViews()
        container.addView(view)

        var bellowsPressure = 0.85f
        var autoBellows = true
        var coupler = true
        var bassOn = true
        var maleOn = true
        var femaleOn = false
        var droneSa = false
        var dronePa = false

        val btnBass = view.findViewById<Button>(R.id.btn_stop_bass)
        val btnMale = view.findViewById<Button>(R.id.btn_stop_male)
        val btnFemale = view.findViewById<Button>(R.id.btn_stop_female)
        val btnSa = view.findViewById<Button>(R.id.btn_stop_drone_sa)
        val btnPa = view.findViewById<Button>(R.id.btn_stop_drone_pa)
        val btnPump = view.findViewById<Button>(R.id.btn_bellows_pump)
        val btnAuto = view.findViewById<Button>(R.id.btn_auto_bellows)
        val btnCoupler = view.findViewById<Button>(R.id.btn_harm_coupler)
        val spScale = view.findViewById<Spinner>(R.id.spinner_harm_scale)
        val keyboard = view.findViewById<PianoKeyboardView>(R.id.harm_keyboard_view)

        fun styleToggle(btn: Button, on: Boolean) {
            btn.setBackgroundResource(if (on) R.drawable.bg_studio_button_accent else R.drawable.bg_studio_button)
            btn.setTextColor(if (on) 0xFF090B10.toInt() else 0xFFFDE68A.toInt())
        }

        btnBass.setOnClickListener { bassOn = !bassOn; styleToggle(btnBass, bassOn) }
        btnMale.setOnClickListener { maleOn = !maleOn; styleToggle(btnMale, maleOn) }
        btnFemale.setOnClickListener { femaleOn = !femaleOn; styleToggle(btnFemale, femaleOn) }

        val tanpura = vm.registry.getById("tanpura")
        btnSa.setOnClickListener {
            droneSa = !droneSa
            styleToggle(btnSa, droneSa)
            if (droneSa) vm.audio.noteOn(48, 0.45f, tanpura, "harm_drone_sa")
            else vm.audio.noteOff("harm_drone_sa", true)
        }
        btnPa.setOnClickListener {
            dronePa = !dronePa
            styleToggle(btnPa, dronePa)
            if (dronePa) vm.audio.noteOn(55, 0.42f, tanpura, "harm_drone_pa")
            else vm.audio.noteOff("harm_drone_pa", true)
        }

        btnPump.setOnClickListener {
            bellowsPressure = (bellowsPressure + 0.25f).coerceAtMost(1.0f)
            btnPump.text = "AIR: ${(bellowsPressure * 100).toInt()}% (Tap Pump)"
        }
        btnAuto.setOnClickListener {
            autoBellows = !autoBellows
            btnAuto.text = "Auto Air: ${if (autoBellows) "ON" else "OFF"}"
            styleToggle(btnAuto, autoBellows)
        }
        btnCoupler.setOnClickListener {
            coupler = !coupler
            btnCoupler.text = "Coupler: ${if (coupler) "ON" else "OFF"}"
            styleToggle(btnCoupler, coupler)
        }

        val scaleNames = listOf(
            "C (Safed 1)", "C# (Kali 1)", "D (Safed 2)", "D# (Kali 2)", "E (Safed 3)",
            "F (Safed 4)", "F# (Kali 3)", "G (Safed 5)", "G# (Kali 4)", "A (Safed 6)", "A# (Kali 5)"
        )
        spScale.adapter = styledSpinnerAdapter(scaleNames)
        spScale.setSelection(vm.audio.transpose.coerceIn(0, 10))
        spScale.onItemSelectedListener = simpleItemSelected { pos ->
            vm.audio.transpose = pos
        }

        val harmInst = vm.registry.getById("harmonium")
        keyboard.startMidi = 48
        keyboard.endMidi = 84
        keyboard.whiteKeyWidthDp = 42f
        keyboard.labelMode = NoteLabelMode.SARGAM
        keyboard.scrollLocked = true
        keyboard.accentColor = 0xFFEAB308.toInt()
        keyboard.listener = object : PianoKeyboardView.Listener {
            override fun onKeyDown(midi: Int, velocity: Float, pointerId: Int) {
                val air = if (autoBellows) 0.9f else bellowsPressure
                val v = (velocity * air).coerceIn(0.15f, 1f)
                if (maleOn || !bassOn) vm.audio.noteOn(midi, v, harmInst, "h_${pointerId}_$midi")
                if (bassOn) vm.audio.noteOn(midi - 12, v * 0.65f, harmInst, "hb_${pointerId}_$midi")
                if (femaleOn || coupler) vm.audio.noteOn(midi + 12, v * 0.65f, harmInst, "hc_${pointerId}_$midi")
                if (!autoBellows) {
                    bellowsPressure = (bellowsPressure - 0.08f).coerceAtLeast(0.2f)
                    btnPump.text = "AIR: ${(bellowsPressure * 100).toInt()}% (Tap Pump)"
                }
            }
            override fun onKeyUp(midi: Int, pointerId: Int) {
                vm.audio.noteOff("h_${pointerId}_$midi")
                vm.audio.noteOff("hb_${pointerId}_$midi")
                vm.audio.noteOff("hc_${pointerId}_$midi")
            }
        }
    }

    fun renderViolin(container: ViewGroup) {
        val view = LayoutInflater.from(context).inflate(R.layout.screen_violin, container, false)
        container.removeAllViews()
        container.addView(view)

        val surface = view.findViewById<ViolinSurfaceView>(R.id.violin_surface_view)
        val btnAuto = view.findViewById<Button>(R.id.btn_violin_autobow)
        val btnPizz = view.findViewById<Button>(R.id.btn_violin_pizz)

        surface.accentColor = vm.currentTheme.accent
        val bowInst = if (vm.currentInstrument.engine == InstrumentEngine.BOWED) vm.currentInstrument else vm.registry.getById("violin")

        surface.listener = object : ViolinSurfaceView.Listener {
            override fun onBowStart(midi: Int, velocity: Float) {
                vm.audio.noteOn(midi, velocity, bowInst, "violin_bow")
            }
            override fun onBowPitchChange(midi: Int, velocity: Float) {
                vm.audio.noteOn(midi, velocity, bowInst, "violin_bow")
            }
            override fun onBowStop() {
                vm.audio.noteOff("violin_bow")
            }
        }

        btnAuto.setOnClickListener {
            surface.autoBow = !surface.autoBow
            btnAuto.text = "Auto Bow: ${if (surface.autoBow) "ON" else "OFF"}"
            btnAuto.setBackgroundResource(if (surface.autoBow) R.drawable.bg_studio_button_accent else R.drawable.bg_studio_button)
            btnAuto.setTextColor(if (surface.autoBow) 0xFF090B10.toInt() else vm.currentTheme.textPrimary)
            if (!surface.autoBow) vm.audio.noteOff("violin_bow")
        }

        val pizzInst = InstrumentDef(
            "pizz", "Pizzicato", "Strings", InstrumentEngine.PLUCK,
            InstrumentParams(wave = "triangle", attack = 0.005f, decay = 0.45f, sustain = 0.05f, release = 0.2f, cutoff = 4200f)
        )
        btnPizz.setOnClickListener {
            vm.audio.noteOn(surface.currentMidi(), 0.9f, pizzInst, "violin_pizz")
        }
    }

    fun renderGuitar(container: ViewGroup) {
        val view = LayoutInflater.from(context).inflate(R.layout.screen_guitar, container, false)
        container.removeAllViews()
        container.addView(view)

        val tunings = linkedMapOf(
            "Standard Guitar (E A D G B E)" to intArrayOf(64, 59, 55, 50, 45, 40),
            "Drop D (D A D G B E)" to intArrayOf(64, 59, 55, 50, 45, 38),
            "Sitar Kharaj Pancham" to intArrayOf(72, 67, 60, 55, 48, 43),
            "Tanpura Pa-Sa-Sa-Sa" to intArrayOf(67, 60, 60, 48, 48, 36)
        )

        val fretboard = view.findViewById<GuitarFretboardView>(R.id.guitar_fretboard_view)
        val spTuning = view.findViewById<Spinner>(R.id.spinner_guitar_tuning)
        val btnMinus = view.findViewById<Button>(R.id.btn_capo_minus)
        val btnPlus = view.findViewById<Button>(R.id.btn_capo_plus)
        val tvCapo = view.findViewById<TextView>(R.id.tv_capo_val)
        val btnStrum = view.findViewById<Button>(R.id.btn_guitar_strum)

        fretboard.accentColor = vm.currentTheme.accent
        val strInst = if (vm.currentInstrument.engine == InstrumentEngine.PLUCK || vm.currentInstrument.engine == InstrumentEngine.SITAR) {
            vm.currentInstrument
        } else {
            vm.registry.getById("acoustic_guitar")
        }

        fretboard.listener = object : GuitarFretboardView.Listener {
            override fun onStringPlucked(stringIndex: Int, midi: Int, velocity: Float) {
                vm.audio.noteOn(midi, velocity, strInst, "gtr_str_$stringIndex")
            }
        }

        val names = tunings.keys.toList()
        spTuning.adapter = styledSpinnerAdapter(names)
        spTuning.onItemSelectedListener = simpleItemSelected { pos ->
            fretboard.openStringMidis = tunings[names[pos]] ?: intArrayOf(64, 59, 55, 50, 45, 40)
        }

        btnMinus.setOnClickListener {
            fretboard.capo = (fretboard.capo - 1).coerceAtLeast(0)
            tvCapo.text = fretboard.capo.toString()
        }
        btnPlus.setOnClickListener {
            fretboard.capo = (fretboard.capo + 1).coerceAtMost(11)
            tvCapo.text = fretboard.capo.toString()
        }

        btnStrum.setOnClickListener {
            val open = fretboard.openStringMidis.reversed()
            vm.viewModelScope.launch {
                open.forEachIndexed { idx, midi ->
                    vm.audio.noteOn(midi + fretboard.capo, 0.85f, strInst, "strum_$idx")
                    delay(35)
                }
            }
        }
    }

    fun renderFlute(container: ViewGroup) {
        val view = LayoutInflater.from(context).inflate(R.layout.screen_flute, container, false)
        container.removeAllViews()
        container.addView(view)

        val flute = view.findViewById<FluteSurfaceView>(R.id.flute_surface_view)
        val btnBlow = view.findViewById<Button>(R.id.btn_flute_blow)
        flute.accentColor = vm.currentTheme.accent

        val windInst = if (vm.currentInstrument.engine == InstrumentEngine.WIND) vm.currentInstrument else vm.registry.getById("bansuri")
        var blowing = false

        flute.listener = object : FluteSurfaceView.Listener {
            override fun onFingeringChanged(midi: Int, closedCount: Int) {
                if (blowing) vm.audio.noteOn(midi, 0.88f, windInst, "flute_breath")
            }
        }

        btnBlow.setOnClickListener {
            blowing = !blowing
            btnBlow.text = if (blowing) "🌬 Air Flowing: ON" else "🌬 Blow Air: OFF"
            btnBlow.setBackgroundResource(if (blowing) R.drawable.bg_studio_button_accent else R.drawable.bg_studio_button)
            btnBlow.setTextColor(if (blowing) 0xFF090B10.toInt() else vm.currentTheme.textPrimary)
            if (blowing) vm.audio.noteOn(flute.currentMidi(), 0.88f, windInst, "flute_breath")
            else vm.audio.noteOff("flute_breath")
        }
    }

    fun renderTabla(container: ViewGroup) {
        val view = LayoutInflater.from(context).inflate(R.layout.screen_tabla, container, false)
        container.removeAllViews()
        container.addView(view)

        val stage = view.findViewById<TablaStageView>(R.id.tabla_stage_view)
        stage.accentColor = vm.currentTheme.accent

        val tablaInst = if (vm.currentInstrument.engine == InstrumentEngine.PERCUSSION) vm.currentInstrument else vm.registry.getById("tabla")
        stage.listener = object : TablaStageView.Listener {
            override fun onBolHit(bolName: String, midi: Int, velocity: Float) {
                vm.audio.noteOn(midi, velocity, tablaInst, "tabla_${bolName}_$midi")
            }
        }

        fun startTaal(name: String) {
            vm.sequencer.loadTaalPreset(name)
            vm.sequencer.start(vm.viewModelScope)
            onRefreshDock()
            onToast("Playing $name")
        }

        view.findViewById<Button>(R.id.btn_taal_teentaal).setOnClickListener { startTaal("Teentaal (16)") }
        view.findViewById<Button>(R.id.btn_taal_keharwa).setOnClickListener { startTaal("Keharwa (8)") }
        view.findViewById<Button>(R.id.btn_taal_dadra).setOnClickListener { startTaal("Dadra (6)") }
        view.findViewById<Button>(R.id.btn_taal_odissi).setOnClickListener { startTaal("Odissi Mardala (16)") }
        view.findViewById<Button>(R.id.btn_taal_stop).setOnClickListener { vm.sequencer.stop() }
    }

    private fun styledSpinnerAdapter(items: List<String>): ArrayAdapter<String> {
        return object : ArrayAdapter<String>(context, android.R.layout.simple_spinner_item, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = super.getView(position, convertView, parent) as TextView
                tv.setTextColor(vm.currentTheme.textPrimary)
                tv.textSize = 11.5f
                return tv
            }
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = super.getDropDownView(position, convertView, parent) as TextView
                tv.setBackgroundColor(vm.currentTheme.bgPanelAlt)
                tv.setTextColor(vm.currentTheme.textPrimary)
                tv.setPadding(24, 20, 24, 20)
                return tv
            }
        }
    }

    private fun simpleItemSelected(onSelected: (Int) -> Unit) = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = onSelected(position)
        override fun onNothingSelected(parent: AdapterView<*>?) {}
    }
}
