package io.github.boulea7.focusspace.core

import java.time.LocalDate
import java.time.ZoneId

/** One bar of the near-7-day chart (SPEC §6 W2 / §7). */
data class DayStat(
    val date: LocalDate,
    val dayKey: String,
    /** Floor counted focus minutes for the day (bar value). */
    val minutes: Int,
    /** Completed focus blocks (tomatoes) for the day. */
    val tomatoCount: Int,
    /** Sum of qualifying focus seconds (>= 60 s records). */
    val focusSeconds: Int,
)

/** Exactly 7 day stats, oldest first, ending at the reference today. */
data class WeekStats(val days: List<DayStat>) {
    val totalMinutes: Int get() = days.sumOf { it.minutes }
    val totalTomatoes: Int get() = days.sumOf { it.tomatoCount }

    init {
        require(days.size == FocusRules.WEEK_DAYS) { "WeekStats requires 7 days, was ${days.size}" }
    }
}

/** One cell of the 6x7 Monday-first month calendar (SPEC §6 W2). */
data class MonthCell(
    val date: LocalDate,
    val dayOfMonth: Int,
    /** False for leading/trailing padding days from adjacent months. */
    val inMonth: Boolean,
    /** Aggregated counted focus minutes for the day (0 for out-of-month cells). */
    val minutes: Int,
    /** Intensity tier 0..4 (0 / 1-24 / 25-49 / 50-99 / >=100 minutes). */
    val tier: Int,
    /** True when the day has at least one focus record with actualSeconds >= 60. */
    val checked: Boolean,
    val isToday: Boolean,
)

/** A rendered month: exactly 42 cells (6 weeks x 7 days, Monday first). */
data class CalendarMonth(
    val year: Int,
    val month: Int, // 1..12
    val cells: List<MonthCell>,
) {
    val weeks: List<List<MonthCell>> get() = cells.chunked(CalendarMonth.GRID_CELLS / WEEKS)

    companion object {
        const val WEEKS: Int = 6
        const val DAYS_PER_WEEK: Int = 7
        const val GRID_CELLS: Int = FocusRules.CALENDAR_GRID_CELLS
    }
}

/** One-shot snapshot for the W2 four big numbers + chart + calendar + list. */
data class FocusStatsSnapshot(
    val today: LocalDate,
    val todayMinutes: Int,
    val todayTomatoes: Int,
    val streak: Int,
    val todayFishTaps: Int,
    val totalFishTaps: Int,
    val bestComboToday: Int,
    val activeDayCount: Int,
    val week: WeekStats,
    val month: CalendarMonth,
    /** Most recent sessions first, capped at [FocusRules.MAX_RECENT_SESSIONS]. */
    val recent: List<FocusSession>,
)

/**
 * Pure statistics rules locked by JVM tests (SPEC §7 统计口径). All functions
 * take plain models and dates; the Android layer only supplies the current
 * instant / timezone via [DateKeys].
 */
object FocusStats {

    private const val SECONDS_PER_MINUTE: Int = 60

    /** Focus records that contribute minutes / streak / calendar lighting. */
    fun countedFocus(sessions: List<FocusSession>): List<FocusSession> =
        sessions.filter { it.countsAsFocusMinute }

    /** Sum of actual seconds of qualifying focus records on [dayKey]. */
    fun dayFocusSeconds(sessions: List<FocusSession>, dayKey: String): Int =
        countedFocus(sessions)
            .filter { it.date == dayKey }
            .sumOf { it.actualSeconds }

    /** `floor(sum(qualifying actualSeconds) / 60)` for a day. */
    fun dayMinutes(sessions: List<FocusSession>, dayKey: String): Int =
        dayFocusSeconds(sessions, dayKey) / SECONDS_PER_MINUTE

    /** Today's focus minutes per SPEC: floor of the summed qualifying seconds. */
    fun todayMinutes(sessions: List<FocusSession>, today: LocalDate): Int =
        dayMinutes(sessions, DateKeys.dayKey(today))

    /**
     * Today's tomato count: completed `kind=focus` blocks only. Early ends
     * (`completed=false`) never count as tomatoes even when >= 60 s.
     */
    fun todayTomatoes(sessions: List<FocusSession>, today: LocalDate): Int {
        val key = DateKeys.dayKey(today)
        return sessions.count {
            it.kind == SessionKind.FOCUS && it.completed && it.date == key
        }
    }

    /** Set of canonical `yyyy-MM-dd` day keys with at least one >= 60 s focus segment. */
    fun activeDayKeys(sessions: List<FocusSession>): Set<String> =
        countedFocus(sessions)
            .map { it.date }
            .filter { DateKeys.parseDayKey(it) != null }
            .toSet()

