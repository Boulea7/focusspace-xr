package io.github.boulea7.focusspace.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Local-date key helpers. Every persisted `date` / `fishTapsByDate` key is a
 * device-local `yyyy-MM-dd` string (SPEC §7); the domain core takes a
 * [ZoneId] (production: `ZoneId.systemDefault()`, tests: fixed zone) so
 * cross-day behaviour is deterministic on the JVM.
 */
object DateKeys {
    val KEY_FORMAT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun localDate(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()

    fun dayKey(date: LocalDate): String = date.format(KEY_FORMAT)

    fun dayKey(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        dayKey(localDate(nowMs, zone))

    /**
     * Parses a canonical day key. Returns null for structurally parseable but
     * semantically invalid values (`2026/12/04`, `2026-13-40`) so one bad
     * record can never crash streak / calendar aggregation.
     */
    fun parseDayKey(key: String): LocalDate? =
        runCatching { LocalDate.parse(key, KEY_FORMAT) }.getOrNull()

    /** `2026-12-04` -> `20261204`, used inside session ids (`fs-20261204-…`). */
    fun compactDayKey(dayKey: String): String = dayKey.replace("-", "")

    /** Shift a year/month pair by [delta] months with calendar arithmetic. */
    fun shiftMonth(year: Int, month: Int, delta: Int): Pair<Int, Int> {
        val shifted = LocalDate.of(year, month, 1).plusMonths(delta.toLong())
        return shifted.year to shifted.monthValue
    }

    /**
     * The stats calendar must not navigate past the current month (SPEC §5.9).
     * A requested future month is clamped to the current one; past months pass.
     */
    fun clampToCurrentMonth(
        year: Int,
        month: Int,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Pair<Int, Int> {
        val today = localDate(nowMs, zone)
        val isFuture = year > today.year || (year == today.year && month > today.monthValue)
        return if (isFuture) today.year to today.monthValue else year to month
    }
}
