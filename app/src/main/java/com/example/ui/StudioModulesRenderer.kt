package com.example.ui

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.StudioViewModel
import com.example.audio.SAAudioEngine
import com.example.model.InstrumentEngine
import com.example.model.PerformanceProfile
import com.example.model.StudioScreen
import com.example.model.StudioThemes
import com.example.ui.views.PianoKeyboardView
import com.example.ui.views.PianoRollView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Renders the 10 studio workstation module screens using native Android Views:
 * Dashboard, Synth Studio, DAW & Roll, Indian Classical, Academy, Tools & AI,
 * Sound Packs, Custom Instrument Creator, Settings, and Diagnostics.
 */
class StudioModulesRenderer(
    private val context: Context,
    private val vm: StudioViewModel,
    private val onNavigate: (StudioScreen) -> Unit,
    private val onThemeChanged: () -> Unit,
    private val onLibraryChanged: () -> Unit,
    private val onRequestMicTuner: (TextView) -> Unit,
    private val onPickWavSample: (rootMidi: Int, lowMidi: Int, highMidi: Int) -> Unit,
    private val onToast: (String) -> Unit
) {

    private val dp get() = context.resources.displayMetrics.density
    private fun Int.dp(): Int = (this * dp).toInt()

    fun render(screen: StudioScreen, container: ViewGroup) {
        container.removeAllViews()
        val scroll = ScrollView(context).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12.dp(), 10.dp(), 12.dp(), 16.dp())
        }
        scroll.addView(body)
        container.addView(scroll)

        when (screen) {
            StudioScreen.DASHBOARD -> buildDashboard(body)
            StudioScreen.SYNTH -> buildSynthStudio(body)
            StudioScreen.DAW -> buildDawScreen(body)
            StudioScreen.INDIAN -> buildIndianStudio(body)
            StudioScreen.ACADEMY -> buildAcademy(body)
            StudioScreen.TOOLS -> buildTools(body)
            StudioScreen.PACKS -> buildSoundPacks(body)
            StudioScreen.CREATOR -> buildCreator(body)
            StudioScreen.SETTINGS -> buildSettings(body)
            StudioScreen.DIAGNOSTICS -> buildDiagnostics(body)
            else -> buildDashboard(body)
        }
    }

    private fun buildDashboard(body: LinearLayout) {
        body.addView(sectionTitle("SA Music Studio Professional"))
        body.addView(subtitle("Developed & Owned by Subrat • Native Android DSP Workstation (${vm.registry.getAll().size} Instruments Ready)"))

        val cards = listOf(
            Triple("🎹 88-Key Concert Piano", "Full A0–C8 multi-touch keyboard with labels & pedals", StudioScreen.PIANO),
            Triple("🪗 Indian Harmonium", "Interactive bellows, reed stops & scale changer", StudioScreen.HARMONIUM),
            Triple("🎻 Expressive Violin", "4-string fingerboard + continuous touch bow pad", StudioScreen.VIOLIN),
            Triple("🎸 Guitar & Sitar", "Multi-fretboard with strum, capo & Indian tunings", StudioScreen.GUITAR),
            Triple("🪈 Bansuri & Wind", "Interactive finger holes & breath synthesis", StudioScreen.FLUTE),
            Triple("🥁 Tabla & Mardala", "Dayan/Bayan bols + Teentaal & Odissi rhythms", StudioScreen.TABLA),
            Triple("🎛 Synthesizer Studio", "Multi-oscillator FM, Subtractive & Organ DSP", StudioScreen.SYNTH),
            Triple("🎚 Mobile DAW & Piano Roll", "Recorded MIDI roll playback & offline 16-bit WAV export", StudioScreen.DAW),
            Triple("🕉 Indian Classical Studio", "Raga library, Tanpura drone & Aroha highlighting", StudioScreen.INDIAN),
            Triple("🎓 Music Academy", "Guided scale, triad & swara practice lessons", StudioScreen.ACADEMY),
            Triple("🧰 Chromatic Tuner & AI", "Live Mic pitch tuner, A4 fork & chord/melody generator", StudioScreen.TOOLS),
            Triple("📦 Sound Pack Manager", "Import 16-bit WAV samples into the Sampler engine", StudioScreen.PACKS)
        )

        addTwoColumnGrid(body, cards.map { (title, desc, nav) ->
            makeCard(title, desc).apply {
                setOnClickListener { onNavigate(nav) }
            }
        })
    }

    private fun buildSynthStudio(body: LinearLayout) {
        body.addView(sectionTitle("Synthesizer DSP Studio — ${vm.currentInstrument.name}"))
        val p = vm.currentInstrument.params

        val card = makeCard("Oscillator & Engine", "Shape waveform, detune, and active synthesis algorithm")
        val waves = listOf("sine", "triangle", "square", "sawtooth", "pulse")
        val spWave = styledSpinner(waves.map { it.uppercase() }, waves.indexOf(p.wave).coerceAtLeast(0)) { idx ->
            p.wave = waves[idx]
        }
        card.addView(labelRow("Waveform"))
        card.addView(spWave)

        val engines = listOf(InstrumentEngine.SYNTH, InstrumentEngine.FM, InstrumentEngine.ORGAN, InstrumentEngine.PLUCK, InstrumentEngine.PAD, InstrumentEngine.REED)
        val spEng = styledSpinner(engines.map { it.name }, engines.indexOf(vm.currentInstrument.engine).coerceAtLeast(0)) { idx ->
            vm.currentInstrument.engine = engines[idx]
        }
        card.addView(labelRow("Synthesis Engine"))
        card.addView(spEng)

        val tvDetune = labelRow("Detune: ${p.detuneCents.toInt()} cents")
        val seekDetune = SeekBar(context).apply {
            max = 40
            progress = p.detuneCents.toInt().coerceIn(0, 40)
            setOnSeekBarChangeListener(simpleSeek { v ->
                p.detuneCents = v.toFloat()
                tvDetune.text = "Detune: $v cents"
            })
        }
        card.addView(tvDetune)
        card.addView(seekDetune)

        val btnAudition = accentButton("Audition Chord (C4 - E4 - G4)") {
            vm.viewModelScope.launch {
                val notes = intArrayOf(60, 64, 67)
                notes.forEach { vm.triggerNoteOn(it, 0.82f, "syn_aud_$it") }
                delay(650)
                notes.forEach { vm.triggerNoteOff("syn_aud_$it") }
            }
        }
        card.addView(btnAudition)
        body.addView(card)

        // Built-in audition mini-keyboard
        val miniKeys = PianoKeyboardView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 150.dp()).apply { topMargin = 10.dp() }
            startMidi = 48
            endMidi = 72
            fitToWidth = true
            scrollLocked = true
            accentColor = vm.currentTheme.accent
            listener = object : PianoKeyboardView.Listener {
                override fun onKeyDown(midi: Int, velocity: Float, pointerId: Int) = vm.triggerNoteOn(midi, velocity, "synk_${pointerId}_$midi")
                override fun onKeyUp(midi: Int, pointerId: Int) = vm.triggerNoteOff("synk_${pointerId}_$midi")
            }
        }
        body.addView(miniKeys)
    }

    private fun buildDawScreen(body: LinearLayout) {
        body.addView(sectionTitle("Multi-Track DAW & Piano Roll"))
        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 8.dp() }
        }
        btnRow.addView(accentButton("▶ Play Recorded MIDI (${vm.currentMidiEvents.size})") {
            if (vm.currentMidiEvents.isEmpty()) {
                onToast("Press ● REC in top bar and play notes first!")
            } else {
                val snapshot = vm.currentMidiEvents.toList()
                vm.viewModelScope.launch {
                    val start = System.currentTimeMillis()
                    for (ev in snapshot.sortedBy { it.timeMs }) {
                        val wait = ev.timeMs - (System.currentTimeMillis() - start)
                        if (wait > 0) delay(wait)
                        if (ev.isNoteOn) vm.triggerNoteOn(ev.midi, ev.velocity, "daw_${ev.midi}")
                        else vm.triggerNoteOff("daw_${ev.midi}")
                    }
                }
            }
        })
        btnRow.addView(studioButton("⬇ Render Offline WAV") {
            val file = vm.renderOfflineDemoWav()
            onToast(if (file != null) "Saved 16-bit WAV: ${file.name}" else "WAV render failed")
        }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.marginStart = 8.dp()
        })
        body.addView(btnRow)

        val roll = PianoRollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 220.dp())
            accentColor = vm.currentTheme.accent
            midiEvents = vm.currentMidiEvents.toList()
        }
        body.addView(roll)
    }

    private fun buildIndianStudio(body: LinearLayout) {
        body.addView(sectionTitle("Indian Classical Studio (Hindustani • Carnatic • Odissi)"))
        val droneRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 10.dp() }
        }
        val tanpura = vm.registry.getById("tanpura")
        droneRow.addView(accentButton("🕉 Tanpura Drone (Sa-Pa-Sa')") {
            vm.audio.noteOn(48, 0.52f, tanpura, "tanpura_sa_lo")
            vm.audio.noteOn(55, 0.44f, tanpura, "tanpura_pa")
            vm.audio.noteOn(60, 0.48f, tanpura, "tanpura_sa_hi")
            onToast("Tanpura Drone Active")
        })
        droneRow.addView(studioButton("Stop Drone") {
            vm.audio.noteOff("tanpura_sa_lo", true)
            vm.audio.noteOff("tanpura_pa", true)
            vm.audio.noteOff("tanpura_sa_hi", true)
            onToast("Tanpura Drone Stopped")
        }.apply { (layoutParams as? LinearLayout.LayoutParams)?.marginStart = 8.dp() })
        body.addView(droneRow)

        val ragaCards = vm.assistant.ragas.map { raga ->
            makeCard(raga.name, "Thaat: ${raga.thaat} • ${raga.time}\n${raga.aroha}").apply {
                addView(studioButton("▶ Play Aroha & Highlight") {
                    vm.highlightedNotes = raga.notes.toSet()
                    vm.viewModelScope.launch {
                        for (m in raga.notes) {
                            vm.triggerNoteOn(m, 0.85f, "raga_$m")
                            delay(280)
                            vm.triggerNoteOff("raga_$m")
                            delay(70)
                        }
                    }
                    onToast("${raga.name} highlighted on Piano")
                })
            }
        }
        addTwoColumnGrid(body, ragaCards)
    }

    private fun buildAcademy(body: LinearLayout) {
        body.addView(sectionTitle("SA Music Learning Academy"))
        val cards = vm.assistant.lessons.map { lesson ->
            makeCard(lesson.title, lesson.description).apply {
                addView(accentButton("Start Guided Practice") {
                    vm.highlightedNotes = lesson.notes.toSet()
                    onNavigate(StudioScreen.PIANO)
                    onToast("Highlighted notes for ${lesson.title}")
                })
            }
        }
        addTwoColumnGrid(body, cards)
    }

    private fun buildTools(body: LinearLayout) {
        body.addView(sectionTitle("Chromatic Tuner & Algorithmic AI Assistant"))

        // 1. Virtual Tuning Fork
        val cFork = makeCard("🎯 Virtual Tuning Fork & A4 Reference", "Switch between 440Hz Concert and 432Hz Baroque")
        val fRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        fRow.addView(studioButton("440 Hz") { vm.audio.a4Tuning = 440f; onToast("A4 = 440 Hz") })
        fRow.addView(studioButton("432 Hz") { vm.audio.a4Tuning = 432f; onToast("A4 = 432 Hz") }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.marginStart = 6.dp()
        })
        fRow.addView(accentButton("🔊 Sound A4") {
            vm.viewModelScope.launch {
                vm.triggerNoteOn(69, 0.8f, "fork_a4")
                delay(1100)
                vm.triggerNoteOff("fork_a4")
            }
        }.apply { (layoutParams as? LinearLayout.LayoutParams)?.marginStart = 6.dp() })
        cFork.addView(fRow)
        body.addView(cFork)

        // 2. Algorithmic Chord & Melody Generator
        val cAi = makeCard("🤖 Algorithmic Chord & Melody Assistant", "Rule-based offline harmonic progression & raga phrase generator")
        val styles = listOf("Pop / Cinematic", "Jazz ii-V-I", "Indian Modal (Yaman)", "Emotional Ballad")
        var selectedStyle = styles.first()
        cAi.addView(styledSpinner(styles, 0) { selectedStyle = styles[it] })
        val aiRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 6.dp() }
        }
        aiRow.addView(accentButton("Play Chords") {
            val prog = vm.assistant.generateProgression(60, selectedStyle)
            vm.viewModelScope.launch {
                for (chord in prog) {
                    chord.forEach { vm.triggerNoteOn(it, 0.7f, "aic_$it") }
                    delay(620)
                    chord.forEach { vm.triggerNoteOff("aic_$it") }
                    delay(120)
                }
            }
        })
        aiRow.addView(studioButton("Play Melody") {
            val mel = vm.assistant.generateMelody(60, "Yaman (Lydian)", 8)
            vm.viewModelScope.launch {
                for (m in mel) {
                    vm.triggerNoteOn(m, 0.85f, "aim_$m")
                    delay(260)
                    vm.triggerNoteOff("aim_$m")
                    delay(60)
                }
            }
        }.apply { (layoutParams as? LinearLayout.LayoutParams)?.marginStart = 6.dp() })
        cAi.addView(aiRow)
        body.addView(cAi)

        // 3. Real Microphone Pitch Detector
        val cMic = makeCard("🎤 Live Microphone Pitch Detector", "Uses native AudioRecord autocorrelation (requests mic permission on demand)")
        val tvReadout = TextView(context).apply {
            text = if (vm.micTuner.isRunning) "Mic Active — Listening…" else "Standby"
            setTextColor(vm.currentTheme.accent)
            typeface = Typeface.MONOSPACE
            textSize = 13f
            setPadding(0, 6.dp(), 0, 6.dp())
        }
        cMic.addView(tvReadout)
        val btnMic = accentButton(if (vm.micTuner.isRunning) "Stop Mic Tuner" else "Enable Mic Tuner") {
            onRequestMicTuner(tvReadout)
        }
        cMic.addView(btnMic)
        body.addView(cMic)
    }

    private fun buildSoundPacks(body: LinearLayout) {
        body.addView(sectionTitle("Authentic Sound Pack & WAV Sample Manager"))
        body.addView(subtitle("Import 16-bit PCM WAV files using Android Document Picker and play them across the keyboard using 'User Sample Instrument'."))

        val card = makeCard("Import WAV Sample", "Set MIDI root key and active note range")
        val etRoot = inputField("Root MIDI (60)", "60")
        val etLow = inputField("Low Key (0)", "0")
        val etHigh = inputField("High Key (127)", "127")
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(etRoot.apply { layoutParams = LinearLayout.LayoutParams(0, 38.dp(), 1f) })
        row.addView(etLow.apply { layoutParams = LinearLayout.LayoutParams(0, 38.dp(), 1f).apply { marginStart = 6.dp() } })
        row.addView(etHigh.apply { layoutParams = LinearLayout.LayoutParams(0, 38.dp(), 1f).apply { marginStart = 6.dp() } })
        card.addView(row)
        card.addView(accentButton("+ Choose WAV File") {
            onPickWavSample(
                etRoot.text.toString().toIntOrNull() ?: 60,
                etLow.text.toString().toIntOrNull() ?: 0,
                etHigh.text.toString().toIntOrNull() ?: 127
            )
        }.apply { (layoutParams as? LinearLayout.LayoutParams)?.topMargin = 8.dp() })
        body.addView(card)

        if (vm.audio.importedSamples.isEmpty()) {
            body.addView(subtitle("No external WAV samples imported yet. Using built-in native synthesis engines."))
        } else {
            vm.audio.importedSamples.forEach { smp ->
                val item = makeCard(smp.name, "Root: MIDI ${smp.rootMidi} • Range: ${smp.lowMidi}–${smp.highMidi} • ${smp.sampleRate} Hz")
                item.addView(studioButton("Delete Sample") {
                    vm.audio.importedSamples.remove(smp)
                    onNavigate(StudioScreen.PACKS)
                })
                body.addView(item)
            }
        }
    }

    private fun buildCreator(body: LinearLayout) {
        body.addView(sectionTitle("Custom Instrument Creator (.sainst)"))
        val card = makeCard("Design Custom Patch", "Save directly to your 112+ Studio Instrument Library")
        val etName = inputField("Instrument Name", "Subrat Custom Lead")
        card.addView(etName)

        val engines = listOf(InstrumentEngine.SYNTH, InstrumentEngine.FM, InstrumentEngine.PLUCK, InstrumentEngine.REED, InstrumentEngine.PAD)
        var selEngine = InstrumentEngine.SYNTH
        card.addView(labelRow("Synthesis Engine"))
        card.addView(styledSpinner(engines.map { it.name }, 0) { selEngine = engines[it] })

        val waves = listOf("sawtooth", "square", "triangle", "sine")
        var selWave = "sawtooth"
        card.addView(labelRow("Waveform"))
        card.addView(styledSpinner(waves.map { it.uppercase() }, 0) { selWave = waves[it] })

        card.addView(accentButton("Save to Studio Library") {
            val created = vm.saveCustomInstrument(etName.text.toString(), selEngine, selWave)
            onLibraryChanged()
            onToast("Created & selected: ${created.name}")
        }.apply { (layoutParams as? LinearLayout.LayoutParams)?.topMargin = 10.dp() })
        body.addView(card)
    }

    private fun buildSettings(body: LinearLayout) {
        body.addView(sectionTitle("Studio Settings, Themes & Performance"))

        val cTheme = makeCard("Visual Studio Theme", "Switch across all 8 studio workstation color themes")
        val themeNames = StudioThemes.all.map { it.name }
        val curIdx = StudioThemes.all.indexOfFirst { it.id == vm.currentTheme.id }.coerceAtLeast(0)
        cTheme.addView(styledSpinner(themeNames, curIdx) { pos ->
            val picked = StudioThemes.all[pos]
            if (picked.id != vm.currentTheme.id) {
                vm.setTheme(picked.id)
                onThemeChanged()
            }
        })
        body.addView(cTheme)

        val cPerf = makeCard("Audio Performance Profile", "Adjust max polyphony and DSP load for your device")
        val profiles = PerformanceProfile.entries
        val pIdx = profiles.indexOf(vm.audio.performanceProfile).coerceAtLeast(0)
        cPerf.addView(styledSpinner(profiles.map { it.displayName }, pIdx) { pos ->
            vm.setPerformanceProfile(profiles[pos])
            onToast("Profile: ${profiles[pos].displayName}")
        })
        body.addView(cPerf)

        val cBackup = makeCard("Project Backup (.samusic)", "Save your current studio project locally")
        val etProj = inputField("Project Name", vm.projectName)
        cBackup.addView(etProj)
        cBackup.addView(accentButton("Export Studio Project") {
            vm.projectName = etProj.text.toString().ifBlank { "Untitled Studio Session" }
            val file = vm.exportProjectJson()
            onToast(if (file != null) "Saved: ${file.name}" else "Export failed")
        }.apply { (layoutParams as? LinearLayout.LayoutParams)?.topMargin = 8.dp() })
        body.addView(cBackup)
    }

    private fun buildDiagnostics(body: LinearLayout) {
        body.addView(sectionTitle("Real-Time System & Audio Engine Diagnostics"))
        val infoCards = listOf(
            makeCard("Application", "SA Music Studio Professional v1.0.0\nDeveloper & Owner: Subrat\nPure Native Kotlin + XML"),
            makeCard("Native AudioTrack DSP", "State: ${if (vm.audio.isStarted) "RUNNING" else "STANDBY"}\nSample Rate: ${SAAudioEngine.SAMPLE_RATE} Hz Stereo PCM"),
            makeCard("Polyphony & Profile", "Profile: ${vm.audio.performanceProfile.displayName}\nActive Voices: ${vm.audio.activeVoiceCount} / ${vm.audio.performanceProfile.maxVoices}"),
            makeCard("Library & Storage", "Instruments: ${vm.registry.getAll().size}\nRecordings: ${vm.recordings.size} • Samples: ${vm.audio.importedSamples.size}")
        )
        addTwoColumnGrid(body, infoCards)

        val logCard = makeCard("Event & Engine Log", "Recent audio engine and studio actions")
        val logText = TextView(context).apply {
            typeface = Typeface.MONOSPACE
            textSize = 11f
            setTextColor(vm.currentTheme.textSecondary)
            text = vm.logs.take(30).joinToString("\n") { "[${it.time}] [${it.category}] ${it.message}" }
        }
        logCard.addView(logText)
        body.addView(logCard)
    }

    // ---- UI Helpers ----
    private fun addTwoColumnGrid(parent: LinearLayout, cards: List<View>) {
        var i = 0
        while (i < cards.size) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val left = cards[i]
            left.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                bottomMargin = 8.dp()
                marginEnd = if (i + 1 < cards.size) 4.dp() else 0
            }
            row.addView(left)
            if (i + 1 < cards.size) {
                val right = cards[i + 1]
                right.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                    bottomMargin = 8.dp()
                    marginStart = 4.dp()
                }
                row.addView(right)
            }
            parent.addView(row)
            i += 2
        }
    }

    private fun sectionTitle(text: String) = TextView(context).apply {
        this.text = text
        setTextColor(vm.currentTheme.accent)
        textSize = 16f
        setTypeface(null, Typeface.BOLD)
        setPadding(0, 0, 0, 4.dp())
    }

    private fun subtitle(text: String) = TextView(context).apply {
        this.text = text
        setTextColor(vm.currentTheme.textSecondary)
        textSize = 12f
        setPadding(0, 0, 0, 10.dp())
    }

    private fun labelRow(text: String) = TextView(context).apply {
        this.text = text
        setTextColor(vm.currentTheme.textSecondary)
        textSize = 11.5f
        setPadding(0, 6.dp(), 0, 2.dp())
    }

    private fun makeCard(title: String, desc: String): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_studio_card)
            setPadding(12.dp(), 10.dp(), 12.dp(), 10.dp())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 8.dp()
            }
            addView(TextView(context).apply {
                text = title
                setTextColor(vm.currentTheme.textPrimary)
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
            })
            addView(TextView(context).apply {
                text = desc
                setTextColor(vm.currentTheme.textSecondary)
                textSize = 11.5f
                setPadding(0, 3.dp(), 0, 6.dp())
            })
        }
    }

    private fun inputField(hint: String, initial: String) = EditText(context).apply {
        this.hint = hint
        setText(initial)
        setBackgroundResource(R.drawable.bg_studio_input)
        setTextColor(vm.currentTheme.textPrimary)
        setHintTextColor(vm.currentTheme.textMuted)
        textSize = 12.5f
        setPadding(10.dp(), 6.dp(), 10.dp(), 6.dp())
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 40.dp()).apply { topMargin = 4.dp() }
    }

    private fun accentButton(label: String, onClick: () -> Unit) = Button(context).apply {
        text = label
        isAllCaps = false
        setBackgroundResource(R.drawable.bg_studio_button_accent)
        setTextColor(0xFF090B10.toInt())
        textSize = 12f
        setTypeface(null, Typeface.BOLD)
        minHeight = 36.dp()
        setPadding(12.dp(), 4.dp(), 12.dp(), 4.dp())
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, 36.dp())
        setOnClickListener { onClick() }
    }

    private fun studioButton(label: String, onClick: () -> Unit) = Button(context).apply {
        text = label
        isAllCaps = false
        setBackgroundResource(R.drawable.bg_studio_button)
        setTextColor(vm.currentTheme.textPrimary)
        textSize = 12f
        setTypeface(null, Typeface.BOLD)
        minHeight = 36.dp()
        setPadding(12.dp(), 4.dp(), 12.dp(), 4.dp())
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, 36.dp())
        setOnClickListener { onClick() }
    }

    private fun styledSpinner(items: List<String>, selected: Int, onPick: (Int) -> Unit): Spinner {
        return Spinner(context).apply {
            setBackgroundResource(R.drawable.bg_studio_input)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 38.dp())
            adapter = object : ArrayAdapter<String>(context, android.R.layout.simple_spinner_item, items) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    return (super.getView(position, convertView, parent) as TextView).apply {
                        setTextColor(vm.currentTheme.textPrimary)
                        textSize = 12f
                        gravity = Gravity.CENTER_VERTICAL
                    }
                }
                override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                    return (super.getDropDownView(position, convertView, parent) as TextView).apply {
                        setBackgroundColor(vm.currentTheme.bgPanelAlt)
                        setTextColor(vm.currentTheme.textPrimary)
                        setPadding(24, 20, 24, 20)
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

    private fun simpleSeek(onChange: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) { if (fromUser) onChange(progress) }
        override fun onStartTrackingTouch(sb: SeekBar?) {}
        override fun onStopTrackingTouch(sb: SeekBar?) {}
    }
}