    /**
     * Streak in days: walk backwards from today while the day has a qualifying
     * focus segment. If today has none but yesterday does, the streak starts at
     * yesterday (never breaks on a still-empty today). Cross-month /
     * cross-year arithmetic is handled by [LocalDate].
     */
    fun streak(sessions: List<FocusSession>, today: LocalDate): Int {
        val activeDays = activeDayKeys(sessions)
            .mapNotNull { DateKeys.parseDayKey(it) }
            .toHashSet()
        var cursor = if (today in activeDays) today else today.minusDays(1)
        var result = 0
        while (cursor in activeDays) {
            result += 1
            cursor = cursor.minusDays(1)
        }
        return result
    }

    /** The 7 local date keys ending at [today], oldest first. */
    fun weekDays(today: LocalDate): List<LocalDate> =
        (FocusRules.WEEK_DAYS - 1 downTo 0).map { offset -> today.minusDays(offset.toLong()) }

    /** Near-7-day aggregation with zero bars for empty days. */
    fun week(sessions: List<FocusSession>, today: LocalDate): WeekStats {
        val minutesByDay = countedFocus(sessions)
            .groupBy { it.date }
            .mapValues { (_, records) -> records.sumOf { it.actualSeconds } / 60 }
        val tomatoesByDay = sessions
            .filter { it.kind == SessionKind.FOCUS && it.completed }
            .groupBy { it.date }
            .mapValues { (_, records) -> records.size }
        val secondsByDay = countedFocus(sessions)
            .groupBy { it.date }
            .mapValues { (_, records) -> records.sumOf { it.actualSeconds } }
        val days = weekDays(today).map { date ->
            val key = DateKeys.dayKey(date)
            DayStat(
                date = date,
                dayKey = key,
                minutes = minutesByDay[key] ?: 0,
                tomatoCount = tomatoesByDay[key] ?: 0,
                focusSeconds = secondsByDay[key] ?: 0,
            )
        }
        return WeekStats(days)
    }

    /**
     * Builds the fixed 42-cell Monday-first grid for [year]/[month].
     * Out-of-month padding cells carry zero minutes and `inMonth=false`.
     */
    fun monthGrid(
        year: Int,
        month: Int,
        sessions: List<FocusSession>,
        today: LocalDate,
    ): CalendarMonth {
        require(month in 1..12) { "month must be 1..12, was $month" }
        val firstOfMonth = LocalDate.of(year, month, 1)
        // ISO day-of-week: Monday=1 ... Sunday=7 -> leading padding count.
        val leadingBlanks = firstOfMonth.dayOfWeek.value - 1
        val gridStart = firstOfMonth.minusDays(leadingBlanks.toLong())

        val minutesByDay = countedFocus(sessions)
            .groupBy { it.date }
            .mapValues { (_, records) -> records.sumOf { it.actualSeconds } / 60 }
        val checkedDays = activeDayKeys(sessions)

        val cells = (0 until CalendarMonth.GRID_CELLS).map { index ->
            val date = gridStart.plusDays(index.toLong())
            val inMonth = date.year == year && date.monthValue == month
            val key = DateKeys.dayKey(date)
            val minutes = if (inMonth) minutesByDay[key] ?: 0 else 0
            MonthCell(
                date = date,
                dayOfMonth = date.dayOfMonth,
                inMonth = inMonth,
                minutes = minutes,
                tier = FocusRules.calendarTier(minutes),
                checked = inMonth && key in checkedDays,
                isToday = date == today,
            )
        }
        return CalendarMonth(year = year, month = month, cells = cells)
    }

    /** Most recent sessions first, capped at [limit] (SPEC: max 20). */
    fun recent(sessions: List<FocusSession>, limit: Int = FocusRules.MAX_RECENT_SESSIONS): List<FocusSession> =
        sessions
            .sortedWith(compareByDescending<FocusSession> { it.endedAtEpochMs }.thenBy { it.id })
            .take(limit.coerceAtLeast(0))

    /** One-shot snapshot for W2; fish maps come from [FishStats] persistence. */
    fun snapshot(
        sessions: List<FocusSession>,
        fishTapsByDate: Map<String, Int>,
        bestComboByDate: Map<String, Int>,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): FocusStatsSnapshot {
        val today = DateKeys.localDate(nowMs, zone)
        val todayKey = DateKeys.dayKey(today)
        return FocusStatsSnapshot(
            today = today,
            todayMinutes = todayMinutes(sessions, today),
            todayTomatoes = todayTomatoes(sessions, today),
            streak = streak(sessions, today),
            todayFishTaps = fishTapsByDate[todayKey] ?: 0,
            totalFishTaps = fishTapsByDate.values.sum(),
            bestComboToday = bestComboByDate[todayKey] ?: 0,
            activeDayCount = activeDayKeys(sessions).size,
            week = week(sessions, today),
            month = monthGrid(today.year, today.monthValue, sessions, today),
            recent = recent(sessions),
        )
    }
}
