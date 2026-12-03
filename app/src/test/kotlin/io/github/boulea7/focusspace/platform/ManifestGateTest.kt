package io.github.boulea7.focusspace.platform

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Locks the zero-permission / offline manifest baseline (SPEC §7 / §11.3):
 * no `uses-permission` at all (in particular no INTERNET), the PICO
 * experimental-api meta, Android 13+ back callback, singleTask + full
 * configChanges Activity and the MainPlanarWindow metadata. This is a JVM
 * source-level gate; the instrumented Manifest test in the SPEC additionally
 * checks the merged manifest on device.
 */
class ManifestGateTest {

    private val manifest: String by lazy {
        val candidates = listOf(
            File("src/main/AndroidManifest.xml"),
            File("../app/src/main/AndroidManifest.xml"),
            File(System.getProperty("user.dir"), "src/main/AndroidManifest.xml"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Cannot locate AndroidManifest.xml from user.dir=${System.getProperty("user.dir")}")
        file.readText(Charsets.UTF_8)
    }

    @Test
    fun declaresNoPermissionsAndNoInternet() {
        assertFalse("Manifest must not declare any <uses-permission>", manifest.contains("uses-permission"))
        assertFalse("INTERNET permission is forbidden by the offline scope", manifest.contains("android.permission.INTERNET"))
    }

    @Test
    fun keepsHeadTrackingFeatureOptional() {
        assertTrue(manifest.contains("android.hardware.vr.headtracking"))
        assertTrue(manifest.contains("android:required=\"false\""))
    }

    @Test
    fun enablesBackInvokedCallbackAndSingleTaskConfigChanges() {
        assertTrue(manifest.contains("android:enableOnBackInvokedCallback=\"true\""))
        assertTrue(manifest.contains("android:launchMode=\"singleTask\""))
        assertTrue(manifest.contains("android:configChanges="))
        assertTrue(manifest.contains("keyboardHidden"))
    }

    @Test
    fun declaresPicoExperimentalMetaAndMainPlanarWindow() {
        assertTrue(manifest.contains("pico.spatial.use_experimental_api"))
        assertTrue(manifest.contains("android:value=\"1\""))
        assertTrue(manifest.contains("MainPlanarWindow"))
        assertTrue(manifest.contains("pico.spatial.windowcontainer.style"))
        // Form.Planar = 1.
        assertTrue(manifest.contains("android:value=\"1\""))
    }

    @Test
    fun wiresFocusApplicationAndLauncher() {
        assertTrue(manifest.contains("android:name=\".platform.FocusApplication\""))
        assertTrue(manifest.contains(".platform.LaunchActivity"))
        assertTrue(manifest.contains("android.intent.action.MAIN"))
        assertTrue(manifest.contains("android.intent.category.LAUNCHER"))
        assertTrue(manifest.contains("android:allowBackup=\"false\""))
    }
}
