package io.github.boulea7.focusspace.ui

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Locks the SPEC §5.5.2 burst-origin selection extracted from
 * [WoodfishPad.drawFishEffects]: the warm-gold halo and particles spread from
 * the real strike landing when a Compose pointer offset exists, and fall back
 * to the Canvas centre for keyboard K / spatial pinch paths that produce no
 * pointer landing.
 */
class WoodfishBurstOriginTest {

    private val canvasCenter = Offset(500f, 400f)

    @Test
    fun nullOriginFallsBackToCanvasCenter() {
        assertEquals(canvasCenter, burstCenter(null, canvasCenter))
    }

    @Test
    fun nonNullOriginIsReturnedAsIs() {
        val strike = Offset(137.5f, 260.25f)
        val resolved = burstCenter(strike, canvasCenter)
        // The exact strike landing wins; no centre substitution.
        assertEquals(strike, resolved)
        assertEquals(137.5f, resolved.x, 0f)
        assertEquals(260.25f, resolved.y, 0f)
    }

    @Test
    fun centreOriginIsNotTreatedAsMissing() {
        // An explicit landing exactly at the centre is still the origin.
        assertEquals(canvasCenter, burstCenter(canvasCenter, Offset(1f, 1f)))
    }
}
