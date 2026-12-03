package io.github.boulea7.focusspace.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import io.github.boulea7.focusspace.state.FocusController

/**
 * Applies the user's text-scale档位 (standard 1.0 / large 1.15) as the Compose
 * font scale for every window. The controller state is collected here so a
 * settings change recomposes W1, W2 and the Subwindow without rebuilding the
 * Activity (SPEC §9).
 */
@Composable
fun FocusScaledContent(controller: FocusController, content: @Composable () -> Unit) {
    val state by controller.state.collectAsState()
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, state.settings.textScale) {
        Density(density = baseDensity.density, fontScale = state.settings.textScale.toFloat())
    }
    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        content()
    }
}
