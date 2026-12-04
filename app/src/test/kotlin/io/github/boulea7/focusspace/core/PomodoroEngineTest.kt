package io.github.boulea7.focusspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/**
 * PomodoroEngine with a fake clock (SPEC §11.3): natural completion, pause
 * freeze / resume rebuild, large background tick without time loss, round
 * 1 -> N -> long-break switching, early-end 60 s boundary and skip rules.
 */
class PomodoroEngineTest {

    private val zone = ZoneId.of("UTC")
    // 2026-12-04T00:00:00Z, so every session date key is 2026-12-04.
    private val t0: Long = 1_796_342_400_000L

    private fun newEngine(
        config: FocusConfig = FocusConfig.DEFAULT,
        clock: FakeClock = FakeClock(t0),
    ): Pair<PomodoroEngine, FakeClock> = PomodoroEngine(config, clock, zone) to clock

    /** Drive the current RUNNING block to its own deadline in one tick. */
    private fun completeAtDeadline(engine: PomodoroEngine, clock: FakeClock): List<PomodoroEvent> {
        val block = engine.state.block ?: error("expected an active block")
        check(!block.isPaused) { "helper only drives RUNNING blocks" }
        clock.now = block.deadlineEpochMs
        return engine.tick(clock.now)
    }

    @Test
    fun startEntersRunningFocusWithConfiguredDurationAndFrame() {
        val (engine, clock) = newEngine()
        val events = engine.start()

        assertTrue(events.isEmpty())
        assertEquals(PomodoroStatus.RUNNING, engine.state.status)
        val block = engine.state.block!!
        assertEquals(SessionKind.FOCUS, block.kind)
        assertEquals(25L * FocusTime.MINUTE_MS, block.plannedMs)
        assertEquals(t0, block.startedAtEpochMs)
        assertEquals(t0 + 25L * FocusTime.MINUTE_MS, block.deadlineEpochMs)
        assertEquals(1, engine.state.roundIndex)
        assertEquals(1, engine.state.cycleIndex)

        val frame = engine.frame(clock.now)
        assertEquals(PomodoroStatus.RUNNING, frame.status)
        assertEquals(SessionKind.FOCUS, frame.kind)
        assertEquals("25:00", frame.label)
        assertEquals(0.0, frame.elapsedProgress, 1e-12)
        assertEquals(1.0, frame.remainingProgress, 1e-12)
        assertEquals(1, frame.roundIndex)
    }

    @Test
    fun readyFrameBeforeStartPreviewsConfiguredFocusDurationWithEmptyArc() {
        // ITEM 2 (onboarding F3): the READY ring must show the upcoming focus
        // length (default 25:00), not 00:00, while the progress arc stays empty.
        val (engine, clock) = newEngine()
        val ready = engine.frame(clock.now)

        assertEquals(PomodoroStatus.READY, ready.status)
        assertNull(engine.state.block)
        assertEquals("25:00", ready.label)
        assertEquals(0L, ready.plannedMs)
        assertEquals(0L, ready.remainingMs)
        assertEquals(0.0, ready.elapsedProgress, 1e-12)
        assertEquals(0.0, ready.remainingProgress, 1e-12)

        // Starting at the same instant keeps the full 25:00 label.
        engine.start()
        assertEquals("25:00", engine.frame(clock.now).label)
        assertEquals(0.0, engine.frame(clock.now).elapsedProgress, 1e-12)
    }

    @Test
    fun readyFrameUsesCustomOneMinuteFocusConfigViaConfigUpdate() {
        // The controller's custom-duration path reaches the engine through
        // updateConfig (FocusController.updateSettings -> engine.updateConfig).
        val (engine, clock) = newEngine(FocusConfig.DEFAULT)
        val customOneMinute = FocusConfig(
            focusMinutes = 1,
            shortBreakMinutes = 5,
            longBreakMinutes = 15,
            roundsBeforeLong = 4,
            longBreakEnabled = true,
        )
        engine.updateConfig(customOneMinute)

        assertEquals(PomodoroStatus.READY, engine.state.status)
        assertEquals("01:00", engine.frame(clock.now).label)
        assertEquals(0.0, engine.frame(clock.now).elapsedProgress, 1e-12)
    }

