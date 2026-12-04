package io.github.boulea7.focusspace.screenshot

import android.content.Context
import com.pico.spatial.ui.platform.HandController
import com.pico.spatial.ui.platform.HandControllerHapticType
import com.pico.spatial.ui.platform.SpatialHandControllerHaptic
import io.github.boulea7.focusspace.core.AppLanguage
import io.github.boulea7.focusspace.core.Clock
import io.github.boulea7.focusspace.core.FocusPreset
import io.github.boulea7.focusspace.core.PomodoroStatus
import io.github.boulea7.focusspace.core.SessionKind
import io.github.boulea7.focusspace.core.SoundChannel
import io.github.boulea7.focusspace.spatial.SpatialHapticFeedback
import io.github.boulea7.focusspace.state.FocusController
import io.github.boulea7.focusspace.ui.FocusHaptics
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate
import java.time.ZoneId

/**
 * Sample-state builders for the JVM store screenshots of FocusSpace.
 *
 * Every screen is driven through the app's own [FocusController] public intents
 * and the real Pomodoro engine / [io.github.boulea7.focusspace.core.FocusStats]
 * pipeline with an injected deterministic [Clock]. The Robolectric Application
 * only backs SharedPreferences, filesDir and the audio shadow pipeline; no
 * Spatial SDK host or CompositionLocal is involved. The test hosts pass empty
 * action lambdas; the fixtures only arrange the sample states the store frames
 * need (running timer + fresh woodfish combo, mid-inhale break guide, the
 * five-channel mix, and a 28-day sample statistics library).
 */
object StoreScreenFixtures {

    /** Deterministic clock read by the controller's engine, stats and fish. */
    class MutableClock(var now: Long) : Clock {
        override fun nowMillis(): Long = now
    }

    private val zone: ZoneId = ZoneId.systemDefault()

    /**
     * Rich sample "today" (a Monday): 128 counted focus minutes across six
     * completed tomatoes and 36 woodfish taps, with a fully lit December grid.
     */
    private val sampleToday: LocalDate = LocalDate.of(2026, 12, 28)

    fun appContext(): Context = RuntimeEnvironment.getApplication()

    /** No-op haptic policy for the JVM render (there is no controller hardware). */
    fun noopHaptics(): FocusHaptics = FocusHaptics(
        SpatialHapticFeedback(object : SpatialHandControllerHaptic {
            override fun feedback(type: HandControllerHapticType, hand: HandController): Unit = Unit
        }),
    )

