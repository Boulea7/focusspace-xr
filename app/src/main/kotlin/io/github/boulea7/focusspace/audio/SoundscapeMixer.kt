package io.github.boulea7.focusspace.audio

import android.animation.ValueAnimator
import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.Log
import android.view.animation.LinearInterpolator
import io.github.boulea7.focusspace.core.FocusRules
import io.github.boulea7.focusspace.core.FocusSettings
import io.github.boulea7.focusspace.core.SoundChannel
import io.github.boulea7.focusspace.tokens.FocusTokens
import java.util.EnumMap

/**
 * Five independent looping soundscape channels (SPEC §5.6 / §8):
 * rain / birds / wind are the vendored CC0 OGGs; white / brown are the
 * deterministic synthesized WAVs. Each channel owns one [MediaPlayer] with
 * 800 ms fade-in / fade-out; switches and volumes live in [FocusSettings] and
 * the Controller is the single writer.
 *
 * Audio focus is handled per SPEC: transient loss pauses every channel keeping
 * position, gain restores the enabled set with a fade, permanent loss stops
 * and asks the Controller to switch all channels off. Every failure is caught so
 * audio problems can never break the timer / woodfish / stats flow.
 *
 * All methods are expected on the main thread (UI intents and the 200 ms tick
 * run there); [MediaPlayer] creation / prepare happens on explicit user toggles,
 * never inside a per-frame Canvas draw.
 */
class SoundscapeMixer(private val appContext: Context) {

    private val audioManager: AudioManager? =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val players: EnumMap<SoundChannel, MediaPlayer> = EnumMap(SoundChannel::class.java)
    private val fades: EnumMap<SoundChannel, ValueAnimator> = EnumMap(SoundChannel::class.java)
    private val volumes: EnumMap<SoundChannel, Float> = EnumMap(SoundChannel::class.java)

    @Volatile private var focusRequested: Boolean = false
    @Volatile private var transientFocusLost: Boolean = false

    /** Invoked on AUDIOFOCUS_GAIN after a transient loss (Controller re-syncs). */
    var focusRegainHandler: (() -> Unit)? = null

    /** Invoked on AUDIOFOCUS_LOSS (permanent); Controller disables all channels. */
    var permanentLossHandler: (() -> Unit)? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
            -> {
                transientFocusLost = true
                pauseAll()
            }

