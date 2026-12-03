package io.github.boulea7.focusspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * FocusStats pure rules (SPEC §7): minute/tomato口径, streak three cases
 * including cross-month and today-empty-yesterday-present, 7-day keys,
 * 42-cell calendar five tiers, 20-record truncation and month clamping.
 */
class FocusStatsTest {

    private val today = LocalDate.of(2026, 12, 4) // Friday

    private fun session(
        date: String,
        actualSeconds: Int,
        completed: Boolean = true,
        kind: SessionKind = SessionKind.FOCUS,
        id: String = "s-$date-$actualSeconds-${kind.id}-${(0..999).random()}",
        endedAt: Long = 1_796_349_600_000L,
    ): FocusSession = FocusSession(
        id = id,
        date = date,
        kind = kind,
        roundIndex = 1,
        cycleIndex = 1,
        plannedMinutes = (actualSeconds / 60).coerceAtLeast(1),
        actualSeconds = actualSeconds,
        completed = completed,
        startedAtEpochMs = endedAt - actualSeconds * 1000L,
        endedAtEpochMs = endedAt,
    )

    @Test
    fun todayMinutesSumsQualifyingFocusSecondsThenFloors() {
        val sessions = listOf(
            session("2026-12-04", 1500, completed = true), // 25 min
            session("2026-12-04", 119, completed = false),   // 119 s >= 60 -> contributes
            session("2026-12-04", 59, completed = false),    // sub-60 excluded
            session("2026-12-04", 300, kind = SessionKind.SHORT_BREAK), // breaks excluded
            session("2026-12-03", 1500),                    // other day
        )
        // (1500 + 119) / 60 = 26 (sum-then-floor, not per-record floor).
        assertEquals(26, FocusStats.todayMinutes(sessions, today))
        assertEquals(25, FocusStats.dayMinutes(sessions, "2026-12-03"))
        assertEquals(0, FocusStats.dayMinutes(sessions, "2026-12-02"))
    }

    @Test
    fun todayTomatoesCountCompletedFocusOnly() {
        val sessions = listOf(
            session("2026-12-04", 1500, completed = true),
            session("2026-12-04", 3000, completed = true),
            session("2026-12-04", 3000, completed = false), // early end, no tomato
            session("2026-12-04", 900, kind = SessionKind.LONG_BREAK, completed = true),
            session("2026-12-03", 1500, completed = true),
        )
        assertEquals(2, FocusStats.todayTomatoes(sessions, today))
    }

    @Test
    fun streakCountsConsecutiveActiveDaysFromToday() {
        val sessions = listOf(
            session("2026-12-04", 1500),
            session("2026-12-03", 1500),
            session("2026-12-02", 60),
        )
        assertEquals(3, FocusStats.streak(sessions, today))
    }

    @Test
    fun streakStartsYesterdayWhenTodayEmpty() {
        val sessions = listOf(
            session("2026-12-03", 1500),
            session("2026-12-02", 1500),
            session("2026-12-01", 1500),
        )
        assertEquals(3, FocusStats.streak(sessions, today))
    }

    @Test
    fun streakBreaksAtFirstGap() {
        val sessions = listOf(
            session("2026-12-04", 1500),
            // 2026-12-03 missing
            session("2026-12-02", 1500),
        )
        assertEquals(1, FocusStats.streak(sessions, today))
    }

    @Test
    fun streakCrossesMonthAndYearBoundaries() {
        val newYear = LocalDate.of(2026, 1, 1)
        val sessions = listOf(
            session("2026-01-01", 1500),
            session("2025-12-31", 1500),
            session("2025-12-30", 1500),
            session("2025-12-29", 30), // sub-60 does not light
        )
        assertEquals(3, FocusStats.streak(sessions, newYear))
    }

    @Test
    fun streakIgnoresSub60RecordsAndSemanticallyBadDates() {
        val sessions = listOf(
            session("2026-12-04", 30),
            session("2026-12-03", 1500),
            session("2026-13-40", 1000), // unparseable day key
            session("2026/12/02", 1000),
        )
        // Today has only a sub-60 record -> cursor starts yesterday (12-03).
        assertEquals(1, FocusStats.streak(sessions, today))
        assertEquals(setOf("2026-12-03"), FocusStats.activeDayKeys(sessions))
    }

    @Test
    fun weekReturnsExactlySevenKeysOldestFirstWithZeroBars() {
        val week = FocusStats.week(emptyList(), today)
        assertEquals(7, week.days.size)
        assertEquals(
            listOf(
                "2026-11-28", "2026-11-29", "2026-11-30",
                "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04",
            ),
            week.days.map { it.dayKey },
        )
        assertTrue(week.days.all { it.minutes == 0 && it.tomatoCount == 0 })
        assertEquals(0, week.totalMinutes)
    }

    @Test
    fun weekAggregatesMinutesAndTomatoesPerDay() {
        val sessions = listOf(
            session("2026-12-02", 1500, completed = true), // 25 min, 1 tomato
            session("2026-12-02", 1500, completed = true), // another 25
            session("2026-12-02", 60, completed = false),  // 1 min early
            session("2026-12-04", 1500, completed = true),
        )
        val week = FocusStats.week(sessions, today)
        val dec2 = week.days.first { it.dayKey == "2026-12-02" }
        assertEquals(51, dec2.minutes) // (1500+1500+60)/60
        assertEquals(2, dec2.tomatoCount) // only completed
        val dec4 = week.days.last()
        assertEquals(25, dec4.minutes)
        assertEquals(1, dec4.tomatoCount)
        assertEquals(76, week.totalMinutes)
        assertEquals(3, week.totalTomatoes)
    }