    @Test
    fun readyLabelReturnsToConfiguredFocusAfterFocusAndShortBreakCycle() {
        // Run the default 25-min focus to natural completion (auto short break),
        // then drive the 5-min short break to its end -> READY with round + 1;
        // the big label must preview 25:00 again rather than stay 00:00.
        val (engine, clock) = newEngine()
        engine.start()

        val focusEvents = completeAtDeadline(engine, clock)
        assertEquals(SessionKind.SHORT_BREAK, (focusEvents.single() as PomodoroEvent.BlockCompleted).nextBlockKind)
        assertEquals(PomodoroStatus.RUNNING, engine.state.status)
        assertEquals(SessionKind.SHORT_BREAK, engine.state.block!!.kind)

        val breakEvents = completeAtDeadline(engine, clock)
        assertNull((breakEvents.single() as PomodoroEvent.BlockCompleted).nextBlockKind)

        assertEquals(PomodoroStatus.READY, engine.state.status)
        assertNull(engine.state.block)
        assertEquals(2, engine.state.roundIndex)
        val ready = engine.frame(clock.now)
        assertEquals("25:00", ready.label)
        assertEquals(0.0, ready.elapsedProgress, 1e-12)
    }

    @Test
    fun tickBeforeDeadlineOnlyUpdatesFrameAndEmitsNothing() {
        val (engine, clock) = newEngine()
        engine.start()

        clock.advance(10 * FocusTime.MINUTE_MS) // 10 minutes into 25
        val events = engine.tick(clock.now)

        assertTrue(events.isEmpty())
        assertEquals(PomodoroStatus.RUNNING, engine.state.status)
        val frame = engine.frame(clock.now)
        assertEquals("15:00", frame.label)
        assertEquals(15L * FocusTime.MINUTE_MS, frame.remainingMs)
        assertEquals(10L * FocusTime.MINUTE_MS, frame.activeElapsedMs)
        assertEquals(0.4, frame.elapsedProgress, 1e-12)
        assertEquals(0.6, frame.remainingProgress, 1e-12)
    }

    @Test
    fun naturalCompletionRecordsCompletedFocusAndAutoStartsShortBreakAtDeadline() {
        val (engine, clock) = newEngine()
        engine.start()

        val events = completeAtDeadline(engine, clock)

        assertEquals(1, events.size)
        val completed = events.single() as PomodoroEvent.BlockCompleted
        assertEquals(SessionKind.SHORT_BREAK, completed.nextBlockKind)
        val session = completed.session
        assertEquals(SessionKind.FOCUS, session.kind)
        assertTrue(session.completed)
        assertEquals(25, session.plannedMinutes)
        assertEquals(1500, session.actualSeconds)
        assertEquals(1, session.roundIndex)
        assertEquals(1, session.cycleIndex)
        assertEquals(t0, session.startedAtEpochMs)
        assertEquals(t0 + 25L * FocusTime.MINUTE_MS, session.endedAtEpochMs)
        assertEquals("2026-12-04", session.date)
        assertEquals("fs-20261204-${t0 + 25L * FocusTime.MINUTE_MS}", session.id)

        // The break starts at the exact focus deadline with a full 5 minutes.
        assertEquals(PomodoroStatus.RUNNING, engine.state.status)
        val breakBlock = engine.state.block!!
        assertEquals(SessionKind.SHORT_BREAK, breakBlock.kind)
        assertEquals(5L * FocusTime.MINUTE_MS, breakBlock.plannedMs)
        assertEquals(t0 + 25L * FocusTime.MINUTE_MS, breakBlock.startedAtEpochMs)
        assertEquals(t0 + 30L * FocusTime.MINUTE_MS, breakBlock.deadlineEpochMs)
        assertEquals(session, engine.state.lastCompletedFocus)
    }

