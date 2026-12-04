package io.github.boulea7.focusspace.core

import java.time.ZoneId

/** High-level timer status. The engine never has a separate "completed" status:
 *  a natural completion emits an event and either auto-starts the next break or
 *  returns to [READY], while the completion panel is driven by the event /
 *  [PomodoroState.lastCompletedFocus] in the UI layer. */
enum class PomodoroStatus { READY, RUNNING, PAUSED }

/**
 * Immutable snapshot of the active timing block. Timing is timestamp based
 * (SPEC §5.4.2): while [PomodoroStatus.RUNNING] the block counts down to
 * [deadlineEpochMs]; while [PomodoroStatus.PAUSED] the frozen
 * [pausedRemainingMs] is authoritative, so wall-clock time spent paused or
 * in the background cannot move the ring or digits.
 */
data class BlockState(
    val kind: SessionKind,
    val roundIndex: Int,
    val cycleIndex: Int,
    val plannedMs: Long,
    /** Epoch ms when this block first became active (session start). */
    val startedAtEpochMs: Long,
    /** RUNNING: absolute deadline epoch ms. PAUSED: 0 (see [pausedRemainingMs]). */
    val deadlineEpochMs: Long = 0L,
    /** PAUSED: frozen remaining milliseconds. RUNNING: null. */
    val pausedRemainingMs: Long? = null,
) {
    val isPaused: Boolean get() = pausedRemainingMs != null

    /** Remaining milliseconds at [nowMs]; frozen while paused. */
    fun remainingMs(nowMs: Long): Long = when {
        pausedRemainingMs != null -> pausedRemainingMs
        else -> (deadlineEpochMs - nowMs).coerceAtLeast(0L)
    }

    /** Accumulated active milliseconds (excludes paused wall time). */
    fun activeElapsedMs(nowMs: Long): Long =
        (plannedMs - remainingMs(nowMs)).coerceIn(0L, plannedMs)
}

data class PomodoroState(
    val status: PomodoroStatus = PomodoroStatus.READY,
    val config: FocusConfig = FocusConfig.DEFAULT,
    val block: BlockState? = null,
    /** Round number of the current/next focus block inside the long-break cycle (1-based). */
    val roundIndex: Int = 1,
    /** Long-break cycle number (1-based; increments after a long break). */
    val cycleIndex: Int = 1,
    /** Latest naturally completed focus session (completion panel source); null initially. */
    val lastCompletedFocus: FocusSession? = null,
) {
    fun remainingMs(nowMs: Long): Long = block?.remainingMs(nowMs) ?: 0L

    fun activeElapsedMs(nowMs: Long): Long = block?.activeElapsedMs(nowMs) ?: 0L
}

/**
 * A render-ready pure frame for the timing ring and `mm:ss` label. Every field
 * is a function of engine time, so the 200 ms UI tick only redraws.
 */
data class TimerFrame(
    val status: PomodoroStatus,
    val kind: SessionKind?,
    val plannedMs: Long,
    val remainingMs: Long,
    val activeElapsedMs: Long,
    /** Elapsed fraction 0..1 (ring fill). */
    val elapsedProgress: Double,
    /** Remaining fraction 0..1 (ring depletion). */
    val remainingProgress: Double,
    /** Ceiling `mm:ss` label. */
    val label: String,
    val roundIndex: Int,
    val cycleIndex: Int,
)

/**
 * Events returned by engine transitions. The application Controller persists
 * the carried session via [FocusLogRepository] and fires the stage cue /
 * haptic / completion panel; the engine itself stays free of Android and IO.
 */
sealed interface PomodoroEvent {
    /**
     * A block reached its planned end naturally. [session] is the record to
     * persist. [nextBlockKind] is the break the engine auto-started
     * ([SessionKind.SHORT_BREAK] / [SessionKind.LONG_BREAK]); null when the
     * engine returned to READY (a completed break advances the cadence).
     */
    data class BlockCompleted(
        val session: FocusSession,
        val nextBlockKind: SessionKind?,
    ) : PomodoroEvent

    /** A focus block was ended early through the confirmation card. */
    data class FocusEndedEarly(val session: FocusSession) : PomodoroEvent

    /** A break was skipped by the user ("跳过休息"). */
    data class BreakSkipped(val session: FocusSession) : PomodoroEvent
}

/**
 * Pure Pomodoro state machine (SPEC §5.4 / §7 cadence rules).
 *
 * Rules locked by JVM tests:
 * - 25/5 and 50/10 presets plus clamped 1–120 / 1–30 / 5–60 custom ranges;
 * - every [FocusConfig.roundsBeforeLong] (2/4/6) completed focus blocks
 *   triggers a long break (15 min default, toggleable); otherwise a short break;
 * - natural focus completion writes `completed=true` and auto-starts the break
 *   at the exact completion instant (a large background tick cannot eat break
 *   time); break completion returns to READY with the round advanced;
 * - pause freezes the remaining model; resume rebuilds the deadline;
 * - early focus end writes `completed=false` with floor active seconds
 *   (>=60 s still counts minutes / streak in [FocusStats]);
 * - focus has no "skip and count complete" path (anti-inflation, SPEC §5.4.6).
 */
