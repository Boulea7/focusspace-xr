package io.github.boulea7.focusspace.screenshot

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.boulea7.focusspace.core.Achievements
import io.github.boulea7.focusspace.core.AppLanguage
import io.github.boulea7.focusspace.i18n.FocusStringsBank
import io.github.boulea7.focusspace.state.FocusController
import io.github.boulea7.focusspace.ui.ConfigPanel
import io.github.boulea7.focusspace.ui.DeskScrollAnchor
import io.github.boulea7.focusspace.ui.FocusDeskContent
import io.github.boulea7.focusspace.ui.SoundscapePanel
import io.github.boulea7.focusspace.ui.StatsWindowContent
import io.github.boulea7.focusspace.ui.WoodfishPad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream

/**
 * Renders FocusSpace's REAL Compose window content on the JVM (Robolectric
 * NATIVE graphics + Roborazzi) and writes the store screenshots to the
 * directory in the `store.screens.dir` system property (set by the Gradle
 * test tasks):
 *
 *   real-desk-overview-zh.png     W1 MainPlanarWindow 1120x720dp, Chinese,
 *                                PRODUCTION DEFAULT geometry (no anchor, every
 *                                scroll state at 0): the responsive wide dual
 *                                column (glass-inner width 1048dp >= 900dp
 *                                breakpoint) puts the complete 240dp timer ring
 *                                card (20:48 / 专注中 / 第 1 / 4 轮, blue arc) in
 *                                the LEFT column followed by the compact
 *                                one-row locked config summary (lock mark +
 *                                「番茄配置 · 25 / 5 · 4 轮」 + 「进行中锁定」
 *                                pill; the full ConfigPanel is swapped out while
 *                                a session runs so the column ends inside the
 *                                viewport), and the RIGHT column carries the
 *                                216dp woodfish hero at 10dp section rhythm
 *                                (今日 36 击, 连击 x5, full original fish, gaze
 *                                hint, 木鱼音效 switch, and the compact
 *                                three-timbre + A−/percent/A+ scale rows); the
 *                                right column scrolls with its strengthened
 *                                40dp bottom fade backing the fold, and the
 *                                pinned 暂停 / 结束 bar stays fully visible
 *   real-config-locked-zh.png     560x460dp host with the ConfigPanel at the
 *                                exact 524dp wide left-column card width; the
 *                                running fixture locks every preset / round chip
 *                                and this frame locks the AA-readable disabled
 *                                palette (selected 25/5 = deep-blue ink on pale
 *                                AccentSoft; 50/10 and 自定义 = TextSecondary)
 *                                after FocusSegmented overrides the PICO Button
 *                                0.3 disabled-layer alpha
 *   real-desk-narrow-zh.png       W1 minimum window 880x600dp (1760x1200 px):
 *                                glass-inner width 808dp < 900dp, so the original
 *                                single scroll column / section order is used;
 *                                the TIMER_CARD anchor (12dp inset) locks the
 *                                narrow fallback and its anchor math
 *   real-desk-running-zh.png     W1 1120x720dp Chinese, TIMER_CARD anchor in
 *                                the wide LEFT column (224dp ring): 25/5 focus
 *                                block RUNNING (~20:48 left, blue ring arc) with
 *                                five fresh woodfish taps (combo x5, 今日 36 击);
 *                                the anchor aligns the timer card to the column
 *                                viewport top so its full rim is visible
 *   real-desk-running-en.png     Same W1 state in the complete English locale;
 *                                the same per-column layout anchor keeps ZH/EN
 *                                geometry identical despite different text metrics
 *   real-desk-fish-strike-zh.png 2240x1440 woodfish CLOSE-UP: the real
 *                                WoodfishPad card at its canonical 340 dp base
 *                                rendered standalone on the pale backdrop (not
 *                                the desk host), so the original warm woodfish
 *                                is the visual centre with the 今日 36 击 row,
 *                                the enhanced 连击 x5 badge, the gaze/tap hint,
 *                                the 木鱼音效 switch and the timbre / scale
 *                                controls. The dual-column in-desk hero is the
 *                                separate real-desk-overview-zh.png frame. This
 *                                is the Roborazzi idle settled frame: the gold
 *                                strike halo / particles / floating +1 are a
 *                                ~500 ms one-shot animation keyed by fishTapSeq
 *                                and are not present in the PNG (the persistent
 *                                strike evidence is the count + combo badge)
 *   real-desk-fish-controls-zh.png
 *                                Extra evidence frame: the wide RIGHT column
 *                                FISH_CONTROLS anchor on the timbre segmented
 *                                row, showing 清亮 / 低沉 / 引磬轻叮 and the
 *                                A− / 100% / A+ scale row with its slider (the
 *                                sound switch / hint / hero fish sit above the
 *                                anchored row and scroll with the column; the
 *                                controls get their own frame instead of
 *                                shrinking the hero fish). Since ITEM 1 the
 *                                production wide hero itself composes the same
 *                                compact tuning block
 *                                (`WoodfishPad(showTuningControls = true,
 *                                compactTuning = true)`), so this anchored
 *                                frame and the head path render one identical
 *                                control set; the frame is a real compact
 *                                controls anchor, not an overview duplicate
 *   real-coach-step-1-zh.png … real-coach-step-5-zh.png
 *                                2240x1440 first-run 5-step coach tour frames
 *                                (coach_seen_v2 unseen fixture, pages advanced
 *                                through nextCoachStep): the fixed CoachTourCard
 *                                in the outer column above the shrunk scroll
 *                                area carries the "n / 5" indicator + page dots,
 *                                the report §5 title/body, Back / Skip secondary
 *                                buttons and Next (pages 1-4) or the blue
 *                                「开始专注」CTA (page 5, finishCoachTourAndStart);
 *                                the READY ring behind the card previews 25:00
 *                                after the READY-label engine fix
 *   real-break-breath-zh.png     Break phase in the wide LEFT column: BOX
 *                                breathing guide mid-inhale (吸气 2, inner breath
 *                                ring) with the guide switch and mode segmented
 *                                control under the compact 224dp ring; the timer
 *                                card uses a tight top inset so the whole break
 *                                card (including the segmented control) fits
 *   real-soundscape-mix-zh.png   The real five-channel SoundscapePanel at its
 *                                exact in-desk card width (1048dp) with the
 *                                rain + birds mix narrative and themed blue /
 *                                warm-grey sliders
 *   real-stats-top-zh.png        W2 independent 720x820dp statistics window
 *                                at scroll=0 (frameCalendar=false): Header +
 *                                the four StatTiles (128 今日专注分钟 / 6 今日
 *                               番茄 / 28 连续打卡天 / 36 今日木鱼击) and the
 *                                full WeekBarChart seven bars
 *                                (25 / 50 / 1 / 40 / 75 / 30 / 128, today's
 *                                128 bar tallest) with no anchor scrolling
 *   real-stats-empty-zh.png      W2 720x820dp zero-data library (no seed):
 *                                the EmptyStatsHero card leads the LazyColumn
 *                                with「还没有专注记录」, the revised >=1-minute
 *                                explanation and the full-width blue
 *                               「去开始第一个专注」CTA (onClose route); the four
 *                                KPI tiles read 0 and the chart / calendar /
 *                                achievement wall remain below the hero
 *   real-stats-week-zh.png       W2 same window with the December calendar
 *                                anchored (frameCalendar=true): Header + the
 *                                complete 2026-12 six-week month grid (today
 *                                cell 28 accented) + legend; the four
 *                                StatTiles and the week chart are scrolled
 *                                above the viewport. The achievement wall
 *                                inserted directly below the calendar now
 *                                appears at the bottom of this anchor frame
 *                                (its title / summary and the first badge
 *                                row); the recent-records list is pushed
 *                                further down and is no longer part of this
 *                                frame's evidence
 *   real-stats-achievements-zh.png
 *                                W2 720x820dp with frameAchievements=true:
 *                                the achievement-wall card top is anchored at
 *                                the 12dp inset, so the summary
 *                                「已解锁 8 / 12 枚」and all three rows of
 *                                four self-drawn Canvas badges are complete:
 *                                8 warm-gold unlocked (first focus, 10
 *                                tomatoes, 3/7/28-day streaks, 100 fish
 *                                taps, combo x10 and x25) and 4 grey
 *                                progress tiles (tomatoes 40/50 and
 *                                40/100, fish 692/1000 and 692/10000)
 *
 * The W1 middle area is a BoxWithConstraints: content width >= 900dp selects
 * the two independent scroll columns (left: banner / timer / full config when
 * idle or the one-row locked summary while a session is active / coach; right:
 * compact 216dp woodfish at 10dp rhythm with the compact timbre + scale rows /
 * soundscape / keyboard hint), each with a 40dp bottom fade overlay; below the
 * breakpoint it keeps the original single column (full config first) with the
 * same fade. Scroll framing is driven by layout anchors
 * ([io.github.boulea7.focusspace.ui.DeskScrollAnchor] per column via
 * `DeskAnchorHost` / `DeskAnchorAlignment`, and
 * `StatsWindowContent(frameCalendar = true)`) measured after the first layout,
 * not by locale-fragile fixed pixel offsets. The Spatial SDK hosts / locals
 * (`DefaultWindowContainer` / `WindowContainer`, native `Subwindow`,
 * `Augment`, `LocalSpatialNavigator`, haptic CompositionLocals) are
 * intentionally not rendered: the tests target the extracted internal content
 * composables ([FocusDeskContent], [SoundscapePanel], [StatsWindowContent])
 * which are the exact trees inside the Spatial panels, and the production call
 * sites in `Main.kt` / `FocusDesk.kt` behave unchanged. State comes from
 * [StoreScreenFixtures] through the app's own controller / engine / stats
 * pipeline with an injected clock; every action callback in the hosts is an
 * empty lambda. Run via `./gradlew :app:recordStoreScreens` to write directly
 * into store/screens/.
 */
