package io.github.boulea7.focusspace.screenshot

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.boulea7.focusspace.state.FocusController
import io.github.boulea7.focusspace.ui.SettingsSubwindowContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.time.LocalDate
import java.time.ZoneId

/**
 * Store evidence frame for the Settings「载入演示数据」confirmation card
 * (candidate #1). The real [SettingsSubwindowContent] is rendered at a
 * 400x520 dp host (xhdpi -> 800x1040 px) with the demo-seed confirm open;
 * the card shows the accent-pressed title, the replacement warning body and
 * the Cancel / Load demo data buttons without clipping. The controller only
 * needs the fixed clock + the open confirm flag; no seed data is rendered by
 * this card itself. Run via `:app:recordStoreScreens` into
 * store/screens/real-settings-demo-seed-zh.png.
 */
@RunWith(RobolectricTestRunner::class)
class SettingsDemoSeedScreenshotTest {

    @Test
    @Config(qualifiers = SETTINGS_DEMO_QUALIFIERS, application = Application::class)
    fun settingsDemoSeedConfirmChinese() {
        val clock = StoreScreenFixtures.MutableClock(
            LocalDate.of(2026, 12, 28).atTime(20, 0)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        )
        val controller = FocusController.createForScreenshot(RuntimeEnvironment.getApplication(), clock)
        controller.requestDemoSeed()
        assertTrue(controller.state.value.demoSeedConfirmOpen)

        val dir = File(System.getProperty("store.screens.dir") ?: "build/store-screens")
        dir.mkdirs()
        val out = File(dir, "real-settings-demo-seed-zh.png")

        captureRoboImage(out.absolutePath) {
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
                    )
                    .padding(20.dp),
            ) {
                SettingsSubwindowContent(
                    controller = controller,
                    haptics = StoreScreenFixtures.noopHaptics(),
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
            "PNG real-settings-demo-seed-zh.png dimensions ${width}x${height} do not match " +
                "qualifier ${SETTINGS_DEMO_WIDTH_PX}x${SETTINGS_DEMO_HEIGHT_PX}",
            SETTINGS_DEMO_WIDTH_PX,
            width,
        )
        assertEquals(
            "PNG real-settings-demo-seed-zh.png dimensions ${width}x${height} do not match " +
                "qualifier ${SETTINGS_DEMO_WIDTH_PX}x${SETTINGS_DEMO_HEIGHT_PX}",
            SETTINGS_DEMO_HEIGHT_PX,
            height,
        )
        println("STORE_SCREEN real-settings-demo-seed-zh.png ${width}x${height} ${out.length()}B -> ${out.absolutePath}")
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
        // 400x520 dp at xhdpi density 2.0 -> 800x1040 px. The 20 dp host
        // padding leaves the real 360 dp SettingsSubwindowWidth panel exact.
        const val SETTINGS_DEMO_QUALIFIERS = "w400dp-h520dp-xhdpi"
        const val SETTINGS_DEMO_WIDTH_PX = 800
        const val SETTINGS_DEMO_HEIGHT_PX = 1040
    }
}
