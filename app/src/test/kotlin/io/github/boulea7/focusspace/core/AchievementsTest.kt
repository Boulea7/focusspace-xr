package io.github.boulea7.focusspace.core

import io.github.boulea7.focusspace.i18n.FocusStringsBank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * Deterministic contract for the 12-badge achievement wall (candidate #2):
 * empty log locks everything, the store-style 28-day seed library unlocks
 * exactly the expected eight badges, streak boundaries cross months/years,
 * metric thresholds clamp progress, and the bilingual title/description
 * lists stay 12 items in [Achievements.DEFINITIONS] order.
 */
class AchievementsTest {

    private val anchor: LocalDate = LocalDate.of(2026, 12, 28)

    private fun byId(badges: List<Achievement>, id: String): Achievement =
        badges.first { it.id == id }

    private fun focusSession(date: LocalDate, id: String, minutes: Int = 25): FocusSession {
        val start = date.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return FocusSession(
            id = id,
            date = DateKeys.dayKey(date),
            kind = SessionKind.FOCUS,
            roundIndex = 1,
            cycleIndex = 1,
            plannedMinutes = minutes,
            actualSeconds = minutes * 60,
            completed = true,
            startedAtEpochMs = start,
            endedAtEpochMs = start + minutes * 60_000L,
        )
    }

    /** The same deterministic 28-day library the demo seeder / store fixture use. */
    private fun seedLikeLog(): FocusLogData {
        val library = DemoDataSeeder.build(anchor)
        return FocusLogData(
            sessions = library.sessions,
            fishTapsByDate = library.fishTapsByDate,
            bestComboByDate = library.bestComboByDate,
        )
    }

    @Test
    fun emptyLogLocksAllTwelve() {
        val badges = Achievements.evaluate(FocusLogData(), anchor)

        assertEquals(Achievements.COUNT, badges.size)
        assertEquals(Achievements.DEFINITIONS.map { it.id }, badges.map { it.id })
        assertTrue(badges.all { !it.unlocked })
        assertTrue(badges.all { it.progress == 0 })
        assertEquals(0, badges.count { it.unlocked })
    }

    @Test
    fun seedLikeLibraryUnlocksExpectedEight() {
        val log = seedLikeLog()
        // The seeder plan sums to 40 completed FOCUS blocks and 692 fish taps.
        assertEquals(40, log.sessions.count { it.kind == SessionKind.FOCUS && it.completed })
        assertEquals(692, log.fishTapsByDate.values.sum())
        assertEquals(36, log.bestComboByDate["2026-12-28"])

        val badges = Achievements.evaluate(log, anchor)
        assertEquals(12, badges.size)
        assertEquals(8, badges.count { it.unlocked })

        val unlockedIds = badges.filter { it.unlocked }.map { it.id }.toSet()
        assertEquals(
            setOf(
                "first_focus",
                "tomatoes_10",
                "streak_3",
                "streak_7",
                "streak_28",
                "fish_100",
                "combo_10",
                "combo_25",
            ),
            unlockedIds,
        )

        val tomatoes50 = byId(badges, "tomatoes_50")
        assertEquals(50, tomatoes50.target)
        assertEquals(40, tomatoes50.progress)
        assertFalse(tomatoes50.unlocked)

        val tomatoes100 = byId(badges, "tomatoes_100")
        assertEquals(40, tomatoes100.progress)
        assertFalse(tomatoes100.unlocked)

        val fish1000 = byId(badges, "fish_1000")
        assertEquals(692, fish1000.progress)
        assertFalse(fish1000.unlocked)

        val fish10000 = byId(badges, "fish_10000")
        assertEquals(692, fish10000.progress)
        assertFalse(fish10000.unlocked)

        val combo10 = byId(badges, "combo_10")
        assertTrue(combo10.unlocked)
        assertEquals(10, combo10.progress) // clamped to target

        val combo25 = byId(badges, "combo_25")
        assertTrue(combo25.unlocked)
        assertEquals(25, combo25.progress) // clamped to target
    }

    @Test
    fun streakBoundaryCrossMonth() {
        // Only Jan 29/30/31 active around the Jan 31 anchor -> streak 3.
        val threeDayLog = FocusLogData(
            sessions = listOf(
                focusSession(LocalDate.of(2026, 1, 29), "j29"),
                focusSession(LocalDate.of(2026, 1, 30), "j30"),
                focusSession(LocalDate.of(2026, 1, 31), "j31"),
            ),
        )
        val janAnchor = LocalDate.of(2026, 1, 31)
        val three = Achievements.evaluate(threeDayLog, janAnchor)
        assertTrue(byId(three, "streak_3").unlocked)
        assertEquals(3, byId(three, "streak_3").progress)
        val streak7 = byId(three, "streak_7")
        assertFalse(streak7.unlocked)
        assertEquals(3, streak7.progress)

        // Continuous 2025-12-04 .. 2026-01-31 = 59 days crosses month/year.
        val longSessions = generateSequence(LocalDate.of(2025, 12, 4)) { it.plusDays(1) }
            .takeWhile { !it.isAfter(janAnchor) }
            .map { focusSession(it, "long-$it") }
            .toList()
        assertEquals(59, longSessions.size)
        assertTrue(longSessions.any { it.date == "2025-12-31" })

        val longBadges = Achievements.evaluate(FocusLogData(sessions = longSessions), janAnchor)
        val streak28 = byId(longBadges, "streak_28")
        assertTrue(streak28.unlocked)
        assertEquals(28, streak28.progress)
        assertTrue(byId(longBadges, "streak_7").unlocked)
        assertTrue(byId(longBadges, "streak_3").unlocked)
    }

    @Test
    fun thresholdBoundaries() {
        fun logWith(
            tomatoes: Int = 0,
            fishToday: Int? = null,
            bestComboToday: Int? = null,
        ): FocusLogData {
            val sessions = (0 until tomatoes).map { i -> focusSession(anchor, "t-$i") }
            val fish = if (fishToday != null) mapOf(DateKeys.dayKey(anchor) to fishToday) else emptyMap()
            val combo = if (bestComboToday != null) mapOf(DateKeys.dayKey(anchor) to bestComboToday) else emptyMap()
            return FocusLogData(sessions = sessions, fishTapsByDate = fish, bestComboByDate = combo)
        }

        // Tomato boundary 9 vs 10.
        val nineTomatoes = Achievements.evaluate(logWith(tomatoes = 9), anchor)
        assertEquals(9, byId(nineTomatoes, "tomatoes_10").progress)
        assertFalse(byId(nineTomatoes, "tomatoes_10").unlocked)
        val tenTomatoes = Achievements.evaluate(logWith(tomatoes = 10), anchor)
        assertTrue(byId(tenTomatoes, "tomatoes_10").unlocked)
        assertEquals(10, byId(tenTomatoes, "tomatoes_10").progress)

        // Combo boundary 9 vs 10.
        val combo9 = Achievements.evaluate(logWith(bestComboToday = 9), anchor)
        assertEquals(9, byId(combo9, "combo_10").progress)
        assertFalse(byId(combo9, "combo_10").unlocked)
        val combo10 = Achievements.evaluate(logWith(bestComboToday = 10), anchor)
        assertTrue(byId(combo10, "combo_10").unlocked)
        assertEquals(10, byId(combo10, "combo_10").progress)

        // Fish boundary 99 vs 100.
        val fish99 = Achievements.evaluate(logWith(fishToday = 99), anchor)
        assertEquals(99, byId(fish99, "fish_100").progress)
        assertFalse(byId(fish99, "fish_100").unlocked)
        val fish100 = Achievements.evaluate(logWith(fishToday = 100), anchor)
        assertTrue(byId(fish100, "fish_100").unlocked)
        assertEquals(100, byId(fish100, "fish_100").progress)

        // Oversized metrics clamp to the target but stay unlocked.
        val huge = Achievements.evaluate(logWith(fishToday = 999_999, bestComboToday = 999), anchor)
        val fish10000 = byId(huge, "fish_10000")
        assertTrue(fish10000.unlocked)
        assertEquals(10_000, fish10000.progress)
        val combo25 = byId(huge, "combo_25")
        assertTrue(combo25.unlocked)
        assertEquals(25, combo25.progress)
    }

    @Test
    fun stringListsParity() {
        val zh = FocusStringsBank.ZH_CN
        val en = FocusStringsBank.EN_US

        assertEquals(Achievements.COUNT, zh.achievementTitles.size)
        assertEquals(Achievements.COUNT, zh.achievementDescriptions.size)
        assertEquals(Achievements.COUNT, en.achievementTitles.size)
        assertEquals(Achievements.COUNT, en.achievementDescriptions.size)

        Achievements.DEFINITIONS.indices.forEach { i ->
            assertTrue("ZH title $i blank", zh.achievementTitles[i].isNotBlank())
            assertTrue("ZH description $i blank", zh.achievementDescriptions[i].isNotBlank())
            assertTrue("EN title $i blank", en.achievementTitles[i].isNotBlank())
            assertTrue("EN description $i blank", en.achievementDescriptions[i].isNotBlank())
        }

        // The localized title lists are positionally aligned with definitions:
        // the four streak / fish / combo targets must appear in definition order.
        assertEquals(
            listOf("连续 3 天", "连续 7 天", "连续 28 天"),
            zh.achievementTitles.subList(4, 7),
        )
        assertEquals(
            listOf("Combo x10", "Combo x25"),
            en.achievementTitles.subList(10, 12),
        )
    }
}
