package io.github.boulea7.focusspace.core

import io.github.boulea7.focusspace.breath.BreathMode

/** UI language (settings key `locale`); default Simplified Chinese. */
enum class AppLanguage(val id: String) {
    ZH_CN("zh-CN"),
    EN_US("en-US"),
    ;

    companion object {
        val DEFAULT: AppLanguage = ZH_CN

        fun fromId(id: String?): AppLanguage =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/**
 * All persisted user settings (SPEC §7 SharedPreferences `focusspace_settings`
 * keys). The Android layer maps these fields to typed SharedPreferences keys;
 * this model is the pure, clamped, testable representation and
 * [FocusSettingsCodec] is its JSON serialization.
 *
 * Note the breathing mode default here is `box` per FocusSpace SPEC §7
 * (the vendored Cloudbreath kernel's own enum default stays `resonant`
 * because the snapshot must remain logic-unchanged; we resolve explicitly).
 */
data class FocusSettings(
    val locale: AppLanguage = AppLanguage.DEFAULT,
    val reduceTransparency: Boolean = false,
    val textScale: Double = FocusRules.TEXT_SCALE_STANDARD,
    val reduceMotion: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val cueSoundEnabled: Boolean = true,
    val cueVolume: Double = FocusRules.CUE_VOLUME_DEFAULT,
    val woodfishTimbre: WoodfishTimbre = WoodfishTimbre.DEFAULT,
    /** Independent mute switch for the woodfish tap / timbre-preview sound. */
    val woodfishSoundEnabled: Boolean = true,
    val fishScale: Double = FocusRules.FISH_SCALE_DEFAULT,
    val breathEnabledDefault: Boolean = false,
    val breathModeId: String = BreathMode.BOX.id,
    val focusPresetId: String = FocusPreset.DEFAULT.id,
    val customFocusMin: Int = 25,
    val customShortMin: Int = 5,
    val longBreakEnabled: Boolean = true,
    val longBreakMin: Int = FocusRules.LONG_BREAK_DEFAULT_MINUTES,
    val roundsBeforeLong: Int = FocusRules.ROUNDS_DEFAULT,
    val soundEnabled: Map<String, Boolean> = SoundChannel.defaultEnabledMap(),
    val soundVolume: Map<String, Double> = SoundChannel.defaultVolumeMap(),
) {
    /** Returns a copy with every numeric/enum field forced into its spec range. */
    fun normalized(): FocusSettings = copy(
        locale = AppLanguage.fromId(locale.id),
        textScale = FocusRules.clampTextScale(textScale),
        cueVolume = FocusRules.clampVolume(cueVolume),
        fishScale = FocusRules.clampFishScale(fishScale),
        woodfishTimbre = WoodfishTimbre.fromId(woodfishTimbre.id),
        // FocusSpace's settings default for an unknown persisted mode is `box`
        // (SPEC §7); the vendored Cloudbreath kernel's own fromId default is
        // resonant and its snapshot must stay unchanged, so resolve here.
        breathModeId = BreathMode.entries.firstOrNull { it.id == breathModeId }?.id
            ?: BreathMode.BOX.id,
        focusPresetId = FocusPreset.fromId(focusPresetId).id,
        customFocusMin = FocusRules.clampFocusMinutes(customFocusMin),
        customShortMin = FocusRules.clampShortBreakMinutes(customShortMin),
        longBreakMin = FocusRules.clampLongBreakMinutes(longBreakMin),
        roundsBeforeLong = FocusRules.normalizeRoundsBeforeLong(roundsBeforeLong),
        soundEnabled = SoundChannel.IDS.associateWith { id ->
            soundEnabled[id] ?: SoundChannel.fromId(id)!!.defaultEnabled
        },
        soundVolume = SoundChannel.IDS.associateWith { id ->
            FocusRules.clampVolume(soundVolume[id] ?: SoundChannel.fromId(id)!!.defaultVolume)
        },
    )

    fun breathMode(): BreathMode =
        BreathMode.entries.firstOrNull { it.id == breathModeId } ?: BreathMode.BOX

    fun focusConfig(): FocusConfig = FocusConfig.fromSettings(this)

    fun soundEnabled(channel: SoundChannel): Boolean =
        soundEnabled[channel.id] ?: channel.defaultEnabled

    fun soundVolume(channel: SoundChannel): Double =
        soundVolume[channel.id] ?: channel.defaultVolume

    /** Returns a copy with one channel's switch/volume updated (volume clamped). */
    fun withSoundChannel(
        channel: SoundChannel,
        enabled: Boolean? = null,
        volume: Double? = null,
    ): FocusSettings = copy(
        soundEnabled = soundEnabled + (channel.id to (enabled ?: soundEnabled(channel))),
        soundVolume = soundVolume + (channel.id to FocusRules.clampVolume(volume ?: soundVolume(channel))),
    )
}
