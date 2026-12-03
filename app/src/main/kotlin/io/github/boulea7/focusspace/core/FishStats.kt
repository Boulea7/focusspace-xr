package io.github.boulea7.focusspace.core

import java.time.ZoneId

/** Result of one woodfish tap after aggregation (drives count / combo UI). */
data class FishTapResult(
    /** Local day key the tap belongs to. */
    val dateKey: String,
    /** Running tap count for [dateKey] after this tap (persisted across kills). */
    val todayTaps: Int,
    /** All-time tap count across all day buckets. */
    val totalTaps: Int,
    /** Current 2-second combo count (1 for a fresh combo). */
    val combo: Int,
    /** Best combo ever reached on [dateKey] after this tap. */
    val bestComboToday: Int,
)

/**
 * Woodfish count + 2-second combo aggregation (SPEC §5.5.2 / §7).
 *
 * The runtime combo window is time based ([FocusRules.COMBO_WINDOW_MS]);
 * only per-day totals and best combos are persisted. The class is a small
 * mutable accumulator seeded from the loaded [FocusLogData] maps; the rule
 * math is also available as pure companion functions for boundary tests.
 * Thread confinement is the Controller's responsibility (single main/IO
 * serial path); the JVM tests drive it from one thread with a fake clock.
 */
class FishStats(
    initialTapsByDate: Map<String, Int> = emptyMap(),
    initialBestComboByDate: Map<String, Int> = emptyMap(),
    private val clock: Clock = SystemClock,
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    private val tapsByDate: MutableMap<String, Int> = LinkedHashMap(initialTapsByDate)
    private val bestComboByDate: MutableMap<String, Int> = LinkedHashMap(initialBestComboByDate)

    private var currentCombo: Int = 0
    private var lastTapAtMs: Long? = null

    val tapsByDateSnapshot: Map<String, Int> get() = tapsByDate.toMap()
    val bestComboByDateSnapshot: Map<String, Int> get() = bestComboByDate.toMap()

    /** Current combo without registering a tap (0 before the first tap). */
    val currentComboValue: Int get() = currentCombo

    /**
     * Register one tap at [nowMs]. Taps within the inclusive 2000 ms window
     * continue the combo; otherwise a new combo starts at 1. Day buckets use
     * the injected timezone, so a sequence crossing midnight splits counts
     * while the time-based combo may continue.
     */
    fun tap(nowMs: Long = clock.nowMillis()): FishTapResult {
        val key = DateKeys.dayKey(nowMs, zone)
        val combo = nextCombo(currentCombo, lastTapAtMs, nowMs)
        currentCombo = combo
        lastTapAtMs = nowMs

        val todayTotal = (tapsByDate[key] ?: 0) + 1
        tapsByDate[key] = todayTotal

        val best = maxOf(bestComboByDate[key] ?: 0, combo)
        bestComboByDate[key] = best

        return FishTapResult(
            dateKey = key,
            todayTaps = todayTotal,
            totalTaps = tapsByDate.values.sum(),
            combo = combo,
            bestComboToday = best,
        )
    }

    companion object {
        /**
         * Pure combo rule. A tap at [nowMs] continues [previousCombo] when the
         * previous tap exists and the gap is within `[0, windowMs]`
         * (boundary inclusive); otherwise the new combo is 1.
         */
        fun nextCombo(
            previousCombo: Int,
            lastTapAtMs: Long?,
            nowMs: Long,
            windowMs: Long = FocusRules.COMBO_WINDOW_MS,
        ): Int {
            if (lastTapAtMs == null) return 1
            val delta = nowMs - lastTapAtMs
            return if (delta in 0..windowMs) previousCombo + 1 else 1
        }

        /** Whether the combo window is still active at [nowMs]. */
        fun isComboWindowActive(
            lastTapAtMs: Long?,
            nowMs: Long,
            windowMs: Long = FocusRules.COMBO_WINDOW_MS,
        ): Boolean {
            if (lastTapAtMs == null) return false
            val delta = nowMs - lastTapAtMs
            return delta in 0..windowMs
        }
    }
}