    @Test
    fun pauseFreezesRemainingAndResumeRebuildsDeadlineWithoutTimeLoss() {
        val (engine, clock) = newEngine()
        engine.start()
        clock.advance(10 * FocusTime.MINUTE_MS)
        engine.tick(clock.now)

        engine.pause(clock.now)
        assertEquals(PomodoroStatus.PAUSED, engine.state.status)
        val frozen = engine.state.block!!.pausedRemainingMs
        assertEquals(15L * FocusTime.MINUTE_MS, frozen)

        // Ten minutes of wall-clock pass while paused; the frame must not move.
        clock.advance(10 * FocusTime.MINUTE_MS)
        assertEquals("15:00", engine.frame(clock.now).label)
        assertEquals(15L * FocusTime.MINUTE_MS, engine.state.remainingMs(clock.now))
        // tick while paused is a no-op.
        assertTrue(engine.tick(clock.now).isEmpty())
        assertEquals(PomodoroStatus.PAUSED, engine.state.status)

        engine.resume(clock.now)
        assertEquals(PomodoroStatus.RUNNING, engine.state.status)
        val resumedDeadline = engine.state.block!!.deadlineEpochMs
        assertEquals(clock.now + 15L * FocusTime.MINUTE_MS, resumedDeadline)

        // Run to the rebuilt deadline: total active time is exactly 25 minutes.
        clock.now = resumedDeadline
        val events = engine.tick(clock.now)
        val session = (events.single() as PomodoroEvent.BlockCompleted).session
        assertEquals(1500, session.actualSeconds)
        assertEquals(resumedDeadline, session.endedAtEpochMs)
        assertEquals(t0 + 25L * FocusTime.MINUTE_MS + 10L * FocusTime.MINUTE_MS, resumedDeadline)
    }

    @Test
    fun largeBackgroundTickCascadesFocusAndBreakWithoutLosingActiveTime() {
        // 1-minute focus + 5-minute short break; a 10-minute tick arrives.
        val config = FocusConfig(
            focusMinutes = 1,
            shortBreakMinutes = 5,
            longBreakMinutes = 15,
            roundsBeforeLong = 4,
            longBreakEnabled = true,
        )
        val (engine, clock) = newEngine(config)
        engine.start()

        clock.advance(10 * FocusTime.MINUTE_MS)
        val events = engine.tick(clock.now)

        // Focus completes at t0+60s; its 5-min break ends at t0+360s, both
        // inside the 10-minute tick, so the engine cascades to READY.
        assertEquals(2, events.size)
        val focusEvent = events[0] as PomodoroEvent.BlockCompleted
        assertEquals(SessionKind.FOCUS, focusEvent.session.kind)
        assertEquals("focus active seconds must not become 600", 60, focusEvent.session.actualSeconds)
        assertEquals(t0 + 60_000L, focusEvent.session.endedAtEpochMs)
        assertEquals(SessionKind.SHORT_BREAK, focusEvent.nextBlockKind)

        val breakEvent = events[1] as PomodoroEvent.BlockCompleted
        assertEquals(SessionKind.SHORT_BREAK, breakEvent.session.kind)
        assertEquals(300, breakEvent.session.actualSeconds)
        assertEquals(t0 + 360_000L, breakEvent.session.endedAtEpochMs)
        assertNull(breakEvent.nextBlockKind)

        assertEquals(PomodoroStatus.READY, engine.state.status)
        assertNull(engine.state.block)
        assertEquals(2, engine.state.roundIndex)
    }