    @Test
    fun monthGridIs42MondayFirstWithFiveTiersAndChecks() {
        val sessions = listOf(
            session("2026-12-02", 24 * 60),  // tier 1 (1-24)
            session("2026-12-03", 25 * 60),  // tier 2 (25-49)
            session("2026-12-04", 49 * 60),  // tier 2, today
            session("2026-12-05", 50 * 60),  // tier 3 (50-99)
            session("2026-12-06", 99 * 60),  // tier 3
            session("2026-12-07", 100 * 60), // tier 4 (>=100)
            session("2026-12-08", 200 * 60), // tier 4
        )
        val month = FocusStats.monthGrid(2026, 12, sessions, today)

        assertEquals(2026, month.year)
        assertEquals(12, month.month)
        assertEquals(42, month.cells.size)
        assertEquals(6, month.weeks.size)
        assertTrue(month.weeks.all { it.size == 7 })
        // Grid starts on Monday 2026-11-30 (Dec 1 is Tuesday).
        assertEquals(LocalDate.of(2026, 11, 30), month.cells.first().date)
        assertEquals(java.time.DayOfWeek.MONDAY, month.cells.first().date.dayOfWeek)
        assertEquals(java.time.DayOfWeek.SUNDAY, month.cells.last().date.dayOfWeek)

        fun cell(day: Int) = month.cells.single { it.inMonth && it.dayOfMonth == day }
        assertEquals(0, cell(1).tier)
        assertFalse(cell(1).checked)
        assertEquals(1, cell(2).tier)
        assertEquals(24, cell(2).minutes)
        assertTrue(cell(2).checked)
        assertEquals(2, cell(3).tier)
        assertEquals(2, cell(4).tier)
        assertTrue(cell(4).isToday)
        assertEquals(3, cell(5).tier)
        assertEquals(3, cell(6).tier)
        assertEquals(4, cell(7).tier)
        assertEquals(4, cell(8).tier)

        // Padding cells from adjacent months are muted and unchecked.
        val padding = month.cells.filter { !it.inMonth }
        assertTrue(padding.isNotEmpty())
        assertTrue(padding.all { it.minutes == 0 && !it.checked })
    }

    @Test
    fun calendarTierBoundariesMatchSpecBands() {
        assertEquals(0, FocusRules.calendarTier(0))
        assertEquals(1, FocusRules.calendarTier(1))
        assertEquals(1, FocusRules.calendarTier(24))
        assertEquals(2, FocusRules.calendarTier(25))
        assertEquals(2, FocusRules.calendarTier(49))
        assertEquals(3, FocusRules.calendarTier(50))
        assertEquals(3, FocusRules.calendarTier(99))
        assertEquals(4, FocusRules.calendarTier(100))
        assertEquals(4, FocusRules.calendarTier(999))
    }

    @Test
    fun recentSessionsSortedDescAndCappedAt20() {
        val sessions = (1..25).map { i ->
            session(
                date = "2026-12-04",
                actualSeconds = 60,
                id = "r-$i",
                endedAt = i.toLong() * 1_000L,
            )
        }
        val recent = FocusStats.recent(sessions)
        assertEquals(20, recent.size)
        // Highest endedAt first: id r-25.
        assertEquals("r-25", recent.first().id)
        assertEquals("r-6", recent.last().id)
        // Explicit limit.
        assertEquals(3, FocusStats.recent(sessions, limit = 3).map { it.id }.size)
        assertEquals(emptyList<FocusSession>(), FocusStats.recent(sessions, limit = 0))
    }

    @Test
    fun snapshotCombinesAllMetricsAndFishMaps() {
        val nowMs = LocalDate.of(2026, 12, 4).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val sessions = listOf(
            session("2026-12-04", 1500, completed = true),
            session("2026-12-03", 1500),
        )
        val snapshot = FocusStats.snapshot(
            sessions = sessions,
            fishTapsByDate = mapOf("2026-12-04" to 128, "2026-12-03" to 40),
            bestComboByDate = mapOf("2026-12-04" to 17),
            nowMs = nowMs,
            zone = ZoneOffset.UTC,
        )
        assertEquals(25, snapshot.todayMinutes)
        assertEquals(1, snapshot.todayTomatoes)
        assertEquals(2, snapshot.streak)
        assertEquals(128, snapshot.todayFishTaps)
        assertEquals(168, snapshot.totalFishTaps)
        assertEquals(17, snapshot.bestComboToday)
        assertEquals(2, snapshot.activeDayCount)
        assertEquals(7, snapshot.week.days.size)
        assertEquals(42, snapshot.month.cells.size)
        assertEquals(2, snapshot.recent.size)
    }

    @Test
    fun monthNavigationClampsFutureAndKeepsPast() {
        val nowMs = LocalDate.of(2026, 12, 4).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals(2026 to 12, DateKeys.clampToCurrentMonth(2027, 1, nowMs, ZoneOffset.UTC))
        assertEquals(2026 to 12, DateKeys.clampToCurrentMonth(2026, 12, nowMs, ZoneOffset.UTC))
        assertEquals(2026 to 11, DateKeys.clampToCurrentMonth(2026, 11, nowMs, ZoneOffset.UTC))
        assertEquals(2025 to 12, DateKeys.clampToCurrentMonth(2025, 12, nowMs, ZoneOffset.UTC))
        assertEquals(2027 to 1, DateKeys.shiftMonth(2026, 12, 1))
        assertEquals(2026 to 12, DateKeys.shiftMonth(2027, 1, -1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun monthGridRejectsInvalidMonth() {
        FocusStats.monthGrid(2026, 13, emptyList(), today)
    }
}
