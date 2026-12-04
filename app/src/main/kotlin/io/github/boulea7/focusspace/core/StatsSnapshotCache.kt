package io.github.boulea7.focusspace.core

import java.time.LocalDate
import java.time.ZoneId

/**
 * Memoizes [FocusStats.snapshot] for the controller's 200 ms render tick.
 *
 * Why this exists (30-minute soak audit): every tick rebuilds the whole
 * [FocusStatsSnapshot], and [FocusStats.snapshot] runs several `groupBy`
 * passes over the entire session log plus a full sort of every session for the
 * recent list — all on the main thread at 5 Hz. The snapshot's only
 * time-dependent input is the local reference day ([DateKeys.localDate]); the
 * session / fish documents only change when the controller appends a session,
 * pushes a woodfish aggregate or clears statistics, and
 * [FocusLogRepository.log] returns the same immutable [FocusLogData] instance
 * between those mutations.
 *
 * The cache therefore returns the identical immutable snapshot on ticks that
 * see the same document instance and the same local day, and recomputes only
 * on a document replacement or a midnight rollover. All cached values are
 * immutable data classes / lists and are safe to share across recompositions.
 *
 * Thread confinement matches [FocusController]: all calls happen on the main
 * thread (the 200 ms Handler tick and the intents that mutate the repository).
 */
class StatsSnapshotCache {

    private var cachedLog: FocusLogData? = null
    private var cachedToday: LocalDate? = null
    private var cachedSnapshot: FocusStatsSnapshot? = null

    /** Number of times the expensive [FocusStats.snapshot] was actually computed. */
    var recomputeCount: Int = 0
        private set

    /**
     * Returns the stats snapshot for [log] at [nowMs]. A cache hit requires
     * referentially the same [FocusLogData] instance (the repository replaces
     * the document on every mutation) and the same local [today] in [zone].
     */
    fun snapshot(
        log: FocusLogData,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): FocusStatsSnapshot {
        val today = DateKeys.localDate(nowMs, zone)
        val cached = cachedSnapshot
        if (cached != null && cachedLog === log && cachedToday == today) {
            return cached
        }
        val fresh = FocusStats.snapshot(
            sessions = log.sessions,
            fishTapsByDate = log.fishTapsByDate,
            bestComboByDate = log.bestComboByDate,
            nowMs = nowMs,
            zone = zone,
        )
        cachedLog = log
        cachedToday = today
        cachedSnapshot = fresh
        recomputeCount += 1
        return fresh
    }
}