            AudioManager.AUDIOFOCUS_GAIN -> {
                if (transientFocusLost) {
                    transientFocusLost = false
                    focusRegainHandler?.invoke()
                }
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                focusRequested = false
                transientFocusLost = false
                stopAll()
                permanentLossHandler?.invoke()
            }
        }
    }

    /**
     * Reconcile every channel with [settings] (used on Start / Resume / focus
     * regain). Enabled channels fade in; disabled channels fade out and pause.
     */
    fun syncFromSettings(settings: FocusSettings, fade: Boolean = true) {
        SoundChannel.entries.forEach { channel ->
            val enabled = settings.soundEnabled(channel)
            val volume = settings.soundVolume(channel).toFloat()
            volumes[channel] = volume
            if (enabled) {
                requestAudioFocus()
                startChannel(channel, volume, fade)
            } else {
                stopChannel(channel, fade)
            }
        }
    }

    /** Toggle one channel from its switch. */
    fun setChannelEnabled(channel: SoundChannel, enabled: Boolean, volume: Double) {
        val v = FocusRules.clampVolume(volume).toFloat()
        volumes[channel] = v
        if (enabled) {
            requestAudioFocus()
            startChannel(channel, v, fade = true)
        } else {
            stopChannel(channel, fade = true)
        }
    }

    /** Live volume drag; applies immediately and cancels any running fade. */
    fun setChannelVolume(channel: SoundChannel, volume: Double) {
        val v = FocusRules.clampVolume(volume).toFloat()
        volumes[channel] = v
        val player = players[channel] ?: return
        cancelFade(channel)
        try {
            player.setVolume(v, v)
        } catch (t: Throwable) {
            Log.w(TAG, "setVolume failed for $channel", t)
        }
    }

    /** Pause all channels keeping playback position (timer pause / focus loss). */
    fun pauseAll() {
        fades.values.forEach { it.cancel() }
        fades.clear()
        players.forEach { (_, player) ->
            try {
                if (player.isPlaying) player.pause()
            } catch (_: Throwable) {
                // Player may be in an error state; ignore.
            }
        }
    }

    /** Fade out and pause every channel (permanent focus loss / shutdown). */
    fun stopAll() {
        SoundChannel.entries.forEach { stopChannel(it, fade = false) }
    }

    fun release() {
        fades.values.forEach { runCatching { it.cancel() } }
        fades.clear()
        players.values.forEach { player ->
            runCatching {
                player.stop()
                player.release()
            }
        }
        players.clear()
        try {
            audioManager?.abandonAudioFocus(focusListener)
        } catch (_: Throwable) {
        }
        focusRequested = false
    }

    // ------------------------------------------------------------------

    private fun startChannel(channel: SoundChannel, targetVolume: Float, fade: Boolean) {
        val player = obtainPlayer(channel) ?: return
        try {
            // Cancel any in-flight fade BEFORE touching the player. Cancelling an
            // old fade-out synchronously fires its onAnimationEnd; the callback is
            // generation-guarded (see fadeVolume) so the superseded fade can no
            // longer pause this player.
            cancelFade(channel)
            if (fade) {
                player.setVolume(0f, 0f)
                // start() on an already-playing MediaPlayer is a no-op; on a
                // paused one it resumes from the kept position. Always ensure
                // playback before the fade-in ramps volume, otherwise a fast
                // off->on toggle inside the 800 ms fade window could leave the
                // channel silent with the fade animation running.
                runCatching { player.start() }
                fadeVolume(channel, player, targetVolume, fadeIn = true)
            } else {
                player.setVolume(targetVolume, targetVolume)
                runCatching { player.start() }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "start channel $channel failed", t)
        }
    }

    private fun stopChannel(channel: SoundChannel, fade: Boolean) {
        val player = players[channel] ?: return
        if (!fade) {
            cancelFade(channel)
            try {
                if (player.isPlaying) player.pause()
                player.setVolume(0f, 0f)
            } catch (_: Throwable) {
            }
            return
        }
        fadeVolume(channel, player, 0f, fadeIn = false)
    }

    private fun fadeVolume(
        channel: SoundChannel,
        player: MediaPlayer,
        target: Float,
        fadeIn: Boolean,
    ) {
        cancelFade(channel)
        val start = if (fadeIn) 0f else (volumes[channel] ?: target)
        val animator = ValueAnimator.ofFloat(start, target).apply {
            duration = FocusTokens.AudioFadeMs.toLong()
            interpolator = LinearInterpolator()
            addUpdateListener { animation ->
                val value = animation.animatedValue as Float
                volumes[channel] = value
                try {
                    player.setVolume(value, value)
                } catch (_: Throwable) {
                }
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    // Only the fade that is still the channel's current animator
                    // may act on the player. A cancelled predecessor's synchronous
                    // cancel callback (fast off->on toggling) must not pause the
                    // player owned by the newer fade-in.
                    if (fades[channel] === animation && !fadeIn) {
                        try {
                            if (player.isPlaying) player.pause()
                        } catch (_: Throwable) {
                        }
                    }
                }
            })
            start()
        }
        fades[channel] = animator
    }

    private fun cancelFade(channel: SoundChannel) {
        fades.remove(channel)?.let { animator ->
            runCatching { animator.cancel() }
        }
    }

    private fun obtainPlayer(channel: SoundChannel): MediaPlayer? {
        players[channel]?.let { return it }
        val assetPath = ASSET_PATHS[channel] ?: return null
        // The AssetFileDescriptor must be closed on every path: if
        // setDataSource/prepare throws after openFd succeeded, the previous
        // apply{} .also { close() } never ran and the descriptor (and its
        // underlying ParcelFileDescriptor) leaked until GC finalization.
        var afd: android.content.res.AssetFileDescriptor? = null
        var player: MediaPlayer? = null
        try {
            afd = appContext.assets.openFd(assetPath)
            player = MediaPlayer()
            player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            player.isLooping = true
            player.prepare()
        } catch (t: Throwable) {
            Log.w(TAG, "failed to create MediaPlayer for $assetPath", t)
            runCatching { player?.release() }
            player = null
        } finally {
            runCatching { afd?.close() }
        }
        return player?.also { players[channel] = it }
    }

    private fun requestAudioFocus() {
        if (focusRequested) return
        val am = audioManager ?: return
        val granted = try {
            am.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } catch (_: Throwable) {
            false
        }
        focusRequested = granted
    }

    private companion object {
        const val TAG = "FocusSoundscape"

        val ASSET_PATHS: Map<SoundChannel, String> = mapOf(
            SoundChannel.RAIN to "audio/ambient_rain.ogg",
            SoundChannel.BIRDS to "audio/ambient_birds.ogg",
            SoundChannel.WIND to "audio/ambient_wind.ogg",
            SoundChannel.WHITE to "audio/white_noise.wav",
            SoundChannel.BROWN to "audio/brown_noise.wav",
        )
    }
}
