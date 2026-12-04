package io.github.boulea7.focusspace.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bilingual copy contract for the W2 statistics merge (glass P1-3 / P1-4 /
 * P2-9 / P2-13 and interaction findings #9 / #10 / #15 / #19):
 *  - the WeekBarChart axis uses full weekday names ([FocusStrings.weekdayChartShort])
 *    while the calendar header keeps the compact [FocusStrings.weekdayShort];
 *  - the subtitle states live sync with the main desk in both locales;
 *  - the calendar legend documents the >=1-minute check rule and the grey
 *    future-day cells in both locales.
 */
class CopyContractTest {

    @Test
    fun statsChartWeekdayNamesAreBilingualAndComplete() {
        val zh = FocusStringsBank.ZH_CN
        val en = FocusStringsBank.EN_US

        assertEquals(
            listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日"),
            zh.weekdayChartShort,
        )
        assertEquals(
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
            en.weekdayChartShort,
        )
        assertEquals(7, zh.weekdayChartShort.size)
        assertEquals(7, en.weekdayChartShort.size)

        // The calendar header keeps the compact single-character ZH set; the
        // EN compact set coincides with the EN chart labels.
        assertEquals(listOf("一", "二", "三", "四", "五", "六", "日"), zh.weekdayShort)
        assertEquals(
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
            en.weekdayShort,
        )
    }

    @Test
    fun statsSubtitleAndCalendarLegendContract() {
        val zh = FocusStringsBank.ZH_CN
        val en = FocusStringsBank.EN_US

        assertEquals("数据与主界面实时同步", zh.statsSubtitle)
        assertEquals("Synced live with the main desk", en.statsSubtitle)

        assertTrue(
            "EN legend must state the at-least-1-focused-minute check rule: ${en.calendarLegend}",
            en.calendarLegend.contains("at least 1 focused minute"),
        )
        assertTrue(
            "EN legend must mention future days: ${en.calendarLegend}",
            en.calendarLegend.contains("future"),
        )
        assertTrue(
            "ZH legend must keep the >=1 minute rule: ${zh.calendarLegend}",
            zh.calendarLegend.contains("≥1 分钟有效专注"),
        )
        assertTrue(
            "ZH legend must document grey future cells: ${zh.calendarLegend}",
            zh.calendarLegend.contains("灰格为未来日期"),
        )
    }

    @Test
    fun lockedConfigSummaryUsesUnitisedMinutesAndCadence() {
        val zh = FocusStringsBank.ZH_CN
        val en = FocusStringsBank.EN_US

        assertEquals("番茄配置 · 25/5 分钟 · 每 4 块长休", zh.configLockedSummary(25, 5, 4))
        assertEquals(
            "Pomodoro · 25/5 min · long break every 4 blocks",
            en.configLockedSummary(25, 5, 4),
        )
        assertEquals("进行中锁定 · 下次开始可改", zh.configLockedHint)
        assertEquals("Locked · editable next session", en.configLockedHint)
    }
}
