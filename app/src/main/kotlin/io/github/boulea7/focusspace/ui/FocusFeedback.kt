package io.github.boulea7.focusspace.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.boulea7.focusspace.spatial.SpatialHapticFeedback
import io.github.boulea7.focusspace.spatial.rememberSpatialHapticFeedback

/**
 * Thin policy wrapper around the vendored PICO haptic helper. Every call is
 * gated by the user's `hapticsEnabled` setting and is only invoked on deliberate
 * commits / woodfish taps / stage transitions — never on gaze hover (the
 * process-wide [io.github.boulea7.focusspace.spatial.ZeroHoverBuzzHapticConfiguration]
 * already zeroes the system hover buzz).
 */
class FocusHaptics(private val delegate: SpatialHapticFeedback) {
    /** Woodfish tap: ~45 level / 180 Hz / 18 ms short pulse. */
    fun fishTap(enabled: Boolean) {
        if (enabled) delegate.commitPinch()
    }

    /** Generic deliberate commit (start / pause / resume / confirm). */
    fun commit(enabled: Boolean) {
        if (enabled) delegate.commitPinch()
    }

    /** Segmented / switch / button selection: ~32 / 220 Hz / 14 ms. */
    fun select(enabled: Boolean) {
        if (enabled) delegate.confirmSelection()
    }

    /** Destructive confirmation (clear stats / end-and-record). */
    fun destructive(enabled: Boolean) {
        if (enabled) delegate.destructiveConfirm()
    }

    /** Successful stage completion (focus finished). */
    fun success(enabled: Boolean) {
        if (enabled) delegate.pulse(level = 60, frequencyHz = 260, durationMs = 30)
    }
}

@Composable
fun rememberFocusHaptics(): FocusHaptics {
    val platform = rememberSpatialHapticFeedback()
    return remember(platform) { FocusHaptics(platform) }
}
