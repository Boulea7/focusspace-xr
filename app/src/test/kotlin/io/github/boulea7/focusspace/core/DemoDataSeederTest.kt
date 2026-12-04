package io.github.boulea7.focusspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/**
 * Deterministic contract for [DemoDataSeeder]: the seeded 28-day library must
 * reproduce the store headline numbers (128 minutes / 6 tomatoes / 28 active
 * days / 36 today fish taps), apply through the real
 * [FocusLogRepository] + [FocusLogStore] pipeline, survive a clear-all, and be
 * byte-for-byte deterministic across builds and correct across a month/year
 * boundary.
 */
class DemoDataSeederTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val anchor: LocalDate = LocalDate.of(2026, 12, 28)

    private fun anchorEveningEpoch(): Long =
        anchor.atTime(20, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun buildMatchesStoreHeadlineNumbers() {
        val library = DemoDataSeeder.build(anchor)

        val snapshot = FocusStats.snapshot(
            sessions = library.sessions,
            fishTapsByDate = library.fishTapsByDate,
            bestComboByDate = library.bestComboByDate,
            nowMs = anchorEveningEpoch(),
        )

        assertEquals(128, snapshot.todayMinutes)
        assertEquals(6, snapshot.todayTomatoes)
        assertEquals(28, snapshot.streak)
        assertEquals(28, snapshot.activeDayCount)
        assertEquals(36, snapshot.todayFishTaps)

        // 40 completed focus blocks across the 28 days (the plan table sum).
        assertEquals(40, library.sessions.count { it.kind == SessionKind.FOCUS })
        // One short-break row per focus block keeps the recent list varied.
        assertEquals(40, library.sessions.count { it.kind == SessionKind.SHORT_BREAK })
        assertEquals(DemoDataSeeder.WINDOW_DAYS, library.fishTapsByDate.size)
        assertEquals(DemoDataSeeder.WINDOW_DAYS, library.bestComboByDate.size)
        assertEquals(36, library.bestComboByDate["2026-12-28"])

        // The convenience fields exposed for the controller / tests agree.
        assertEquals(128, library.todayMinutes)
        assertEquals(6, library.todayTomatoes)
        assertEquals(28, library.activeDays)
        assertEquals(36, library.todayFishTaps)
    }

    @Test
    fun repositoryApplyAndClear() {
        val file = File(tempFolder.root, "focus-log.json")
        val clock = FakeClock(0L)
        val store = FocusLogStore(file, clock)
        // No FlushScheduler: append/update only mark the document dirty; the
        // explicit flush below performs the single atomic write.
        val repository = FocusLogRepository(store, clock)

        val library = DemoDataSeeder.build(anchor)

        repository.clearAllStats()
        library.sessions.forEach { session -> repository.appendSession(session) }
        repository.updateFishAggregates(library.fishTapsByDate, library.bestComboByDate)
        repository.flush()
        assertTrue(file.exists())

        val seeded = FocusStats.snapshot(
            sessions = repository.log.sessions,
            fishTapsByDate = repository.log.fishTapsByDate,
            bestComboByDate = repository.log.bestComboByDate,
            nowMs = anchorEveningEpoch(),
        )
        assertEquals(128, seeded.todayMinutes)
        assertEquals(6, seeded.todayTomatoes)
        assertEquals(28, seeded.streak)
        assertEquals(28, seeded.activeDayCount)
        assertEquals(36, seeded.todayFishTaps)
        assertEquals(80, repository.log.sessions.size) // 40 focus + 40 breaks

        // Clear-all resets the in-memory document and deletes the persisted file.
        repository.clearAllStats()
        assertTrue(repository.log.sessions.isEmpty())
        assertTrue(repository.log.fishTapsByDate.isEmpty())
        assertTrue(repository.log.bestComboByDate.isEmpty())
        assertTrue(!file.exists())
    }

    @Test
    fun deterministicAndCrossMonth() {
        val first = DemoDataSeeder.build(anchor)
        val second = DemoDataSeeder.build(anchor)
        assertEquals(first, second)

        val januaryAnchor = LocalDate.of(2026, 1, 15)
        val crossMonth = DemoDataSeeder.build(januaryAnchor)
        val expectedKeys = (0 until DemoDataSeeder.WINDOW_DAYS)
            .map { offset -> DateKeys.dayKey(januaryAnchor.minusDays(offset.toLong())) }
            .toSet()

        assertEquals(DemoDataSeeder.WINDOW_DAYS, crossMonth.fishTapsByDate.size)
        assertEquals(expectedKeys, crossMonth.fishTapsByDate.keys)
        // 28 days back from 2026-01-15 is 2025-12-19, so the window must
        // include the cross-year day 2025-12-31.
        assertTrue(crossMonth.fishTapsByDate.containsKey("2025-12-31"))
        assertEquals(28, crossMonth.activeDays)
        // The offset-0 plan is the six-block 128-minute day for any anchor.
        assertEquals(128, crossMonth.todayMinutes)
        assertEquals(6, crossMonth.todayTomatoes)
        assertEquals(36, crossMonth.todayFishTaps)
    }
}