    @Test
    fun roundsSwitchToLongBreakAfterConfiguredCountAndCycleResets() {
        val config = FocusConfig(
            focusMinutes = 1,
            shortBreakMinutes = 1,
            longBreakMinutes = 15,
            roundsBeforeLong = 2,
            longBreakEnabled = true,
        )
        val (engine, clock) = newEngine(config)

        // Round 1: focus -> short break -> READY round 2.
        engine.start()
        val r1Focus = completeAtDeadline(engine, clock).single() as PomodoroEvent.BlockCompleted
        assertEquals(SessionKind.SHORT_BREAK, r1Focus.nextBlockKind)
        val r1Break = completeAtDeadline(engine, clock).single() as PomodoroEvent.BlockCompleted
        assertEquals(SessionKind.SHORT_BREAK, r1Break.session.kind)
        assertEquals(PomodoroStatus.READY, engine.state.status)
        assertEquals(2, engine.state.roundIndex)
        assertEquals(1, engine.state.cycleIndex)

        // Round 2: the second focus triggers the long break; long break ends
        // the cycle and resets round to 1 / cycle to 2.
        engine.start()
        assertEquals(2, engine.state.block!!.roundIndex)
        val r2Focus = completeAtDeadline(engine, clock).single() as PomodoroEvent.BlockCompleted
        assertEquals(SessionKind.LONG_BREAK, r2Focus.nextBlockKind)
        assertEquals(SessionKind.LONG_BREAK, engine.state.block!!.kind)
        assertEquals(15L * FocusTime.MINUTE_MS, engine.state.block!!.plannedMs)

        val longBreak = completeAtDeadline(engine, clock).single() as PomodoroEvent.BlockCompleted
        assertEquals(SessionKind.LONG_BREAK, longBreak.session.kind)
        assertEquals(15, longBreak.session.plannedMinutes)
        assertEquals(PomodoroStatus.READY, engine.state.status)
        assertEquals(1, engine.state.roundIndex)
        assertEquals(2, engine.state.cycleIndex)

        // Index sequence on the four persisted records.
        val records = listOf(r1Focus.session, r1Break.session, r2Focus.session, longBreak.session)
        assertEquals(
            listOf(
                SessionKind.FOCUS to (1 to 1),
                SessionKind.SHORT_BREAK to (1 to 1),
                SessionKind.FOCUS to (2 to 1),
                SessionKind.LONG_BREAK to (2 to 1),
            ),
            records.map { it.kind to (it.roundIndex to it.cycleIndex) },
        )
    }

    @Test
    fun longBreakDisabledAlwaysUsesShortBreak() {
        val config = FocusConfig(1, 1, 15, roundsBeforeLong = 2, longBreakEnabled = false)
        val (engine, clock) = newEngine(config)

        engine.start()
        completeAtDeadline(engine, clock) // round 1 focus -> short
        completeAtDeadline(engine, clock) // short -> READY round 2
        engine.start()
        val event = completeAtDeadline(engine, clock).single() as PomodoroEvent.BlockCompleted
        assertEquals(SessionKind.SHORT_BREAK, event.nextBlockKind)
    }

    @Test
    fun earlyEndFocusRecordsIncompleteWithFloorSecondsAndReturnsReady() {
        val (engine, clock) = newEngine()
        engine.start()
        clock.advance(90_000L) // 90 active seconds
        engine.tick(clock.now)

        val events = engine.endFocusEarly(clock.now)
        val session = (events.single() as PomodoroEvent.FocusEndedEarly).session
        assertFalse(session.completed)
        assertEquals(90, session.actualSeconds)
        assertTrue(session.countsAsFocusMinute) // >= 60 s
        assertEquals(PomodoroStatus.READY, engine.state.status)
        assertNull(engine.state.block)
        // Round cadence is not advanced by an early end.
        assertEquals(1, engine.state.roundIndex)

        // The same round can be started again with the same round index.
        engine.start()
        assertEquals(1, engine.state.block!!.roundIndex)
    }

    @Test
    fun earlyEndUnder60SecondsKeepsRecordButDoesNotCount() {
        val (engine, clock) = newEngine()
        engine.start()
        clock.advance(30_000L)
        val session = (engine.endFocusEarly(clock.now).single() as PomodoroEvent.FocusEndedEarly).session
        assertEquals(30, session.actualSeconds)
        assertFalse(session.completed)
        assertFalse(session.countsAsFocusMinute)
    }

    @Test
    fun earlyEndWhilePausedUsesFrozenActiveTime() {
        val config = FocusConfig(5, 5, 15, 4, true)
        val (engine, clock) = newEngine(config)
        engine.start()
        clock.advance(2 * FocusTime.MINUTE_MS) // 120 s active
        engine.pause(clock.now)
        clock.advance(10 * FocusTime.MINUTE_MS) // confirmation card delay
        val session = (engine.endFocusEarly(clock.now).single() as PomodoroEvent.FocusEndedEarly).session
        assertEquals("paused wall time must not count", 120, session.actualSeconds)
        assertEquals(clock.now, session.endedAtEpochMs)
    }

