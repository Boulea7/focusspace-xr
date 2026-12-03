package io.github.boulea7.focusspace.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import io.github.boulea7.focusspace.core.WoodfishTimbre
import java.util.EnumMap

/**
 * Low-latency woodfish tap player backed by a single [SoundPool]
 * (`maxStreams = 16`, SPEC §8 requires >= 8 so 20 rapid taps never drop a
 * stream or pile up clipping). The three timbres are the deterministic
 * synthesized WAVs in `assets/audio/woodfish_*.wav`.
 *
 * Loading / playback failures are swallowed and logged: the visual rebound,
 * gold effect, haptic and count still work (SPEC §5.5.5).
 */
class WoodfishPlayer(appContext: Context) {

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val sampleIds: EnumMap<WoodfishTimbre, Int> = EnumMap(WoodfishTimbre::class.java)

    init {
        WoodfishTimbre.entries.forEach { timbre ->
            val path = ASSET_PATHS[timbre] ?: return@forEach
            try {
                val afd = appContext.assets.openFd(path)
                val id = soundPool.load(afd, PRIORITY)
                sampleIds[timbre] = id
                runCatching { afd.close() }
            } catch (t: Throwable) {
                Log.w(TAG, "failed to load woodfish timbre $timbre ($path)", t)
            }
        }
    }

    /** Play one tap of [timbre] at full woodfish level; never throws. */
    fun play(timbre: WoodfishTimbre) {
        val sampleId = sampleIds[timbre] ?: return
        try {
            soundPool.play(
                sampleId,
                TAP_VOLUME,
                TAP_VOLUME,
                PRIORITY,
                /* loop = */ 0,
                /* rate = */ 1f,
            )
        } catch (t: Throwable) {
            Log.w(TAG, "woodfish play failed for $timbre", t)
        }
    }

    fun release() {
        runCatching { soundPool.release() }
    }

    private companion object {
        const val TAG = "FocusWoodfish"
        const val MAX_STREAMS: Int = 16
        const val PRIORITY: Int = 1
        const val TAP_VOLUME: Float = 0.95f

        val ASSET_PATHS: Map<WoodfishTimbre, String> = mapOf(
            WoodfishTimbre.CLEAR to "audio/woodfish_clear.wav",
            WoodfishTimbre.DEEP to "audio/woodfish_deep.wav",
            WoodfishTimbre.BELL to "audio/woodfish_bell.wav",
        )
    }
}
