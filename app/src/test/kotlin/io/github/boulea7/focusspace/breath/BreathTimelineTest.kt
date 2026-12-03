// FOCUSSPACE-VENDOR-TEST: copied with the Cloudbreath breath kernel snapshot
// from cloudbreath-xr @ b49d7bd5fbd58a345b79070e411c0611246b2bf3 (MIT,
// Copyright (c) 2026 Boulea7); package relocated; assertions unchanged so the
// millisecond constants stay locked value-for-value with Cloudbreath.
package io.github.boulea7.focusspace.breath

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BreathTimeline: phase walk across exact boundaries, cycle counting and
 * session progress. These lock the millisecond semantics the UI animates from.
 */
class BreathTimelineTest {

    private val planned5Min = 5 * BreathPatterns.DEFAULT_DURATION_MINUTES * CloudbreathTime.MINUTE_MS

    @Test
    fun atZeroStartsAtFirstPhaseWithFullRemaining() {
        val frame = BreathTimeline.frame(BreathMode.FOUR_SEVEN_EIGHT, 0L, planned5Min)
        assertEquals(Phase.INHALE, frame.phase)
        assertEquals(0, frame.phaseIndex)
        assertEquals(0L, frame.phaseElapsedMs)
        assertEquals(4_000L, frame.phaseRemainingMs)
        assertEquals(0.0, frame.phaseProgress, 1e-12)
        assertEquals(4, frame.phaseCountdownSeconds)
        assertEquals(0, frame.cycleCount)
        assertEquals(0.0, frame.cycleProgress, 1e-12)
        assertEquals(planned5Min, frame.sessionRemainingMs)
        assertEquals(0.0, frame.sessionProgress, 1e-12)
    }

    @Test
    fun midInhaleReportsProgressAndRemaining() {
        val frame = BreathTimeline.frame(BreathMode.FOUR_SEVEN_EIGHT, 2_000L, planned5Min)
        assertEquals(Phase.INHALE, frame.phase)
        assertEquals(2_000L, frame.phaseElapsedMs)
        assertEquals(2_000L, frame.phaseRemainingMs)
        assertEquals(0.5, frame.phaseProgress, 1e-12)
        assertEquals(2, frame.phaseCountdownSeconds)
    }

    @Test
    fun exactPhaseBoundaryBelongsToNextPhaseAtStart() {
        // 478: inhale ends at 4000 -> HOLD_IN starts.
        val at4000 = BreathTimeline.frame(BreathMode.FOUR_SEVEN_EIGHT, 4_000L, planned5Min)
        assertEquals(Phase.HOLD_IN, at4000.phase)
        assertEquals(1, at4000.phaseIndex)
        assertEquals(0L, at4000.phaseElapsedMs)
        assertEquals(7_000L, at4000.phaseRemainingMs)
        assertEquals(7, at4000.phaseCountdownSeconds)

        // HOLD_IN ends at 11000 -> EXHALE starts (8000).
        val at11000 = BreathTimeline.frame(BreathMode.FOUR_SEVEN_EIGHT, 11_000L, planned5Min)
        assertEquals(Phase.EXHALE, at11000.phase)
        assertEquals(2, at11000.phaseIndex)
        assertEquals(8_000L, at11000.phaseRemainingMs)
        assertEquals(8, at11000.phaseCountdownSeconds)

        // Just before a boundary stays in the previous phase with 1 ms left.
        val at10999 = BreathTimeline.frame(BreathMode.FOUR_SEVEN_EIGHT, 10_999L, planned5Min)
        assertEquals(Phase.HOLD_IN, at10999.phase)
        assertEquals(6_999L, at10999.phaseElapsedMs)
        assertEquals(1L, at10999.phaseRemainingMs)
        assertEquals(1, at10999.phaseCountdownSeconds)
    }

    @Test
    fun cycleBoundaryIncrementsCycleCountAndRestartsInhale() {
        // Exactly one 19 s cycle completed.
        val atCycleEnd = BreathTimeline.frame(BreathMode.FOUR_SEVEN_EIGHT, 19_000L, planned5Min)
        assertEquals(1, atCycleEnd.cycleCount)
        assertEquals(Phase.INHALE, atCycleEnd.phase)
        assertEquals(0L, atCycleEnd.phaseElapsedMs)
        assertEquals(4_000L, atCycleEnd.phaseRemainingMs)
        assertEquals(0.0, atCycleEnd.cycleProgress, 1e-12)

        // Two cycles + 2 s into the third inhale.
        val twoCyclesPlus = BreathTimeline.frame(BreathMode.FOUR_SEVEN_EIGHT, 38_000L + 2_000L, planned5Min)
        assertEquals(2, twoCyclesPlus.cycleCount)
        assertEquals(Phase.INHALE, twoCyclesPlus.phase)
        assertEquals(2_000L, twoCyclesPlus.phaseElapsedMs)
    }

