package io.github.boulea7.focusspace.audio

import android.app.Application
import io.github.boulea7.focusspace.core.FocusSettings
import io.github.boulea7.focusspace.core.SoundChannel
import io.github.boulea7.focusspace.core.WoodfishTimbre
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 30-minute soak audit regression for the Android audio resource path.
 *
 * The Robolectric sandbox does not provide a real MediaPlayer/asset-fd
 * pipeline (obtainPlayer deliberately swallows creation failures so audio can
 * never break the timer), so this test locks the lifecycle contract that the
 * on-device soak additionally verifies by ear: driving all five channels
 * through sync/volume/pause/reconcile, releasing every player and fade, and
 * calling release() again (process teardown / lifecycle races) must never
 * throw and must clear the player registry. The AssetFileDescriptor
 * close-on-all-paths hardening is in [SoundscapeMixer.obtainPlayer].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SoundscapeMixerLifecycleTest {

    @Test
    fun mixerDrivesAllChannelsAndReleaseClearsPlayers() {
        val context = RuntimeEnvironment.getApplication()
        val mixer = SoundscapeMixer(context)

        val allOn = FocusSettings().normalized().copy(
            soundEnabled = SoundChannel.IDS.associateWith { true },
            soundVolume = SoundChannel.IDS.associateWith { 0.5 },
        ).normalized()

        // fade=false keeps the 800 ms ValueAnimator out of the deterministic
        // lifecycle path; player creation failures are swallowed by design.
        mixer.syncFromSettings(allOn, fade = false)
        SoundChannel.entries.forEach { channel ->
            mixer.setChannelVolume(channel, 0.8)
            mixer.setChannelVolume(channel, 0.0)
        }
        mixer.pauseAll()

        // Reconcile back to the default mix (rain only).
        mixer.syncFromSettings(FocusSettings().normalized(), fade = false)
        mixer.pauseAll()

        mixer.release()
        assertEquals("release must clear the player map", 0, playersMap(mixer).size)
        assertEquals("release must clear the fade map", 0, fadesMap(mixer).size)
        // Releasing twice must stay safe.
        mixer.release()
        assertEquals(0, playersMap(mixer).size)
    }

    @Test
    fun soundPoolPlayersPlayAndReleaseIdempotently() {
        val context = RuntimeEnvironment.getApplication()
        val woodfish = WoodfishPlayer(context)
        val cues = StageCuePlayer(context)

        WoodfishTimbre.entries.forEach { timbre -> woodfish.play(timbre) }
        cues.playBell(0.35)
        cues.playJingle(0.35)
        // Out-of-range volume is coerced / ignored safely.
        cues.playBell(2.0)

        woodfish.release()
        woodfish.release()
        cues.release()
        cues.release()
    }

    private fun playersMap(mixer: SoundscapeMixer): Map<*, *> =
        readPrivateMap(mixer, "players")

    private fun fadesMap(mixer: SoundscapeMixer): Map<*, *> =
        readPrivateMap(mixer, "fades")

    private fun readPrivateMap(target: Any, fieldName: String): Map<*, *> {
        val field = target.javaClass.getDeclaredField(fieldName)
        field.isAccessible = true
        return field.get(target) as Map<*, *>
    }
}
