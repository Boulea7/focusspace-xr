package io.github.boulea7.focusspace.ui

import android.view.KeyEvent as AndroidKeyEvent

/**
 * Intents produced by the W1 desk root keyboard map. The root [FocusDesk]
 * onKeyEvent filters ACTION_DOWN / auto-repeat first and then maps the raw
 * key code through [routeDeskKey]; the composable owns the actual controller
 * calls and haptics.
 */
internal enum class DeskKeyIntent {
    /** Space / Enter: start, pause or resume via the primary action. */
    TOGGLE_PRIMARY,
    /** S: open the independent W2 statistics window. */
    OPEN_STATS,
    /** G: open the Settings Subwindow. */
    OPEN_SETTINGS,
    /** Esc: always route through the controller back priority chain. */
    BACK,
    /** K: one woodfish strike. */
    FISH_TAP,
    /** Left bracket: shrink the woodfish by one 0.05 step. */
    SCALE_DOWN,
    /** Right bracket: enlarge the woodfish by one 0.05 step. */
    SCALE_UP,
    /** T: cycle the three woodfish timbres. */
    CYCLE_TIMBRE,
    /** Key is unknown, or a shortcut is dormant while a modal layer owns the chain. */
    NONE,
}

/**
 * Pure key router for the W1 desk root (interaction 问题 8; SPEC §5.9 key-chain
 * ownership).
 *
 * @param keyCode `KeyEvent.keyCode` of an ACTION_DOWN, non-repeat event.
 * @param modalOpen true when any modal layer is up: the end-confirm card, the
 *  completion panel, the Settings Subwindow, the clear-stats confirm card or
 *  the demo-data seed confirm card. While true every gameplay shortcut
 *  (K / brackets / S / G / Space / Enter / T) sleeps and only Esc stays live,
 *  so the topmost card / Subwindow owns the key chain.
 */
internal fun routeDeskKey(keyCode: Int, modalOpen: Boolean): DeskKeyIntent {
    // Esc always goes through the controller priority back chain, even over a
    // modal (the controller decides which layer to close first).
    if (keyCode == AndroidKeyEvent.KEYCODE_ESCAPE) return DeskKeyIntent.BACK
    if (modalOpen) return DeskKeyIntent.NONE
    return when (keyCode) {
        AndroidKeyEvent.KEYCODE_K -> DeskKeyIntent.FISH_TAP
        AndroidKeyEvent.KEYCODE_LEFT_BRACKET -> DeskKeyIntent.SCALE_DOWN
        AndroidKeyEvent.KEYCODE_RIGHT_BRACKET -> DeskKeyIntent.SCALE_UP
        AndroidKeyEvent.KEYCODE_S -> DeskKeyIntent.OPEN_STATS
        AndroidKeyEvent.KEYCODE_G -> DeskKeyIntent.OPEN_SETTINGS
        AndroidKeyEvent.KEYCODE_SPACE,
        AndroidKeyEvent.KEYCODE_ENTER,
        -> DeskKeyIntent.TOGGLE_PRIMARY
        AndroidKeyEvent.KEYCODE_T -> DeskKeyIntent.CYCLE_TIMBRE
        else -> DeskKeyIntent.NONE
    }
}
