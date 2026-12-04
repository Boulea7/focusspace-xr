package io.github.boulea7.focusspace.ui

import android.view.KeyEvent as AndroidKeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pure routing contract for the W1 desk root keyboard map (interaction 问题 8;
 * SPEC §5.9). The root handler filters ACTION_DOWN / repeatCount and delegates
 * the key-code + modal state decision here; these tests lock the mapping and
 * the modal guard so a modal card (end confirm / completion / Settings /
 * clear-stats / demo-seed) cannot let K count taps or brackets rescale fish.
 */
class DeskKeyRoutingTest {

    @Test
    fun escapeAlwaysRoutesBackEvenWhenModalOpen() {
        assertEquals(DeskKeyIntent.BACK, routeDeskKey(AndroidKeyEvent.KEYCODE_ESCAPE, modalOpen = true))
        assertEquals(DeskKeyIntent.BACK, routeDeskKey(AndroidKeyEvent.KEYCODE_ESCAPE, modalOpen = false))
    }

    @Test
    fun allGameplayShortcutsSleepWhileModalOpen() {
        val modalKeys = mapOf(
            AndroidKeyEvent.KEYCODE_K to "K",
            AndroidKeyEvent.KEYCODE_LEFT_BRACKET to "[",
            AndroidKeyEvent.KEYCODE_RIGHT_BRACKET to "]",
            AndroidKeyEvent.KEYCODE_S to "S",
            AndroidKeyEvent.KEYCODE_G to "G",
            AndroidKeyEvent.KEYCODE_SPACE to "Space",
            AndroidKeyEvent.KEYCODE_ENTER to "Enter",
            AndroidKeyEvent.KEYCODE_T to "T",
        )
        modalKeys.forEach { (keyCode, name) ->
            assertEquals(
                "key $name must be NONE while a modal is open",
                DeskKeyIntent.NONE,
                routeDeskKey(keyCode, modalOpen = true),
            )
        }
    }

    @Test
    fun keysMapToIntentsWhenNoModalIsOpen() {
        assertEquals(DeskKeyIntent.FISH_TAP, routeDeskKey(AndroidKeyEvent.KEYCODE_K, modalOpen = false))
        assertEquals(
            DeskKeyIntent.SCALE_DOWN,
            routeDeskKey(AndroidKeyEvent.KEYCODE_LEFT_BRACKET, modalOpen = false),
        )
        assertEquals(
            DeskKeyIntent.SCALE_UP,
            routeDeskKey(AndroidKeyEvent.KEYCODE_RIGHT_BRACKET, modalOpen = false),
        )
        assertEquals(DeskKeyIntent.OPEN_STATS, routeDeskKey(AndroidKeyEvent.KEYCODE_S, modalOpen = false))
        assertEquals(DeskKeyIntent.OPEN_SETTINGS, routeDeskKey(AndroidKeyEvent.KEYCODE_G, modalOpen = false))
        assertEquals(
            DeskKeyIntent.TOGGLE_PRIMARY,
            routeDeskKey(AndroidKeyEvent.KEYCODE_SPACE, modalOpen = false),
        )
        assertEquals(
            DeskKeyIntent.TOGGLE_PRIMARY,
            routeDeskKey(AndroidKeyEvent.KEYCODE_ENTER, modalOpen = false),
        )
        assertEquals(DeskKeyIntent.CYCLE_TIMBRE, routeDeskKey(AndroidKeyEvent.KEYCODE_T, modalOpen = false))
    }

    @Test
    fun unknownKeyMapsToNoneInBothModalStates() {
        // KEYCODE_A is not part of the desk map; an out-of-range code too.
        assertEquals(DeskKeyIntent.NONE, routeDeskKey(AndroidKeyEvent.KEYCODE_A, modalOpen = false))
        assertEquals(DeskKeyIntent.NONE, routeDeskKey(AndroidKeyEvent.KEYCODE_A, modalOpen = true))
        assertEquals(DeskKeyIntent.NONE, routeDeskKey(9999, modalOpen = false))
        assertEquals(DeskKeyIntent.NONE, routeDeskKey(9999, modalOpen = true))
    }

    @Test
    fun androidKeyCodesMatchTheDocumentedDesktopMap() {
        // Locks the numeric contract behind the aliases so a platform constant
        // change / stub mismatch cannot silently remap the desk shortcuts.
        // Android KeyEvent codes are their own layout (not ASCII): K=39, T=48.
        assertEquals(39, AndroidKeyEvent.KEYCODE_K)
        assertEquals(71, AndroidKeyEvent.KEYCODE_LEFT_BRACKET)
        assertEquals(72, AndroidKeyEvent.KEYCODE_RIGHT_BRACKET)
        assertEquals(47, AndroidKeyEvent.KEYCODE_S)
        assertEquals(35, AndroidKeyEvent.KEYCODE_G)
        assertEquals(62, AndroidKeyEvent.KEYCODE_SPACE)
        assertEquals(66, AndroidKeyEvent.KEYCODE_ENTER)
        assertEquals(48, AndroidKeyEvent.KEYCODE_T)
        assertEquals(111, AndroidKeyEvent.KEYCODE_ESCAPE)
    }
}
