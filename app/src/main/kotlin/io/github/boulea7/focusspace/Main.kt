package io.github.boulea7.focusspace

import androidx.compose.runtime.CompositionLocalProvider
import io.github.boulea7.focusspace.state.FocusController
import io.github.boulea7.focusspace.spatial.ZeroHoverBuzzHapticConfiguration
import io.github.boulea7.focusspace.ui.FocusDesk
import io.github.boulea7.focusspace.ui.FocusScaledContent
import io.github.boulea7.focusspace.ui.StatsWindowContent
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.foundation.dsl.WorldScale
import com.pico.spatial.ui.platform.LocalControllerHapticConfiguration
import com.pico.spatial.ui.platform.resize.ContainerResizeType
import androidx.compose.ui.unit.dp

/**
 * FocusSpace Spatial window graph (SPEC §6), built by
 * [io.github.boulea7.focusspace.platform.FocusApplication] via `launch(::mainApp)`:
 *
 * 1. [DefaultWindowContainer] — W1 main console (Manifest `MainPlanarWindow`,
 *    Planar, material background, 1120×720 dp default);
 * 2. [WindowContainer] id [FocusController.FOCUS_STATS_WINDOW_ID] — W2
 *    independent 720×820 dp statistics window, opened on demand from W1 through
 *    `LocalSpatialNavigator` as a stable singleton; both surfaces collect the
 *    same process-wide [FocusController] StateFlow.
 *
 * The settings surface is an in-window PICO `Subwindow` (see [FocusDesk]) and
 * the status pill is the native `Augment`; all four surfaces share one state
 * controller and one zero-hover-buzz haptic configuration.
 */
fun mainApp(scope: SpatialAppScope) = with(scope) {
    DefaultWindowContainer {
        PicoTheme {
            CompositionLocalProvider(
                LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
            ) {
                FocusScaledContent(FocusController.shared) {
                    FocusDesk(FocusController.shared)
                }
            }
        }
    }

    WindowContainer(
        id = FocusController.FOCUS_STATS_WINDOW_ID,
        resizeType = ContainerResizeType.Automatic,
        defaultSize = WindowContainerSize(width = 720.dp, height = 820.dp, depth = 0.dp),
        form = Form.Planar,
        worldScale = WorldScale.Dynamic,
        enableMaterialBackground = true,
    ) {
        PicoTheme {
            CompositionLocalProvider(
                LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
            ) {
                FocusScaledContent(FocusController.shared) {
                    StatsWindowContent(FocusController.shared)
                }
            }
        }
    }
}
