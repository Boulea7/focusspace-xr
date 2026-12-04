package io.github.boulea7.focusspace.ui

import io.github.boulea7.focusspace.core.FocusSession
import io.github.boulea7.focusspace.core.SessionKind
import io.github.boulea7.focusspace.i18n.FocusStringsBank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks the recent-record description contract (ITEM 4 / onboarding F4-F5,
 * interaction #5): an early-ended FOCUS row reports the REAL active seconds
 * (`m 分 s 秒 · 专注` / `m min s sec · Focus`) instead of the planned minutes,
 * while naturally completed focus and break rows keep the planned-minute copy.
 */
class RecordDescriptionTest {

    private fun session(
        kind: SessionKind = SessionKind.FOCUS,
        plannedMinutes: Int = 25,
        actualSeconds: Int,
        completed: Boolean,
    ): FocusSession = FocusSession(
        id = "fs-test-$actualSeconds-$completed",
        date = "2026-12-04",
        kind = kind,
        roundIndex = 1,
        cycleIndex = 1,
        plannedMinutes = plannedMinutes,
        actualSeconds = actualSeconds,
        completed = completed,
        startedAtEpochMs = 1_796_342_400_000L,
        endedAtEpochMs = 1_796_342_400_000L + actualSeconds * 1000L,
    )

    @Test
    fun earlyFocusUsesRealSecondsInChineseAndNeverPlannedMinutes() {
        val zh = FocusStringsBank.ZH_CN
        val description = recordDescription(
            session(plannedMinutes = 25, actualSeconds = 12, completed = false),
            zh,
        )

        assertTrue("ZH early description must show real seconds: $description", description.contains("0 分 12 秒"))
        assertTrue("ZH early description must keep the focus suffix: $description", description.contains("· 专注"))
        assertFalse("ZH early description must not quote the 25 planned minutes: $description", description.contains("25 分钟"))
    }

    @Test
    fun earlyFocusUsesRealSecondsInEnglish() {
        val en = FocusStringsBank.EN_US
        val description = recordDescription(
            session(plannedMinutes = 25, actualSeconds = 12, completed = false),
            en,
        )

        assertTrue("EN early description must show real seconds: $description", description.contains("0 min 12 sec"))
        assertTrue("EN early description must keep the focus suffix: $description", description.contains("· Focus"))
        assertFalse("EN early description must not quote the 25 planned minutes: $description", description.contains("25 min"))
    }

    @Test
    fun naturallyCompletedFocusKeepsPlannedMinutes() {
        val zh = FocusStringsBank.ZH_CN
        val en = FocusStringsBank.EN_US
        val completed = session(plannedMinutes = 25, actualSeconds = 1500, completed = true)

        assertEquals("25 分钟 · 专注", recordDescription(completed, zh))
        assertEquals("25 min · Focus", recordDescription(completed, en))
    }

    @Test
    fun breakRowsKeepPlannedMinuteCopy() {
        val zh = FocusStringsBank.ZH_CN
        val en = FocusStringsBank.EN_US
        val shortBreak = session(
            kind = SessionKind.SHORT_BREAK,
            plannedMinutes = 5,
            actualSeconds = 300,
            completed = true,
        )
        val longBreak = session(
            kind = SessionKind.LONG_BREAK,
            plannedMinutes = 15,
            actualSeconds = 900,
            completed = true,
        )

        assertEquals("5 分钟 · 短休", recordDescription(shortBreak, zh))
        assertEquals("5 min · Short break", recordDescription(shortBreak, en))
        assertEquals("15 分钟 · 长休", recordDescription(longBreak, zh))
        assertEquals("15 min · Long break", recordDescription(longBreak, en))
    }
}
