package io.github.boulea7.focusspace.core

import org.json.JSONObject

/**
 * SharedPreferences key names for `focusspace_settings` (SPEC §7) and the
 * JSON codec for [FocusSettings]. The Android `FocusSettingsStore` reads/writes
 * these exact keys with typed `getBoolean/getInt/getFloat/...`; the codec
 * keeps the model serializable and unit-testable on the JVM.
 */
object FocusSettingsKeys {
    const val PREFS_NAME: String = "focusspace_settings"

    const val LOCALE: String = "locale"
    const val REDUCE_TRANSPARENCY: String = "reduceTransparency"
    const val TEXT_SCALE: String = "textScale"
    const val REDUCE_MOTION: String = "reduceMotion"
    const val HAPTICS_ENABLED: String = "hapticsEnabled"
    const val CUE_SOUND_ENABLED: String = "cueSoundEnabled"
    const val CUE_VOLUME: String = "cueVolume"
    const val WOODFISH_TIMBRE: String = "woodfishTimbre"
    const val WOODFISH_SOUND_ENABLED: String = "woodfishSoundEnabled"
    const val FISH_SCALE: String = "fishScale"
    const val BREATH_ENABLED_DEFAULT: String = "breathEnabledDefault"
    const val BREATH_MODE: String = "breathMode"
    const val FOCUS_PRESET: String = "focusPreset"
    const val CUSTOM_FOCUS_MIN: String = "customFocusMin"
    const val CUSTOM_SHORT_MIN: String = "customShortMin"
    const val LONG_BREAK_ENABLED: String = "longBreakEnabled"
    const val LONG_BREAK_MIN: String = "longBreakMin"
    const val ROUNDS_BEFORE_LONG: String = "roundsBeforeLong"

    fun soundEnabledKey(channelId: String): String = "sound_${channelId}_enabled"
    fun soundVolumeKey(channelId: String): String = "sound_${channelId}_volume"
}

/**
 * Tolerant org.json codec for [FocusSettings]. Missing / unknown values fall
 * back to SPEC defaults and the result is [FocusSettings.normalized], so a
 * hand-edited or older settings document can never carry an out-of-range
 * value into the engine or UI.
 */
object FocusSettingsCodec {

    fun toJson(settings: FocusSettings): JSONObject {
        val s = settings.normalized()
        val root = JSONObject()
            .put(FocusSettingsKeys.LOCALE, s.locale.id)
            .put(FocusSettingsKeys.REDUCE_TRANSPARENCY, s.reduceTransparency)
            .put(FocusSettingsKeys.TEXT_SCALE, s.textScale)
            .put(FocusSettingsKeys.REDUCE_MOTION, s.reduceMotion)
            .put(FocusSettingsKeys.HAPTICS_ENABLED, s.hapticsEnabled)
            .put(FocusSettingsKeys.CUE_SOUND_ENABLED, s.cueSoundEnabled)
            .put(FocusSettingsKeys.CUE_VOLUME, s.cueVolume)
            .put(FocusSettingsKeys.WOODFISH_TIMBRE, s.woodfishTimbre.id)
            .put(FocusSettingsKeys.WOODFISH_SOUND_ENABLED, s.woodfishSoundEnabled)
            .put(FocusSettingsKeys.FISH_SCALE, s.fishScale)
            .put(FocusSettingsKeys.BREATH_ENABLED_DEFAULT, s.breathEnabledDefault)
            .put(FocusSettingsKeys.BREATH_MODE, s.breathModeId)
            .put(FocusSettingsKeys.FOCUS_PRESET, s.focusPresetId)
            .put(FocusSettingsKeys.CUSTOM_FOCUS_MIN, s.customFocusMin)
            .put(FocusSettingsKeys.CUSTOM_SHORT_MIN, s.customShortMin)
            .put(FocusSettingsKeys.LONG_BREAK_ENABLED, s.longBreakEnabled)
            .put(FocusSettingsKeys.LONG_BREAK_MIN, s.longBreakMin)
            .put(FocusSettingsKeys.ROUNDS_BEFORE_LONG, s.roundsBeforeLong)
        SoundChannel.IDS.forEach { id ->
            root.put(FocusSettingsKeys.soundEnabledKey(id), s.soundEnabled[id] ?: SoundChannel.fromId(id)!!.defaultEnabled)
            root.put(FocusSettingsKeys.soundVolumeKey(id), s.soundVolume[id] ?: SoundChannel.fromId(id)!!.defaultVolume)
        }
        return root
    }

    fun fromJson(root: JSONObject): FocusSettings {
        val defaults = FocusSettings()
        val soundEnabled = SoundChannel.IDS.associateWith { id ->
            root.optBoolean(FocusSettingsKeys.soundEnabledKey(id), defaults.soundEnabled[id] ?: SoundChannel.fromId(id)!!.defaultEnabled)
        }
        val soundVolume = SoundChannel.IDS.associateWith { id ->
            root.optDouble(FocusSettingsKeys.soundVolumeKey(id), defaults.soundVolume[id] ?: SoundChannel.fromId(id)!!.defaultVolume)
        }
        return FocusSettings(
            locale = AppLanguage.fromId(root.optString(FocusSettingsKeys.LOCALE, defaults.locale.id)),
            reduceTransparency = root.optBoolean(FocusSettingsKeys.REDUCE_TRANSPARENCY, defaults.reduceTransparency),
            textScale = root.optDouble(FocusSettingsKeys.TEXT_SCALE, defaults.textScale),
            reduceMotion = root.optBoolean(FocusSettingsKeys.REDUCE_MOTION, defaults.reduceMotion),
            hapticsEnabled = root.optBoolean(FocusSettingsKeys.HAPTICS_ENABLED, defaults.hapticsEnabled),
            cueSoundEnabled = root.optBoolean(FocusSettingsKeys.CUE_SOUND_ENABLED, defaults.cueSoundEnabled),
            cueVolume = root.optDouble(FocusSettingsKeys.CUE_VOLUME, defaults.cueVolume),
            woodfishTimbre = WoodfishTimbre.fromId(root.optString(FocusSettingsKeys.WOODFISH_TIMBRE, defaults.woodfishTimbre.id)),
            woodfishSoundEnabled = root.optBoolean(FocusSettingsKeys.WOODFISH_SOUND_ENABLED, defaults.woodfishSoundEnabled),
            fishScale = root.optDouble(FocusSettingsKeys.FISH_SCALE, defaults.fishScale),
            breathEnabledDefault = root.optBoolean(FocusSettingsKeys.BREATH_ENABLED_DEFAULT, defaults.breathEnabledDefault),
            breathModeId = root.optString(FocusSettingsKeys.BREATH_MODE, defaults.breathModeId),
            focusPresetId = root.optString(FocusSettingsKeys.FOCUS_PRESET, defaults.focusPresetId),
            customFocusMin = root.optInt(FocusSettingsKeys.CUSTOM_FOCUS_MIN, defaults.customFocusMin),
            customShortMin = root.optInt(FocusSettingsKeys.CUSTOM_SHORT_MIN, defaults.customShortMin),
            longBreakEnabled = root.optBoolean(FocusSettingsKeys.LONG_BREAK_ENABLED, defaults.longBreakEnabled),
            longBreakMin = root.optInt(FocusSettingsKeys.LONG_BREAK_MIN, defaults.longBreakMin),
            roundsBeforeLong = root.optInt(FocusSettingsKeys.ROUNDS_BEFORE_LONG, defaults.roundsBeforeLong),
            soundEnabled = soundEnabled,
            soundVolume = soundVolume,
        ).normalized()
    }
}
