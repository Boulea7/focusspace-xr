package io.github.boulea7.focusspace.soak

import io.github.boulea7.focusspace.breath.BreathMode
import io.github.boulea7.focusspace.breath.BreathTimeline
import io.github.boulea7.focusspace.core.AppLanguage
import io.github.boulea7.focusspace.core.CalendarMonth
import io.github.boulea7.focusspace.core.FakeClock
import io.github.boulea7.focusspace.core.FocusLogData
import io.github.boulea7.focusspace.core.FocusLogRepository
import io.github.boulea7.focusspace.core.FocusLogStore
import io.github.boulea7.focusspace.core.FocusPreset
import io.github.boulea7.focusspace.core.FocusRules
import io.github.boulea7.focusspace.core.FocusSettings
import io.github.boulea7.focusspace.core.FocusSettingsCodec
import io.github.boulea7.focusspace.core.FocusSession
import io.github.boulea7.focusspace.core.FocusStats
import io.github.boulea7.focusspace.core.FocusTime
import io.github.boulea7.focusspace.core.FishStats
import io.github.boulea7.focusspace.core.PomodoroEngine
import io.github.boulea7.focusspace.core.PomodoroEvent
import io.github.boulea7.focusspace.core.PomodoroStatus
import io.github.boulea7.focusspace.core.SessionKind
import io.github.boulea7.focusspace.core.SoundChannel
import io.github.boulea7.focusspace.core.WoodfishTimbre
import io.github.boulea7.focusspace.i18n.FocusI18n
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.ZoneId
import kotlin.random.Random

/**
 * Pure-JVM soak simulation for the FocusSpace session core (Item 2 of the
 * contest stability work).
 *
 * The Android-bound [io.github.boulea7.focusspace.state.FocusController] is a
 * thin orchestrator over the same classes driven here — [PomodoroEngine],
 * [FocusLogRepository] + atomic [FocusLogStore], [FishStats],
 * [FocusStats] and [FocusSettingsCodec] — with the same intent ordering and
 * event handling (append enriched sessions, push fish aggregates, persist
 * settings). The 200 ms Handler tick / audio players / Compose are covered by
 * the Robolectric screenshot tests and the on-device [docs/SOAK_CHECKLIST.md]
 * protocol; this test gives a fast, deterministic, seed-fixed 45-minute
 * regression run.
 *
 * The scenario advances a fake clock one simulated second per iteration for
 * 2700 iterations (45 min) plus three seeded large background jumps, and
 * performs a seeded user action on ~90 % of seconds: focus start / pause /
 * resume / early end, break skip, woodfish taps with combos, language
 * switches, settings / cadence / timbre changes, one clear-all, and nine
 * flush + fresh-store reload round trips (process-restart simulation).
 */
class SoakSimulationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun fortyFiveMinuteSeededUseKeepsInvariantsAndBoundedState() {
        val dir = tempFolder.newFolder("soak-45min")
        val report = runSoak(SOAK_SEED, dir)
        // Deterministic scenario summary captured in the JUnit XML system-out
        // and quoted in docs/SOAK_CHECKLIST.md.
        println(
            "SOAK_REPORT seed=${report.seed} simulatedMs=${report.simulatedMs} seconds=${report.seconds} " +
                "actions=${report.actionCount} taps=${report.tapCount} natural=${report.naturalCompletions} " +
                "earlyEnds=${report.earlyEnds} skips=${report.breakSkips} pauses=${report.pauseCount} " +
                "resumes=${report.resumeCount} localeSwitches=${report.localeSwitches} settingChanges=${report.settingChanges} " +
                "restartRoundTrips=${report.restartRoundTrips} clears=${report.clearCount} breathFrames=${report.breathFrames} " +
                "maxSessions=${report.maxSessions} maxFishDayKeys=${report.maxFishDayKeys} finalSessions=${report.finalSessions} " +
                "finalFishTaps=${report.finalFishTaps} wallMs=${report.wallMs}",
        )
        // The whole deterministic scenario (including ~10 persistence reloads)
        // must stay well under the 20 s JVM budget.
        assertTrue("soak wall time ${report.wallMs}ms exceeds 20s", report.wallMs < 20_000L)

