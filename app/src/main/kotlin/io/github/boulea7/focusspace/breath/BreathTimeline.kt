// FOCUSSPACE-VENDOR: from cloudbreath-xr @ b49d7bd5fbd58a345b79070e411c0611246b2bf3
// (MIT, Copyright (c) 2026 Boulea7); package relocated from
// io.github.boulea7.cloudbreath.core to io.github.boulea7.focusspace.breath;
// logic unchanged. Snapshot source kernel commit: d4be6cfde119a8ab80f3e408aae578b01615dab2.
// See THIRD_PARTY_NOTICES.md for the license ledger and MIT full text.
package io.github.boulea7.focusspace.breath

/**
 * Immutable per-frame rhythm state. Everything the UI needs to render the cloud,
 * the phase label/countdown and the session progress is a pure function of
 * [activeElapsedMs] (RUNNING-only accumulated time) plus the configured mode
 * and planned duration — there is no independent animation clock, so pausing
 * or returning from background cannot desynchronise the cloud.
 */
data class BreathFrame(
    val mode: BreathMode,
    val activeElapsedMs: Long,
    val plannedMs: Long,
    /** Current phase in the mode's phase table. */
    val phase: Phase,
    /** Index of [phase] inside [BreathPattern.phases]. */
    val phaseIndex: Int,
    /** Milliseconds elapsed inside the current phase. */
    val phaseElapsedMs: Long,
    /** Milliseconds remaining in the current phase (half-open interval). */
    val phaseRemainingMs: Long,
    /** 0..1 progress inside the current phase. */
    val phaseProgress: Double,
    /** Ceiling seconds for the phase countdown digit. */
    val phaseCountdownSeconds: Int,
    /** Number of fully completed cycles (increments at each cycle boundary). */
    val cycleCount: Int,
    val cycleDurationMs: Long,
    /** 0..1 progress inside the current cycle. */
    val cycleProgress: Double,
    /** plannedMs - activeElapsedMs, clamped at 0. */
    val sessionRemainingMs: Long,
    /** 0..1 session progress. */
    val sessionProgress: Double,
)

/**
 * Pure phase/timing math (SPEC 4.1). Time is split into cycles of
 * [BreathPattern.cycleDurationMs]; within a cycle the phase table is walked
 * with half-open intervals `[segmentStart, segmentEnd)`, so an exact boundary
 * belongs to the next phase at progress 0.
 */
object BreathTimeline {

    fun frame(
        mode: BreathMode,
        activeElapsedMs: Long,
        plannedMs: Long,
    ): BreathFrame {
        val pattern = BreathPatterns.pattern(mode)
        val elapsed = activeElapsedMs.coerceAtLeast(0L)
        val planned = plannedMs.coerceAtLeast(1L)

        val cycleMs = pattern.cycleDurationMs
        val completedCycles = (elapsed / cycleMs).toInt()
        val withinCycle = elapsed % cycleMs

        var segmentStart = 0L
        var phaseIndex = 0
        var segment = pattern.phases[0]
        for ((index, candidate) in pattern.phases.withIndex()) {
            val segmentEnd = segmentStart + candidate.durationMs
            if (withinCycle < segmentEnd || index == pattern.phases.lastIndex) {
                phaseIndex = index
                segment = candidate
                break
            }
            segmentStart = segmentEnd
        }

        val phaseElapsed = withinCycle - segmentStart
        val phaseRemaining = segment.durationMs - phaseElapsed
        val phaseProgress = if (segment.durationMs <= 0L) 0.0
        else phaseElapsed.toDouble() / segment.durationMs

        val sessionRemaining = (planned - elapsed).coerceAtLeast(0L)
        val sessionProgress = (elapsed.toDouble() / planned).coerceIn(0.0, 1.0)

        return BreathFrame(
            mode = mode,
            activeElapsedMs = elapsed,
            plannedMs = planned,
            phase = segment.phase,
            phaseIndex = phaseIndex,
            phaseElapsedMs = phaseElapsed,
            phaseRemainingMs = phaseRemaining,
            phaseProgress = phaseProgress,
            phaseCountdownSeconds = BreathPatterns.countdownSeconds(phaseRemaining),
            cycleCount = completedCycles,
            cycleDurationMs = cycleMs,
            cycleProgress = withinCycle.toDouble() / cycleMs,
            sessionRemainingMs = sessionRemaining,
            sessionProgress = sessionProgress,
        )
    }
}
