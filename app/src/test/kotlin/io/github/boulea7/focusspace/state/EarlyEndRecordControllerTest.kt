package io.github.boulea7.focusspace.state

import android.app.Application
import io.github.boulea7.focusspace.core.FakeClock
import io.github.boulea7.focusspace.core.PomodoroStatus
import io.github.boulea7.focusspace.core.SessionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Controller integration for ITEM 4 (onboarding F4 / interaction #5): an
 * early end after 12 real seconds records the session with `completed=false`,
 * `actualSeconds=12` and the planned 25 minutes, so the W2 RecordRow can show
 * the real duration instead of the plan.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class EarlyEndRecordControllerTest {

    // 2026-12-04T00:00:00Z.
    private val t0: Long = 1_796_342_400_000L

    @Test
    fun earlyEndAfterTwelveSecondsRecordsIncompleteSessionWithRealSeconds() {
        val context = RuntimeEnvironment.getApplication()
        val clock = FakeClock(t0)
        val controller = FocusController.createForScreenshot(context, clock)

        controller.startFocus()
        assertEquals(
            PomodoroStatus.RUNNING,
            controller.state.value.frame.status,
        )

        clock.advance(12_000L)
        controller.requestEndConfirm()
        assertTrue(controller.state.value.confirmEndOpen)

        controller.confirmEndEarly()
        assertFalse(controller.state.value.confirmEndOpen)

        val sessions = controller.state.value.log.sessions
        assertEquals("exactly one session must be recorded", 1, sessions.size)
        val recorded = sessions.first()
        assertEquals(SessionKind.FOCUS, recorded.kind)
        assertFalse("early end must be marked incomplete", recorded.completed)
        assertEquals("real active seconds must be floored to 12", 12, recorded.actualSeconds)
        assertEquals("the planned 25-minute config is still the snapshot", 25, recorded.plannedMinutes)
        assertEquals(PomodoroStatus.READY, controller.state.value.frame.status)
    }
}