    private fun epochAt(date: LocalDate, hour: Int, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun newController(clock: MutableClock, locale: AppLanguage): FocusController {
        val controller = FocusController.createForScreenshot(appContext(), clock)
        if (locale != AppLanguage.ZH_CN) controller.setLocale(locale)
        // The first-run coach row is a dismissible hint; store frames show the
        // settled console, i.e. the state of a returning user.
        controller.dismissCoach()
        return controller
    }

    /**
     * First-run 5-step coach tour fixture (ITEM 3): a fresh controller whose
     * `coach_tour_seen_v2` is unseen, advanced to the requested 0-based page
     * via the real [FocusController.nextCoachStep] intent. Unlike [newController]
     * it never dismisses the tour, so the fixed [io.github.boulea7.focusspace.ui.CoachTourCard]
     * is composed for the `real-coach-step-N-zh.png` frames.
     */
    fun coachTourController(
        locale: AppLanguage = AppLanguage.ZH_CN,
        step: Int = 0,
    ): FocusController {
        val clock = MutableClock(epochAt(LocalDate.of(2026, 12, 28), 20, 0))
        val controller = FocusController.createForScreenshot(appContext(), clock)
        if (locale != AppLanguage.ZH_CN) controller.setLocale(locale)
        require(step in 0..4) { "coach step must be 0..4, was $step" }
        repeat(step) { controller.nextCoachStep() }
        check(controller.state.value.coachVisible) { "coach tour must be visible for step $step" }
        check(controller.state.value.coachStep == step) {
            "coach step must be $step, got ${controller.state.value.coachStep}"
        }
        return controller
    }

    /**
     * Main W1 frame: a real 25/5 focus block running about 4 minutes in,
     * followed by five rapid woodfish taps inside the 2 s combo window
     * (combo x5 with the enhanced gold burst). The controller carries the same
     * 28-day sample library as the stats window and 31 earlier taps today, so
     * the fish pad reads 「今日 36 击」 after the five live taps.
     */
    fun runningDeskController(locale: AppLanguage = AppLanguage.ZH_CN): FocusController {
        val clock = MutableClock(epochAt(sampleToday.minusDays(27), 9, 0))
        val controller = seedSampleHistory(clock, locale, todaySeedFishTaps = 31)

        // Return to the production 25/5 preset for the live hero block.
        controller.selectPreset(FocusPreset.PRESET_25_5.id)
        val liveStart = epochAt(sampleToday, 20, 0)
        clock.now = liveStart
        controller.startFocus()
        check(controller.state.value.frame.status == PomodoroStatus.RUNNING) {
            "hero focus block must be RUNNING"
        }
        // ~4 m 12 s elapsed: visible blue ring arc and a ~20:48 countdown.
        clock.now = liveStart + HERO_ELAPSED_MS
        repeat(HERO_LIVE_TAPS) {
            clock.now += HERO_TAP_GAP_MS
            controller.tapWoodfish()
        }
        val state = controller.state.value
        check(state.frame.status == PomodoroStatus.RUNNING) { "hero block must stay RUNNING" }
        check(state.fishTapSeq >= HERO_LIVE_TAPS) { "fish taps must advance fishTapSeq" }
        check(state.fishComboDisplay == HERO_LIVE_TAPS) {
            "expected combo $HERO_LIVE_TAPS, got ${state.fishComboDisplay}"
        }
        return controller
    }

    /**
     * Break-phase frame: a real 25-minute focus block is completed through the
     * engine (fake clock + synchronous tick), the auto-started 5-minute short
     * break is entered, the BOX breathing guide is switched on, and the clock
     * is parked 2.8 s into the 4 s inhale (phase label 吸气, countdown 2,
     * inner breath ring expanded by the pure BreathMotion envelope).
     */
    fun breakBreathController(): FocusController {
        val start = epochAt(LocalDate.now(zone), 10, 0)
        val clock = MutableClock(start)
        val controller = newController(clock, AppLanguage.ZH_CN)

        controller.startFocus()
        clock.now = start + FOCUS_25_MIN_MS + COMPLETION_OVERSHOOT_MS
        controller.tickOnceForScreenshot()
        val afterFocus = controller.state.value
        check(afterFocus.frame.kind != null && afterFocus.frame.kind != SessionKind.FOCUS) {
            "focus completion must auto-start a break, got kind=${afterFocus.frame.kind}"
        }
        controller.setBreathActive(true)

        clock.now = start + FOCUS_25_MIN_MS + BREATH_INHALE_ELAPSED_MS
        controller.tickOnceForScreenshot()
        val state = controller.state.value
        check(state.frame.kind == SessionKind.SHORT_BREAK) {
            "expected a short break, got ${state.frame.kind}"
        }
        check(state.breathFrame != null) { "breath frame must be present with the guide on" }
        return controller
    }

    /**
     * Five-channel mixer with the store narrative mix: rain (default on, 40%)
     * and forest birds (enabled, 50%) live; wind / white / brown off at 50%.
     */
    fun soundscapeController(): FocusController {
        val clock = MutableClock(System.currentTimeMillis())
        val controller = newController(clock, AppLanguage.ZH_CN)
        controller.setSoundChannelEnabled(SoundChannel.BIRDS, true)
        controller.setSoundChannelVolume(SoundChannel.RAIN, 0.40)
        controller.setSoundChannelVolume(SoundChannel.BIRDS, 0.50)
        controller.setSoundChannelVolume(SoundChannel.WIND, 0.50)
        controller.setSoundChannelVolume(SoundChannel.WHITE, 0.50)
        controller.setSoundChannelVolume(SoundChannel.BROWN, 0.50)
        return controller
    }

    /**
     * W2 stats window: 28 consecutive active days (the sample December grid is
     * fully lit), the last 7 days with crafted minute totals
     * 25 / 50 / 1 / 40 / 75 / 30 / 128 (Tue..Mon), six completed tomatoes and
     * 128 counted minutes today, 36 woodfish taps today. Every number is produced
     * by the real [FocusStats] snapshot from real session records.
     */
    fun statsController(): FocusController {
        val clock = MutableClock(epochAt(sampleToday.minusDays(27), 9, 0))
        return seedSampleHistory(clock, AppLanguage.ZH_CN, todaySeedFishTaps = 36)
    }

    /**
     * W2 zero-data fixture (ITEM 4): a fresh controller with the deterministic
     * clock and NO seeded library, so the stats window renders the
     * [io.github.boulea7.focusspace.ui.EmptyStatsHero] first item and all KPI
     * tiles read zero. The checks lock the empty precondition the frame
     * evidences.
     */
    fun emptyStatsController(): FocusController {
        val clock = MutableClock(epochAt(LocalDate.of(2026, 12, 28), 20, 0))
        val controller = FocusController.createForScreenshot(appContext(), clock)
        val stats = controller.state.value.stats
        check(stats.recent.isEmpty()) { "empty stats fixture must have no recent sessions" }
        check(stats.todayMinutes == 0) { "empty stats fixture must have 0 today minutes" }
        check(stats.todayTomatoes == 0) { "empty stats fixture must have 0 today tomatoes" }
        check(stats.todayFishTaps == 0) { "empty stats fixture must have 0 today fish taps" }
        return controller
    }

    /**
     * Seed Dec 1..[sampleToday] through the real controller intents and engine:
     * each day's focus blocks run to natural completion under the fake clock,
     * and the following break is advanced by its real planned length. Fish taps
     * are recorded per day through [FocusController.tapWoodfish].
     */
    private fun seedSampleHistory(
        clock: MutableClock,
        locale: AppLanguage,
        todaySeedFishTaps: Int,
    ): FocusController {
        val controller = newController(clock, locale)
        // dayOffset 0 = sampleToday (Dec 28) ... 27 = Dec 1. Block minute
        // plans per day; offsets 0..6 are the near-7-day chart narrative.
        val plans: Map<Int, List<Int>> = mapOf(
            0 to listOf(25, 25, 20, 20, 19, 19), // today: 128 min, 6 tomatoes
            1 to listOf(30), // Dec 27 Sun
            2 to listOf(75), // Dec 26 Sat
            3 to listOf(40), // Dec 25 Fri
            4 to listOf(1), // Dec 24 Thu: near-zero stub bar
            5 to listOf(50), // Dec 23 Wed
            6 to listOf(25), // Dec 22 Tue
            7 to listOf(25, 25),
            8 to listOf(50),
            9 to listOf(25),
            10 to listOf(40),
            11 to listOf(25, 20),
            12 to listOf(75),
            13 to listOf(30),
            14 to listOf(25, 25, 25),
            15 to listOf(50),
            16 to listOf(25),
            17 to listOf(40),
            18 to listOf(20, 20),
            19 to listOf(60),
            20 to listOf(25),
            21 to listOf(30),
            22 to listOf(25, 25),
            23 to listOf(50),
            24 to listOf(25),
            25 to listOf(40),
            26 to listOf(25, 20),
            27 to listOf(25),
        )
        for (dayOffset in 27 downTo 0) {
            val date = sampleToday.minusDays(dayOffset.toLong())
            val blocks = plans[dayOffset] ?: listOf(25)
            blocks.forEachIndexed { index, minutes ->
                clock.now = epochAt(date, 9 + index * 2, (index * 17) % 60)
                runCompletedFocusBlock(controller, clock, minutes)
            }
            val taps = if (dayOffset == 0) todaySeedFishTaps else fishTapsForDay(dayOffset)
            repeat(taps) {
                clock.now += FISH_TAP_STAGGER_MS
                controller.tapWoodfish()
            }
        }
        return controller
    }

    /** Run one custom-duration focus block to natural completion plus its break. */
    private fun runCompletedFocusBlock(
        controller: FocusController,
        clock: MutableClock,
        minutes: Int,
    ) {
        controller.selectPreset(FocusPreset.CUSTOM.id)
        controller.setCustomFocusMin(minutes)
        controller.startFocus()
        check(controller.state.value.frame.status == PomodoroStatus.RUNNING) {
            "seed block ($minutes min) must start RUNNING"
        }
        clock.now += minutes * 60_000L + COMPLETION_OVERSHOOT_MS
        controller.tickOnceForScreenshot()
        val breakPlannedMs = controller.state.value.frame.plannedMs
        check(breakPlannedMs > 0L && controller.state.value.frame.kind != SessionKind.FOCUS) {
            "focus completion must auto-start a break for $minutes-min block"
        }
        clock.now += breakPlannedMs + COMPLETION_OVERSHOOT_MS
        controller.tickOnceForScreenshot()
        check(controller.state.value.frame.status == PomodoroStatus.READY) {
            "break completion must return to READY for $minutes-min block"
        }
    }

    /** Deterministic per-day tap counts for the older seeded days. */
    private fun fishTapsForDay(dayOffset: Int): Int = 12 + (dayOffset * 7) % 26

    private const val FOCUS_25_MIN_MS: Long = 25L * 60_000L
    private const val COMPLETION_OVERSHOOT_MS: Long = 300L

    /** 2.8 s into the 4 s BOX inhale -> phase countdown ceil(1.2 s) = 2. */
    private const val BREATH_INHALE_ELAPSED_MS: Long = 2_800L
    private const val HERO_ELAPSED_MS: Long = 4L * 60_000L + 12_000L
    private const val HERO_LIVE_TAPS: Int = 5
    private const val HERO_TAP_GAP_MS: Long = 150L
    private const val FISH_TAP_STAGGER_MS: Long = 400L
}
