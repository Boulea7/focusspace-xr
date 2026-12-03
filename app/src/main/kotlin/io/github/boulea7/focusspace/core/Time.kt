package io.github.boulea7.focusspace.core

/**
 * Injectable clock so the pure domain core never calls
 * `System.currentTimeMillis()` directly. Production code uses [SystemClock];
 * JVM tests pass a fake clock or explicit `nowMs` values.
 *
 * The vendored breathing kernel keeps its own `io.github.boulea7.focusspace.breath.Clock`
 * snapshot untouched; this port is the timer engine's clock.
 */
interface Clock {
    fun nowMillis(): Long
}

object SystemClock : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

/** Millisecond constants and clock-label formatting shared by engine and UI. */
object FocusTime {
    const val SECOND_MS: Long = 1_000L
    const val MINUTE_MS: Long = 60_000L
    const val HOUR_MS: Long = 3_600_000L

    /**
     * Ceiling seconds used by countdown digits (`ceil(remainingMs / 1000)`).
     * Non-positive input yields 0, so a frozen/over-run frame never shows a
     * negative digit.
     */
    fun ceilSeconds(remainingMs: Long): Int {
        if (remainingMs <= 0L) return 0
        return ((remainingMs + SECOND_MS - 1L) / SECOND_MS).toInt()
    }

    /**
     * `mm:ss` clock label for remaining time using ceiling seconds
     * (299.001 s -> `05:00`, exactly 299 s -> `04:59`). Minutes are not
     * wrapped at 60 so the 120-minute custom focus renders `120:00`.
     */
    fun formatMmSs(remainingMs: Long): String {
        val totalSeconds = ceilSeconds(remainingMs.coerceAtLeast(0L))
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "%02d:%02d".format(minutes, seconds)
    }
}
