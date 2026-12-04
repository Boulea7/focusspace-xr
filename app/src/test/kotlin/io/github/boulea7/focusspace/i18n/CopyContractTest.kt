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

    @Test
    fun coachTourKeysAreCompleteAndStepThreeNamesStartFocus() {
        val zh = FocusStringsBank.ZH_CN
        val en = FocusStringsBank.EN_US

        // The indicator lambda renders "step / total" in both locales.
        assertEquals("1 / 5", zh.coachStepIndicator(1, 5))
        assertEquals("5 / 5", zh.coachStepIndicator(5, 5))
        assertEquals("1 / 5", en.coachStepIndicator(1, 5))
        assertEquals("5 / 5", en.coachStepIndicator(5, 5))

        // All 14 plain coach string keys are non-blank in both bundles.
        val zhCoachStrings = listOf(
            zh.coachStep1Title, zh.coachStep1Body,
            zh.coachStep2Title, zh.coachStep2Body,
            zh.coachStep3Title, zh.coachStep3Body,
            zh.coachStep4Title, zh.coachStep4Body,
            zh.coachStep5Title, zh.coachStep5Body,
            zh.coachBack, zh.coachNext, zh.coachSkip, zh.coachReplay,
        )
        val enCoachStrings = listOf(
            en.coachStep1Title, en.coachStep1Body,
            en.coachStep2Title, en.coachStep2Body,
            en.coachStep3Title, en.coachStep3Body,
            en.coachStep4Title, en.coachStep4Body,
            en.coachStep5Title, en.coachStep5Body,
            en.coachBack, en.coachNext, en.coachSkip, en.coachReplay,
        )
        assertEquals(14, zhCoachStrings.size)
        assertEquals(14, enCoachStrings.size)
        zhCoachStrings.forEach { assertTrue("ZH coach key must be non-blank: $it", it.isNotBlank()) }
        enCoachStrings.forEach { assertTrue("EN coach key must be non-blank: $it", it.isNotBlank()) }

        // Step 3 points at the bottom Start-focus CTA in both locales.
        assertTrue(zh.coachStep3Title.contains("开始专注"))
        assertTrue(en.coachStep3Title.contains("Start focus"))

        // Verbatim report §5 copy anchors (titles + nav + replay entry).
        assertEquals("欢迎使用专注舱", zh.coachStep1Title)
        assertEquals("Welcome to FocusSpace", en.coachStep1Title)
        assertEquals("默认 25 分钟专注 + 5 分钟休息", zh.coachStep2Title)
        assertEquals("Default: 25 min focus + 5 min break", en.coachStep2Title)
        assertEquals("敲木鱼、混音，都不打断计时", zh.coachStep4Title)
        assertEquals("Tap the fish or mix sounds — the timer keeps running", en.coachStep4Title)
        assertEquals("到点自动记录，休息后再继续", zh.coachStep5Title)
        assertEquals("Saved automatically, then a break starts", en.coachStep5Title)
        assertEquals("上一步", zh.coachBack)
        assertEquals("Back", en.coachBack)
        assertEquals("下一步", zh.coachNext)
        assertEquals("Next", en.coachNext)
        assertEquals("跳过引导", zh.coachSkip)
        assertEquals("Skip tour", en.coachSkip)
        assertEquals("重新查看首次引导", zh.coachReplay)
        assertEquals("Replay first-run guide", en.coachReplay)
    }
}
