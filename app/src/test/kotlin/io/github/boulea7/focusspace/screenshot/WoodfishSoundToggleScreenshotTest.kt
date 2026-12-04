package io.github.boulea7.focusspace.screenshot

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.boulea7.focusspace.core.AppLanguage
import io.github.boulea7.focusspace.i18n.FocusStringsBank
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
 * Evidence frame for the independent woodfish sound switch (candidate 3):
 * the real [WoodfishPad] card at its standalone 640x780 dp host size shows
 * the「木鱼音效」row (label + PICO Switch in the ON state) directly below the
 * gaze/tap hint and above the three timbre segmented control. The fixture is
 * the same running 25/5 controller with five live taps (今日 36 击 / 连击 x5)
 * used by the W1 desk frames. Run via `:app:recordStoreScreens`; the PNG is
 * written straight into store/screens/real-desk-fish-sound-zh.png.
 */
@RunWith(RobolectricTestRunner::class)
class WoodfishSoundToggleScreenshotTest {

    @Test
    @Config(qualifiers = SOUND_TOGGLE_QUALIFIERS, application = Application::class)
    fun woodfishSoundToggleChinese() {
        val controller = StoreScreenFixtures.runningDeskController(AppLanguage.ZH_CN)
        val dir = File(System.getProperty("store.screens.dir") ?: "build/store-screens")
        dir.mkdirs()
        val out = File(dir, "real-desk-fish-sound-zh.png")

        captureRoboImage(out.absolutePath) {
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
            ) {
                WoodfishPad(
                    copy = FocusStringsBank.forLocale(state.settings.locale),
                    state = state,
                    controller = controller,
                    haptics = StoreScreenFixtures.noopHaptics(),
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        assertTrue("screenshot was not written: ${out.absolutePath}", out.exists())
        assertTrue(
            "screenshot too small: ${out.absolutePath} (${out.length()} bytes)",
            out.length() > 30_000,
        )
        val (width, height) = readPngDimensions(out)
        assertTrue("screenshot has no decodable dimensions: ${out.absolutePath}", width > 0 && height > 0)
        assertEquals(
            "PNG real-desk-fish-sound-zh.png dimensions ${width}x${height} do not match " +
                "qualifier ${SOUND_TOGGLE_WIDTH_PX}x${SOUND_TOGGLE_HEIGHT_PX}",
            SOUND_TOGGLE_WIDTH_PX,
            width,
        )
        assertEquals(
            "PNG real-desk-fish-sound-zh.png dimensions ${width}x${height} do not match " +
                "qualifier ${SOUND_TOGGLE_WIDTH_PX}x${SOUND_TOGGLE_HEIGHT_PX}",
            SOUND_TOGGLE_HEIGHT_PX,
            height,
        )
        println("STORE_SCREEN real-desk-fish-sound-zh.png ${width}x${height} ${out.length()}B -> ${out.absolutePath}")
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

    private companion object {
        // 640x780 dp at xhdpi density 2.0 -> 1280x1560 px. The card gets 16 dp
        // host padding and wraps the full WoodfishPad (count row, 340 dp fish,
        // hint, sound switch, timbres, scale row).
        const val SOUND_TOGGLE_QUALIFIERS = "w640dp-h780dp-xhdpi"
        const val SOUND_TOGGLE_WIDTH_PX = 1280
        const val SOUND_TOGGLE_HEIGHT_PX = 1560
    }
}
