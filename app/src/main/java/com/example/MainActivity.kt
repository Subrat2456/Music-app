package com.example

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.model.DockTab
import com.example.model.InstrumentDef
import com.example.model.StudioScreen
import com.example.ui.BottomDockRenderer
import com.example.ui.InstrumentScreenRenderer
import com.example.ui.StudioModulesRenderer
import com.example.ui.views.StereoMeterView
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val vm: StudioViewModel by viewModels()

    private lateinit var rootContainer: FrameLayout
    private lateinit var topbarScroll: View
    private lateinit var leftPanelContainer: FrameLayout
    private lateinit var rightPanelContainer: FrameLayout
    private lateinit var drawerScrim: View
    private lateinit var splashOverlay: View

    private lateinit var spinnerTopInstrument: Spinner
    private lateinit var tvBpmValue: TextView
    private lateinit var btnRecord: Button
    private lateinit var btnMetronome: Button
    private lateinit var btnOrientation: Button
    private lateinit var stereoMeter: StereoMeterView
    private lateinit var tvVoiceCounter: TextView
    private lateinit var tvInstrumentsHeader: TextView
    private lateinit var tvInstCount: TextView
    private lateinit var tvRecTimer: TextView
    private lateinit var lvInstruments: ListView
    private lateinit var catChipsContainer: LinearLayout
    private lateinit var screenTabsContainer: LinearLayout
    private lateinit var screenStageContainer: FrameLayout
    private lateinit var dockTabsContainer: LinearLayout
    private lateinit var dockBodyContainer: FrameLayout
    private lateinit var btnDockCollapse: Button

    private lateinit var instrumentRenderer: InstrumentScreenRenderer
    private lateinit var modulesRenderer: StudioModulesRenderer
    private lateinit var dockRenderer: BottomDockRenderer

    private var filteredInstruments: List<InstrumentDef> = emptyList()
    private lateinit var instrumentListAdapter: InstrumentListAdapter
    private var suppressTopSpinnerEvent = false
    private var lastTapMs = 0L
    private var meterJob: Job? = null

    private var pendingMicReadout: TextView? = null
    private var pendingWavParams = Triple(60, 0, 127)

    private val requestMicPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            toggleMicTuner(pendingMicReadout)
        } else {
            pendingMicReadout?.text = "Microphone permission denied"
            showToast("Microphone permission is needed for live pitch tuner")
        }
    }

    private val pickWavLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val (root, low, high) = pendingWavParams
            val smp = vm.importWavSampleFromUri(uri, root, low, high)
            showToast(if (smp != null) "Imported sample: ${smp.name}" else "Please select a 16-bit PCM WAV file")
            if (vm.activeScreen == StudioScreen.PACKS) {
                navigateTo(StudioScreen.PACKS)
            }
        }
    }

    private val isLandscape: Boolean
        get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        bindViews()
        applyEdgeToEdgeInsets()

        instrumentRenderer = InstrumentScreenRenderer(
            context = this,
            vm = vm,
            onRefreshDock = { if (vm.dockExpanded) renderDock(vm.activeDock) },
            onToast = { showToast(it) }
        )
        modulesRenderer = StudioModulesRenderer(
            context = this,
            vm = vm,
            onNavigate = { navigateTo(it) },
            onThemeChanged = { applyStudioTheme() },
            onLibraryChanged = {
                populateTopInstrumentSpinner()
                refreshInstrumentCatalog()
            },
            onRequestMicTuner = { tv -> handleMicTunerClick(tv) },
            onPickWavSample = { r, l, h ->
                pendingWavParams = Triple(r, l, h)
                pickWavLauncher.launch(arrayOf("audio/wav", "audio/x-wav", "audio/*"))
            },
            onToast = { showToast(it) }
        )
        dockRenderer = BottomDockRenderer(this, vm) { showToast(it) }

        setupSplashOverlay()
        setupTopbar()
        setupLeftInstrumentPanel()
        setupRightDspPanel()
        setupScreenTabs()
        setupBottomDock()
        applyStudioTheme(refreshContent = false)

        vm.sequencer.onStepChanged = { step ->
            runOnUiThread {
                if (vm.dockExpanded && vm.activeDock == DockTab.SEQUENCER) {
                    dockRenderer.highlightSequencerStep(step)
                }
            }
        }

        navigateTo(vm.activeScreen)
        syncDockVisibility()
        startLiveUiLoop()
    }

    override fun onDestroy() {
        super.onDestroy()
        meterJob?.cancel()
        vm.sequencer.onStepChanged = null
    }

    private fun bindViews() {
        rootContainer = findViewById(R.id.root_container)
        topbarScroll = findViewById(R.id.topbar_scroll)
        leftPanelContainer = findViewById(R.id.left_panel_container)
        rightPanelContainer = findViewById(R.id.right_panel_container)
        drawerScrim = findViewById(R.id.drawer_scrim)
        splashOverlay = findViewById(R.id.splash_overlay)

        spinnerTopInstrument = findViewById(R.id.spinner_top_instrument)
        tvBpmValue = findViewById(R.id.tv_bpm_value)
        btnRecord = findViewById(R.id.btn_record)
        btnMetronome = findViewById(R.id.btn_metronome)
        btnOrientation = findViewById(R.id.btn_orientation_toggle)
        stereoMeter = findViewById(R.id.stereo_meter)
        tvVoiceCounter = findViewById(R.id.tv_voice_counter)
        tvInstrumentsHeader = findViewById(R.id.tv_instruments_header)
        tvInstCount = findViewById(R.id.tv_inst_count)
        tvRecTimer = findViewById(R.id.tv_rec_timer)
        lvInstruments = findViewById(R.id.lv_instruments)
        catChipsContainer = findViewById(R.id.cat_chips_container)
        screenTabsContainer = findViewById(R.id.screen_tabs_container)
        screenStageContainer = findViewById(R.id.screen_stage_container)
        dockTabsContainer = findViewById(R.id.dock_tabs_container)
        dockBodyContainer = findViewById(R.id.dock_body_container)
        btnDockCollapse = findViewById(R.id.btn_dock_collapse)
    }

    private fun applyEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootContainer) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    private fun setupSplashOverlay() {
        if (vm.splashDismissed) {
            splashOverlay.visibility = View.GONE
            vm.audio.start()
        } else {
            splashOverlay.visibility = View.VISIBLE
            findViewById<Button>(R.id.btn_launch_studio).setOnClickListener {
                vm.unlockAudio()
                splashOverlay.visibility = View.GONE
                showToast("SA Music Studio Audio Engine Active")
            }
        }
    }

    private fun setupTopbar() {
        findViewById<Button>(R.id.btn_toggle_left).setOnClickListener { toggleLeftPanel() }
        findViewById<Button>(R.id.btn_toggle_right).setOnClickListener { toggleRightPanel() }
        drawerScrim.setOnClickListener { closePortraitDrawers() }

        findViewById<View>(R.id.brand_badge).setOnClickListener { navigateTo(StudioScreen.DASHBOARD) }
        findViewById<Button>(R.id.btn_settings).setOnClickListener { navigateTo(StudioScreen.SETTINGS) }

        populateTopInstrumentSpinner()

        tvBpmValue.text = vm.sequencer.bpm.toString()
        findViewById<Button>(R.id.btn_bpm_minus).setOnClickListener {
            vm.sequencer.bpm = (vm.sequencer.bpm - 5).coerceAtLeast(30)
            tvBpmValue.text = vm.sequencer.bpm.toString()
        }
        findViewById<Button>(R.id.btn_bpm_plus).setOnClickListener {
            vm.sequencer.bpm = (vm.sequencer.bpm + 5).coerceAtMost(300)
            tvBpmValue.text = vm.sequencer.bpm.toString()
        }
        findViewById<Button>(R.id.btn_tap_tempo).setOnClickListener {
            val now = System.currentTimeMillis()
            if (lastTapMs > 0L && now - lastTapMs < 2000L) {
                vm.sequencer.bpm = (60000L / (now - lastTapMs)).toInt().coerceIn(30, 300)
                tvBpmValue.text = vm.sequencer.bpm.toString()
            }
            lastTapMs = now
        }

        updateMetronomeButtonUi()
        btnMetronome.setOnClickListener {
            vm.sequencer.metronomeOn = !vm.sequencer.metronomeOn
            updateMetronomeButtonUi()
            if (vm.sequencer.metronomeOn && !vm.sequencer.isPlaying) {
                vm.sequencer.start(lifecycleScope)
            }
        }

        btnRecord.isSelected = vm.isRecording
        btnRecord.setOnClickListener {
            if (!vm.isRecording) {
                vm.startRecording()
                btnRecord.isSelected = true
                showToast("Recording stereo WAV + MIDI…")
            } else {
                val take = vm.stopRecording()
                btnRecord.isSelected = false
                tvRecTimer.text = "00:00.0"
                buildDockTabs()
                if (vm.dockExpanded && vm.activeDock == DockTab.RECORDINGS) renderDock(DockTab.RECORDINGS)
                if (take != null) showToast("Saved ${take.name}")
            }
        }

        findViewById<Button>(R.id.btn_play).setOnClickListener {
            vm.sequencer.start(lifecycleScope)
        }
        findViewById<Button>(R.id.btn_stop).setOnClickListener {
            vm.sequencer.stop()
            vm.stopPlayback()
            vm.audio.panic()
        }

        // Language selector
        val spLang = findViewById<Spinner>(R.id.spinner_language)
        val langLabels = listOf("EN", "हिंदी", "ଓଡ଼ିଆ")
        val langCodes = listOf("en", "hi", "or")
        spLang.adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, langLabels) {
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
        spLang.setSelection(langCodes.indexOf(vm.languageCode).coerceAtLeast(0))
        spLang.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                vm.setLanguage(langCodes[position])
                updateLocalizedHeader()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Portrait / Landscape Orientation Quick Toggle
        btnOrientation.text = if (isLandscape) "↻ Port" else "↻ Land"
        btnOrientation.setOnClickListener {
            requestedOrientation = if (isLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }
    }

    private fun updateMetronomeButtonUi() {
        btnMetronome.setBackgroundResource(if (vm.sequencer.metronomeOn) R.drawable.bg_studio_button_accent else R.drawable.bg_studio_button)
        btnMetronome.setTextColor(if (vm.sequencer.metronomeOn) 0xFF090B10.toInt() else vm.currentTheme.textPrimary)
    }

    private fun toggleLeftPanel() {
        val show = leftPanelContainer.visibility != View.VISIBLE
        if (!isLandscape && show) rightPanelContainer.visibility = View.GONE
        leftPanelContainer.visibility = if (show) View.VISIBLE else View.GONE
        updatePortraitScrim()
    }

    private fun toggleRightPanel() {
        val show = rightPanelContainer.visibility != View.VISIBLE
        if (!isLandscape && show) leftPanelContainer.visibility = View.GONE
        rightPanelContainer.visibility = if (show) View.VISIBLE else View.GONE
        updatePortraitScrim()
    }

    private fun closePortraitDrawers() {
        if (!isLandscape) {
            leftPanelContainer.visibility = View.GONE
            rightPanelContainer.visibility = View.GONE
            drawerScrim.visibility = View.GONE
        }
    }

    private fun updatePortraitScrim() {
        if (!isLandscape) {
            val anyOpen = leftPanelContainer.visibility == View.VISIBLE || rightPanelContainer.visibility == View.VISIBLE
            drawerScrim.visibility = if (anyOpen) View.VISIBLE else View.GONE
        } else {
            drawerScrim.visibility = View.GONE
        }
    }

    private fun populateTopInstrumentSpinner() {
        val all = vm.registry.getAll()
        val labels = all.map { "${it.name} (${it.category})" }
        suppressTopSpinnerEvent = true
        spinnerTopInstrument.adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, labels) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                return (super.getView(position, convertView, parent) as TextView).apply {
                    setTextColor(vm.currentTheme.textPrimary)
                    textSize = 11.5f
                    maxLines = 1
                }
            }
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                return (super.getDropDownView(position, convertView, parent) as TextView).apply {
                    setBackgroundColor(vm.currentTheme.bgPanelAlt)
                    setTextColor(vm.currentTheme.textPrimary)
                    setPadding(20, 18, 20, 18)
                }
            }
        }
        val curIdx = all.indexOfFirst { it.id == vm.currentInstrument.id }.coerceAtLeast(0)
        spinnerTopInstrument.setSelection(curIdx, false)
        spinnerTopInstrument.post { suppressTopSpinnerEvent = false }

        spinnerTopInstrument.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (suppressTopSpinnerEvent) return
                val picked = vm.registry.getAll().getOrNull(position) ?: return
                onInstrumentSelected(picked.id)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun setupLeftInstrumentPanel() {
        val etSearch = findViewById<EditText>(R.id.et_inst_search)
        etSearch.setText(vm.searchQuery)
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                vm.searchQuery = s?.toString().orEmpty()
                refreshInstrumentCatalog()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        findViewById<Button>(R.id.btn_filter_fav).setOnClickListener {
            vm.filterMode = if (vm.filterMode == "fav") "all" else "fav"
            refreshInstrumentCatalog()
        }
        findViewById<Button>(R.id.btn_filter_recent).setOnClickListener {
            vm.filterMode = if (vm.filterMode == "recent") "all" else "recent"
            refreshInstrumentCatalog()
        }

        instrumentListAdapter = InstrumentListAdapter()
        lvInstruments.adapter = instrumentListAdapter
        refreshInstrumentCatalog()
    }

    private fun refreshInstrumentCatalog() {
        updateLocalizedHeader()

        // Category chips
        catChipsContainer.removeAllViews()
        val density = resources.displayMetrics.density
        vm.registry.getCategories().forEach { cat ->
            val active = vm.filterMode == "all" && vm.selectedCategory == cat
            val chip = TextView(this).apply {
                text = cat
                textSize = 11f
                setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (active) 0xFF090B10.toInt() else vm.currentTheme.textSecondary)
                setBackgroundResource(if (active) R.drawable.bg_studio_button_accent else R.drawable.bg_studio_input)
                setPadding((10 * density).toInt(), (4 * density).toInt(), (10 * density).toInt(), (4 * density).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = (5 * density).toInt()
                }
                setOnClickListener {
                    vm.selectedCategory = cat
                    vm.filterMode = "all"
                    refreshInstrumentCatalog()
                }
            }
            catChipsContainer.addView(chip)
        }

        var list = vm.registry.getAll()
        list = when (vm.filterMode) {
            "fav" -> list.filter { vm.registry.favorites.contains(it.id) }
            "recent" -> vm.registry.recent.map { vm.registry.getById(it) }
            else -> if (vm.selectedCategory == "All") list else list.filter { it.category == vm.selectedCategory }
        }
        val q = vm.searchQuery.trim().lowercase()
        if (q.isNotEmpty()) {
            list = list.filter { it.name.lowercase().contains(q) || it.category.lowercase().contains(q) }
        }
        filteredInstruments = list
        tvInstCount.text = list.size.toString()
        instrumentListAdapter.notifyDataSetChanged()
    }

    private fun updateLocalizedHeader() {
        val total = vm.registry.getAll().size
        tvInstrumentsHeader.text = when (vm.languageCode) {
            "hi" -> getString(R.string.instruments_header_hi, total)
            "or" -> getString(R.string.instruments_header_or, total)
            else -> getString(R.string.instruments_header_en, total)
        }
    }

    private fun onInstrumentSelected(id: String) {
        val autoScreen = vm.selectInstrument(id)
        val idx = vm.registry.getAll().indexOfFirst { it.id == id }
        if (idx >= 0) {
            suppressTopSpinnerEvent = true
            spinnerTopInstrument.setSelection(idx, false)
            spinnerTopInstrument.post { suppressTopSpinnerEvent = false }
        }
        instrumentListAdapter.notifyDataSetChanged()
        closePortraitDrawers()
        if (autoScreen != null && vm.activeScreen != autoScreen) {
            navigateTo(autoScreen)
        } else if (vm.activeScreen == StudioScreen.SYNTH) {
            navigateTo(StudioScreen.SYNTH)
        }
    }

    private fun setupRightDspPanel() {
        val btnSustain = findViewById<Button>(R.id.btn_sustain_toggle)
        fun updateSus() {
            btnSustain.text = getString(if (vm.audio.sustainPedal) R.string.btn_sustain_on else R.string.btn_sustain_off)
            btnSustain.setBackgroundResource(if (vm.audio.sustainPedal) R.drawable.bg_studio_button_accent else R.drawable.bg_studio_button)
            btnSustain.setTextColor(if (vm.audio.sustainPedal) 0xFF090B10.toInt() else vm.currentTheme.textPrimary)
        }
        updateSus()
        btnSustain.setOnClickListener {
            vm.audio.setSustain(!vm.audio.sustainPedal)
            updateSus()
        }
        findViewById<Button>(R.id.btn_panic_notes).setOnClickListener {
            vm.audio.panic()
            showToast("All notes off")
        }

        val groups = findViewById<LinearLayout>(R.id.dsp_slider_groups)
        groups.removeAllViews()

        addDspGroup(groups, "MASTER & PITCH", listOf(
            DspSlider("Master Vol", 0, 100, (vm.audio.masterVol * 100).toInt(), { "$it%" }) { vm.audio.masterVol = it / 100f },
            DspSlider("Octave Shift", -3, 3, vm.audio.octaveShift, { if (it > 0) "+$it" else "$it" }) { vm.audio.octaveShift = it },
            DspSlider("Transpose", -12, 12, vm.audio.transpose, { if (it > 0) "+$it" else "$it" }) { vm.audio.transpose = it },
            DspSlider("Fine Tune", -100, 100, vm.audio.fineTuneCents, { "${it}c" }) { vm.audio.fineTuneCents = it },
            DspSlider("Stereo Pan", -100, 100, (vm.audio.stereoPan * 100).toInt(), { if (it == 0) "C" else if (it < 0) "L${-it}" else "R$it" }) { vm.audio.stereoPan = it / 100f }
        ))

        addDspGroup(groups, "ADSR ENVELOPE", listOf(
            DspSlider("Attack", 1, 150, (vm.audio.globalAttack * 100).toInt(), { "${"%.2f".format(it / 100f)}s" }) { vm.audio.useGlobalAdsrOverride = true; vm.audio.globalAttack = it / 100f },
            DspSlider("Decay", 5, 250, (vm.audio.globalDecay * 100).toInt(), { "${"%.2f".format(it / 100f)}s" }) { vm.audio.useGlobalAdsrOverride = true; vm.audio.globalDecay = it / 100f },
            DspSlider("Sustain", 0, 100, (vm.audio.globalSustain * 100).toInt(), { "$it%" }) { vm.audio.useGlobalAdsrOverride = true; vm.audio.globalSustain = it / 100f },
            DspSlider("Release", 5, 300, (vm.audio.globalRelease * 100).toInt(), { "${"%.2f".format(it / 100f)}s" }) { vm.audio.useGlobalAdsrOverride = true; vm.audio.globalRelease = it / 100f }
        ))

        addDspGroup(groups, "FILTER & 3-BAND EQ", listOf(
            DspSlider("Cutoff", 200, 18000, vm.audio.filterCutoff.toInt(), { if (it >= 1000) "${"%.1f".format(it / 1000f)}k" else "${it}Hz" }) { vm.audio.filterCutoff = it.toFloat() },
            DspSlider("Resonance", 10, 120, (vm.audio.filterResonance * 10).toInt(), { "${"%.1f".format(it / 10f)}" }) { vm.audio.filterResonance = it / 10f },
            DspSlider("Bass EQ", -12, 12, vm.audio.eqLowDb.toInt(), { "${it}dB" }) { vm.audio.eqLowDb = it.toFloat() },
            DspSlider("Mid EQ", -12, 12, vm.audio.eqMidDb.toInt(), { "${it}dB" }) { vm.audio.eqMidDb = it.toFloat() },
            DspSlider("Treble EQ", -12, 12, vm.audio.eqHighDb.toInt(), { "${it}dB" }) { vm.audio.eqHighDb = it.toFloat() }
        ))

        addDspGroup(groups, "EFFECTS & EXPRESSION", listOf(
            DspSlider("Reverb Mix", 0, 100, (vm.audio.reverbMix * 100).toInt(), { "$it%" }) { vm.audio.reverbMix = it / 100f },
            DspSlider("Delay Mix", 0, 100, (vm.audio.delayMix * 100).toInt(), { "$it%" }) { vm.audio.delayMix = it / 100f },
            DspSlider("Chorus / Mod", 0, 100, (vm.audio.chorusMix * 100).toInt(), { "$it%" }) { vm.audio.chorusMix = it / 100f },
            DspSlider("Drive / Warmth", 0, 100, (vm.audio.driveAmount * 100).toInt(), { "$it%" }) { vm.audio.driveAmount = it / 100f }
        ))
    }

    private data class DspSlider(
        val name: String,
        val minVal: Int,
        val maxVal: Int,
        val initial: Int,
        val fmt: (Int) -> String,
        val onChange: (Int) -> Unit
    )

    private fun addDspGroup(parent: LinearLayout, title: String, sliders: List<DspSlider>) {
        val d = resources.displayMetrics.density
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_studio_card)
            setPadding((8 * d).toInt(), (6 * d).toInt(), (8 * d).toInt(), (6 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (8 * d).toInt()
            }
        }
        card.addView(TextView(this).apply {
            text = title
            setTextColor(vm.currentTheme.accent)
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, (4 * d).toInt())
        })

        sliders.forEach { s ->
            val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val tvLabel = TextView(this).apply {
                text = s.name
                setTextColor(vm.currentTheme.textSecondary)
                textSize = 11f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tvVal = TextView(this).apply {
                text = s.fmt(s.initial)
                setTextColor(vm.currentTheme.textPrimary)
                typeface = Typeface.MONOSPACE
                textSize = 10.5f
            }
            header.addView(tvLabel)
            header.addView(tvVal)
            card.addView(header)

            val seek = SeekBar(this).apply {
                max = s.maxVal - s.minVal
                progress = (s.initial - s.minVal).coerceIn(0, max)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (fromUser) {
                            val real = s.minVal + progress
                            tvVal.text = s.fmt(real)
                            s.onChange(real)
                        }
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            }
            card.addView(seek)
        }
        parent.addView(card)
    }

    private fun setupScreenTabs() {
        screenTabsContainer.removeAllViews()
        val d = resources.displayMetrics.density
        StudioScreen.entries.filter { it != StudioScreen.SETTINGS }.forEach { scr ->
            val active = scr == vm.activeScreen
            val tab = Button(this).apply {
                text = scr.title
                isAllCaps = false
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                setBackgroundResource(if (active) R.drawable.bg_tab_active else R.drawable.bg_tab_inactive)
                setTextColor(if (active) vm.currentTheme.accent else vm.currentTheme.textSecondary)
                minHeight = (30 * d).toInt()
                setPadding((10 * d).toInt(), 0, (10 * d).toInt(), 0)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (30 * d).toInt()).apply {
                    marginEnd = (4 * d).toInt()
                }
                setOnClickListener { navigateTo(scr) }
            }
            screenTabsContainer.addView(tab)
        }
    }

    private fun navigateTo(screen: StudioScreen) {
        vm.activeScreen = screen
        setupScreenTabs()
        when (screen) {
            StudioScreen.PIANO -> instrumentRenderer.renderPiano(screenStageContainer)
            StudioScreen.HARMONIUM -> instrumentRenderer.renderHarmonium(screenStageContainer)
            StudioScreen.VIOLIN -> instrumentRenderer.renderViolin(screenStageContainer)
            StudioScreen.GUITAR -> instrumentRenderer.renderGuitar(screenStageContainer)
            StudioScreen.FLUTE -> instrumentRenderer.renderFlute(screenStageContainer)
            StudioScreen.TABLA -> instrumentRenderer.renderTabla(screenStageContainer)
            else -> modulesRenderer.render(screen, screenStageContainer)
        }
    }

    private fun setupBottomDock() {
        buildDockTabs()
        btnDockCollapse.setOnClickListener {
            vm.dockExpanded = !vm.dockExpanded
            syncDockVisibility()
        }
    }

    private fun buildDockTabs() {
        dockTabsContainer.removeAllViews()
        val d = resources.displayMetrics.density
        val defs = listOf(
            DockTab.SEQUENCER to getString(R.string.dock_sequencer),
            DockTab.MIXER to getString(R.string.dock_mixer),
            DockTab.CHORDS to getString(R.string.dock_chords),
            DockTab.VISUALIZER to getString(R.string.dock_visualizer),
            DockTab.RECORDINGS to getString(R.string.dock_recordings, vm.recordings.size)
        )
        defs.forEach { (tab, title) ->
            val active = vm.activeDock == tab && vm.dockExpanded
            val b = Button(this).apply {
                text = title
                isAllCaps = false
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setBackgroundResource(if (active) R.drawable.bg_tab_active else R.drawable.bg_tab_inactive)
                setTextColor(if (active) vm.currentTheme.accent else vm.currentTheme.textSecondary)
                minHeight = (28 * d).toInt()
                setPadding((8 * d).toInt(), 0, (8 * d).toInt(), 0)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (28 * d).toInt()).apply {
                    marginEnd = (4 * d).toInt()
                }
                setOnClickListener {
                    vm.activeDock = tab
                    vm.dockExpanded = true
                    syncDockVisibility()
                }
            }
            dockTabsContainer.addView(b)
        }
    }

    private fun syncDockVisibility() {
        dockBodyContainer.visibility = if (vm.dockExpanded) View.VISIBLE else View.GONE
        btnDockCollapse.text = if (vm.dockExpanded) "▼" else "▲"
        buildDockTabs()
        if (vm.dockExpanded) {
            renderDock(vm.activeDock)
        }
    }

    private fun renderDock(tab: DockTab) {
        dockRenderer.render(tab, dockBodyContainer)
    }

    private fun applyStudioTheme(refreshContent: Boolean = true) {
        val t = vm.currentTheme
        rootContainer.setBackgroundColor(t.bgApp)
        topbarScroll.setBackgroundColor(t.bgPanel)
        findViewById<View>(R.id.left_panel_root).setBackgroundColor(t.bgPanel)
        findViewById<View>(R.id.right_panel_root).setBackgroundColor(t.bgPanel)
        findViewById<View>(R.id.main_workspace_root).setBackgroundColor(t.bgApp)
        findViewById<View>(R.id.bottom_dock_root).setBackgroundColor(t.bgPanel)
        findViewById<TextView>(R.id.tv_brand_label).setTextColor(t.accent)
        tvInstCount.setTextColor(t.accent)
        setupScreenTabs()
        setupRightDspPanel()
        refreshInstrumentCatalog()
        buildDockTabs()
        if (refreshContent) {
            navigateTo(vm.activeScreen)
            if (vm.dockExpanded) renderDock(vm.activeDock)
        }
    }

    private fun handleMicTunerClick(readoutTv: TextView) {
        pendingMicReadout = readoutTv
        if (vm.micTuner.isRunning) {
            vm.micTuner.stop()
            readoutTv.text = "Standby"
            navigateTo(StudioScreen.TOOLS)
            return
        }
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            toggleMicTuner(readoutTv)
        } else {
            requestMicPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun toggleMicTuner(readoutTv: TextView?) {
        vm.micTuner.start(vm.audio.a4Tuning) { reading ->
            runOnUiThread {
                readoutTv?.text = reading
            }
        }
        showToast("Live Mic Pitch Detector active")
    }

    private fun startLiveUiLoop() {
        meterJob?.cancel()
        meterJob = lifecycleScope.launch {
            while (isActive) {
                stereoMeter.leftLevel = (vm.audio.peakLeft * 1.45f).coerceIn(0f, 1f)
                stereoMeter.rightLevel = (vm.audio.peakRight * 1.45f).coerceIn(0f, 1f)
                tvVoiceCounter.text = "${vm.audio.activeVoiceCount}/${vm.audio.performanceProfile.maxVoices}"

                if (vm.isRecording) {
                    val elapsed = (System.currentTimeMillis() - vm.recordStartMs) / 1000f
                    tvRecTimer.text = "00:${"%04.1f".format(elapsed)}"
                }

                dockRenderer.activeSpectrumView?.let { viz ->
                    viz.waveform = vm.audio.waveformBuffer
                    viz.spectrum = vm.audio.spectrumBins
                    viz.invalidate()
                }
                delay(33L)
            }
        }
    }

    private fun showToast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private inner class InstrumentListAdapter : BaseAdapter() {
        override fun getCount(): Int = filteredInstruments.size
        override fun getItem(position: Int): InstrumentDef = filteredInstruments[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val row = convertView ?: LayoutInflater.from(this@MainActivity)
                .inflate(R.layout.item_instrument_row, parent, false)
            val inst = filteredInstruments[position]
            val active = inst.id == vm.currentInstrument.id
            val isFav = vm.registry.favorites.contains(inst.id)

            val tvName = row.findViewById<TextView>(R.id.tv_inst_name)
            val tvBadge = row.findViewById<TextView>(R.id.tv_inst_badge)
            val tvFav = row.findViewById<TextView>(R.id.tv_inst_fav)

            row.setBackgroundResource(if (active) R.drawable.bg_tab_active else R.drawable.bg_studio_card)
            tvName.text = inst.name
            tvName.setTextColor(if (active) vm.currentTheme.accent else vm.currentTheme.textPrimary)
            tvBadge.text = inst.badge.uppercase()
            tvFav.text = if (isFav) "★" else "☆"
            tvFav.setTextColor(if (isFav) 0xFFFBBF24.toInt() else vm.currentTheme.textMuted)

            row.setOnClickListener { onInstrumentSelected(inst.id) }
            tvFav.setOnClickListener {
                vm.toggleFavorite(inst.id)
                refreshInstrumentCatalog()
            }
            return row
        }
    }
}