@RunWith(RobolectricTestRunner::class)
class StoreScreenScreenshotTest {

    @Test
    @Config(qualifiers = MAIN_QUALIFIERS, application = Application::class)
    fun realDeskRunningChinese() {
        val controller = StoreScreenFixtures.runningDeskController(AppLanguage.ZH_CN)
        captureStorePng(
            fileName = "real-desk-running-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            DeskCaptureHost(
                controller,
                anchorSection = DeskScrollAnchor.TIMER_CARD,
                anchorTopInsetDp = TIMER_ANCHOR_INSET_DP,
            )
        }
    }

    @Test
    @Config(qualifiers = MAIN_QUALIFIERS, application = Application::class)
    fun realDeskRunningEnglish() {
        val controller = StoreScreenFixtures.runningDeskController(AppLanguage.EN_US)
        captureStorePng(
            fileName = "real-desk-running-en.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            DeskCaptureHost(
                controller,
                anchorSection = DeskScrollAnchor.TIMER_CARD,
                anchorTopInsetDp = TIMER_ANCHOR_INSET_DP,
            )
        }
    }

    @Test
    @Config(qualifiers = MAIN_QUALIFIERS, application = Application::class)
    fun realDeskOverviewChinese() {
        val controller = StoreScreenFixtures.runningDeskController(AppLanguage.ZH_CN)
        captureStorePng(
            fileName = "real-desk-overview-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            // Production-default geometry: no anchor, every column at scroll 0.
            // The W1 wide dual column puts the 240 dp ring card plus the compact
            // locked config summary in the left column and the 240 dp woodfish
            // hero (12 dp rhythm) in the right column, so ring / summary / fish /
            // sound switch all share the first 1120x720 viewport.
            DeskCaptureHost(
                controller,
                anchorSection = null,
            )
        }
    }

    @Test
    @Config(qualifiers = CONFIG_LOCKED_QUALIFIERS, application = Application::class)
    fun realConfigLockedChinese() {
        val controller = StoreScreenFixtures.runningDeskController(AppLanguage.ZH_CN)
        captureStorePng(
            fileName = "real-config-locked-zh.png",
            expectedWidthPx = CONFIG_LOCKED_WIDTH_PX,
            expectedHeightPx = CONFIG_LOCKED_HEIGHT_PX,
        ) {
            // The full ConfigPanel at the exact wide left-column card width
            // (560 dp host minus 2*18 dp padding = 524 dp, matching the
            // 1120x720 dual-column left column). The running fixture locks the
            // preset / rounds chips; this frame locks the AA-readable disabled
            // chip colors (selected 25/5 = deep-blue ink on pale blue;
            // 50/10 and 自定义 = TextSecondary) after the PICO Button's 0.3
            // disabled alpha is neutralised inside FocusSegmented.
            ConfigLockedCaptureHost(controller)
        }
    }

    @Test
    @Config(qualifiers = NARROW_QUALIFIERS, application = Application::class)
    fun realDeskNarrowFallbackChinese() {
        val controller = StoreScreenFixtures.runningDeskController(AppLanguage.ZH_CN)
        captureStorePng(
            fileName = "real-desk-narrow-zh.png",
            expectedWidthPx = NARROW_WIDTH_PX,
            expectedHeightPx = NARROW_HEIGHT_PX,
        ) {
            // 880x600 dp minimum window -> 808 dp glass-inner width < 900 dp
            // breakpoint -> the original single scroll column with the timer
            // card anchor; locks the narrow fallback against regression.
            DeskCaptureHost(
                controller,
                anchorSection = DeskScrollAnchor.TIMER_CARD,
                anchorTopInsetDp = 12,
            )
        }
    }

    @Test
    @Config(qualifiers = MAIN_QUALIFIERS, application = Application::class)
    fun realDeskFishStrikeChinese() {
        val controller = StoreScreenFixtures.runningDeskController(AppLanguage.ZH_CN)
        captureStorePng(
            fileName = "real-desk-fish-strike-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            // Dedicated woodfish hero close-up at the full W1 capture size:
            // the real WoodfishPad card at its canonical 340 dp base, centred
            // on the same pale backdrop as the desk hosts. The dual-column
            // overview frame carries the in-desk context (ring + fish together);
            // this frame is the woodfish close-up used by detail-1 and the
            // poster's fish narrative. The fixture keeps 今日 36 击 / 连击 x5.
            val state by controller.state.collectAsState()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFE4ECFF),
                                Color(0xFFF7F2E8),
                                Color(0xFFE8EDFB),
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                WoodfishPad(
                    copy = FocusStringsBank.forLocale(state.settings.locale),
                    state = state,
                    controller = controller,
                    haptics = StoreScreenFixtures.noopHaptics(),
                    modifier = Modifier.padding(horizontal = FISH_STRIKE_HOST_PADDING_DP.dp),
                )
            }
        }
    }

    @Test
    @Config(qualifiers = MAIN_QUALIFIERS, application = Application::class)
    fun realDeskFishControlsChinese() {
        val controller = StoreScreenFixtures.runningDeskController(AppLanguage.ZH_CN)
        captureStorePng(
            fileName = "real-desk-fish-controls-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            DeskCaptureHost(
                controller,
                anchorSection = DeskScrollAnchor.FISH_CONTROLS,
                anchorTopInsetDp = CONTROLS_ANCHOR_INSET_DP,
            )
        }
    }

    @Test
    @Config(qualifiers = MAIN_QUALIFIERS, application = Application::class)
    fun coachTourStepFrames() {
        // The five fixed first-run coach pages at the real 1120x720 W1 size.
        // Each page is a fresh unseen-v2 controller advanced via nextCoachStep;
        // the card is mounted in FocusDeskContent's fixed outer column (no
        // anchor / scroll), so every page is captured at scroll=0.
        for (step in 0..4) {
            val controller = StoreScreenFixtures.coachTourController(AppLanguage.ZH_CN, step)
            captureStorePng(
                fileName = "real-coach-step-${step + 1}-zh.png",
                expectedWidthPx = MAIN_WIDTH_PX,
                expectedHeightPx = MAIN_HEIGHT_PX,
            ) {
                DeskCaptureHost(
                    controller,
                    anchorSection = null,
                )
            }
        }
    }

    @Test
    @Config(qualifiers = MAIN_QUALIFIERS, application = Application::class)
    fun realBreakBreathChinese() {
        val controller = StoreScreenFixtures.breakBreathController()
        captureStorePng(
            fileName = "real-break-breath-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) {
            // The break TimerSection card is nearly the whole 480 dp viewport
            // tall (ring + switch + mode segmented); the 12 dp inset keeps the
            // card's top rim and the segmented row in frame while the stronger
            // 40 dp bottom fade only covers empty surface below the card.
            DeskCaptureHost(
                controller,
                anchorSection = DeskScrollAnchor.TIMER_CARD,
                anchorTopInsetDp = BREAK_ANCHOR_INSET_DP,
            )
        }
    }

    @Test
    @Config(qualifiers = SOUNDSCAPE_QUALIFIERS, application = Application::class)
    fun realSoundscapeMixerChinese() {
        val controller = StoreScreenFixtures.soundscapeController()
        val png = captureStorePng(
            fileName = "real-soundscape-mix-zh.png",
            expectedWidthPx = SOUNDSCAPE_WIDTH_PX,
            expectedHeightPx = SOUNDSCAPE_HEIGHT_PX,
        ) { SoundscapeCaptureHost(controller) }
        // Pixel regression for the brown-noise glyph integer-division defect
        // (glass P1-1 / U1): the fixed wave must carry a real vertical amplitude
        // instead of collapsing to the 3-4 px round-capped dash.
        assertBrownNoiseWaveAmplitude(png)
    }

    @Test
    @Config(qualifiers = STATS_QUALIFIERS, application = Application::class)
    fun realStatsWeekChinese() {
        val controller = StoreScreenFixtures.statsController()
        captureStorePng(
            fileName = "real-stats-week-zh.png",
            expectedWidthPx = STATS_WIDTH_PX,
            expectedHeightPx = STATS_HEIGHT_PX,
        ) {
            // The achievement wall now follows the calendar; a 0 dp calendar
            // inset scrolls the calendar card to the list top so the viewport
            // fold lands in the gap after the wall's first complete badge row
            // instead of cutting its status labels.
            StatsCaptureHost(controller, frameCalendar = true, calendarTopInsetDp = WEEK_CALENDAR_ANCHOR_INSET_DP)
        }
    }

    @Test
    @Config(qualifiers = STATS_QUALIFIERS, application = Application::class)
    fun realStatsAchievementsChinese() {
        val controller = StoreScreenFixtures.statsController()
        // Lock the evaluated wall state for the 28-day seed library before
        // rendering: exactly 8 unlocked badges and the four progress tiles.
        val badges = Achievements.evaluate(
            controller.state.value.log,
            controller.state.value.stats.today,
        )
        assertEquals(12, badges.size)
        assertEquals(8, badges.count { it.unlocked })
        val byId = badges.associateBy { it.id }
        assertEquals(40, byId.getValue("tomatoes_50").progress)
        assertEquals(692, byId.getValue("fish_1000").progress)
        assertTrue(byId.getValue("combo_25").unlocked)
        // Progress is clamped to the target (combo_25 target 25); the seeded
        // per-day best combos actually peak at 37 (day offset 11 formula).
        assertEquals(25, byId.getValue("combo_25").progress)
        assertEquals(37, controller.state.value.log.bestComboByDate.values.maxOrNull())

        captureStorePng(
            fileName = "real-stats-achievements-zh.png",
            expectedWidthPx = STATS_WIDTH_PX,
            expectedHeightPx = STATS_HEIGHT_PX,
        ) { StatsCaptureHost(controller, frameAchievements = true) }
    }

    @Test
    @Config(qualifiers = STATS_QUALIFIERS, application = Application::class)
    fun realStatsTopChinese() {
        val controller = StoreScreenFixtures.statsController()
        captureStorePng(
            fileName = "real-stats-top-zh.png",
            expectedWidthPx = STATS_WIDTH_PX,
            expectedHeightPx = STATS_HEIGHT_PX,
        ) { StatsCaptureHost(controller, frameCalendar = false) }
    }

    @Test
    @Config(qualifiers = STATS_QUALIFIERS, application = Application::class)
    fun realStatsEmptyChinese() {
        val controller = StoreScreenFixtures.emptyStatsController()
        captureStorePng(
            fileName = "real-stats-empty-zh.png",
            expectedWidthPx = STATS_WIDTH_PX,
            expectedHeightPx = STATS_HEIGHT_PX,
        ) {
            // Scroll=0: the EmptyStatsHero is the first LazyColumn item, with
            // the four zero KPI tiles / week chart / calendar / wall below.
            StatsCaptureHost(controller, frameCalendar = false)
        }
    }

    private fun captureStorePng(
        fileName: String,
        expectedWidthPx: Int,
        expectedHeightPx: Int,
        content: @Composable () -> Unit,
    ): File {
        val dir = File(System.getProperty("store.screens.dir") ?: "build/store-screens")
        dir.mkdirs()
        val out = File(dir, fileName)
        // roborazzi.test.record=true is set by the Gradle Test tasks; without
        // it Roborazzi defaults to task type None and silently no-ops.
        captureRoboImage(out.absolutePath) { content() }

        assertTrue("screenshot was not written: ${out.absolutePath}", out.exists())
        assertTrue("screenshot too small: ${out.absolutePath} (${out.length()} bytes)", out.length() > 30_000)
        // Read dimensions straight from the PNG IHDR chunk. BitmapFactory.decodeFile
        // trips Robolectric's FileDescriptor interceptor on JDK 21 module access.
        val (width, height) = readPngDimensions(out)
        assertTrue("screenshot has no decodable dimensions: ${out.absolutePath}", width > 0 && height > 0)
        assertEquals(
            "PNG $fileName dimensions ${width}x${height} do not match qualifier ${expectedWidthPx}x${expectedHeightPx}",
            expectedWidthPx,
            width,
        )
        assertEquals(
            "PNG $fileName dimensions ${width}x${height} do not match qualifier ${expectedWidthPx}x${expectedHeightPx}",
            expectedHeightPx,
            height,
        )
        println("STORE_SCREEN $fileName ${width}x${height} ${out.length()}B -> ${out.absolutePath}")
        return out
    }

    /**
     * Pixel-level regression for the five-track「棕噪」(brown noise) glyph.
     *
     * The frame is 2192x1320 (1096x660 dp host at xhdpi). The last channel row
     * puts the 26 dp [io.github.boulea7.focusspace.ui.ChannelGlyph] Canvas at a
     * 52 px box whose ink column is x ~86..142 and whose centre is y ~1162.
     * The ROI is deliberately tightened to that glyph column (x 76..156): the
     * localized「棕噪」label starts around x=172, so a wider ROI would measure
     * the label's 32 px glyph height even when the icon itself is the broken
     * horizontal dash. On the defective integer-division render the dark core
     * spans only 4 px (the round-capped bar); the repaired two-sine wave spans
     * roughly 24-30 px of ink, so the 14 px floor separates the two states.
     *
     * The PNG is decoded with `javax.imageio.ImageIO` (reached reflectively
     * because the Android-stub test compile classpath lacks java.desktop)
     * rather than `BitmapFactory`, which trips Robolectric's FileDescriptor
     * interceptor on JDK 21 (see [readPngDimensions]).
     */
    private fun assertBrownNoiseWaveAmplitude(png: File) {
        val span = brownWaveDarkVerticalSpan(png)
        assertTrue(
            "brown-noise glyph ROI ${BROWN_WAVE_ROI_X0}..${BROWN_WAVE_ROI_X1} x " +
                "${BROWN_WAVE_ROI_Y0}..${BROWN_WAVE_ROI_Y1} found no dark stroke pixels in ${png.name}",
            span.darkPixels > 0,
        )
        assertTrue(
            "brown-noise wave vertical span ${span.spanPx}px (dark y ${span.minY}..${span.maxY}, " +
                "${span.darkPixels} dark pixels) is below the ${BROWN_WAVE_MIN_SPAN_PX}px " +
                "amplitude floor; the integer-division dash regression may be back",
            span.spanPx >= BROWN_WAVE_MIN_SPAN_PX,
        )
        println(
            "BROWN_WAVE_REGRESSION ${png.name} span=${span.spanPx}px " +
                "y=${span.minY}..${span.maxY} dark=${span.darkPixels}",
        )
    }

    /**
     * Measures the vertical span of dark pixels in the brown-noise icon ROI.
     *
     * The PNG is decoded with `javax.imageio.ImageIO` (the task-prescribed
     * JDK decoder; `BitmapFactory.decodeFile` trips Robolectric's
     * FileDescriptor interceptor on JDK 21, see [readPngDimensions]). The
     * Android-unit-test Kotlin/Java compile classpath resolves against the
     * SDK stub `android.jar`, which omits the `java.desktop` package
     * `javax.imageio`; the forked Robolectric test JVM is the full JDK 21,
     * so the decoder is reached reflectively here and no build classpath
     * change is needed.
     */
    private fun brownWaveDarkVerticalSpan(png: File): BrownWaveSpan {
        val imageIoClass = Class.forName("javax.imageio.ImageIO")
        val readFile = imageIoClass.getMethod("read", File::class.java)
        val image = readFile.invoke(null, png)
            ?: error("ImageIO could not decode the store PNG: ${png.absolutePath}")
        val getRgb = image.javaClass.getMethod(
            "getRGB",
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
        )
        var minY = Int.MAX_VALUE
        var maxY = Int.MIN_VALUE
        var darkPixels = 0
        for (y in BROWN_WAVE_ROI_Y0 until BROWN_WAVE_ROI_Y1) {
            for (x in BROWN_WAVE_ROI_X0 until BROWN_WAVE_ROI_X1) {
                val rgb = getRgb.invoke(image, x, y) as Int
                val r = (rgb shr 16) and 0xFF
                val g = (rgb shr 8) and 0xFF
                val b = rgb and 0xFF
                // Luminance threshold tuned against the off-channel TextMuted
                // stroke (#6B6354, lum ~100) on the near-white glass card;
                // anti-aliased edge pixels stay below 200.
                val luminance = 0.299 * r + 0.587 * g + 0.114 * b
                if (luminance < BROWN_WAVE_DARK_LUM_MAX) {
                    darkPixels++
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (darkPixels == 0) return BrownWaveSpan(-1, -1, 0, 0)
        return BrownWaveSpan(minY, maxY, maxY - minY + 1, darkPixels)
    }

    private data class BrownWaveSpan(val minY: Int, val maxY: Int, val spanPx: Int, val darkPixels: Int)

    /** Parses the PNG IHDR width/height (big-endian uint32 at bytes 16..23). */
    private fun readPngDimensions(png: File): Pair<Int, Int> {
        DataInputStream(FileInputStream(png)).use { input ->
            val signature = ByteArray(8)
            input.readFully(signature)
            check(signature.contentEquals(
                byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A),
            )) {
                "not a PNG: ${png.absolutePath}"
            }
            input.readInt() // IHDR chunk length
            val type = ByteArray(4)
            input.readFully(type)
            check(type.contentEquals("IHDR".toByteArray())) { "missing IHDR: ${png.absolutePath}" }
            val width = input.readInt()
            val height = input.readInt()
            return width to height
        }
    }

    /**
     * Soft pale focus-blue -> warm milk backdrop standing in for the Spatial
     * window material / passthrough environment behind the translucent white
     * liquid-glass panel. Test-only host decoration; the rendered tree itself
     * is the real [FocusDeskContent].
     */
    @Composable
    private fun StoreBackdrop(modifier: Modifier = Modifier) {
        Box(
            modifier = modifier.background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFE4ECFF),
                        Color(0xFFF7F2E8),
                        Color(0xFFE8EDFB),
                    ),
                ),
            ),
        )
    }

    /** Host for the 1120x720dp W1 main window content. */
    @Composable
    private fun DeskCaptureHost(
        controller: FocusController,
        anchorSection: DeskScrollAnchor? = null,
        anchorTopInsetDp: Int = 16,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            StoreBackdrop(modifier = Modifier.fillMaxSize())
            FocusDeskContent(
                controller = controller,
                haptics = StoreScreenFixtures.noopHaptics(),
                onOpenStats = { },
                onToggleLocale = { },
                onOpenSettings = { },
                anchorSection = anchorSection,
                anchorTopInsetDp = anchorTopInsetDp,
            )
        }
    }

    /**
     * Host for the locked [ConfigPanel] evidence frame: the card keeps its real
     * wide left-column width (524 dp) inside a 560 dp host with 18 dp side
     * padding, and the running fixture renders every preset / round chip in its
     * disabled (locked) state with the AA-readable contrast palette.
     */
    @Composable
    private fun ConfigLockedCaptureHost(controller: FocusController) {
        val state by controller.state.collectAsState()
        val copy = FocusStringsBank.forLocale(state.settings.locale)
        Box(modifier = Modifier.fillMaxSize()) {
            StoreBackdrop(modifier = Modifier.fillMaxSize())
            ConfigPanel(
                copy = copy,
                state = state,
                controller = controller,
                haptics = StoreScreenFixtures.noopHaptics(),
                modifier = Modifier.padding(horizontal = CONFIG_LOCKED_HOST_PADDING_DP.dp, vertical = 12.dp),
            )
        }
    }

    /**
     * Host for the standalone five-channel mixer. The card keeps its exact
     * in-desk width: W1 is 1120dp wide minus the 12dp outer padding on each
     * side and the 24dp window padding on each side -> 1048dp. The qualifier
     * is 1096dp wide with a 24dp host padding, so the card is 1048dp.
     */
    @Composable
    private fun SoundscapeCaptureHost(controller: FocusController) {
        val state by controller.state.collectAsState()
        val copy = FocusStringsBank.forLocale(state.settings.locale)
        Box(modifier = Modifier.fillMaxSize()) {
            StoreBackdrop(modifier = Modifier.fillMaxSize())
            SoundscapePanel(
                copy = copy,
                state = state,
                controller = controller,
                haptics = StoreScreenFixtures.noopHaptics(),
                modifier = Modifier.padding(SOUNDSCAPE_HOST_PADDING_DP.dp),
            )
        }
    }

    /** Host for the independent 720x820dp W2 statistics window content. */
    @Composable
    private fun StatsCaptureHost(
        controller: FocusController,
        frameCalendar: Boolean = false,
        frameAchievements: Boolean = false,
        calendarTopInsetDp: Int = 12,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            StoreBackdrop(modifier = Modifier.fillMaxSize())
            StatsWindowContent(
                controller = controller,
                onClose = { },
                frameCalendar = frameCalendar,
                frameAchievements = frameAchievements,
                calendarTopInsetDp = calendarTopInsetDp,
            )
        }
    }

    private companion object {
        // Real panel sizes from AndroidManifest metadata (MainPlanarWindow
        // defaultsize 1120x720dp) and Main.kt (stats WindowContainer
        // 720x820dp), at xhdpi density 2.0 -> dp sizes render 2x px.
        const val MAIN_QUALIFIERS = "w1120dp-h720dp-xhdpi"
        const val MAIN_WIDTH_PX = 2240
        const val MAIN_HEIGHT_PX = 1440

        // W1 minimum window (Main.kt minWidth=880 / minHeight=600) at xhdpi.
        // Glass-inner content width is 880 - 2*12 outer - 2*24 window = 808 dp,
        // below WIDE_LAYOUT_MIN_CONTENT_DP=900 -> single-column fallback.
        const val NARROW_QUALIFIERS = "w880dp-h600dp-xhdpi"
        const val NARROW_WIDTH_PX = 1760
        const val NARROW_HEIGHT_PX = 1200

        // Locked ConfigPanel evidence host: 560 dp wide with 18 dp side padding
        // -> the card is 524 dp, exactly the wide W1 left column width
        // (1048 dp content split 1.05:1 minus the 24 dp column gap).
        const val CONFIG_LOCKED_QUALIFIERS = "w560dp-h460dp-xhdpi"
        const val CONFIG_LOCKED_WIDTH_PX = 1120
        const val CONFIG_LOCKED_HEIGHT_PX = 920
        const val CONFIG_LOCKED_HOST_PADDING_DP = 18

        const val STATS_QUALIFIERS = "w720dp-h820dp-xhdpi"
        const val STATS_WIDTH_PX = 1440
        const val STATS_HEIGHT_PX = 1640

        // After the achievement wall was inserted below the calendar, the week
        // anchor uses a tight 0 dp inset so the fold clears the first badge
        // row's status line (cuts in the inter-row gap).
        const val WEEK_CALENDAR_ANCHOR_INSET_DP = 0

        // Soundscape card real width 1048dp + 2*24dp host padding = 1096dp;
        // the card wraps its title/hint/five 72dp rows to ~612dp tall, so a
        // 660dp host keeps the 24dp padding on every side.
        const val SOUNDSCAPE_HOST_PADDING_DP = 24
        const val SOUNDSCAPE_QUALIFIERS = "w1096dp-h660dp-xhdpi"
        const val SOUNDSCAPE_WIDTH_PX = 2192
        const val SOUNDSCAPE_HEIGHT_PX = 1320

        // Brown-noise glyph pixel regression ROI (see assertBrownNoiseWaveAmplitude).
        // Icon-only column around the last row's 52 px ChannelGlyph box; the
        // y band covers the repaired wave excursion around the ~y1162 centre.
        const val BROWN_WAVE_ROI_X0 = 76
        const val BROWN_WAVE_ROI_X1 = 156
        const val BROWN_WAVE_ROI_Y0 = 1112
        const val BROWN_WAVE_ROI_Y1 = 1212
        const val BROWN_WAVE_DARK_LUM_MAX = 200.0
        const val BROWN_WAVE_MIN_SPAN_PX = 14

        // Anchor insets (dp below the scroll viewport top) tuned against the
        // rendered PNGs: the running timer card is ~326dp tall and the fish
        // hero shows count + 340dp fish + hint, so a 12/8dp inset keeps the
        // full card rim and the bottom hint in the 480dp viewport; the break
        // card is nearly viewport-tall but the W1 bottom fade is now a 40dp
        // three-stop band, so the break anchor uses a 12dp inset that lands the
        // fade over blank surface instead of the residual phase/round glyph
        // (glass P1-2); the controls frame aligns the timbre row at 12dp.
        const val TIMER_ANCHOR_INSET_DP = 12
        const val FISH_HERO_ANCHOR_INSET_DP = 8
        const val BREAK_ANCHOR_INSET_DP = 12
        const val CONTROLS_ANCHOR_INSET_DP = 12

        // Standalone fish-strike close-up host: horizontal padding around the
        // full WoodfishPad card at its 340 dp canonical base (the card is
        // centred vertically in the 720 dp main capture).
        const val FISH_STRIKE_HOST_PADDING_DP = 40
    }
}