class PomodoroEngine(
    initialConfig: FocusConfig = FocusConfig.DEFAULT,
    private val clock: Clock = SystemClock,
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    var state: PomodoroState = PomodoroState(config = initialConfig)
        private set

    /** Current clock instant (tests inject a fake clock). */
    fun nowMillis(): Long = clock.nowMillis()

    /**
     * Replace the config used by the next started block. A block already
     * running keeps the duration snapshot it started with.
     */
    fun updateConfig(config: FocusConfig) {
        state = state.copy(config = config)
    }

    /** Start the next focus block from READY. No-op in any other status. */
    fun start(nowMs: Long = clock.nowMillis()): List<PomodoroEvent> {
        if (state.status != PomodoroStatus.READY) return emptyList()
        val config = state.config
        val block = BlockState(
            kind = SessionKind.FOCUS,
            roundIndex = state.roundIndex,
            cycleIndex = state.cycleIndex,
            plannedMs = config.focusMs,
            startedAtEpochMs = nowMs,
            deadlineEpochMs = nowMs + config.focusMs,
        )
        state = state.copy(status = PomodoroStatus.RUNNING, block = block)
        return emptyList()
    }

    /** Freeze the active block's remaining time. No-op unless RUNNING. */
    fun pause(nowMs: Long = clock.nowMillis()): List<PomodoroEvent> {
        val block = state.block ?: return emptyList()
        if (state.status != PomodoroStatus.RUNNING) return emptyList()
        val remaining = (block.deadlineEpochMs - nowMs).coerceAtLeast(0L)
        state = state.copy(
            status = PomodoroStatus.PAUSED,
            block = block.copy(deadlineEpochMs = 0L, pausedRemainingMs = remaining),
        )
        return emptyList()
    }

    /** Rebuild the deadline from the frozen remaining time. No-op unless PAUSED. */
    fun resume(nowMs: Long = clock.nowMillis()): List<PomodoroEvent> {
        val block = state.block ?: return emptyList()
        if (state.status != PomodoroStatus.PAUSED) return emptyList()
        val remaining = block.pausedRemainingMs ?: 0L
        state = state.copy(
            status = PomodoroStatus.RUNNING,
            block = block.copy(
                deadlineEpochMs = nowMs + remaining,
                pausedRemainingMs = null,
            ),
        )
        return emptyList()
    }

    /**
     * Advance the engine to [nowMs]. Processes every block whose deadline has
     * passed, including cascades (focus -> break -> READY) from one large
     * background tick. Absolute timestamps mean no active time is lost.
     * PAUSED blocks never advance.
     */
    fun tick(nowMs: Long = clock.nowMillis()): List<PomodoroEvent> {
        val events = ArrayList<PomodoroEvent>()
        var iterations = 0
        while (state.status == PomodoroStatus.RUNNING) {
            val block = state.block ?: break
            if (block.deadlineEpochMs > nowMs) break
            // Defensive bound: blocks are minute-scale and a tick is one call;
            // the cascade here is at most focus + one break.
            if (++iterations > MAX_CASCADE_BLOCKS) break
            events += completeNaturally(endedAtMs = block.deadlineEpochMs)
        }
        return events
    }

    /**
     * End the active focus block early after the confirmation card. Computes
     * floor active seconds from the frozen/running timing model, records
     * `completed=false`, and returns to READY without advancing the round
     * cadence (the same round can be started again).
     */
    fun endFocusEarly(nowMs: Long = clock.nowMillis()): List<PomodoroEvent> {
        val block = state.block ?: return emptyList()
        if (block.kind != SessionKind.FOCUS) return emptyList()
        if (state.status != PomodoroStatus.RUNNING && state.status != PomodoroStatus.PAUSED) {
            return emptyList()
        }
        val actualSeconds = (block.activeElapsedMs(nowMs) / FocusTime.SECOND_MS).toInt()
        val session = buildSession(block, endedAtEpochMs = nowMs, actualSeconds = actualSeconds, completed = false)
        state = state.copy(status = PomodoroStatus.READY, block = null)
        return listOf(PomodoroEvent.FocusEndedEarly(session))
    }

    /**
     * Skip the active break ("跳过休息"). Records the partial break with
     * `completed=false` and advances the cadence exactly like a natural break
     * end. Focus blocks cannot be skipped this way.
     */
    fun skipBreak(nowMs: Long = clock.nowMillis()): List<PomodoroEvent> {
        val block = state.block ?: return emptyList()
        if (block.kind == SessionKind.FOCUS) return emptyList()
        if (state.status != PomodoroStatus.RUNNING && state.status != PomodoroStatus.PAUSED) {
            return emptyList()
        }
        val actualSeconds = (block.activeElapsedMs(nowMs) / FocusTime.SECOND_MS).toInt()
        val session = buildSession(block, endedAtEpochMs = nowMs, actualSeconds = actualSeconds, completed = false)
        state = advanceAfterBreak(block)
        return listOf(PomodoroEvent.BreakSkipped(session))
    }

    /** Dismiss the completion panel notice (UI back / close). */
    fun clearCompletionNotice() {
        if (state.lastCompletedFocus != null) {
            state = state.copy(lastCompletedFocus = null)
        }
    }

    /** Pure render frame at [nowMs] for the ring and countdown. */
    fun frame(nowMs: Long = clock.nowMillis()): TimerFrame {
        val block = state.block
        val planned = block?.plannedMs ?: 0L
        val remaining = state.remainingMs(nowMs)
        val active = state.activeElapsedMs(nowMs)
        // On the READY first screen (and after a break returns to READY) there
        // is no active block, so remaining is 0 and the old label rendered
        // "00:00" - a misleading first screen. The ring's big number previews
        // the focus length that the next Start will run (default 25:00, or the
        // configured custom length, e.g. 01:00). The arc stays empty because
        // elapsedProgress still keys off the absent block's planned == 0.
        val labelMs = if (state.status == PomodoroStatus.READY && block == null) {
            state.config.focusMs
        } else {
            remaining
        }
        return TimerFrame(
            status = state.status,
            kind = block?.kind,
            plannedMs = planned,
            remainingMs = remaining,
            activeElapsedMs = active,
            elapsedProgress = if (planned <= 0L) 0.0 else (active.toDouble() / planned).coerceIn(0.0, 1.0),
            remainingProgress = if (planned <= 0L) 0.0 else (remaining.toDouble() / planned).coerceIn(0.0, 1.0),
            label = FocusTime.formatMmSs(labelMs),
            roundIndex = state.roundIndex,
            cycleIndex = state.cycleIndex,
        )
    }

    private fun completeNaturally(endedAtMs: Long): PomodoroEvent {
        val block = state.block!!
        val actualSeconds = (block.plannedMs / FocusTime.SECOND_MS).toInt()
        val session = buildSession(block, endedAtMs, actualSeconds, completed = true)
        return when (block.kind) {
            SessionKind.FOCUS -> {
                val config = state.config
                val longDue = config.longBreakEnabled && block.roundIndex >= config.roundsBeforeLong
                val nextKind = if (longDue) SessionKind.LONG_BREAK else SessionKind.SHORT_BREAK
                val nextPlannedMs = if (longDue) config.longBreakMs else config.shortBreakMs
                // Start the break at the exact focus deadline so excess time in
                // the tick (e.g. 10 min background gap) never shortens it.
                val nextBlock = BlockState(
                    kind = nextKind,
                    roundIndex = block.roundIndex,
                    cycleIndex = block.cycleIndex,
                    plannedMs = nextPlannedMs,
                    startedAtEpochMs = endedAtMs,
                    deadlineEpochMs = endedAtMs + nextPlannedMs,
                )
                state = state.copy(
                    status = PomodoroStatus.RUNNING,
                    block = nextBlock,
                    lastCompletedFocus = session,
                )
                PomodoroEvent.BlockCompleted(session, nextKind)
            }

            SessionKind.SHORT_BREAK -> {
                state = advanceAfterBreak(block)
                PomodoroEvent.BlockCompleted(session, null)
            }

            SessionKind.LONG_BREAK -> {
                state = advanceAfterBreak(block)
                PomodoroEvent.BlockCompleted(session, null)
            }
        }
    }

    /** READY transition after a break: short break advances the round; long
     *  break closes the cycle and resets the round to 1. */
    private fun advanceAfterBreak(block: BlockState): PomodoroState = when (block.kind) {
        SessionKind.SHORT_BREAK -> state.copy(
            status = PomodoroStatus.READY,
            block = null,
            roundIndex = block.roundIndex + 1,
            cycleIndex = block.cycleIndex,
        )

        SessionKind.LONG_BREAK -> state.copy(
            status = PomodoroStatus.READY,
            block = null,
            roundIndex = 1,
            cycleIndex = block.cycleIndex + 1,
        )

        SessionKind.FOCUS -> state // unreachable for break advancement
    }

    private fun buildSession(
        block: BlockState,
        endedAtEpochMs: Long,
        actualSeconds: Int,
        completed: Boolean,
    ): FocusSession {
        val date = DateKeys.dayKey(endedAtEpochMs, zone)
        val id = "fs-${DateKeys.compactDayKey(date)}-$endedAtEpochMs"
        return FocusSession(
            id = id,
            date = date,
            kind = block.kind,
            roundIndex = block.roundIndex,
            cycleIndex = block.cycleIndex,
            plannedMinutes = (block.plannedMs / FocusTime.MINUTE_MS).toInt(),
            actualSeconds = actualSeconds,
            completed = completed,
            startedAtEpochMs = block.startedAtEpochMs,
            endedAtEpochMs = endedAtEpochMs,
        )
    }

    private companion object {
        const val MAX_CASCADE_BLOCKS: Int = 8
    }
}
