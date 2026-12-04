package io.github.boulea7.focusspace.state

import android.app.Application
import io.github.boulea7.focusspace.core.FakeClock
import io.github.boulea7.focusspace.core.PomodoroStatus
import io.github.boulea7.focusspace.data.FocusSettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Controller contract for the 5-step first-run coach tour (ITEM 3 / onboarding
 * F1-F5): first launch shows page 1, next/prev walk the 0..4 pages, skip and
 * the last-page CTA persist `coach_tour_seen_v2`, a reopened controller stays
 * dismissed, the Settings replay entry reopens at page one and closes settings,
 * and the final-page CTA starts the first focus block.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CoachTourControllerTest {

    // 2026-12-04T00:00:00Z (same fixed epoch as the core engine tests).
    private val t0: Long = 1_796_342_400_000L

    @Test
    fun firstLaunchWalksPagesAndSkipPersistsV2() {
        val context = RuntimeEnvironment.getApplication()
        val controller = FocusController.createForScreenshot(context, FakeClock(t0))

        assertTrue("first launch must show the coach tour", controller.state.value.coachVisible)
        assertEquals(0, controller.state.value.coachStep)

        // Four Next presses reach the fifth page (0-based step 4).
        repeat(4) { controller.nextCoachStep() }
        assertTrue(controller.state.value.coachVisible)
        assertEquals(4, controller.state.value.coachStep)

        // Prev returns to page 4 (0-based 3); walking back four times reaches
        // page 1 and an extra Prev is a no-op on the first page.
        controller.prevCoachStep()
        assertEquals(3, controller.state.value.coachStep)
        repeat(3) { controller.prevCoachStep() }
        assertEquals(0, controller.state.value.coachStep)
        controller.prevCoachStep()
        assertEquals(0, controller.state.value.coachStep)

        controller.skipCoachTour()
        assertFalse(controller.state.value.coachVisible)
        assertEquals(0, controller.state.value.coachStep)
        assertTrue(
            "skip must persist coach_tour_seen_v2",
            FocusSettingsStore(context).isCoachTourSeenV2(),
        )

        // A brand-new controller instance reads the persistence and stays closed.
        val reopened = FocusController.createForScreenshot(context, FakeClock(t0))
        assertFalse(reopened.state.value.coachVisible)
        assertEquals(0, reopened.state.value.coachStep)
    }

    @Test
    fun backKeyWalksCoachPagesAndSkipsOnFirstPage() {
        val context = RuntimeEnvironment.getApplication()
        val controller = FocusController.createForScreenshot(context, FakeClock(t0))

        repeat(3) { controller.nextCoachStep() }
        assertEquals(3, controller.state.value.coachStep)

        // Esc/B on a later page steps back and is consumed.
        assertTrue(controller.handleBack())
        assertEquals(2, controller.state.value.coachStep)
        assertTrue(controller.state.value.coachVisible)

        // Walk to the first page; one more back skips and persists.
        repeat(2) { controller.handleBack() }
        assertEquals(0, controller.state.value.coachStep)
        assertTrue(controller.state.value.coachVisible)
        assertTrue(controller.handleBack())
        assertFalse(controller.state.value.coachVisible)
        assertTrue(FocusSettingsStore(context).isCoachTourSeenV2())
    }

    @Test
    fun replayFromSettingsReopensAtFirstPageAndFinalCtaStartsFocus() {
        val context = RuntimeEnvironment.getApplication()
        val controller = FocusController.createForScreenshot(context, FakeClock(t0))
        controller.skipCoachTour()

        controller.openSettings()
        assertTrue(controller.state.value.settingsOpen)

        controller.replayCoach()
        assertFalse("replay must close the settings subwindow", controller.state.value.settingsOpen)
        assertTrue(controller.state.value.coachVisible)
        assertEquals(0, controller.state.value.coachStep)

        // Advance to the fifth page and use the final primary CTA.
        repeat(4) { controller.nextCoachStep() }
        assertEquals(4, controller.state.value.coachStep)
        controller.finishCoachTourAndStart()

        assertFalse(controller.state.value.coachVisible)
        assertEquals(0, controller.state.value.coachStep)
        assertTrue(FocusSettingsStore(context).isCoachTourSeenV2())
        assertEquals(
            "the final coach CTA is the start-focus action",
            PomodoroStatus.RUNNING,
            controller.state.value.frame.status,
        )
    }
}
