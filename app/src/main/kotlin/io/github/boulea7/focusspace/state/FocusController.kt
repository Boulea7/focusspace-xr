package io.github.boulea7.focusspace.state

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import io.github.boulea7.focusspace.audio.SoundscapeMixer
import io.github.boulea7.focusspace.audio.StageCuePlayer
import io.github.boulea7.focusspace.audio.WoodfishPlayer
import io.github.boulea7.focusspace.breath.BreathFrame
import io.github.boulea7.focusspace.breath.BreathTimeline
import io.github.boulea7.focusspace.core.Clock
import io.github.boulea7.focusspace.core.DateKeys
import io.github.boulea7.focusspace.core.DemoDataSeeder
import io.github.boulea7.focusspace.core.ExecutorFlushScheduler
import io.github.boulea7.focusspace.core.FishStats
import io.github.boulea7.focusspace.core.FocusLogRepository
import io.github.boulea7.focusspace.core.FocusLogStore
import io.github.boulea7.focusspace.core.FocusRules
import io.github.boulea7.focusspace.core.FocusSettings
import io.github.boulea7.focusspace.core.FocusSession
import io.github.boulea7.focusspace.core.PomodoroEngine
import io.github.boulea7.focusspace.core.PomodoroEvent
import io.github.boulea7.focusspace.core.PomodoroStatus
import io.github.boulea7.focusspace.core.SessionKind
import io.github.boulea7.focusspace.core.SoundChannel
import io.github.boulea7.focusspace.core.StatsSnapshotCache
import io.github.boulea7.focusspace.core.SystemClock
import io.github.boulea7.focusspace.core.WoodfishTimbre
import io.github.boulea7.focusspace.data.FocusSettingsStore
import io.github.boulea7.focusspace.i18n.FocusI18n
import io.github.boulea7.focusspace.tokens.FocusTokens
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * The single process-level state controller for FocusSpace (SPEC §6 / §11.2).
 *
 * Owns the one [PomodoroEngine], the [FocusLogRepository] + atomic JSON store,
 * the [FishStats] aggregator, the settings store and all audio players. Every
 * spatial surface (W1 desk, W2 stats window, settings Subwindow, Augment
 * capsule) collects [state] and sends intents here; no Composable or second
 * singleton holds timer / count state.
 *
 * Threading: all public intents and the 200 ms [Handler] tick run on the main
 * thread; log writes are coalesced onto a daemon single-thread executor by
 * [FocusLogRepository]. Audio players are application-context singletons.
 */
