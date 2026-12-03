package io.github.boulea7.focusspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * FishStats (SPEC §5.5 / §7): per-day aggregation across midnight, the
 * inclusive 2000 ms combo window, best-combo persistence seeding and a
 * deterministic 50-tap rapid sequence.
 */
class FishStatsTest {

    private val utc = ZoneOffset.UTC

    private fun epochMs(date: LocalDate, hour: Int = 0, minute: Int = 0, second: Int = 0, milli: Int = 0): Long =
        date.atTime(hour, minute, second, milli * 1_000_000)
            .atZone(utc)
            .toInstant()
            .toEpochMilli()

    private val dec4 = LocalDate.of(2026, 12, 4)
    private val dec5 = LocalDate.of(2026, 12, 5)

    @Test
    fun firstTapStartsComboOneAndCountsToday() {
        val clock = FakeClock(epochMs(dec4, 10, 0))
        val fish = FishStats(clock = clock, zone = utc)

        val result = fish.tap()

        assertEquals("2026-12-04", result.dateKey)
        assertEquals(1, result.todayTaps)
        assertEquals(1, result.totalTaps)
        assertEquals(1, result.combo)
        assertEquals(1, result.bestComboToday)
        assertEquals(mapOf("2026-12-04" to 1), fish.tapsByDateSnapshot)
        assertEquals(mapOf("2026-12-04" to 1), fish.bestComboByDateSnapshot)
    }

    @Test
    fun rapidTapsWithinWindowBuildCombo() {
        val clock = FakeClock(epochMs(dec4))
        val fish = FishStats(clock = clock, zone = utc)

        var last: FishTapResult? = null
        repeat(10) { i ->
            clock.advance(150L) // 150 ms apart, well inside 2000 ms
            last = fish.tap()
            assertEquals(i + 1, last!!.combo)
            assertEquals(i + 1, last!!.todayTaps)
        }
        assertEquals(10, last!!.bestComboToday)
        assertEquals(10, fish.tapsByDateSnapshot["2026-12-04"])
        assertEquals(10, fish.bestComboByDateSnapshot["2026-12-04"])
    }

    @Test
    fun comboWindowBoundaryIsInclusiveAndTimeoutResets() {
        // Pure rule boundary checks.
        assertEquals(1, FishStats.nextCombo(1, null, 1000L))
        assertEquals(2, FishStats.nextCombo(1, 0L, 2_000L))   // exactly 2000 ms
        assertEquals(1, FishStats.nextCombo(1, 0L, 2_001L))   // 2001 ms -> reset
        assertEquals(3, FishStats.nextCombo(2, 5_000L, 6_500L)) // 1500 ms gap
        // Backwards clock delta is treated as a fresh combo.
        assertEquals(1, FishStats.nextCombo(5, 10_000L, 9_000L))

        assertTrue(FishStats.isComboWindowActive(0L, 2_000L))
        assertFalse(FishStats.isComboWindowActive(0L, 2_001L))
        assertFalse(FishStats.isComboWindowActive(null, 1L))

        // End-to-end timeout through the accumulator.
        val clock = FakeClock(0L)
        val fish = FishStats(clock = clock, zone = utc)
        assertEquals(1, fish.tap(0L).combo)
        assertEquals(2, fish.tap(2_000L).combo) // boundary continues
        assertEquals(1, fish.tap(4_001L).combo) // gap from previous tap = 2001
    }

    @Test
    fun fiftyTapSequenceNeverLosesCountAndReachesCombo50() {
        val clock = FakeClock(epochMs(dec4, 9, 0))
        val fish = FishStats(clock = clock, zone = utc)

        repeat(50) { i ->
            clock.advance(100L) // 100 ms cadence -> combo window never expires
            val result = fish.tap()
            assertEquals(i + 1, result.todayTaps)
            assertEquals(i + 1, result.totalTaps)
            assertEquals(i + 1, result.combo)
        }
        assertEquals(50, fish.tapsByDateSnapshot["2026-12-04"])
        assertEquals(50, fish.bestComboByDateSnapshot["2026-12-04"])

        // After the window expires the next tap is combo 1 but total keeps growing.
        clock.advance(2_001L)
        val afterPause = fish.tap()
        assertEquals(1, afterPause.combo)
        assertEquals(51, afterPause.todayTaps)
        assertEquals(51, afterPause.totalTaps)
        // Best combo for the day remains 50.
        assertEquals(50, afterPause.bestComboToday)
    }

    @Test
    fun crossMidnightSplitsDayBucketsWhileComboMayContinue() {
        val clock = FakeClock(epochMs(dec4, 23, 59, 59, milli = 900))
        val fish = FishStats(clock = clock, zone = utc)

        val t1 = fish.tap() // 2026-12-04 23:59:59.900
        assertEquals("2026-12-04", t1.dateKey)
        assertEquals(1, t1.todayTaps)

        clock.now = epochMs(dec5, 0, 0, 0, milli = 100) // 200 ms later
        val t2 = fish.tap()
        assertEquals("2026-12-05", t2.dateKey)
        assertEquals("new day starts at 1", 1, t2.todayTaps)
        assertEquals("200 ms gap keeps the time-based combo", 2, t2.combo)
        assertEquals("best combo recorded on the new day", 2, t2.bestComboToday)

        // Three more rapid taps on the new day -> combo 5, best 5.
        repeat(3) {
            clock.advance(200L)
            fish.tap()
        }
        val snapshot = fish.tapsByDateSnapshot
        assertEquals(1, snapshot["2026-12-04"])
        assertEquals(4, snapshot["2026-12-05"])
        assertEquals(5, fish.bestComboByDateSnapshot["2026-12-05"])
        // The old day's best stays 1 (its only tap).
        assertEquals(1, fish.bestComboByDateSnapshot["2026-12-04"])
    }

    @Test
    fun restoresPersistedAggregatesAndContinuesCounting() {
        val clock = FakeClock(epochMs(dec4, 12, 0))
        val fish = FishStats(
            initialTapsByDate = mapOf("2026-12-04" to 128, "2026-12-03" to 40),
            initialBestComboByDate = mapOf("2026-12-04" to 17),
            clock = clock,
            zone = utc,
        )

        val result = fish.tap()
        assertEquals(129, result.todayTaps)
        assertEquals(169, result.totalTaps) // 128 + 40 + 1
        assertEquals(1, result.combo) // runtime combo is not persisted
        assertEquals("persisted best combo is retained", 17, result.bestComboToday)
        assertEquals(129, fish.tapsByDateSnapshot["2026-12-04"])
    }

    @Test
    fun differentTimezoneMovesDayBoundary() {
        // 2026-12-04T23:30 UTC is already 2026-12-05 in Asia/Shanghai (UTC+8).
        val clock = FakeClock(epochMs(dec4, 23, 30))
        val utcFish = FishStats(clock = clock, zone = utc)
        val shanghaiFish = FishStats(clock = clock, zone = ZoneOffset.ofHours(8))

        assertEquals("2026-12-04", utcFish.tap().dateKey)
        assertEquals("2026-12-05", shanghaiFish.tap().dateKey)
    }
}
