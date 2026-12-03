// FOCUSSPACE-VENDOR: from cloudbreath-xr @ b49d7bd5fbd58a345b79070e411c0611246b2bf3
// (MIT, Copyright (c) 2026 Boulea7); package relocated from
// io.github.boulea7.cloudbreath.core to io.github.boulea7.focusspace.breath;
// logic unchanged. Snapshot source kernel commit: d4be6cfde119a8ab80f3e408aae578b01615dab2.
// See THIRD_PARTY_NOTICES.md for the license ledger and MIT full text.
package io.github.boulea7.focusspace.breath

/**
 * Injectable clock so the domain core never calls `System.currentTimeMillis()`
 * directly. Production code uses [SystemClock]; JVM tests pass a fake clock or
 * explicit `nowMs` values.
 */
interface Clock {
    fun nowMillis(): Long
}

object SystemClock : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

/** Millisecond / second formatting constants shared by the timing engine and UI. */
object CloudbreathTime {
    const val SECOND_MS: Long = 1_000L
    const val MINUTE_MS: Long = 60_000L

    /**
     * Ceiling seconds used by the phase countdown (`ceil(remainingMs / 1000)`
     * per SPEC 4.1). Non-positive input yields 0.
     */
    fun ceilSeconds(remainingMs: Long): Int {
        if (remainingMs <= 0L) return 0
        return ((remainingMs + SECOND_MS - 1L) / SECOND_MS).toInt()
    }

    /** `mm:ss` clock label for session remaining time (ceiling seconds). */
    fun formatMmSs(remainingMs: Long): String {
        val totalSeconds = ceilSeconds(remainingMs.coerceAtLeast(0L))
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "%02d:%02d".format(minutes, seconds)
    }
}
