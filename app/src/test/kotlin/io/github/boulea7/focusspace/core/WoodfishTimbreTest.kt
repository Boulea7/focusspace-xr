package io.github.boulea7.focusspace.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Locks the keyboard `T` timbre cycle (ITEM 1 / SPEC §5.5.4): the cycle
 * follows the segmented control's [WoodfishTimbre.entries] order
 * CLEAR -> DEEP -> BELL -> CLEAR and wraps at the end.
 */
class WoodfishTimbreTest {

    @Test
    fun entriesOrderIsClearDeepBell() {
        assertEquals(
            listOf(WoodfishTimbre.CLEAR, WoodfishTimbre.DEEP, WoodfishTimbre.BELL),
            WoodfishTimbre.entries.toList(),
        )
    }

    @Test
    fun nextTimbreCyclesInEntriesOrderAndWraps() {
        assertEquals(WoodfishTimbre.DEEP, nextTimbre(WoodfishTimbre.CLEAR))
        assertEquals(WoodfishTimbre.BELL, nextTimbre(WoodfishTimbre.DEEP))
        assertEquals(WoodfishTimbre.CLEAR, nextTimbre(WoodfishTimbre.BELL))
    }
}
