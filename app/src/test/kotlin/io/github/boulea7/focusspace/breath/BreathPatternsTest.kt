// FOCUSSPACE-VENDOR-TEST: copied with the Cloudbreath breath kernel snapshot
// from cloudbreath-xr @ b49d7bd5fbd58a345b79070e411c0611246b2bf3 (MIT,
// Copyright (c) 2026 Boulea7); package relocated; assertions unchanged so the
// millisecond constants stay locked value-for-value with Cloudbreath.
package io.github.boulea7.focusspace.breath

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SPEC 4.1 table: every phase millisecond constant, phase order, cycle period
 * and approximate frequency must match the spec exactly.
 */
class BreathPatternsTest {

    @Test
    fun fourSevenEightPhaseConstantsMatchSpec() {
        val pattern = BreathPatterns.FOUR_SEVEN_EIGHT
        assertEquals(
            listOf(Phase.INHALE, Phase.HOLD_IN, Phase.EXHALE),
            pattern.phases.map { it.phase },
        )
        assertEquals(4_000L, pattern.phases[0].durationMs)
        assertEquals(7_000L, pattern.phases[1].durationMs)
        assertEquals(8_000L, pattern.phases[2].durationMs)
        // No hold-out phase for 4-7-8.
        assertEquals(3, pattern.phases.size)
        assertEquals(19_000L, pattern.cycleDurationMs)
    }

    @Test
    fun boxPhaseConstantsMatchSpec() {
        val pattern = BreathPatterns.BOX
        assertEquals(
            listOf(Phase.INHALE, Phase.HOLD_IN, Phase.EXHALE, Phase.HOLD_OUT),
            pattern.phases.map { it.phase },
        )
        assertTrue(pattern.phases.all { it.durationMs == 4_000L })
        assertEquals(16_000L, pattern.cycleDurationMs)
    }

    @Test
    fun resonantPhaseConstantsMatchSpec() {
        val pattern = BreathPatterns.RESONANT
        assertEquals(
            listOf(Phase.INHALE, Phase.EXHALE),
            pattern.phases.map { it.phase },
        )
        assertEquals(5_500L, pattern.phases[0].durationMs)
        assertEquals(5_400L, pattern.phases[1].durationMs)
        assertEquals(10_900L, pattern.cycleDurationMs)
    }

    @Test
    fun cycleFrequenciesMatchSpecApproximations() {
        // 4-7-8: 19 s cycle -> ~3.2 breaths/min.
        assertEquals(3.1579, BreathPatterns.cyclesPerMinute(BreathPatterns.FOUR_SEVEN_EIGHT), 0.01)
        // Box: 16 s -> exactly 3.75 / min.
        assertEquals(3.75, BreathPatterns.cyclesPerMinute(BreathPatterns.BOX), 1e-9)
        // Resonant: 10.9 s -> ~5.5 / min.
        assertEquals(5.5046, BreathPatterns.cyclesPerMinute(BreathPatterns.RESONANT), 0.01)
    }

    @Test
    fun modeIdsAreStableAndParseTolerantly() {
        assertEquals("478", BreathMode.FOUR_SEVEN_EIGHT.id)
        assertEquals("box", BreathMode.BOX.id)
        assertEquals("resonant", BreathMode.RESONANT.id)

        assertEquals(BreathMode.FOUR_SEVEN_EIGHT, BreathMode.fromId("478"))
        assertEquals(BreathMode.BOX, BreathMode.fromId("box"))
        assertEquals(BreathMode.RESONANT, BreathMode.fromId("resonant"))
        // Unknown / null / blank-ish values fall back to the spec default.
        assertEquals(BreathMode.RESONANT, BreathMode.fromId("unknown"))
        assertEquals(BreathMode.RESONANT, BreathMode.fromId(null))
    }

    @Test
    fun durationOptionsAreExactlyThreeFiveTen() {
        assertEquals(listOf(3, 5, 10), BreathPatterns.DURATION_OPTIONS_MINUTES)
        assertEquals(5, BreathPatterns.DEFAULT_DURATION_MINUTES)
    }

    @Test
    fun phaseLabelKeysMapToBilingualCopyKeys() {
        assertEquals("phase_inhale", Phase.INHALE.labelKey)
        assertEquals("phase_exhale", Phase.EXHALE.labelKey)
        assertEquals("phase_hold", Phase.HOLD_IN.labelKey)
        assertEquals("phase_hold", Phase.HOLD_OUT.labelKey)
    }

    @Test
    fun countdownUsesCeilingSeconds() {
        // Exact whole-second phases start at their digit.
        assertEquals(4, BreathPatterns.countdownSeconds(4_000L))
        assertEquals(7, BreathPatterns.countdownSeconds(7_000L))
        assertEquals(8, BreathPatterns.countdownSeconds(8_000L))
        // ceil(4001/1000) = 5 (values above a full phase are outside the
        // engine's range but the helper implements the raw ceil formula).
        assertEquals(5, BreathPatterns.countdownSeconds(4_001L))
        assertEquals(4, BreathPatterns.countdownSeconds(3_001L))
        assertEquals(3, BreathPatterns.countdownSeconds(3_000L))
        assertEquals(1, BreathPatterns.countdownSeconds(1L))
        assertEquals(0, BreathPatterns.countdownSeconds(0L))
        // Non-integer resonant phases follow the mandated ceil formula.
        assertEquals(6, BreathPatterns.countdownSeconds(5_500L))
        assertEquals(6, BreathPatterns.countdownSeconds(5_400L))
        assertEquals(5, BreathPatterns.countdownSeconds(5_000L))
        assertEquals(6, BreathPatterns.countdownSeconds(5_001L))
        // Negative / zero are clamped.
        assertEquals(0, BreathPatterns.countdownSeconds(-10L))
    }

    @Test
    fun timeFormatMmSsBoundaries() {
        assertEquals("00:00", CloudbreathTime.formatMmSs(0L))
        assertEquals("00:00", CloudbreathTime.formatMmSs(-5_000L))
        assertEquals("00:01", CloudbreathTime.formatMmSs(1_000L))
        assertEquals("00:01", CloudbreathTime.formatMmSs(1L)) // ceil
        assertEquals("02:30", CloudbreathTime.formatMmSs(150_000L))
        assertEquals("05:00", CloudbreathTime.formatMmSs(300_000L))
        // 299.001 s ceilings to 300 s -> 05:00.
        assertEquals("05:00", CloudbreathTime.formatMmSs(299_001L))
        // Exactly 299 s -> 04:59.
        assertEquals("04:59", CloudbreathTime.formatMmSs(299_000L))
        assertEquals("10:00", CloudbreathTime.formatMmSs(600_000L))
        assertEquals("01:01", CloudbreathTime.formatMmSs(61_000L))
    }

    @Test
    fun patternRejectsEmptyPhasesAndNonPositiveDurations() {
        try {
            BreathPattern(BreathMode.BOX, emptyList())
            throw AssertionError("expected IllegalArgumentException for empty phases")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
        try {
            PhaseSegment(Phase.INHALE, 0L)
            throw AssertionError("expected IllegalArgumentException for zero duration")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
        // Empty / unknown ids also resolve to the default mode.
        assertEquals(BreathMode.RESONANT, BreathMode.fromId(""))
    }
}
