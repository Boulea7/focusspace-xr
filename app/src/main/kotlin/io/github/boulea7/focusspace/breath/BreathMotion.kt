// FOCUSSPACE-VENDOR: from cloudbreath-xr @ b49d7bd5fbd58a345b79070e411c0611246b2bf3
// (MIT, Copyright (c) 2026 Boulea7); package relocated from
// io.github.boulea7.cloudbreath.core to io.github.boulea7.focusspace.breath;
// logic unchanged. Snapshot source kernel commit: d4be6cfde119a8ab80f3e408aae578b01615dab2.
// See THIRD_PARTY_NOTICES.md for the license ledger and MIT full text.
package io.github.boulea7.focusspace.breath

import kotlin.math.cos
import kotlin.math.PI

/**
 * Pure cloud deformation envelope (SPEC 4.1 + accessibility rule SPEC 8).
 *
 * The cloud is a pure function of the engine phase progress — no independent
 * animation clock — so pause / resume / background return stay perfectly aligned.
 *
 * `fullness` is the cloud's "breath fullness" in [0,1]: 0 = contracted/dim
 * (end of exhale), 1 = expanded/bright (end of inhale).
 */
object BreathMotion {
    /** READY idle cloud scale (SPEC step 1: static at scale ~0.92). */
    const val READY_SCALE: Double = 0.92

    /** Running envelope endpoints (SPEC 4.1: scale 0.88 <-> 1.10). */
    const val SCALE_MIN: Double = 0.88
    const val SCALE_MAX: Double = 1.10
    const val SCALE_AMPLITUDE: Double = SCALE_MAX - SCALE_MIN // 0.22

    /** Reduced-motion amplitude (SPEC 8: 0.22 -> 0.10, linear curve). */
    const val REDUCED_SCALE_AMPLITUDE: Double = 0.10

    /** Halo alpha endpoints (SPEC 4.1: 0.45 + 0.55*e -> 0.45 <-> 1.00). */
    const val GLOW_ALPHA_MIN: Double = 0.45
    const val GLOW_ALPHA_MAX: Double = 1.00

    /**
     * Breath fullness for a phase at progress [phaseProgress] in `[0,1]`.
     *
     * Normal motion uses the sine ease `e = 0.5 - 0.5*cos(pi*p)` on inhale
     * (and its reverse on exhale); holds pin the endpoint. With
     * [reduceMotion] the curve is linear instead (SPEC 8).
     */
    fun fullness(phase: Phase, phaseProgress: Double, reduceMotion: Boolean = false): Double {
        val p = phaseProgress.coerceIn(0.0, 1.0)
        return when (phase) {
            Phase.INHALE -> if (reduceMotion) p else sineEaseInOut(p)
            Phase.EXHALE -> if (reduceMotion) 1.0 - p else 1.0 - sineEaseInOut(p)
            Phase.HOLD_IN -> 1.0
            Phase.HOLD_OUT -> 0.0
        }
    }

    /**
     * Cloud scale for a given fullness. Normal amplitude is 0.22 around the
     * 0.88 floor; reduced motion keeps the same floor with 0.10 amplitude.
     */
    fun scale(fullness: Double, reduceMotion: Boolean = false): Double {
        val amplitude = if (reduceMotion) REDUCED_SCALE_AMPLITUDE else SCALE_AMPLITUDE
        return SCALE_MIN + amplitude * fullness.coerceIn(0.0, 1.0)
    }

    /** Halo / brightness alpha for a given fullness (0.45 <-> 1.00). */
    fun glowAlpha(fullness: Double): Double =
        GLOW_ALPHA_MIN + (GLOW_ALPHA_MAX - GLOW_ALPHA_MIN) * fullness.coerceIn(0.0, 1.0)

    /** Convenience: scale directly from phase + progress. */
    fun scaleFor(phase: Phase, phaseProgress: Double, reduceMotion: Boolean = false): Double =
        scale(fullness(phase, phaseProgress, reduceMotion), reduceMotion)

    /** Convenience: glow alpha directly from phase + progress. */
    fun glowAlphaFor(phase: Phase, phaseProgress: Double, reduceMotion: Boolean = false): Double =
        glowAlpha(fullness(phase, phaseProgress, reduceMotion))

    /** `e = 0.5 - 0.5*cos(pi*p)`: zero-slope at both endpoints. */
    fun sineEaseInOut(p: Double): Double = 0.5 - 0.5 * cos(PI * p.coerceIn(0.0, 1.0))
}