    @Test
    fun boxWalksFourEqualPhasesAndCyclesAt16Seconds() {
        assertEquals(Phase.INHALE, BreathTimeline.frame(BreathMode.BOX, 0L, planned5Min).phase)
        assertEquals(Phase.HOLD_IN, BreathTimeline.frame(BreathMode.BOX, 4_000L, planned5Min).phase)
        assertEquals(Phase.EXHALE, BreathTimeline.frame(BreathMode.BOX, 8_000L, planned5Min).phase)
        assertEquals(Phase.HOLD_OUT, BreathTimeline.frame(BreathMode.BOX, 12_000L, planned5Min).phase)

        val atCycle = BreathTimeline.frame(BreathMode.BOX, 16_000L, planned5Min)
        assertEquals(1, atCycle.cycleCount)
        assertEquals(Phase.INHALE, atCycle.phase)
        assertEquals(4_000L, atCycle.phaseRemainingMs)

        // Mid hold-out.
        val midHoldOut = BreathTimeline.frame(BreathMode.BOX, 14_000L, planned5Min)
        assertEquals(Phase.HOLD_OUT, midHoldOut.phase)
        assertEquals(2_000L, midHoldOut.phaseElapsedMs)
        assertEquals(2_000L, midHoldOut.phaseRemainingMs)
    }

    @Test
    fun resonantSwitchesAt5500AndCyclesAt10900() {
        val before = BreathTimeline.frame(BreathMode.RESONANT, 5_499L, planned5Min)
        assertEquals(Phase.INHALE, before.phase)
        assertEquals(1L, before.phaseRemainingMs)

        val atSwitch = BreathTimeline.frame(BreathMode.RESONANT, 5_500L, planned5Min)
        assertEquals(Phase.EXHALE, atSwitch.phase)
        assertEquals(5_400L, atSwitch.phaseRemainingMs)
        // Ceiling of 5.4 s is 6 at the first frame (spec formula).
        assertEquals(6, atSwitch.phaseCountdownSeconds)

        val atCycle = BreathTimeline.frame(BreathMode.RESONANT, 10_900L, planned5Min)
        assertEquals(1, atCycle.cycleCount)
        assertEquals(Phase.INHALE, atCycle.phase)
        assertEquals(5_500L, atCycle.phaseRemainingMs)
    }

    @Test
    fun sessionRemainingAndProgressTrackPlannedDuration() {
        val half = BreathTimeline.frame(BreathMode.BOX, 150_000L, 300_000L)
        assertEquals(150_000L, half.sessionRemainingMs)
        assertEquals(0.5, half.sessionProgress, 1e-12)

        val done = BreathTimeline.frame(BreathMode.BOX, 300_000L, 300_000L)
        assertEquals(0L, done.sessionRemainingMs)
        assertEquals(1.0, done.sessionProgress, 1e-12)

        // Over-run is clamped for session fields but phase math keeps cycling.
        val over = BreathTimeline.frame(BreathMode.BOX, 301_000L, 300_000L)
        assertEquals(0L, over.sessionRemainingMs)
        assertEquals(1.0, over.sessionProgress, 1e-12)
        assertTrue(over.cycleCount >= 18) // 301s / 16s
    }

    @Test
    fun negativeElapsedIsTreatedAsZero() {
        val frame = BreathTimeline.frame(BreathMode.BOX, -100L, planned5Min)
        assertEquals(0L, frame.activeElapsedMs)
        assertEquals(Phase.INHALE, frame.phase)
    }

    @Test
    fun largeDeltaWalksManyCyclesWithoutState() {
        // A single 30-minute active delta must resolve deterministically.
        val elapsed = 30 * 60_000L
        val frame = BreathTimeline.frame(BreathMode.FOUR_SEVEN_EIGHT, elapsed, 10 * 60_000L)
        // 1_800_000 = 94 * 19_000 + 14_000 -> 94 completed cycles, 14 s into cycle:
        // INHALE [0,4s) HOLD_IN [4,11s) EXHALE [11,19s) -> EXHALE at 3 s elapsed.
        assertEquals(94, frame.cycleCount)
        assertEquals(14_000L, elapsed % frame.cycleDurationMs)
        assertEquals(Phase.EXHALE, frame.phase)
        assertEquals(3_000L, frame.phaseElapsedMs)
        assertEquals(5_000L, frame.phaseRemainingMs)
        // Session fields clamp at the 10-minute plan.
        assertEquals(0L, frame.sessionRemainingMs)
        assertEquals(1.0, frame.sessionProgress, 1e-12)
    }
}
