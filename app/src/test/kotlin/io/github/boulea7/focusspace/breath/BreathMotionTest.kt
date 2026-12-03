// FOCUSSPACE-VENDOR-TEST: copied with the Cloudbreath breath kernel snapshot
// from cloudbreath-xr @ b49d7bd5fbd58a345b79070e411c0611246b2bf3 (MIT,
// Copyright (c) 2026 Boulea7); package relocated; assertions unchanged so the
// millisecond constants stay locked value-for-value with Cloudbreath.
package io.github.boulea7.focusspace.breath

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BreathMotion: the cloud scale / glow envelope is a pure phase-progress
 * function with the SPEC 4.1 endpoints and the SPEC 8 reduced-motion curve.
 */
class BreathMotionTest {

    private fun assertEqualsDelta(expected: Double, actual: Double) =
        assertEquals(expected, actual, 1e-9)

    @Test
    fun inhaleEndpointsMatchSpecScaleAndGlow() {
        // p=0: contracted/dim.
        assertEqualsDelta(0.0, BreathMotion.fullness(Phase.INHALE, 0.0))
        assertEqualsDelta(BreathMotion.SCALE_MIN, BreathMotion.scaleFor(Phase.INHALE, 0.0))
        assertEqualsDelta(BreathMotion.GLOW_ALPHA_MIN, BreathMotion.glowAlphaFor(Phase.INHALE, 0.0))

        // p=1: expanded/bright (scale 1.10, glow 1.00).
        assertEqualsDelta(1.0, BreathMotion.fullness(Phase.INHALE, 1.0))
        assertEqualsDelta(BreathMotion.SCALE_MAX, BreathMotion.scaleFor(Phase.INHALE, 1.0))
        assertEqualsDelta(BreathMotion.GLOW_ALPHA_MAX, BreathMotion.glowAlphaFor(Phase.INHALE, 1.0))
    }

    @Test
    fun inhaleMidpointUsesSineEase() {
        // At p=0.5 the sine ease is ~0.5 -> scale 0.99, glow 0.725.
        assertEqualsDelta(0.5, BreathMotion.fullness(Phase.INHALE, 0.5))
        assertEqualsDelta(0.99, BreathMotion.scaleFor(Phase.INHALE, 0.5))
        assertEqualsDelta(0.725, BreathMotion.glowAlphaFor(Phase.INHALE, 0.5))
    }

    @Test
    fun exhaleIsReverseOfInhale() {
        // Exhale starts full and ends empty.
        assertEqualsDelta(1.0, BreathMotion.fullness(Phase.EXHALE, 0.0))
        assertEqualsDelta(BreathMotion.SCALE_MAX, BreathMotion.scaleFor(Phase.EXHALE, 0.0))
        assertEqualsDelta(0.0, BreathMotion.fullness(Phase.EXHALE, 1.0))
        assertEqualsDelta(BreathMotion.SCALE_MIN, BreathMotion.scaleFor(Phase.EXHALE, 1.0))
        // Mid-exhale matches mid-inhale envelope value.
        assertEqualsDelta(0.5, BreathMotion.fullness(Phase.EXHALE, 0.5))
        assertEqualsDelta(0.99, BreathMotion.scaleFor(Phase.EXHALE, 0.5))
    }

    @Test
    fun holdPhasesPinEndpoints() {
        // HOLD_IN keeps the expanded endpoint at any progress.
        for (p in listOf(0.0, 0.25, 0.5, 0.9, 1.0)) {
            assertEqualsDelta(1.0, BreathMotion.fullness(Phase.HOLD_IN, p))
            assertEqualsDelta(BreathMotion.SCALE_MAX, BreathMotion.scaleFor(Phase.HOLD_IN, p))
        }
        // HOLD_OUT keeps the contracted endpoint.
        for (p in listOf(0.0, 0.25, 0.5, 0.9, 1.0)) {
            assertEqualsDelta(0.0, BreathMotion.fullness(Phase.HOLD_OUT, p))
            assertEqualsDelta(BreathMotion.SCALE_MIN, BreathMotion.scaleFor(Phase.HOLD_OUT, p))
        }
    }

    @Test
    fun normalInhaleScaleIsMonotonic() {
        var previous = BreathMotion.scaleFor(Phase.INHALE, 0.0)
        for (i in 1..20) {
            val p = i / 20.0
            val current = BreathMotion.scaleFor(Phase.INHALE, p)
            assertTrue("scale must increase at p=$p: $previous -> $current", current > previous)
            previous = current
        }
        // Exhale is strictly decreasing.
        previous = BreathMotion.scaleFor(Phase.EXHALE, 0.0)
        for (i in 1..20) {
            val p = i / 20.0
            val current = BreathMotion.scaleFor(Phase.EXHALE, p)
            assertTrue("scale must decrease at p=$p: $previous -> $current", current < previous)
            previous = current
        }
    }

    @Test
    fun reducedMotionUsesLinearCurveAndSmallerAmplitude() {
        // Linear fullness at midpoint = 0.5 -> scale 0.88 + 0.10*0.5 = 0.93.
        assertEqualsDelta(0.5, BreathMotion.fullness(Phase.INHALE, 0.5, reduceMotion = true))
        assertEqualsDelta(0.93, BreathMotion.scaleFor(Phase.INHALE, 0.5, reduceMotion = true))
        // Endpoints: floor 0.88 and reduced max 0.98 (amplitude 0.10).
        assertEqualsDelta(0.88, BreathMotion.scaleFor(Phase.INHALE, 0.0, reduceMotion = true))
        assertEqualsDelta(0.98, BreathMotion.scaleFor(Phase.INHALE, 1.0, reduceMotion = true))
        assertEqualsDelta(0.88, BreathMotion.scaleFor(Phase.EXHALE, 1.0, reduceMotion = true))
        assertEqualsDelta(0.98, BreathMotion.scaleFor(Phase.EXHALE, 0.0, reduceMotion = true))

        // Reduced inhale is linear: scale at p=0.25 is exactly 0.905.
        assertEqualsDelta(0.905, BreathMotion.scaleFor(Phase.INHALE, 0.25, reduceMotion = true))
        // Normal sine at p=0.25 is not linear (e < 0.25 due to slow start).
        val normalAtQuarter = BreathMotion.scaleFor(Phase.INHALE, 0.25, reduceMotion = false)
        assertTrue(normalAtQuarter < 0.88 + 0.22 * 0.25)
    }

    @Test
    fun progressIsClampedAndReadyScaleIsSpecConstant() {
        // Out-of-range progress clamps to the nearest endpoint.
        assertEqualsDelta(BreathMotion.SCALE_MAX, BreathMotion.scaleFor(Phase.INHALE, 1.5))
        assertEqualsDelta(BreathMotion.SCALE_MIN, BreathMotion.scaleFor(Phase.INHALE, -0.5))
        assertEqualsDelta(BreathMotion.SCALE_MIN, BreathMotion.scaleFor(Phase.EXHALE, 1.5))
        assertEquals(0.92, BreathMotion.READY_SCALE, 1e-12)
    }
}
