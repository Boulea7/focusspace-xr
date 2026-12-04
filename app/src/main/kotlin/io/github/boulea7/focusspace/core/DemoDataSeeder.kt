package io.github.boulea7.focusspace.core

import java.time.LocalDate
import java.time.ZoneId

/**
 * Deterministic 28-day demo library used by Settings「载入演示数据」.
 *
 * The minute/tomato/tap plan is the exact same seed table as
 * `StoreScreenFixtures.seedSampleHistory` (the store screenshots' source of
 * truth): anchor day offset 0 carries `[25, 25, 20, 20, 19, 19]` = 128 counted
 * minutes and six completed tomatoes, today has 36 woodfish taps, and every
 * one of the 28 days is active. The seeder builds plain [FocusSession] records
 * directly (natural-completion sessions with `actualSeconds = minutes * 60`
 * aggregate identically to engine-produced records through [FocusStats]); it
 * never uses Random and never touches Android APIs.
 *
 * @param anchor the local "today" the window ends on.
 * @param sessions 40 completed FOCUS records plus one 5-minute SHORT_BREAK after
 *   every focus block (break rows add variety to the recent list without
 *   affecting minute / tomato assertions).
 * @param fishTapsByDate per-day tap totals (today 36; older days
 *   `12 + (dayOffset * 7) % 26`).
 * @param bestComboByDate one single 400 ms-spaced chain per day, so the best
 *   combo for a day equals that day's tap count.
 */
data class DemoLibrary(
    val anchor: LocalDate,
    val sessions: List<FocusSession>,
    val fishTapsByDate: Map<String, Int>,
    val bestComboByDate: Map<String, Int>,
    val todayMinutes: Int,
    val todayTomatoes: Int,
    val activeDays: Int,
    val todayFishTaps: Int,
)

object DemoDataSeeder {

    /** Number of trailing days (including the anchor) covered by the demo. */
    const val WINDOW_DAYS: Int = 28

    /**
     * Block minute plans keyed by day offset from the anchor
     * (`0` = anchor/today … `27` = 28 days ago). Verbatim copy of the
     * `plans` table in StoreScreenFixtures so the loaded demo reproduces the
     * store headline numbers and the near-7-day chart narrative.
     */
    private val PLAN: Map<Int, List<Int>> = mapOf(
        0 to listOf(25, 25, 20, 20, 19, 19), // today: 128 min, 6 tomatoes
        1 to listOf(30), // Dec 27 Sun
        2 to listOf(75), // Dec 26 Sat
        3 to listOf(40), // Dec 25 Fri
        4 to listOf(1), // Dec 24 Thu: near-zero stub bar
        5 to listOf(50), // Dec 23 Wed
        6 to listOf(25), // Dec 22 Tue
        7 to listOf(25, 25),
        8 to listOf(50),
        9 to listOf(25),
        10 to listOf(40),
        11 to listOf(25, 20),
        12 to listOf(75),
        13 to listOf(30),
        14 to listOf(25, 25, 25),
        15 to listOf(50),
        16 to listOf(25),
        17 to listOf(40),
        18 to listOf(20, 20),
        19 to listOf(60),
        20 to listOf(25),
        21 to listOf(30),
        22 to listOf(25, 25),
        23 to listOf(50),
        24 to listOf(25),
        25 to listOf(40),
        26 to listOf(25, 20),
        27 to listOf(25),
    )

    /** Build the deterministic demo library ending on [anchor]. */
    fun build(anchor: LocalDate, zone: ZoneId = ZoneId.systemDefault()): DemoLibrary {
        val sessions = mutableListOf<FocusSession>()
        val fishTapsByDate = LinkedHashMap<String, Int>()
        val bestComboByDate = LinkedHashMap<String, Int>()

        // Oldest day first so ids / ordering mirror the fixture's seeding order.
        for (dayOffset in WINDOW_DAYS - 1 downTo 0) {
            val date = anchor.minusDays(dayOffset.toLong())
            val key = DateKeys.dayKey(date)
            val compact = DateKeys.compactDayKey(key)
            val blocks = PLAN[dayOffset] ?: listOf(25)

            blocks.forEachIndexed { index, minutes ->
                // Same deterministic wall-clock placement as the screenshot
                // fixture: block i starts at 9 + 2i o'clock, minute (17i) % 60.
                val startedAtMs = date
                    .atTime(9 + index * 2, (index * 17) % 60)
                    .atZone(zone)
                    .toInstant()
                    .toEpochMilli()
                val focusDurationMs = minutes * 60_000L

                sessions += FocusSession(
                    id = "demo-focus-$compact-$index",
                    date = key,
                    kind = SessionKind.FOCUS,
                    roundIndex = index + 1,
                    cycleIndex = 1,
                    plannedMinutes = minutes,
                    actualSeconds = minutes * 60,
                    completed = true,
                    startedAtEpochMs = startedAtMs,
                    endedAtEpochMs = startedAtMs + focusDurationMs,
                    soundChannels = emptyMap(),
                    fishTaps = 0,
                )

                // A completed 5-minute short break immediately after the focus
                // block; break records never contribute minutes / tomatoes.
                val breakStartedAtMs = startedAtMs + focusDurationMs
                sessions += FocusSession(
                    id = "demo-break-$compact-$index",
                    date = key,
                    kind = SessionKind.SHORT_BREAK,
                    roundIndex = index + 1,
                    cycleIndex = 1,
                    plannedMinutes = 5,
                    actualSeconds = 300,
                    completed = true,
                    startedAtEpochMs = breakStartedAtMs,
                    endedAtEpochMs = breakStartedAtMs + 300_000L,
                    soundChannels = emptyMap(),
                    fishTaps = 0,
                )
            }

            // Today's headline is 36 taps; older days use the fixture formula.
            // The 400 ms stagger is inside FocusRules.COMBO_WINDOW_MS (2000 ms),
            // so each day's taps form one chain and best combo == tap count.
            val taps = if (dayOffset == 0) {
                TODAY_FISH_TAPS
            } else {
                12 + (dayOffset * 7) % 26
            }
            fishTapsByDate[key] = taps
            bestComboByDate[key] = taps
        }

        val todayKey = DateKeys.dayKey(anchor)
        return DemoLibrary(
            anchor = anchor,
            sessions = sessions,
            fishTapsByDate = fishTapsByDate,
            bestComboByDate = bestComboByDate,
            todayMinutes = FocusStats.dayMinutes(sessions, todayKey),
            todayTomatoes = FocusStats.todayTomatoes(sessions, anchor),
            activeDays = FocusStats.activeDayKeys(sessions).size,
            todayFishTaps = fishTapsByDate[todayKey] ?: 0,
        )
    }

    /** Headline woodfish tap count for the anchor day (store KPI 36). */
    const val TODAY_FISH_TAPS: Int = 36
}