    @Test
    fun focusCannotBeSkippedButBreakCan() {
        val config = FocusConfig(1, 1, 15, 4, true)
        val (engine, clock) = newEngine(config)
        engine.start()

        // No skip-to-complete on a focus block (anti-inflation).
        assertTrue(engine.skipBreak(clock.now).isEmpty())
        assertEquals(SessionKind.FOCUS, engine.state.block!!.kind)
        assertEquals(PomodoroStatus.RUNNING, engine.state.status)

        // Complete focus naturally -> short break.
        completeAtDeadline(engine, clock)
        val breakBlock = engine.state.block!!
        assertEquals(SessionKind.SHORT_BREAK, breakBlock.kind)

        // Skip the break 30 s in.
        clock.now = breakBlock.startedAtEpochMs + 30_000L
        val events = engine.skipBreak(clock.now)
        val skipped = events.single() as PomodoroEvent.BreakSkipped
        assertFalse(skipped.session.completed)
        assertEquals(30, skipped.session.actualSeconds)
        assertEquals(SessionKind.SHORT_BREAK, skipped.session.kind)
        assertEquals(PomodoroStatus.READY, engine.state.status)
        assertEquals(2, engine.state.roundIndex)
    }

    @Test
    fun startAndPauseAreNoOpsInWrongStatus() {
        val (engine, clock) = newEngine()
        // READY: pause/resume do nothing.
        assertTrue(engine.pause(clock.now).isEmpty())
        assertTrue(engine.resume(clock.now).isEmpty())

        engine.start()
        val firstBlock = engine.state.block
        // Second start while RUNNING is ignored.
        assertTrue(engine.start(clock.now).isEmpty())
        assertEquals(firstBlock, engine.state.block)
        // Resume while RUNNING is ignored.
        assertTrue(engine.resume(clock.now).isEmpty())

        engine.pause(clock.now)
        // Pause again while PAUSED is ignored.
        assertTrue(engine.pause(clock.now).isEmpty())
    }

    @Test
    fun configUpdateAppliesToNextBlockOnly() {
        val (engine, clock) = newEngine(FocusConfig.DEFAULT)
        engine.start()
        assertEquals(25L * FocusTime.MINUTE_MS, engine.state.block!!.plannedMs)

        engine.updateConfig(FocusConfig(1, 30, 60, 6, true))
        // Running block keeps its snapshot.
        assertEquals(25L * FocusTime.MINUTE_MS, engine.state.block!!.plannedMs)

        engine.endFocusEarly(clock.now)
        engine.start()
        assertEquals(1L * FocusTime.MINUTE_MS, engine.state.block!!.plannedMs)
    }

    @Test
    fun customMaxFocusRenders120Minutes() {
        val config = FocusConfig(
            focusMinutes = FocusRules.FOCUS_MAX_MINUTES,
            shortBreakMinutes = FocusRules.SHORT_BREAK_MAX_MINUTES,
            longBreakMinutes = FocusRules.LONG_BREAK_MAX_MINUTES,
            roundsBeforeLong = 6,
            longBreakEnabled = true,
        )
        val (engine, clock) = newEngine(config)
        engine.start()
        assertEquals("120:00", engine.frame(clock.now).label)
        assertEquals(120L * FocusTime.MINUTE_MS, engine.state.block!!.plannedMs)
    }

    @Test
    fun frameCeilingLabelAtOneMsBeforeDeadline() {
        val (engine, clock) = newEngine()
        engine.start()
        clock.now = t0 + 25L * FocusTime.MINUTE_MS - 1L
        val frame = engine.frame(clock.now)
        assertEquals(1L, frame.remainingMs)
        assertEquals("00:01", frame.label) // ceil(1 ms) = 1 second
    }

    @Test
    fun clearCompletionNoticeClearsLastCompletedFocus() {
        val (engine, clock) = newEngine()
        engine.start()
        completeAtDeadline(engine, clock)
        assertTrue(engine.state.lastCompletedFocus != null)
        engine.clearCompletionNotice()
        assertNull(engine.state.lastCompletedFocus)
        // Clearing again is safe.
        engine.clearCompletionNotice()
    }
}
