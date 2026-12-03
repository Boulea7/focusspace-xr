package io.github.boulea7.focusspace.platform

import android.os.Build
import android.os.Bundle
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import io.github.boulea7.focusspace.state.FocusController
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity

/**
 * Spatial entry Activity wired with the Android 13+ / Android 16
 * [OnBackInvokedCallback] (and the legacy `onBackPressed` path on API 32).
 * System back, PICO controller Y/B and the physical Esc key all route through
 * [FocusController.handleBack] with the SPEC §5.9 priority:
 * W2 stats window -> clear-stats confirm -> settings Subwindow -> end confirm
 * card -> completion panel -> running-focus end confirmation -> root (finish).
 *
 * The Activity declares `configChanges` for every configuration change and
 * `launchMode="singleTask"`, so language / density / window changes never
 * recreate it or the shared controller.
 */
class LaunchActivity : SpatialLaunchActivity() {

    private var backCallback: OnBackInvokedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = OnBackInvokedCallback {
                val handled = FocusController.shared.handleBack()
                if (!handled) {
                    finish()
                }
            }
            backCallback = callback
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback,
            )
        }
    }

    @Deprecated("Deprecated in Java; used only on API 32 where OnBackInvokedCallback is unavailable")
    override fun onBackPressed() {
        if (!FocusController.shared.handleBack()) {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = backCallback
            if (callback != null) {
                try {
                    onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
                } catch (_: Throwable) {
                    // Dispatcher may already be detached.
                }
                backCallback = null
            }
        }
        try {
            FocusController.shared.flushToDisk()
        } catch (_: Throwable) {
            // Exit path must not throw.
        }
        super.onDestroy()
    }
}