class FocusController private constructor(
    private val appContext: Context,
    // Production uses the wall clock; the JVM screenshot fixtures inject a
    // deterministic [Clock] so sample sessions / break phases are reproducible.
    private val clock: Clock = SystemClock,
) {

    private val settingsStore = FocusSettingsStore(appContext)

    @Volatile
    var settings: FocusSettings = settingsStore.load()
        private set

    private val logDir: File = File(appContext.filesDir, "focusspace").apply { mkdirs() }
    private val logStore = FocusLogStore(File(logDir, FOCUS_LOG_FILE), clock)
    private val flushScheduler = ExecutorFlushScheduler.singleThreadDaemon("focusspace-log-io")
    private val repository = FocusLogRepository(logStore, clock, flushScheduler)

    private val engine = PomodoroEngine(settings.focusConfig(), clock)
    private var fish = FishStats(
        initialTapsByDate = repository.log.fishTapsByDate,
        initialBestComboByDate = repository.log.bestComboByDate,
        clock = clock,
    )

    // Memoizes the full-log stats aggregation across the 200 ms ticks; see
    // StatsSnapshotCache for the 30-minute soak audit rationale.
    private val statsSnapshotCache = StatsSnapshotCache()

    private val mixer = SoundscapeMixer(appContext)
    private val woodfish = WoodfishPlayer(appContext)
    private val cues = StageCuePlayer(appContext)

    private val mainHandler = Handler(Looper.getMainLooper())
    private val tickRunnable = object : Runnable {
        override fun run() {
            try {
                tick()
            } catch (t: Throwable) {
                Log.e(TAG, "tick failed", t)
            }
            mainHandler.postDelayed(this, FocusTokens.StageTickMs)
        }
    }

    // ---- UI routing / transient runtime state (mirrored into FocusUiState) ----
    private var settingsOpen: Boolean = false
    private var confirmEndOpen: Boolean = false
    private var clearStatsConfirmOpen: Boolean = false
    private var demoSeedConfirmOpen: Boolean = false
    private var statsOpen: Boolean = false
    // The versioned 5-step tour shows on first launch (coach_tour_seen_v2);
    // coachStep is the 0-based page index shared into FocusUiState.
    private var coachVisible: Boolean = !settingsStore.isCoachTourSeenV2()
    private var coachStep: Int = 0
    private var bannerDismissed: Boolean = false
    private var breathActive: Boolean = settings.breathEnabledDefault

    private var lastSignal: StageSignal? = null
    private var signalSeq: Long = 0L
    private var fishTapSeq: Long = 0L
    private var lastFishCombo: Int = 0
    private var lastFishTapAtMs: Long = 0L
    private var blockFishTaps: Int = 0

    /**
     * Last breathing phase key (`mode:phaseIndex:phase`) used to fire the phase
     * switch bell (SPEC §5.8.2 / §11.2). Null until the first frame of a
     * breathing session is observed, so entering a break / toggling the guide
     * never rings for the opening phase; only real phase transitions ring.
     */
    private var lastBreathPhaseKey: String? = null

    /** Registered by the W1 composable with its LocalSpatialNavigator to close W2 on back. */
    var statsCloseAction: (() -> Unit)? = null

    private val _state = MutableStateFlow(buildState(clock.nowMillis()))
    val state: StateFlow<FocusUiState> = _state.asStateFlow()

    init {
        FocusI18n.setLanguage(settings.locale)
        engine.updateConfig(settings.focusConfig())
        mixer.focusRegainHandler = {
            // Audio focus returned after a transient loss: restore the enabled mix.
            runCatching { mixer.syncFromSettings(settings, fade = true) }
        }
        mixer.permanentLossHandler = { disableAllSoundChannels() }
    }

    /** Start the 200 ms render tick. Called once from [FocusApplication]. */
    fun start() {
        mainHandler.removeCallbacks(tickRunnable)
        mainHandler.post(tickRunnable)
        publish()
    }

    /**
     * Screenshot-fixture hook: run one synchronous tick against the injected
     * [clock] — the exact body of the production 200 ms Handler runnable. The
     * JVM screenshot tests drive real focus/break transitions and breath frames
     * deterministically this way instead of waiting on wall time or a Looper.
     */
    internal fun tickOnceForScreenshot() {
        tick()
    }

    // ==================================================================
    // Tick + engine events
    // ==================================================================

    private fun tick() {
        val now = clock.nowMillis()
        val events = engine.tick(now)
        if (events.isNotEmpty()) handleEngineEvents(events)
        publish(now)
        detectBreathPhaseCue(_state.value.breathFrame)
    }

    /**
     * Play the gentle phase-switch bell when the breathing guide moves to a new
     * phase (same pure-frame key tracking as the vendored Cloudbreath kernel).
     * A null frame (not on a break or guide off) clears the tracking so the next
     * breathing session starts silently at its first phase.
     */
    private fun detectBreathPhaseCue(frame: BreathFrame?) {
        if (frame == null) {
            lastBreathPhaseKey = null
            return
        }
        val key = "${frame.mode.id}:${frame.phaseIndex}:${frame.phase.name}"
        val previous = lastBreathPhaseKey
        lastBreathPhaseKey = key
        if (previous != null && previous != key && settings.cueSoundEnabled) {
            runCatching { cues.playBell(settings.cueVolume) }
        }
    }

    private fun handleEngineEvents(events: List<PomodoroEvent>) {
        for (event in events) {
            when (event) {
                is PomodoroEvent.BlockCompleted -> {
                    repository.appendSession(enrichSession(event.session))
                    if (event.nextBlockKind != null) {
                        // Natural focus completion -> the engine auto-started a break.
                        if (settings.cueSoundEnabled) cues.playJingle(settings.cueVolume)
                        breathActive = settings.breathEnabledDefault
                        // Fresh break: the opening breath phase must not ring.
                        lastBreathPhaseKey = null
                        emitSignal(
                            StageSignal.FocusCompleted(
                                session = event.session,
                                nextBlockKind = event.nextBlockKind,
                                seq = ++signalSeq,
                            ),
                        )
                    } else {
                        // A break finished naturally -> READY with cadence advanced.
                        if (settings.cueSoundEnabled) cues.playBell(settings.cueVolume)
                        breathActive = false
                        lastBreathPhaseKey = null
                        emitSignal(StageSignal.BreakCompleted(event.session, ++signalSeq))
                    }
                }

                is PomodoroEvent.FocusEndedEarly -> {
                    repository.appendSession(enrichSession(event.session))
                    emitSignal(StageSignal.EarlyEnded(event.session, ++signalSeq))
                }

                is PomodoroEvent.BreakSkipped -> {
                    repository.appendSession(event.session)
                    breathActive = false
                    lastBreathPhaseKey = null
                    emitSignal(StageSignal.BreakSkipped(event.session, ++signalSeq))
                }
            }
        }
    }

    private fun emitSignal(signal: StageSignal) {
        lastSignal = signal
    }

    /** Attach the current sound-volume snapshot and this block's fish taps to a record. */
    private fun enrichSession(session: FocusSession): FocusSession {
        val soundSnapshot = SoundChannel.IDS.associateWith { id ->
            settings.soundVolume(SoundChannel.fromId(id)!!)
        }
        val fishTaps = if (session.kind == SessionKind.FOCUS) blockFishTaps else 0
        return session.copy(soundChannels = soundSnapshot, fishTaps = fishTaps)
    }

    // ==================================================================
    // Pomodoro intents
    // ==================================================================

    fun startFocus() {
        if (engine.state.status != PomodoroStatus.READY) return
        val now = clock.nowMillis()
        engine.start(now)
        blockFishTaps = 0
        confirmEndOpen = false
        runCatching { mixer.syncFromSettings(settings, fade = true) }
        publish(now)
    }

    fun pauseFocus() {
        if (engine.state.status != PomodoroStatus.RUNNING) return
        engine.pause(clock.nowMillis())
        runCatching { mixer.pauseAll() }
        publish()
    }

    fun resumeFocus() {
        if (engine.state.status != PomodoroStatus.PAUSED) return
        engine.resume(clock.nowMillis())
        runCatching { mixer.syncFromSettings(settings, fade = true) }
        publish()
    }

    fun requestEndConfirm() {
        val block = engine.state.block
        val active = engine.state.status == PomodoroStatus.RUNNING ||
            engine.state.status == PomodoroStatus.PAUSED
        if (active && block?.kind == SessionKind.FOCUS) {
            confirmEndOpen = true
            publish()
        }
    }

    fun cancelEndConfirm() {
        if (!confirmEndOpen) return
        confirmEndOpen = false
        publish()
    }

    fun confirmEndEarly() {
        val events = engine.endFocusEarly(clock.nowMillis())
        confirmEndOpen = false
        handleEngineEvents(events)
        publish()
    }

    fun skipBreak() {
        val events = engine.skipBreak(clock.nowMillis())
        handleEngineEvents(events)
        publish()
    }

    fun dismissCompletion() {
        if (engine.state.lastCompletedFocus == null) return
        engine.clearCompletionNotice()
        publish()
    }

    // ==================================================================
    // Woodfish intents
    // ==================================================================

    /** One woodfish tap from any channel (gaze-pinch / controller / K / Space). */
    fun tapWoodfish() {
        val now = clock.nowMillis()
        val result = fish.tap(now)
        lastFishCombo = result.combo
        lastFishTapAtMs = now
        fishTapSeq += 1L
        blockFishTaps += 1
        repository.updateFishAggregates(fish.tapsByDateSnapshot, fish.bestComboByDateSnapshot)
        if (settings.woodfishSoundEnabled) {
            runCatching { woodfish.play(settings.woodfishTimbre) }
        }
        publish(now)
    }

    fun setFishScale(scale: Double) {
        updateSettings { it.copy(fishScale = FocusRules.clampFishScale(scale)) }
    }

    /** Keyboard `[` / `]` and A− / A+ buttons; step 0.05. */
    fun adjustFishScale(delta: Double) {
        setFishScale(settings.fishScale + delta)
    }

    /** Two-finger / two-hand transform gesture: multiplicative zoom, clamped. */
    fun zoomFishScale(zoomFactor: Float) {
        val next = (settings.fishScale * zoomFactor.toDouble())
            .coerceIn(FocusRules.FISH_SCALE_MIN, FocusRules.FISH_SCALE_MAX)
        setFishScale(next)
    }

    fun setTimbre(timbre: WoodfishTimbre) {
        updateSettings { it.copy(woodfishTimbre = timbre) }
        // SPEC §5.5.4: switching timbre previews one tap (sound only, no count).
        // The woodfish mute switch gates the preview too; updateSettings has
        // already replaced `settings` with the fresh snapshot.
        if (settings.woodfishSoundEnabled) {
            runCatching { woodfish.play(timbre) }
        }
    }

    // ==================================================================
    // Soundscape intents
    // ==================================================================

    fun setSoundChannelEnabled(channel: SoundChannel, enabled: Boolean) {
        val next = settings.withSoundChannel(channel, enabled = enabled)
        settings = next
        settingsStore.save(next)
        runCatching { mixer.setChannelEnabled(channel, enabled, next.soundVolume(channel)) }
        publish()
    }

    fun setSoundChannelVolume(channel: SoundChannel, volume: Double) {
        val next = settings.withSoundChannel(channel, volume = volume)
        settings = next
        settingsStore.save(next)
        runCatching { mixer.setChannelVolume(channel, next.soundVolume(channel)) }
        publish()
    }

    /** Audio focus permanent loss: switch every channel off and persist. */
    private fun disableAllSoundChannels() {
        val next = settings.copy(
            soundEnabled = SoundChannel.IDS.associateWith { false },
        ).normalized()
        settings = next
        settingsStore.save(next)
        publish()
    }

    // ==================================================================
    // Settings intents
    // ==================================================================

    fun setLocale(locale: io.github.boulea7.focusspace.core.AppLanguage) {
        updateSettings { it.copy(locale = locale) }
    }

    fun toggleLocale() {
        val next = if (settings.locale == io.github.boulea7.focusspace.core.AppLanguage.ZH_CN) {
            io.github.boulea7.focusspace.core.AppLanguage.EN_US
        } else {
            io.github.boulea7.focusspace.core.AppLanguage.ZH_CN
        }
        setLocale(next)
    }

    fun selectPreset(presetId: String) {
        updateSettings { it.copy(focusPresetId = presetId) }
    }

    fun setCustomFocusMin(minutes: Int) {
        updateSettings { it.copy(customFocusMin = FocusRules.clampFocusMinutes(minutes)) }
    }

    fun setCustomShortMin(minutes: Int) {
        updateSettings { it.copy(customShortMin = FocusRules.clampShortBreakMinutes(minutes)) }
    }

    fun setRoundsBeforeLong(rounds: Int) {
        updateSettings { it.copy(roundsBeforeLong = FocusRules.normalizeRoundsBeforeLong(rounds)) }
    }

    fun setLongBreakEnabled(enabled: Boolean) {
        updateSettings { it.copy(longBreakEnabled = enabled) }
    }

    fun setLongBreakMin(minutes: Int) {
        updateSettings { it.copy(longBreakMin = FocusRules.clampLongBreakMinutes(minutes)) }
    }

    fun setReduceTransparency(enabled: Boolean) = updateSettings { it.copy(reduceTransparency = enabled) }

    fun setTextScale(scale: Double) =
        updateSettings { it.copy(textScale = FocusRules.clampTextScale(scale)) }

    fun setReduceMotion(enabled: Boolean) = updateSettings { it.copy(reduceMotion = enabled) }

    fun setHapticsEnabled(enabled: Boolean) = updateSettings { it.copy(hapticsEnabled = enabled) }

    fun setCueSoundEnabled(enabled: Boolean) = updateSettings { it.copy(cueSoundEnabled = enabled) }

    /** Independent persistent mute for the woodfish tap / timbre-preview sound. */
    fun setWoodfishSoundEnabled(enabled: Boolean) =
        updateSettings { it.copy(woodfishSoundEnabled = enabled) }

    fun setCueVolume(volume: Double) =
        updateSettings { it.copy(cueVolume = FocusRules.clampVolume(volume)) }

    fun setBreathDefaultEnabled(enabled: Boolean) =
        updateSettings { it.copy(breathEnabledDefault = enabled) }

    fun setBreathMode(modeId: String) = updateSettings { it.copy(breathModeId = modeId) }.also {
        // Mode change restarts phase tracking; the new mode's opening phase is silent.
        lastBreathPhaseKey = null
    }

    /** Runtime breathing toggle for the current break (does not change the default). */
    fun setBreathActive(active: Boolean) {
        breathActive = active
        // Re-anchoring on the current phase means toggling the guide on never
        // plays a cue for the phase already in progress.
        lastBreathPhaseKey = null
        publish()
    }

    private fun updateSettings(transform: (FocusSettings) -> FocusSettings) {
        val next = transform(settings).normalized()
        settings = next
        settingsStore.save(next)
        FocusI18n.setLanguage(next.locale)
        engine.updateConfig(next.focusConfig())
        publish()
    }

    // ==================================================================
    // Surface routing + back stack
    // ==================================================================

    fun openSettings() {
        settingsOpen = true
        publish()
    }

    fun closeSettings() {
        settingsOpen = false
        publish()
    }

    fun openStats() {
        statsOpen = true
        publish()
    }

    fun onStatsOpened() {
        statsOpen = true
        publish()
    }

    fun onStatsClosed() {
        if (!statsOpen) return
        statsOpen = false
        publish()
    }

    // ==================================================================
    // First-run 5-step coach tour (coach_seen_v2)
    // ==================================================================

    /** Advance the paginated tour one page (clamped at the last page). */
    fun nextCoachStep() {
        if (!coachVisible) return
        if (coachStep < COACH_LAST_STEP) {
            coachStep += 1
            publish()
        }
    }

    /** Go back one tour page; no-op on the first page. */
    fun prevCoachStep() {
        if (!coachVisible) return
        if (coachStep > 0) {
            coachStep -= 1
            publish()
        }
    }

    /** Dismiss the tour via Skip / Esc-on-first-page and persist seen v2. */
    fun skipCoachTour() {
        coachVisible = false
        coachStep = 0
        settingsStore.setCoachTourSeenV2(true)
        publish()
    }

    /** Last-page primary action: persist dismissal and start the first focus. */
    fun finishCoachTourAndStart() {
        coachVisible = false
        coachStep = 0
        settingsStore.setCoachTourSeenV2(true)
        publish()
        startFocus()
    }

    /** Settings「重新查看首次引导」: close settings and reopen at page one. */
    fun replayCoach() {
        settingsOpen = false
        coachStep = 0
        coachVisible = true
        publish()
    }

    /**
     * Legacy hint dismissal kept for the screenshot fixtures / older call
     * sites; the paginated tour's skip path is the v2 persistence entry.
     */
    fun dismissCoach() {
        skipCoachTour()
    }

    fun dismissRecoveryBanner() {
        bannerDismissed = true
        publish()
    }

    fun requestClearStats() {
        clearStatsConfirmOpen = true
        publish()
    }

    fun cancelClearStats() {
        clearStatsConfirmOpen = false
        publish()
    }

    fun confirmClearStats() {
        repository.clearAllStats()
        fish = FishStats()
        lastFishCombo = 0
        lastFishTapAtMs = 0L
        blockFishTaps = 0
        clearStatsConfirmOpen = false
        publish()
    }

    /** Open the「载入演示数据」confirmation card in the Settings data section. */
    fun requestDemoSeed() {
        demoSeedConfirmOpen = true
        publish()
    }

    fun cancelDemoSeed() {
        if (!demoSeedConfirmOpen) return
        demoSeedConfirmOpen = false
        publish()
    }

    /**
     * Replace all statistics with the deterministic 28-day demo library
     * ([DemoDataSeeder], the same 128 min / 6 tomatoes / 28 days / 36 taps
     * headline as the store frames). The repository is rewritten first, then
     * the in-memory [FishStats] accumulator is rebuilt from the new log maps:
     * otherwise the next [tapWoodfish] would merge a stale empty snapshot and
     * overwrite the seeded per-day fish totals (today would fall back to 1).
     * Language and preferences are untouched.
     */
    fun confirmDemoSeed() {
        repository.clearAllStats()
        val anchor = DateKeys.localDate(clock.nowMillis())
        val library = DemoDataSeeder.build(anchor)
        library.sessions.forEach { session -> repository.appendSession(session) }
        repository.updateFishAggregates(library.fishTapsByDate, library.bestComboByDate)
        fish = FishStats(
            initialTapsByDate = repository.log.fishTapsByDate,
            initialBestComboByDate = repository.log.bestComboByDate,
            clock = clock,
        )
        lastFishCombo = 0
        lastFishTapAtMs = 0L
        blockFishTaps = 0
        demoSeedConfirmOpen = false
        publish()
    }

    /**
     * Unified Android 13+ OnBackInvoked / Esc / controller B-Y router
     * (SPEC §5.9 priority). Returns true when the back was consumed.
     */
    fun handleBack(): Boolean {
        // 1. Independent stats window.
        if (statsOpen) {
            val action = statsCloseAction
            if (action != null) {
                action()
            } else {
                statsOpen = false
                publish()
            }
            return true
        }
        // 1b. First-run coach tour: Esc / B steps back one page; on the first
        // page it skips and persists the v2 seen flag.
        if (coachVisible) {
            if (coachStep > 0) {
                coachStep -= 1
                publish()
            } else {
                skipCoachTour()
            }
            return true
        }
        // 2. Clear-stats confirmation (modal above settings).
        if (clearStatsConfirmOpen) {
            clearStatsConfirmOpen = false
            publish()
            return true
        }
        // 2b. Demo-data seed confirmation (same modal layer as clear stats).
        if (demoSeedConfirmOpen) {
            demoSeedConfirmOpen = false
            publish()
            return true
        }
        // 3. Settings Subwindow.
        if (settingsOpen) {
            settingsOpen = false
            publish()
            return true
        }
        // 4. End-session confirmation card.
        if (confirmEndOpen) {
            confirmEndOpen = false
            publish()
            return true
        }
        // 5. Completion panel -> dismiss to the break / ready view.
        if (engine.state.lastCompletedFocus != null) {
            dismissCompletion()
            return true
        }
        // 6. Active focus block: back opens the end confirmation (no silent exit).
        val block = engine.state.block
        val active = engine.state.status == PomodoroStatus.RUNNING ||
            engine.state.status == PomodoroStatus.PAUSED
        if (active && block?.kind == SessionKind.FOCUS) {
            requestEndConfirm()
            return true
        }
        // 7. Root READY page: let the Activity finish.
        return false
    }

    // ==================================================================
    // Lifecycle (Application activity callbacks)
    // ==================================================================

    fun onActivityStopped() {
        runCatching { mixer.pauseAll() }
        // Force the coalesced log to disk on the single IO thread and wait
        // briefly; never run the tmp/fsync/backup/rename write on the main thread.
        runCatching { flushScheduler.submitAndAwait { repository.flush() } }
    }

    fun onActivityStarted() {
        // Returning to the foreground while a block runs restores the enabled mix.
        if (engine.state.status == PomodoroStatus.RUNNING) {
            runCatching { mixer.syncFromSettings(settings, fade = true) }
        }
    }

    fun flushToDisk() {
        runCatching { flushScheduler.submitAndAwait { repository.flush() } }
    }

    fun release() {
        mainHandler.removeCallbacks(tickRunnable)
        runCatching { mixer.release() }
        runCatching { woodfish.release() }
        runCatching { cues.release() }
        runCatching { flushScheduler.shutdown() }
        runCatching { repository.flush() }
    }

    // ==================================================================
    // State snapshot
    // ==================================================================

    private fun publish(now: Long = clock.nowMillis()) {
        _state.value = buildState(now)
    }

    private fun buildState(now: Long): FocusUiState {
        val frame = engine.frame(now)
        val logData = repository.log
        // Cached across ticks with the same log document + local day; the
        // snapshot value is immutable and shared safely by every surface.
        val statsSnapshot = statsSnapshotCache.snapshot(logData, now)
        val comboDisplay = if (
            lastFishTapAtMs > 0L &&
            FishStats.isComboWindowActive(lastFishTapAtMs, now)
        ) {
            lastFishCombo
        } else {
            0
        }
        val breathFrame = if (
            breathActive &&
            frame.kind != null &&
            frame.kind != SessionKind.FOCUS &&
            frame.plannedMs > 0L
        ) {
            BreathTimeline.frame(settings.breathMode(), frame.activeElapsedMs, frame.plannedMs)
        } else {
            null
        }
        val recoveryCode = if (bannerDismissed) null else repository.recoveryHint
        return FocusUiState(
            nowMs = now,
            settings = settings,
            frame = frame,
            stats = statsSnapshot,
            log = logData,
            fishComboDisplay = comboDisplay,
            fishTapSeq = fishTapSeq,
            settingsOpen = settingsOpen,
            confirmEndOpen = confirmEndOpen,
            clearStatsConfirmOpen = clearStatsConfirmOpen,
            demoSeedConfirmOpen = demoSeedConfirmOpen,
            statsOpen = statsOpen,
            coachVisible = coachVisible,
            coachStep = coachStep,
            breathActive = breathActive,
            breathFrame = breathFrame,
            completion = engine.state.lastCompletedFocus,
            signal = lastSignal,
            signalSeq = signalSeq,
            recoveryCode = recoveryCode,
        )
    }

    companion object {
        const val FOCUS_STATS_WINDOW_ID: String = "focus_stats"
        private const val FOCUS_LOG_FILE: String = "focus-log.json"
        private const val TAG: String = "FocusController"
        /** Zero-based index of the fifth and final coach page. */
        private const val COACH_LAST_STEP: Int = 4

        @Volatile
        private var instance: FocusController? = null

        /** Create (once) and start the process-wide controller from [FocusApplication]. */
        fun start(application: Application): FocusController =
            instance ?: synchronized(this) {
                instance ?: FocusController(application.applicationContext).also {
                    instance = it
                    it.start()
                }
            }

        /** The shared singleton; only valid after [start]. */
        val shared: FocusController
            get() = instance ?: error("FocusController.start() was not called")

        /**
         * Build a standalone controller for the JVM screenshot tests with an
         * injectable [Clock]. Unlike [start] this does not install the process
         * singleton and does not post the 200 ms tick loop; the fixtures drive
         * transitions via [FocusController.tickOnceForScreenshot]. The Android
         * context is the Robolectric Application, so SharedPreferences,
         * filesDir and the audio shadow pipeline are the real ones.
         */
        internal fun createForScreenshot(appContext: Context, clock: Clock): FocusController =
            FocusController(appContext, clock)
    }
}
