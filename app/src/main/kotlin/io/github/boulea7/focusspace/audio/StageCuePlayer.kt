package io.github.boulea7.focusspace.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log

/**
 * Stage cue player for the two CC0 cue assets (SPEC §8):
 * `cue_bell.ogg` for breathing phase / break transitions and
 * `complete_jingle.ogg` for a natural focus completion.
 *
 * Volume follows the independent `cueVolume` setting (default 0.35) and the
 * Controller only calls these when `cueSoundEnabled` is on. Failures are
 * swallowed so the stage text / ring / haptic stay consistent.
 */
class StageCuePlayer(appContext: Context) {

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private var bellId: Int = 0
    private var jingleId: Int = 0

    init {
        bellId = load(appContext, "audio/cue_bell.ogg")
        jingleId = load(appContext, "audio/complete_jingle.ogg")
    }

    fun playBell(volume: Double) {
        play(bellId, volume.coerceIn(0.0, 1.0).toFloat() * BELL_GAIN)
    }

    fun playJingle(volume: Double) {
        play(jingleId, volume.coerceIn(0.0, 1.0).toFloat() * JINGLE_GAIN)
    }

    fun release() {
        runCatching { soundPool.release() }
    }

    private fun load(context: Context, path: String): Int = try {
        val afd = context.assets.openFd(path)
        val id = soundPool.load(afd, 1)
        runCatching { afd.close() }
        id
    } catch (t: Throwable) {
        Log.w(TAG, "failed to load cue $path", t)
        0
    }

    private fun play(sampleId: Int, volume: Float) {
        if (sampleId == 0 || volume <= 0f) return
        try {
            soundPool.play(sampleId, volume, volume, 1, 0, 1f)
        } catch (t: Throwable) {
            Log.w(TAG, "cue play failed", t)
        }
    }

    private companion object {
        const val TAG = "FocusCue"
        // Cue assets are mastered at different levels; keep them gentle.
        const val BELL_GAIN: Float = 1.0f
        const val JINGLE_GAIN: Float = 1.1f
    }
}
