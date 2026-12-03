package io.github.boulea7.focusspace

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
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
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.resize.ContainerResizeType
import androidx.compose.ui.unit.Dp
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
        // SPEC §5.7/§6: W1 desk must not shrink below 880x600 dp (ring, fish
        // and five-track rows need the room). WindowContainerScope member
        // extension, same proven usage as lamp-letters-xr on BOM 6.3.4.
        val deskConstraints = Modifier.windowConstraints(
            minWidth = 880.dp,
            minHeight = 600.dp,
            minDepth = 0.dp,
            maxWidth = Dp.Infinity,
            maxHeight = Dp.Infinity,
            maxDepth = Dp.Infinity,
        )
        PicoTheme {
            CompositionLocalProvider(
                LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
            ) {
                FocusScaledContent(FocusController.shared) {
                    FocusDesk(FocusController.shared, rootModifier = deskConstraints)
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
        val statsNavigator = LocalSpatialNavigator.current
        // SPEC §5.7/§6: W2 stats keeps 640x720 dp minimum so the four tiles,
        // 7-day chart and month calendar never collapse.
        val statsConstraints = Modifier.windowConstraints(
            minWidth = 640.dp,
            minHeight = 720.dp,
            minDepth = 0.dp,
            maxWidth = Dp.Infinity,
            maxHeight = Dp.Infinity,
            maxDepth = Dp.Infinity,
        )
        PicoTheme {
            CompositionLocalProvider(
                LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
            ) {
                FocusScaledContent(FocusController.shared) {
                    StatsWindowContent(
                        controller = FocusController.shared,
                        rootModifier = statsConstraints,
                        // Same close route the StatsWindow close button used
                        // before the content was extracted for JVM screenshots.
                        onClose = {
                            runCatching {
                                statsNavigator.closeWindowContainer(
                                    FocusController.FOCUS_STATS_WINDOW_ID,
                                    FocusController.FOCUS_STATS_WINDOW_ID,
                                )
                            }
                            FocusController.shared.onStatsClosed()
                        },
                    )
                }
            }
        }
    }
}
