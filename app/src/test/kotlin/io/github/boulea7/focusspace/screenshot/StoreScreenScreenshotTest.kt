package io.github.boulea7.focusspace.screenshot

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.boulea7.focusspace.core.AppLanguage
import io.github.boulea7.focusspace.i18n.FocusStringsBank
import io.github.boulea7.focusspace.state.FocusController
import io.github.boulea7.focusspace.ui.FocusDeskContent
import io.github.boulea7.focusspace.ui.SoundscapePanel
import io.github.boulea7.focusspace.ui.StatsWindowContent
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
 *   real-desk-running-zh.png     W1 MainPlanarWindow 1120x720dp, Chinese
 *                                default: 25/5 focus block RUNNING (~20:48 left,
 *                                blue ring arc) with five fresh woodfish taps
 *                                (combo x5, 今日 36 击); scroll framed on the
 *                                timer card with the fish count row in view
 *   real-desk-running-en.png     Same W1 state in the complete English locale
 *   real-desk-fish-strike-zh.png Extra evidence frame: the W1 scroll framed on
 *                                the original woodfish pad with the gold strike
 *                                halo / particles / +1 and combo x5
 *   real-break-breath-zh.png     Break phase: BOX breathing guide mid-inhale
 *                                (吸气 2, inner breath ring) with the guide
 *                                switch and mode segmented control
 *   real-soundscape-mix-zh.png   The real five-channel SoundscapePanel at its
 *                                exact in-desk card width (1048dp) with the
 *                                rain + birds mix narrative
 *   real-stats-week-zh.png       W2 independent 720x820dp statistics window
 *                                with a 28-day sample library: 128 min / 6
 *                                tomatoes / 28-day streak / 36 fish taps, the
 *                                near-7-day chart and the December calendar
 *
 * The Spatial SDK hosts / locals (`DefaultWindowContainer` /
 * `WindowContainer`, native `Subwindow`, `Augment`,
 * `LocalSpatialNavigator`, haptic CompositionLocals) are intentionally not
 * rendered: the tests target the extracted internal content composables
 * ([FocusDeskContent], [SoundscapePanel], [StatsWindowContent]) which are the
 * exact trees inside the Spatial panels, and the production call sites in
 * `Main.kt` / `FocusDesk.kt` behave unchanged. State comes from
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
        ) { DeskCaptureHost(controller, initialScrollYPx = DESK_TIMER_SCROLL_PX) }
    }

    @Test
    @Config(qualifiers = MAIN_QUALIFIERS, application = Application::class)
    fun realDeskRunningEnglish() {
        val controller = StoreScreenFixtures.runningDeskController(AppLanguage.EN_US)
        captureStorePng(
            fileName = "real-desk-running-en.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) { DeskCaptureHost(controller, initialScrollYPx = DESK_TIMER_SCROLL_PX) }
    }

    @Test
    @Config(qualifiers = MAIN_QUALIFIERS, application = Application::class)
    fun realDeskFishStrikeChinese() {
        val controller = StoreScreenFixtures.runningDeskController(AppLanguage.ZH_CN)
        captureStorePng(
            fileName = "real-desk-fish-strike-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) { DeskCaptureHost(controller, initialScrollYPx = DESK_FISH_SCROLL_PX) }
    }

    @Test
    @Config(qualifiers = MAIN_QUALIFIERS, application = Application::class)
    fun realBreakBreathChinese() {
        val controller = StoreScreenFixtures.breakBreathController()
        captureStorePng(
            fileName = "real-break-breath-zh.png",
            expectedWidthPx = MAIN_WIDTH_PX,
            expectedHeightPx = MAIN_HEIGHT_PX,
        ) { DeskCaptureHost(controller, initialScrollYPx = BREATH_TIMER_SCROLL_PX) }
    }

    @Test
    @Config(qualifiers = SOUNDSCAPE_QUALIFIERS, application = Application::class)
    fun realSoundscapeMixerChinese() {
        val controller = StoreScreenFixtures.soundscapeController()
        captureStorePng(
            fileName = "real-soundscape-mix-zh.png",
            expectedWidthPx = SOUNDSCAPE_WIDTH_PX,
            expectedHeightPx = SOUNDSCAPE_HEIGHT_PX,
        ) { SoundscapeCaptureHost(controller) }
    }

    @Test
    @Config(qualifiers = STATS_QUALIFIERS, application = Application::class)
    fun realStatsWeekChinese() {
        val controller = StoreScreenFixtures.statsController()
        captureStorePng(
            fileName = "real-stats-week-zh.png",
            expectedWidthPx = STATS_WIDTH_PX,
            expectedHeightPx = STATS_HEIGHT_PX,
        ) { StatsCaptureHost(controller) }
    }

    private fun captureStorePng(
        fileName: String,
        expectedWidthPx: Int,
        expectedHeightPx: Int,
        content: @Composable () -> Unit,
    ) {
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
    }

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
    private fun DeskCaptureHost(controller: FocusController, initialScrollYPx: Int) {
        Box(modifier = Modifier.fillMaxSize()) {
            StoreBackdrop(modifier = Modifier.fillMaxSize())
            FocusDeskContent(
                controller = controller,
                haptics = StoreScreenFixtures.noopHaptics(),
                onOpenStats = { },
                onToggleLocale = { },
                onOpenSettings = { },
                initialScrollYPx = initialScrollYPx,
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
    private fun StatsCaptureHost(controller: FocusController) {
        Box(modifier = Modifier.fillMaxSize()) {
            StoreBackdrop(modifier = Modifier.fillMaxSize())
            StatsWindowContent(
                controller = controller,
                onClose = { },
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

        const val STATS_QUALIFIERS = "w720dp-h820dp-xhdpi"
        const val STATS_WIDTH_PX = 1440
        const val STATS_HEIGHT_PX = 1640

        // Soundscape card real width 1048dp + 2*24dp host padding = 1096dp;
        // the card wraps its title/hint/five 72dp rows to ~612dp tall, so a
        // 660dp host keeps the 24dp padding on every side.
        const val SOUNDSCAPE_HOST_PADDING_DP = 24
        const val SOUNDSCAPE_QUALIFIERS = "w1096dp-h660dp-xhdpi"
        const val SOUNDSCAPE_WIDTH_PX = 2192
        const val SOUNDSCAPE_HEIGHT_PX = 1320

        // Scroll offsets in px at xhdpi (density 2.0). Tuned against the
        // rendered PNGs: the ConfigPanel card is ~382dp tall, so ~406dp
        // (812px) aligns the TimerSection card with the scroll viewport top;
        // the WoodfishPad card starts ~756dp into the column (~1512px).
        const val DESK_TIMER_SCROLL_PX = 812
        const val BREATH_TIMER_SCROLL_PX = 812
        const val DESK_FISH_SCROLL_PX = 1512
    }
}
