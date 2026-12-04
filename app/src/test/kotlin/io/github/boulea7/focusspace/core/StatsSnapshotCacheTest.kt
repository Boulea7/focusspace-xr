package io.github.boulea7.focusspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.ZoneId

/**
 * [StatsSnapshotCache] memoization used by [io.github.boulea7.focusspace.state.FocusController]
 * on every 200 ms tick. Locks the cache-hit / invalidation contract so the
 * soak-audit allocation fix cannot silently serve stale statistics.
 */
class StatsSnapshotCacheTest {

    private val zone: ZoneId = ZoneId.of("UTC")

    // 2026-12-04T00:00:00Z (same fixed epoch as PomodoroEngineTest).
    private val t0: Long = 1_796_342_400_000L

    private fun focusSession(
        id: String,
        date: String = "2026-12-04",
        endedAt: Long = t0 + 25L * FocusTime.MINUTE_MS,
        completed: Boolean = true,
    ): FocusSession = FocusSession(
        id = id,
        date = date,
        kind = SessionKind.FOCUS,
        roundIndex = 1,
        cycleIndex = 1,
        plannedMinutes = 25,
        actualSeconds = 1500,
        completed = completed,
        startedAtEpochMs = endedAt - 1500L * FocusTime.SECOND_MS,
        endedAtEpochMs = endedAt,
    )

    @Test
    fun sameDocumentAndSameDayReturnsTheSameSnapshotInstance() {
        val cache = StatsSnapshotCache()
        val log = FocusLogData(sessions = listOf(focusSession("s1")))

        val first = cache.snapshot(log, t0 + 60_000L, zone)
        // Different nowMs inside the same UTC day: the ring tick time changes
        // but the day-level statistics do not.
        val second = cache.snapshot(log, t0 + 200_000L, zone)

        assertSame(first, second)
        assertEquals(1, cache.recomputeCount)
        assertEquals(FocusRules.WEEK_DAYS, second.week.days.size)
        assertEquals(FocusRules.CALENDAR_GRID_CELLS, second.month.cells.size)
        assertEquals(1, second.todayTomatoes)
    }

    @Test
    fun replacedDocumentRecomputesAndReflectsTheNewSession() {
        val cache = StatsSnapshotCache()
        val empty = FocusLogData()

        val before = cache.snapshot(empty, t0 + 60_000L, zone)
        assertEquals(0, before.todayTomatoes)

        // FocusLogRepository replaces the document on every append / aggregate
        // update (data.copy(...)); referential identity is the cache key.
        val appended = empty.copy(sessions = empty.sessions + focusSession("s1"))
        val after = cache.snapshot(appended, t0 + 120_000L, zone)

        assertNotSame(before, after)
        assertEquals(1, after.todayTomatoes)
        assertEquals(2, cache.recomputeCount)

        // A further tick with the same new document is a hit again.
        val again = cache.snapshot(appended, t0 + 1_000_000L, zone)
        assertSame(after, again)
        assertEquals(2, cache.recomputeCount)
    }

    @Test
    fun fishAggregateMapReplacementIsVisibleThroughTheCache() {
        val cache = StatsSnapshotCache()
        val log0 = FocusLogData(fishTapsByDate = mapOf("2026-12-04" to 3))
        val s0 = cache.snapshot(log0, t0 + 60_000L, zone)
        assertEquals(3, s0.todayFishTaps)

        val log1 = log0.copy(fishTapsByDate = mapOf("2026-12-04" to 36))
        val s1 = cache.snapshot(log1, t0 + 120_000L, zone)
        assertEquals(36, s1.todayFishTaps)
        assertEquals(2, cache.recomputeCount)
    }

    @Test
    fun midnightRolloverRecomputesWithTheNewReferenceDay() {
        val cache = StatsSnapshotCache()
        // One completed focus on 2026-12-04 at 01:00 UTC.
        val log = FocusLogData(
            sessions = listOf(focusSession("s1", endedAt = t0 + 3_600_000L)),
        )

        val dec4 = cache.snapshot(log, t0 + 3_600_000L, zone)
        assertEquals("2026-12-04", DateKeys.dayKey(dec4.today))
        assertEquals(1, dec4.todayTomatoes)

        // 2026-12-05T02:00 UTC: the reference day rolled over; the Dec 4
        // record moves into the week bar but today's tomato count is 0.
        val dec5 = cache.snapshot(log, t0 + 26L * FocusTime.HOUR_MS, zone)
        assertEquals("2026-12-05", DateKeys.dayKey(dec5.today))
        assertEquals(0, dec5.todayTomatoes)
        val dec4Bar = dec5.week.days.first { it.dayKey == "2026-12-04" }
        assertEquals(1, dec4Bar.tomatoCount)
        assertEquals(2, cache.recomputeCount)
    }
}