        // Coverage: the scenario really exercised the requested paths.
        assertEquals(45 * 60, report.seconds)
        assertTrue("simulated time ${report.simulatedMs}ms < 45min", report.simulatedMs >= 45L * FocusTime.MINUTE_MS)
        assertTrue("actions=${report.actionCount}", report.actionCount > 2_000)
        assertTrue("woodfish taps=${report.tapCount}", report.tapCount > 400)
        assertTrue("natural focus/break completions=${report.naturalCompletions}", report.naturalCompletions >= 8)
        assertTrue("early ends=${report.earlyEnds}", report.earlyEnds >= 1)
        assertTrue("break skips=${report.breakSkips}", report.breakSkips >= 1)
        assertTrue("pauses=${report.pauseCount}", report.pauseCount >= 5)
        assertTrue("resumes=${report.resumeCount}", report.resumeCount >= 5)
        assertTrue("locale switches=${report.localeSwitches}", report.localeSwitches >= 4)
        assertTrue("settings changes=${report.settingChanges}", report.settingChanges >= 4)
        assertEquals(10, report.restartRoundTrips)
        assertEquals(1, report.clearCount)
        assertTrue("breath frames=${report.breathFrames}", report.breathFrames > 0)

        // Bounded per-day fish buckets: the run starts 23:58 UTC and crosses
        // midnight exactly once, so at most two day keys can exist.
        assertTrue("fish day keys=${report.maxFishDayKeys}", report.maxFishDayKeys <= 2)
        // The raw session log is the durable append history (no retention cap
        // by design); its peak size can never exceed the number of terminal
        // events appended across the whole run (the clear only shrinks it).
        val totalTerminalEvents = report.naturalCompletions + report.earlyEnds + report.breakSkips
        assertTrue(
            "peak sessions=${report.maxSessions} > terminal events=$totalTerminalEvents",
            report.maxSessions <= totalTerminalEvents,
        )
        assertTrue("final sessions=${report.finalSessions}", report.finalSessions <= totalTerminalEvents)

