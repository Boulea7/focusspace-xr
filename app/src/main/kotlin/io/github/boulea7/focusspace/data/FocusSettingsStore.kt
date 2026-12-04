package io.github.boulea7.focusspace.data

import android.content.Context
import android.content.SharedPreferences
import io.github.boulea7.focusspace.core.AppLanguage
import io.github.boulea7.focusspace.core.FocusSettings
import io.github.boulea7.focusspace.core.FocusSettingsKeys
import io.github.boulea7.focusspace.core.SoundChannel
import io.github.boulea7.focusspace.core.WoodfishTimbre

/**
 * Android persistence for [FocusSettings] backed by
 * `SharedPreferences("focusspace_settings")` (SPEC §7).
 *
 * Each SPEC key is stored with its typed primitive; doubles that only ever
 * hold clamped 0..1 / scale values are stored as floats (precision is ample for
 * 1 % volume steps and 0.05 scale steps). Every read goes through
 * [FocusSettings.normalized] so a hand-edited or older preference can never
 * carry an out-of-range value into the engine or UI.
 *
 * The store is intentionally tiny and synchronous (`apply()` for writes); the
 * focus log JSON has its own atomic repository and IO executor.
 */
class FocusSettingsStore(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(
            FocusSettingsKeys.PREFS_NAME,
            Context.MODE_PRIVATE,
        ),
    )

    fun load(): FocusSettings {
        val defaults = FocusSettings()
        val soundEnabled = SoundChannel.IDS.associateWith { id ->
            prefs.getBoolean(FocusSettingsKeys.soundEnabledKey(id), defaults.soundEnabled[id]!!)
        }
        val soundVolume = SoundChannel.IDS.associateWith { id ->
            prefs.getFloat(
                FocusSettingsKeys.soundVolumeKey(id),
                defaults.soundVolume[id]!!.toFloat(),
            ).toDouble()
        }
        return FocusSettings(
            locale = AppLanguage.fromId(
                prefs.getString(FocusSettingsKeys.LOCALE, defaults.locale.id),
            ),
            reduceTransparency = prefs.getBoolean(
                FocusSettingsKeys.REDUCE_TRANSPARENCY, defaults.reduceTransparency,
            ),
            textScale = prefs.getFloat(FocusSettingsKeys.TEXT_SCALE, defaults.textScale.toFloat()).toDouble(),
            reduceMotion = prefs.getBoolean(FocusSettingsKeys.REDUCE_MOTION, defaults.reduceMotion),
            hapticsEnabled = prefs.getBoolean(FocusSettingsKeys.HAPTICS_ENABLED, defaults.hapticsEnabled),
            cueSoundEnabled = prefs.getBoolean(FocusSettingsKeys.CUE_SOUND_ENABLED, defaults.cueSoundEnabled),
            cueVolume = prefs.getFloat(FocusSettingsKeys.CUE_VOLUME, defaults.cueVolume.toFloat()).toDouble(),
            woodfishTimbre = WoodfishTimbre.fromId(
                prefs.getString(FocusSettingsKeys.WOODFISH_TIMBRE, defaults.woodfishTimbre.id),
            ),
            woodfishSoundEnabled = prefs.getBoolean(
                FocusSettingsKeys.WOODFISH_SOUND_ENABLED, defaults.woodfishSoundEnabled,
            ),
            fishScale = prefs.getFloat(FocusSettingsKeys.FISH_SCALE, defaults.fishScale.toFloat()).toDouble(),
            breathEnabledDefault = prefs.getBoolean(
                FocusSettingsKeys.BREATH_ENABLED_DEFAULT, defaults.breathEnabledDefault,
            ),
            breathModeId = prefs.getString(FocusSettingsKeys.BREATH_MODE, defaults.breathModeId)
                ?: defaults.breathModeId,
            focusPresetId = prefs.getString(FocusSettingsKeys.FOCUS_PRESET, defaults.focusPresetId)
                ?: defaults.focusPresetId,
            customFocusMin = prefs.getInt(FocusSettingsKeys.CUSTOM_FOCUS_MIN, defaults.customFocusMin),
            customShortMin = prefs.getInt(FocusSettingsKeys.CUSTOM_SHORT_MIN, defaults.customShortMin),
            longBreakEnabled = prefs.getBoolean(
                FocusSettingsKeys.LONG_BREAK_ENABLED, defaults.longBreakEnabled,
            ),
            longBreakMin = prefs.getInt(FocusSettingsKeys.LONG_BREAK_MIN, defaults.longBreakMin),
            roundsBeforeLong = prefs.getInt(FocusSettingsKeys.ROUNDS_BEFORE_LONG, defaults.roundsBeforeLong),
            soundEnabled = soundEnabled,
            soundVolume = soundVolume,
        ).normalized()
    }

    /** Persist the full normalized settings snapshot. */
    fun save(settings: FocusSettings) {
        val s = settings.normalized()
        prefs.edit().apply {
            putString(FocusSettingsKeys.LOCALE, s.locale.id)
            putBoolean(FocusSettingsKeys.REDUCE_TRANSPARENCY, s.reduceTransparency)
            putFloat(FocusSettingsKeys.TEXT_SCALE, s.textScale.toFloat())
            putBoolean(FocusSettingsKeys.REDUCE_MOTION, s.reduceMotion)
            putBoolean(FocusSettingsKeys.HAPTICS_ENABLED, s.hapticsEnabled)
            putBoolean(FocusSettingsKeys.CUE_SOUND_ENABLED, s.cueSoundEnabled)
            putFloat(FocusSettingsKeys.CUE_VOLUME, s.cueVolume.toFloat())
            putString(FocusSettingsKeys.WOODFISH_TIMBRE, s.woodfishTimbre.id)
            putBoolean(FocusSettingsKeys.WOODFISH_SOUND_ENABLED, s.woodfishSoundEnabled)
            putFloat(FocusSettingsKeys.FISH_SCALE, s.fishScale.toFloat())
            putBoolean(FocusSettingsKeys.BREATH_ENABLED_DEFAULT, s.breathEnabledDefault)
            putString(FocusSettingsKeys.BREATH_MODE, s.breathModeId)
            putString(FocusSettingsKeys.FOCUS_PRESET, s.focusPresetId)
            putInt(FocusSettingsKeys.CUSTOM_FOCUS_MIN, s.customFocusMin)
            putInt(FocusSettingsKeys.CUSTOM_SHORT_MIN, s.customShortMin)
            putBoolean(FocusSettingsKeys.LONG_BREAK_ENABLED, s.longBreakEnabled)
            putInt(FocusSettingsKeys.LONG_BREAK_MIN, s.longBreakMin)
            putInt(FocusSettingsKeys.ROUNDS_BEFORE_LONG, s.roundsBeforeLong)
            SoundChannel.IDS.forEach { id ->
                putBoolean(FocusSettingsKeys.soundEnabledKey(id), s.soundEnabled[id] ?: false)
                putFloat(FocusSettingsKeys.soundVolumeKey(id), (s.soundVolume[id] ?: 0.5).toFloat())
            }
            apply()
        }
    }

    // ---- First-run coach tour dismissal (not part of FocusSettings model) ----

    fun isCoachDismissed(): Boolean = prefs.getBoolean(KEY_COACH_DISMISSED, false)

    fun setCoachDismissed(dismissed: Boolean) {
        prefs.edit().putBoolean(KEY_COACH_DISMISSED, dismissed).apply()
    }

    /**
     * Versioned 5-step coach tour seen flag (ITEM 3). The v1 single hint key
     * stays for backward reads; the new paginated tour gates first launch on
     * `coach_tour_seen_v2` so returning users who only saw the old hint still
     * get the new guide once.
     */
    fun isCoachTourSeenV2(): Boolean = prefs.getBoolean(KEY_COACH_TOUR_SEEN_V2, false)

    fun setCoachTourSeenV2(seen: Boolean) {
        prefs.edit().putBoolean(KEY_COACH_TOUR_SEEN_V2, seen).apply()
    }

    companion object {
        private const val KEY_COACH_DISMISSED = "coach_dismissed"
        private const val KEY_COACH_TOUR_SEEN_V2 = "coach_tour_seen_v2"
    }
}
