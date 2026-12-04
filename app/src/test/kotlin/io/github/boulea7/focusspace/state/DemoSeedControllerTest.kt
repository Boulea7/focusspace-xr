package io.github.boulea7.focusspace.state

import android.app.Application
import io.github.boulea7.focusspace.screenshot.StoreScreenFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

/**
 * Controller-level contract for Settings「载入演示数据」(candidate #1):
 * the confirmation intent opens the card, [FocusController.confirmDemoSeed]
 * rewrites the repository AND rebuilds the in-memory [io.github.boulea7.focusspace.core.FishStats]
 * accumulator from the seeded maps (the key integration point the spec calls
 * out — a repository-only seed would be overwritten by the next tap), and
 * clear-all afterwards resets every headline number.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DemoSeedControllerTest {

    private fun epochAt(date: LocalDate, hour: Int, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun confirmDemoSeedSeedsStatsAndKeepsFishAggregatorInSync() {
        val clock = StoreScreenFixtures.MutableClock(epochAt(LocalDate.of(2026, 12, 28), 20, 0))
        val controller = FocusController.createForScreenshot(RuntimeEnvironment.getApplication(), clock)

        controller.requestDemoSeed()
        assertTrue(controller.state.value.demoSeedConfirmOpen)

        controller.confirmDemoSeed()

        val seeded = controller.state.value.stats
        assertEquals("today minutes", 128, seeded.todayMinutes)
        assertEquals("today tomatoes", 6, seeded.todayTomatoes)
        assertEquals("streak", 28, seeded.streak)
        assertEquals("active days", 28, seeded.activeDayCount)
        assertEquals("today fish taps", 36, seeded.todayFishTaps)
        assertFalse("confirm card must close after seeding", controller.state.value.demoSeedConfirmOpen)

        // Regression for the stale-accumulator overwrite: the rebuilt FishStats
        // starts from the seeded 36-tap today bucket, so one more tap lands at
        // 37 instead of restarting the day at 1 and clobbering the seed.
        controller.tapWoodfish()
        assertEquals(37, controller.state.value.stats.todayFishTaps)

        // The existing clear-stats flow still empties everything after a seed.
        controller.confirmClearStats()
        val cleared = controller.state.value.stats
        assertEquals(0, cleared.todayMinutes)
        assertEquals(0, cleared.todayTomatoes)
        assertEquals(0, cleared.streak)
        assertEquals(0, cleared.todayFishTaps)
    }
}
