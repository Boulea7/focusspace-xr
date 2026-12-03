// FOCUSSPACE-VENDOR: from cloudbreath-xr @ b49d7bd5fbd58a345b79070e411c0611246b2bf3
// (MIT, Copyright (c) 2026 Boulea7); package relocated from
// io.github.boulea7.cloudbreath.core to io.github.boulea7.focusspace.breath;
// logic unchanged. Snapshot source kernel commit: d4be6cfde119a8ab80f3e408aae578b01615dab2.
// See THIRD_PARTY_NOTICES.md for the license ledger and MIT full text.
package io.github.boulea7.focusspace.breath

/** Stable persisted mode ids (top-level compile-time constants so enum entries can reference them). */
const val BREATH_MODE_ID_478: String = "478"
const val BREATH_MODE_ID_BOX: String = "box"
const val BREATH_MODE_ID_RESONANT: String = "resonant"

/**
 * Breathing phase of a pattern. [labelKey] maps to the bilingual string keys
 * (`phase_inhale` / `phase_hold` / `phase_exhale`) consumed by the UI copy.
 */
enum class Phase {
    INHALE,
    HOLD_IN,
    EXHALE,
    HOLD_OUT,
    ;

    val labelKey: String
        get() = when (this) {
            INHALE -> "phase_inhale"
            EXHALE -> "phase_exhale"
            HOLD_IN, HOLD_OUT -> "phase_hold"
        }
}

/** One timed phase inside a [BreathPattern]. Durations are active milliseconds. */
data class PhaseSegment(
    val phase: Phase,
    val durationMs: Long,
) {
    init {
        require(durationMs > 0L) { "Phase duration must be positive: $phase=$durationMs" }
    }
}

/**
 * The three verified breathing modes (SPEC 4.1). The [id] is the stable
 * persisted / JSON value (`478` / `box` / `resonant`); display names live in
 * the bilingual UI strings, not here.
 */
enum class BreathMode(val id: String) {
    FOUR_SEVEN_EIGHT(BREATH_MODE_ID_478),
    BOX(BREATH_MODE_ID_BOX),
    RESONANT(BREATH_MODE_ID_RESONANT),
    ;

    companion object {
        const val ID_478: String = BREATH_MODE_ID_478
        const val ID_BOX: String = BREATH_MODE_ID_BOX
        const val ID_RESONANT: String = BREATH_MODE_ID_RESONANT

        /** Default mode per SPEC step 1: resonant (~5.5 breaths/min). */
        val DEFAULT: BreathMode = RESONANT

        /** Tolerant parse for persisted values; unknown / null falls back to default. */
        fun fromId(id: String?): BreathMode =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/**
 * An ordered phase table for one mode. The cycle duration is the sum of its
 * phase constants and is the only rhythm period the engine uses.
 */
data class BreathPattern(
    val mode: BreathMode,
    val phases: List<PhaseSegment>,
) {
    val cycleDurationMs: Long = phases.sumOf { it.durationMs }

    init {
        require(phases.isNotEmpty()) { "BreathPattern requires at least one phase" }
    }
}

/**
 * Canonical breathing constants and pattern tables (SPEC 4.1 table).
 *
 * These millisecond values are the single source of truth: the engine, the
 * cloud motion envelope and the JVM tests all derive from them. Do not duplicate
 * phase durations in UI or animation code.
 */
object BreathPatterns {
    // 4-7-8: inhale 4000 -> hold-in 7000 -> exhale 8000 (no hold-out).
    const val INHALE_478_MS: Long = 4_000L
    const val HOLD_IN_478_MS: Long = 7_000L
    const val EXHALE_478_MS: Long = 8_000L

    // Box breathing: four equal 4000 ms phases.
    const val BOX_PHASE_MS: Long = 4_000L

    // Resonant: inhale 5500 -> exhale 5400 (no holds), ~5.5 cycles/min.
    const val RESONANT_INHALE_MS: Long = 5_500L
    const val RESONANT_EXHALE_MS: Long = 5_400L

    /** Session length options in minutes (SPEC: 3 / 5 / 10). */
    val DURATION_OPTIONS_MINUTES: List<Int> = listOf(3, 5, 10)
    const val DEFAULT_DURATION_MINUTES: Int = 5

    /** A check-in lights a calendar day only when active seconds reach this. */
    const val MIN_LIGHTING_ACTIVE_SECONDS: Int = 60

    /** Recent-records window in the journal window (SPEC 5.2). */
    const val MAX_RECENT_RECORDS: Int = 20

    val FOUR_SEVEN_EIGHT: BreathPattern = BreathPattern(
        mode = BreathMode.FOUR_SEVEN_EIGHT,
        phases = listOf(
            PhaseSegment(Phase.INHALE, INHALE_478_MS),
            PhaseSegment(Phase.HOLD_IN, HOLD_IN_478_MS),
            PhaseSegment(Phase.EXHALE, EXHALE_478_MS),
        ),
    )

    val BOX: BreathPattern = BreathPattern(
        mode = BreathMode.BOX,
        phases = listOf(
            PhaseSegment(Phase.INHALE, BOX_PHASE_MS),
            PhaseSegment(Phase.HOLD_IN, BOX_PHASE_MS),
            PhaseSegment(Phase.EXHALE, BOX_PHASE_MS),
            PhaseSegment(Phase.HOLD_OUT, BOX_PHASE_MS),
        ),
    )

    val RESONANT: BreathPattern = BreathPattern(
        mode = BreathMode.RESONANT,
        phases = listOf(
            PhaseSegment(Phase.INHALE, RESONANT_INHALE_MS),
            PhaseSegment(Phase.EXHALE, RESONANT_EXHALE_MS),
        ),
    )

    val PATTERNS: Map<BreathMode, BreathPattern> = mapOf(
        BreathMode.FOUR_SEVEN_EIGHT to FOUR_SEVEN_EIGHT,
        BreathMode.BOX to BOX,
        BreathMode.RESONANT to RESONANT,
    )

    fun pattern(mode: BreathMode): BreathPattern =
        PATTERNS[mode] ?: error("No breath pattern for mode $mode")

    /**
     * Countdown digit shown for a phase: `ceil(remainingMs / 1000)` seconds
     * (SPEC 4.1). A full 4000 ms phase starts at 4; a 5400 ms phase starts at 6.
     */
    fun countdownSeconds(phaseRemainingMs: Long): Int =
        CloudbreathTime.ceilSeconds(phaseRemainingMs)

    /** Cycles per minute for a pattern (documentation / test assertions). */
    fun cyclesPerMinute(pattern: BreathPattern): Double =
        60_000.0 / pattern.cycleDurationMs
}
