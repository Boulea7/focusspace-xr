package io.github.boulea7.focusspace.state

import io.github.boulea7.focusspace.breath.BreathFrame
import io.github.boulea7.focusspace.core.FocusLogData
import io.github.boulea7.focusspace.core.FocusSettings
import io.github.boulea7.focusspace.core.FocusSession
import io.github.boulea7.focusspace.core.FocusStatsSnapshot
import io.github.boulea7.focusspace.core.SessionKind
import io.github.boulea7.focusspace.core.TimerFrame

/**
 * One-shot stage signal emitted by engine transitions. The root composable
 * observes [FocusUiState.signalSeq] to fire the matching haptic; audio cues are
 * played by the Controller at transition time. The signal itself is retained so
 * recomposition / window re-creation can still read the latest outcome.
 */
sealed interface StageSignal {
    val seq: Long

    data class FocusCompleted(
        val session: FocusSession,
        val nextBlockKind: SessionKind?,
        override val seq: Long,
    ) : StageSignal

    data class BreakCompleted(
        val session: FocusSession,
        override val seq: Long,
    ) : StageSignal

    data class EarlyEnded(
        val session: FocusSession,
        override val seq: Long,
    ) : StageSignal

    data class BreakSkipped(
        val session: FocusSession,
        override val seq: Long,
    ) : StageSignal
}

/**
 * Immutable render snapshot shared by W1 desk, W2 stats window, the settings
 * Subwindow and the Augment capsule. Every surface collects the same
 * `FocusController.state` StateFlow and only sends intents; no screen owns a
 * second timer / count state (SPEC §6 state sharing).
 */
data class FocusUiState(
    val nowMs: Long,
    val settings: FocusSettings,
    /** Pure engine frame for the ring + mm:ss. */
    val frame: TimerFrame,
    /** W2 snapshot: four numbers, 7-day chart, current month, recent list. */
    val stats: FocusStatsSnapshot,
    /** Raw log document so W2 can page the calendar to other months. */
    val log: FocusLogData,
    /** Active 2 s combo count for the fish (0 once the window expires). */
    val fishComboDisplay: Int,
    /** Increments on every woodfish tap; the fish pad keys its rebound/burst on it. */
    val fishTapSeq: Long,
    /** Overlay / surface routing flags (single back stack). */
    val settingsOpen: Boolean,
    val confirmEndOpen: Boolean,
    val clearStatsConfirmOpen: Boolean,
    /** Modal confirmation for the one-tap 28-day demo data seeding. */
    val demoSeedConfirmOpen: Boolean = false,
    val statsOpen: Boolean,
    val coachVisible: Boolean,
    /** Zero-based page index of the 5-step first-run coach tour (0..4). */
    val coachStep: Int,
    /** Runtime breathing-guide toggle for the current break (default from settings). */
    val breathActive: Boolean,
    /** Breath phase frame while a break is active and breathing is on; else null. */
    val breathFrame: BreathFrame?,
    /** Latest naturally completed focus session driving the completion panel. */
    val completion: FocusSession?,
    /** Latest stage transition signal (haptic trigger). */
    val signal: StageSignal?,
    val signalSeq: Long,
    /** Recovery banner code: `store_corrupt` / `store_restored` / null. */
    val recoveryCode: String?,
)