        // Hard-cap stress: 10 000 historical sessions still render the fixed
        // W2 derived structures at their declared caps.
        val zone = ZoneId.of("UTC")
        val big = FocusLogData(
            sessions = (1..10_000).map { i ->
                FocusSession(
                    id = "stress-$i",
                    date = "2026-12-04",
                    kind = SessionKind.FOCUS,
                    roundIndex = 1,
                    cycleIndex = 1,
                    plannedMinutes = 1,
                    actualSeconds = 60,
                    completed = true,
                    startedAtEpochMs = SOAK_START_MS + i * FocusTime.MINUTE_MS,
                    endedAtEpochMs = SOAK_START_MS + i * FocusTime.MINUTE_MS + FocusTime.MINUTE_MS,
                )
            },
        )
        val bigSnap = FocusStats.snapshot(
            sessions = big.sessions,
            fishTapsByDate = emptyMap(),
            bestComboByDate = emptyMap(),
            nowMs = SOAK_START_MS + 10_000L * FocusTime.MINUTE_MS,
            zone = zone,
        )
        assertEquals(FocusRules.MAX_RECENT_SESSIONS, bigSnap.recent.size)
        assertEquals(FocusRules.WEEK_DAYS, bigSnap.week.days.size)
        assertEquals(FocusRules.CALENDAR_GRID_CELLS, bigSnap.month.cells.size)
    }

    @Test
    fun sameFixedSeedReplaysIdentically() {
        val dirA = tempFolder.newFolder("replay-a")
        val dirB = tempFolder.newFolder("replay-b")
        val a = runSoak(SOAK_SEED, dirA)
        val b = runSoak(SOAK_SEED, dirB)

        // All deterministic counters match; wall time is inherently variable.
        assertEquals(a.copy(wallMs = 0L, logJson = ""), b.copy(wallMs = 0L, logJson = ""))
        // The persisted focus-log document (including write-time stamps driven
        // by the same fake clock) is byte-identical across replays.
        assertEquals(a.logJson, b.logJson)
    }

    // ------------------------------------------------------------------
    // Scenario harness
    // ------------------------------------------------------------------

    private fun runSoak(seed: Long, dir: File): SoakReport {
        val zone = ZoneId.of("UTC")
        val rng = Random(seed)
        val clock = FakeClock(SOAK_START_MS)

        val logFile = File(dir, FOCUS_LOG_FILE)
        val store = FocusLogStore(logFile, clock)
        // Pure-JVM harness: no async debounce; checkpoints flush explicitly,
        // mirroring FocusController.flushToDisk()/onActivityStopped().
        val repository = FocusLogRepository(store, clock, null)

        // Compressed but real cadence: 1-2 min custom focus / 1-2 min short
        // breaks / 5-6 min long breaks every 2/4/6 rounds, so 45 simulated
        // minutes walk many complete cycles through the production engine.
        var settings = FocusSettings(
            locale = AppLanguage.ZH_CN,
            focusPresetId = FocusPreset.CUSTOM.id,
            customFocusMin = FocusRules.FOCUS_MIN_MINUTES,
            customShortMin = FocusRules.SHORT_BREAK_MIN_MINUTES,
            longBreakMin = FocusRules.LONG_BREAK_MIN_MINUTES,
            roundsBeforeLong = FocusRules.ROUNDS_DEFAULT,
            longBreakEnabled = true,
            breathEnabledDefault = true,
            breathModeId = BreathMode.BOX.id,
        ).normalized()
        FocusI18n.setLanguage(settings.locale)

        val engine = PomodoroEngine(settings.focusConfig(), clock, zone)
        var fish = FishStats(
            initialTapsByDate = repository.log.fishTapsByDate,
            initialBestComboByDate = repository.log.bestComboByDate,
            clock = clock,
            zone = zone,
        )

        var simulatedMs = 0L
        var actionCount = 0
        var tapCount = 0
        var naturalCompletions = 0
        var earlyEnds = 0
        var breakSkips = 0
        var pauseCount = 0
        var resumeCount = 0
        var localeSwitches = 0
        var settingChanges = 0
        var restartRoundTrips = 0
        var clearCount = 0
        var breathFrames = 0
        var maxSessions = 0
        var maxFishDayKeys = 0
        // Taps counted since the last clear, matching the fresh FishStats.
        var blockFishTaps = 0

        val wallStart = System.nanoTime()

        fun persistFish() {
            repository.updateFishAggregates(fish.tapsByDateSnapshot, fish.bestComboByDateSnapshot)
        }

        /** Mirror FocusController.enrichSession: volume snapshot + block taps. */
        fun enrich(session: FocusSession): FocusSession = session.copy(
            soundChannels = SoundChannel.IDS.associateWith { DEFAULT_CHANNEL_VOLUME },
            fishTaps = if (session.kind == SessionKind.FOCUS) blockFishTaps else 0,
        )

        fun consume(events: List<PomodoroEvent>) {
            for (event in events) {
                when (event) {
                    is PomodoroEvent.BlockCompleted -> {
                        repository.appendSession(enrich(event.session))
                        naturalCompletions++
                    }

                    is PomodoroEvent.FocusEndedEarly -> {
                        repository.appendSession(enrich(event.session))
                        earlyEnds++
                    }

                    is PomodoroEvent.BreakSkipped -> {
                        repository.appendSession(enrich(event.session))
                        breakSkips++
                    }
                }
            }
        }

        fun tapFish() {
            val result = fish.tap(clock.now)
            assertTrue("combo must be >= 1", result.combo >= 1)
            tapCount++
            blockFishTaps++
            persistFish()
        }

        fun assertSettingsRoundTrip() {
            val json = FocusSettingsCodec.toJson(settings)
            assertEquals(settings, FocusSettingsCodec.fromJson(json))
            val settingsFile = File(dir, SETTINGS_ROUNDTRIP_FILE)
            settingsFile.writeText(json.toString(), Charsets.UTF_8)
            val reparsed = FocusSettingsCodec.fromJson(
                JSONObject(settingsFile.readText(Charsets.UTF_8)),
            )
            assertEquals(settings, reparsed)
        }

        fun reloadLogAndAssertRoundTrip() {
            repository.flush()
            val reloaded = FocusLogRepository(
                FocusLogStore(logFile, clock),
                clock,
                null,
            ).log
            // updatedAtEpochMs is a write-time stamp intentionally re-stamped by
            // the store; compare the business document exactly.
            assertEquals(repository.log.schemaVersion, reloaded.schemaVersion)
            assertEquals(repository.log.sessions, reloaded.sessions)
            assertEquals(repository.log.fishTapsByDate, reloaded.fishTapsByDate)
            assertEquals(repository.log.bestComboByDate, reloaded.bestComboByDate)
            restartRoundTrips++
        }

        fun assertPerSecondInvariants() {
            val frame = engine.frame(clock.now)
            assertTrue("remainingMs negative: ${frame.remainingMs}", frame.remainingMs >= 0L)
            assertTrue(
                "activeElapsed ${frame.activeElapsedMs} outside 0..${frame.plannedMs}",
                frame.activeElapsedMs in 0L..frame.plannedMs.coerceAtLeast(1L),
            )
            assertTrue(frame.elapsedProgress in 0.0..1.0)
            assertTrue(frame.remainingProgress in 0.0..1.0)
            assertTrue(frame.label.isNotBlank())
            val block = engine.state.block
            if (block != null) {
                assertTrue(block.plannedMs > 0L)
                val remaining = block.remainingMs(clock.now)
                assertTrue("block remaining $remaining outside 0..${block.plannedMs}", remaining in 0L..block.plannedMs)
            }
            // Counters / maps never go negative and stay within Int range.
            repository.log.sessions.forEach { session ->
                assertTrue(session.actualSeconds >= 0)
                assertTrue(session.plannedMinutes >= 0)
                assertTrue(session.roundIndex >= 1)
                assertTrue(session.cycleIndex >= 1)
                session.soundChannels.values.forEach { volume ->
                    assertTrue(volume in 0.0..1.0)
                }
            }
            repository.log.fishTapsByDate.values.forEach { value ->
                assertTrue(value >= 0 && value <= Int.MAX_VALUE)
            }
            repository.log.bestComboByDate.values.forEach { value ->
                assertTrue(value >= 0 && value <= Int.MAX_VALUE)
            }
            assertEquals(tapCount, fish.tapsByDateSnapshot.values.sum())
            maxSessions = maxOf(maxSessions, repository.log.sessions.size)
            maxFishDayKeys = maxOf(maxFishDayKeys, fish.tapsByDateSnapshot.size)
        }

        fun assertStatsCaps() {
            val snapshot = FocusStats.snapshot(
                sessions = repository.log.sessions,
                fishTapsByDate = repository.log.fishTapsByDate,
                bestComboByDate = repository.log.bestComboByDate,
                nowMs = clock.now,
                zone = zone,
            )
            assertEquals(FocusRules.WEEK_DAYS, snapshot.week.days.size)
            assertEquals(FocusRules.CALENDAR_GRID_CELLS, snapshot.month.cells.size)
            assertTrue(snapshot.recent.size <= FocusRules.MAX_RECENT_SESSIONS)
            assertTrue(snapshot.month.weeks.size == CalendarMonth.WEEKS)
        }

        val totalSeconds = 45 * 60
        for (second in 1..totalSeconds) {
            clock.advance(FocusTime.SECOND_MS)
            simulatedMs += FocusTime.SECOND_MS

            // Seeded large background jumps at fixed simulated seconds: the
            // engine must cascade focus -> break without losing time.
            when (second) {
                600 -> {
                    clock.advance(3L * FocusTime.MINUTE_MS)
                    simulatedMs += 3L * FocusTime.MINUTE_MS
                }

                1500 -> {
                    clock.advance(5L * FocusTime.MINUTE_MS)
                    simulatedMs += 5L * FocusTime.MINUTE_MS
                }

                2400 -> {
                    clock.advance(3L * FocusTime.MINUTE_MS)
                    simulatedMs += 3L * FocusTime.MINUTE_MS
                }
            }

            // The production tick body: engine.tick then event handling.
            consume(engine.tick(clock.now))
            assertPerSecondInvariants()

            // Drive the pure breath kernel on every break frame.
            val frame = engine.frame(clock.now)
            if (
                settings.breathEnabledDefault &&
                frame.kind != null &&
                frame.kind != SessionKind.FOCUS &&
                frame.plannedMs > 0L
            ) {
                val breath = BreathTimeline.frame(
                    mode = settings.breathMode(),
                    activeElapsedMs = frame.activeElapsedMs,
                    plannedMs = frame.plannedMs,
                )
                breathFrames++
                assertTrue(breath.phaseIndex >= 0)
                assertTrue(breath.phaseProgress in 0.0..1.0)
                assertTrue(breath.cycleProgress in 0.0..1.0)
                assertTrue(breath.sessionProgress in 0.0..1.0)
                assertTrue(breath.phaseCountdownSeconds >= 0)
                assertTrue(breath.sessionRemainingMs >= 0L)
            }

            // Fixed-schedule lifecycle beats (deterministic coverage regardless
            // of the RNG action distribution).
            when (second) {
                400 -> consume(engine.endFocusEarly(clock.now))
                750 -> consume(engine.skipBreak(clock.now))
                1350 -> {
                    // Mirror FocusController.confirmClearStats: reset the log
                    // document / files and the fish accumulator, keep the timer.
                    repository.clearAllStats()
                    fish = FishStats(clock = clock, zone = zone)
                    tapCount = 0
                    blockFishTaps = 0
                    clearCount++
                }

                1900 -> consume(engine.endFocusEarly(clock.now))
                2200 -> consume(engine.skipBreak(clock.now))
            }

            // Seeded user action roughly every simulated second.
            if (rng.nextDouble() < ACTION_PROBABILITY) {
                actionCount++
                when (engine.state.status) {
                    PomodoroStatus.READY -> {
                        val roll = rng.nextInt(100)
                        when {
                            roll < 70 -> {
                                engine.start(clock.now)
                                blockFishTaps = 0
                            }

                            roll < 85 -> {
                                // Cadence / duration changes inside the clamped
                                // ranges; short blocks keep the soak cycling.
                                settings = settings.copy(
                                    customFocusMin = FocusRules.FOCUS_MIN_MINUTES + rng.nextInt(2),
                                    customShortMin = FocusRules.SHORT_BREAK_MIN_MINUTES + rng.nextInt(2),
                                    longBreakMin = FocusRules.LONG_BREAK_MIN_MINUTES + rng.nextInt(2),
                                    roundsBeforeLong = FocusRules.ROUND_OPTIONS[rng.nextInt(FocusRules.ROUND_OPTIONS.size)],
                                ).normalized()
                                settingChanges++
                                engine.updateConfig(settings.focusConfig())
                                assertSettingsRoundTrip()
                            }

                            roll < 95 -> {
                                settings = settings.copy(
                                    fishScale = FISH_SCALE_VALUES[rng.nextInt(FISH_SCALE_VALUES.size)],
                                    woodfishTimbre = WoodfishTimbre.entries[rng.nextInt(WoodfishTimbre.entries.size)],
                                    cueVolume = VOLUME_VALUES[rng.nextInt(VOLUME_VALUES.size)],
                                    woodfishSoundEnabled = rng.nextBoolean(),
                                ).normalized()
                                settingChanges++
                                assertSettingsRoundTrip()
                            }

                            else -> {
                                settings = toggleLocale(settings)
                                localeSwitches++
                                FocusI18n.setLanguage(settings.locale)
                                assertSettingsRoundTrip()
                            }
                        }
                    }

                    PomodoroStatus.RUNNING -> {
                        val kind = engine.state.block?.kind
                        val roll = rng.nextInt(100)
                        when {
                            kind == SessionKind.FOCUS && roll < 88 -> tapFish()
                            kind != SessionKind.FOCUS && roll < 65 -> tapFish()
                            kind == SessionKind.FOCUS && roll < 93 -> {
                                engine.pause(clock.now)
                                pauseCount++
                            }

                            kind != SessionKind.FOCUS && roll < 72 -> consume(engine.skipBreak(clock.now))
                            else -> tapFish()
                        }
                    }

                    PomodoroStatus.PAUSED -> {
                        val roll = rng.nextInt(100)
                        when {
                            roll < 80 -> {
                                engine.resume(clock.now)
                                resumeCount++
                            }

                            roll < 92 -> consume(engine.endFocusEarly(clock.now))
                            // Otherwise the user leaves it paused for a second.
                        }
                    }
                }
            }

            if (second % 120 == 0) assertStatsCaps()

            // Every 300 simulated seconds: language flip + settings round trip
            // + flush and a fresh-store reload (process restart simulation).
            if (second % PERSIST_CHECKPOINT_SECONDS == 0) {
                settings = toggleLocale(settings)
                localeSwitches++
                FocusI18n.setLanguage(settings.locale)
                assertSettingsRoundTrip()
                reloadLogAndAssertRoundTrip()
            }
        }

        // Final forced flush + restart round trip.
        reloadLogAndAssertRoundTrip()
        assertStatsCaps()

        val wallMs = (System.nanoTime() - wallStart) / 1_000_000L
        return SoakReport(
            seed = seed,
            simulatedMs = simulatedMs,
            seconds = totalSeconds,
            actionCount = actionCount,
            tapCount = tapCount,
            naturalCompletions = naturalCompletions,
            earlyEnds = earlyEnds,
            breakSkips = breakSkips,
            pauseCount = pauseCount,
            resumeCount = resumeCount,
            localeSwitches = localeSwitches,
            settingChanges = settingChanges,
            restartRoundTrips = restartRoundTrips,
            clearCount = clearCount,
            breathFrames = breathFrames,
            maxSessions = maxSessions,
            maxFishDayKeys = maxFishDayKeys,
            finalSessions = repository.log.sessions.size,
            finalFishTaps = repository.log.fishTapsByDate.values.sum(),
            wallMs = wallMs,
            logJson = logFile.readText(Charsets.UTF_8),
        )
    }

    private fun toggleLocale(settings: FocusSettings): FocusSettings =
        settings.copy(
            locale = if (settings.locale == AppLanguage.ZH_CN) AppLanguage.EN_US else AppLanguage.ZH_CN,
        ).normalized()

    private data class SoakReport(
        val seed: Long,
        val simulatedMs: Long,
        val seconds: Int,
        val actionCount: Int,
        val tapCount: Int,
        val naturalCompletions: Int,
        val earlyEnds: Int,
        val breakSkips: Int,
        val pauseCount: Int,
        val resumeCount: Int,
        val localeSwitches: Int,
        val settingChanges: Int,
        val restartRoundTrips: Int,
        val clearCount: Int,
        val breathFrames: Int,
        val maxSessions: Int,
        val maxFishDayKeys: Int,
        val finalSessions: Int,
        val finalFishTaps: Int,
        val wallMs: Long,
        val logJson: String,
    )

    private companion object {
        const val SOAK_SEED: Long = 20261204L

        // 2026-12-04T23:58:00Z: the 1 s steps cross midnight after 120 s,
        // exercising two per-day fish buckets and date-key rollover.
        const val SOAK_START_MS: Long = 1_796_428_680_000L
        const val FOCUS_LOG_FILE: String = "focus-log.json"
        const val SETTINGS_ROUNDTRIP_FILE: String = "settings-roundtrip.json"
        const val ACTION_PROBABILITY: Double = 0.90
        const val PERSIST_CHECKPOINT_SECONDS: Int = 300
        const val DEFAULT_CHANNEL_VOLUME: Double = 0.4

        val FISH_SCALE_VALUES: List<Double> = listOf(0.8, 0.95, 1.0, 1.15, 1.4)
        val VOLUME_VALUES: List<Double> = listOf(0.0, 0.25, 0.35, 0.6, 1.0)
    }
}
