package io.github.boulea7.focusspace.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FocusSettings defaults / clamping / preset resolution and the JSON codec
 * (SPEC §7 settings keys and ranges).
 */
class FocusSettingsTest {

    @Test
    fun defaultsMatchSpec() {
        val s = FocusSettings()
        assertEquals(AppLanguage.ZH_CN, s.locale)
        assertFalse(s.reduceTransparency)
        assertEquals(1.0, s.textScale, 1e-12)
        assertFalse(s.reduceMotion)
        assertTrue(s.hapticsEnabled)
        assertTrue(s.cueSoundEnabled)
        assertEquals(0.35, s.cueVolume, 1e-12)
        assertEquals(WoodfishTimbre.CLEAR, s.woodfishTimbre)
        assertTrue(s.woodfishSoundEnabled)
        assertEquals(1.0, s.fishScale, 1e-12)
        assertFalse(s.breathEnabledDefault)
        assertEquals("box", s.breathModeId)
        assertEquals("25", s.focusPresetId)
        assertEquals(25, s.customFocusMin)
        assertEquals(5, s.customShortMin)
        assertTrue(s.longBreakEnabled)
        assertEquals(15, s.longBreakMin)
        assertEquals(4, s.roundsBeforeLong)

        // Rain is the only default-on channel at 40 %; others off at 50 %.
        assertTrue(s.soundEnabled(SoundChannel.RAIN))
        assertEquals(0.4, s.soundVolume(SoundChannel.RAIN), 1e-12)
        listOf(SoundChannel.BIRDS, SoundChannel.WIND, SoundChannel.WHITE, SoundChannel.BROWN).forEach { ch ->
            assertFalse(s.soundEnabled(ch))
            assertEquals(0.5, s.soundVolume(ch), 1e-12)
        }
        assertEquals(5, s.soundEnabled.size)
        assertEquals(5, s.soundVolume.size)
    }

    @Test
    fun normalizedClampsEveryNumericAndEnumField() {
        val s = FocusSettings(
            locale = AppLanguage.fromId("fr-FR"), // unknown -> default zh
            textScale = 9.9,
            cueVolume = 2.0,
            fishScale = 0.1,
            woodfishTimbre = WoodfishTimbre.fromId("gong"), // unknown -> clear
            breathModeId = "chant", // unknown -> box
            focusPresetId = "marathon", // unknown -> 25
            customFocusMin = 999,
            customShortMin = -5,
            longBreakMin = 1,
            roundsBeforeLong = 3,
            soundVolume = mapOf("rain" to 5.0, "birds" to -1.0),
            soundEnabled = mapOf("rain" to false),
        ).normalized()

        assertEquals(AppLanguage.ZH_CN, s.locale)
        assertEquals(1.3, s.textScale, 1e-12)
        assertEquals(1.0, s.cueVolume, 1e-12)
        assertEquals(0.8, s.fishScale, 1e-12)
        assertEquals(WoodfishTimbre.CLEAR, s.woodfishTimbre)
        assertEquals("box", s.breathModeId)
        assertEquals("25", s.focusPresetId)
        assertEquals(120, s.customFocusMin)
        assertEquals(1, s.customShortMin)
        assertEquals(5, s.longBreakMin)
        assertEquals(2, s.roundsBeforeLong) // 3 snaps to the nearest option bucket
        // Missing channel maps are filled with defaults; provided values clamp.
        assertEquals(1.0, s.soundVolume(SoundChannel.RAIN), 1e-12)
        assertEquals(0.0, s.soundVolume(SoundChannel.BIRDS), 1e-12)
        assertEquals(0.5, s.soundVolume(SoundChannel.WIND), 1e-12)
        assertFalse(s.soundEnabled["rain"]!!) // explicit false preserved
        assertFalse(s.soundEnabled["birds"]!!) // missing key filled with its default (off)
        assertEquals(5, s.soundEnabled.size) // every channel key present after normalization
    }

    @Test
    fun roundNormalizationBuckets() {
        assertEquals(2, FocusRules.normalizeRoundsBeforeLong(1))
        assertEquals(2, FocusRules.normalizeRoundsBeforeLong(2))
        assertEquals(2, FocusRules.normalizeRoundsBeforeLong(3))
        assertEquals(4, FocusRules.normalizeRoundsBeforeLong(4))
        assertEquals(4, FocusRules.normalizeRoundsBeforeLong(5))
        assertEquals(6, FocusRules.normalizeRoundsBeforeLong(6))
        assertEquals(6, FocusRules.normalizeRoundsBeforeLong(99))
        assertEquals(listOf(2, 4, 6), FocusRules.ROUND_OPTIONS)
    }

    @Test
    fun configFromSettingsResolvesPresetsAndCustom() {
        assertEquals(
            FocusConfig(25, 5, 15, 4, true),
            FocusSettings().focusConfig(),
        )
        val preset50 = FocusSettings(focusPresetId = FocusPreset.PRESET_50_10.id)
        assertEquals(FocusConfig(50, 10, 15, 4, true), preset50.focusConfig())

        val custom = FocusSettings(
            focusPresetId = FocusPreset.CUSTOM.id,
            customFocusMin = 90,
            customShortMin = 12,
            longBreakMin = 20,
            roundsBeforeLong = 6,
            longBreakEnabled = false,
        )
        assertEquals(FocusConfig(90, 12, 20, 6, false), custom.focusConfig())

        // Out-of-range custom values clamp through config resolution.
        val clamped = FocusSettings(
            focusPresetId = "custom",
            customFocusMin = 1_000,
            customShortMin = 0,
            longBreakMin = 999,
            roundsBeforeLong = 7,
        ).focusConfig()
        assertEquals(120, clamped.focusMinutes)
        assertEquals(1, clamped.shortBreakMinutes)
        assertEquals(60, clamped.longBreakMinutes)
        assertEquals(6, clamped.roundsBeforeLong)
    }

    @Test
    fun settingsCodecRoundTripsAndUsesSpecKeys() {
        val settings = FocusSettings(
            locale = AppLanguage.EN_US,
            reduceMotion = true,
            hapticsEnabled = false,
            cueVolume = 0.8,
            woodfishTimbre = WoodfishTimbre.DEEP,
            fishScale = 1.25,
            breathEnabledDefault = true,
            breathModeId = "478",
            focusPresetId = "50",
            roundsBeforeLong = 6,
        ).withSoundChannel(SoundChannel.RAIN, enabled = true, volume = 0.7)
            .withSoundChannel(SoundChannel.BIRDS, enabled = true, volume = 0.3)

        val json = FocusSettingsCodec.toJson(settings)
        val root = JSONObject(json.toString())
        // Exact SharedPreferences key names from SPEC §7.
        assertEquals("en-US", root.getString("locale"))
        assertTrue(root.getBoolean("reduceMotion"))
        assertFalse(root.getBoolean("hapticsEnabled"))
        assertEquals("deep", root.getString("woodfishTimbre"))
        assertEquals("478", root.getString("breathMode"))
        assertEquals("50", root.getString("focusPreset"))
        assertEquals(6, root.getInt("roundsBeforeLong"))
        assertEquals(true, root.getBoolean("sound_rain_enabled"))
        assertEquals(0.7, root.getDouble("sound_rain_volume"), 1e-12)
        assertEquals(true, root.getBoolean("sound_birds_enabled"))
        assertEquals(0.3, root.getDouble("sound_birds_volume"), 1e-12)
        // Defaulted untouched channel key exists.
        assertEquals(false, root.getBoolean("sound_wind_enabled"))

        val restored = FocusSettingsCodec.fromJson(root)
        assertEquals(settings.normalized(), restored)
        assertEquals(AppLanguage.EN_US, restored.locale)
        assertEquals(WoodfishTimbre.DEEP, restored.woodfishTimbre)
        assertEquals("478", restored.breathModeId)
        assertEquals(0.7, restored.soundVolume(SoundChannel.RAIN), 1e-12)
        assertTrue(restored.soundEnabled(SoundChannel.BIRDS))
    }

    @Test
    fun settingsCodecAppliesDefaultsToEmptyJsonAndClampsGarbage() {
        val restored = FocusSettingsCodec.fromJson(JSONObject("{}"))
        assertEquals(FocusSettings().normalized(), restored)

        val garbage = JSONObject(
            """
            {"locale":"xx","textScale":50,"fishScale":0,"cueVolume":9,
             "customFocusMin":"not-an-int","sound_rain_volume":3}
            """.trimIndent(),
        )
        val normalized = FocusSettingsCodec.fromJson(garbage)
        assertEquals(AppLanguage.ZH_CN, normalized.locale)
        assertEquals(1.3, normalized.textScale, 1e-12)
        assertEquals(0.8, normalized.fishScale, 1e-12)
        assertEquals(1.0, normalized.cueVolume, 1e-12)
        // Non-numeric int falls back to default 25.
        assertEquals(25, normalized.customFocusMin)
        assertEquals(1.0, normalized.soundVolume(SoundChannel.RAIN), 1e-12)
    }

    @Test
    fun woodfishSoundSwitchCodecAndBackCompat() {
        val muted = FocusSettings(woodfishSoundEnabled = false)
        val json = FocusSettingsCodec.toJson(muted)
        assertEquals("woodfishSoundEnabled", FocusSettingsKeys.WOODFISH_SOUND_ENABLED)
        assertFalse(JSONObject(json.toString()).getBoolean("woodfishSoundEnabled"))

        val restored = FocusSettingsCodec.fromJson(JSONObject(json.toString()))
        assertFalse(restored.woodfishSoundEnabled)
        // Explicit false survives normalization.
        assertFalse(muted.normalized().woodfishSoundEnabled)

        // Old JSON / old SharedPreferences snapshots without the key default on.
        assertTrue(FocusSettingsCodec.fromJson(JSONObject("{}")).woodfishSoundEnabled)
        val legacy = JSONObject(
            """{"locale":"zh-CN","woodfishTimbre":"deep","fishScale":1.1}""",
        )
        assertTrue(FocusSettingsCodec.fromJson(legacy).woodfishSoundEnabled)

        // An explicit true round-trips as well.
        assertTrue(
            FocusSettingsCodec.fromJson(
                JSONObject(FocusSettingsCodec.toJson(FocusSettings(woodfishSoundEnabled = true)).toString()),
            ).woodfishSoundEnabled,
        )
    }

    @Test
    fun withSoundChannelUpdatesMapAndClampsVolume() {
        // Volume-only update keeps the channel's existing switch state (WHITE
        // defaults off) and clamps the volume.
        val updated = FocusSettings().withSoundChannel(SoundChannel.WHITE, volume = 2.5)
        assertFalse(updated.soundEnabled(SoundChannel.WHITE))
        assertEquals(1.0, updated.soundVolume(SoundChannel.WHITE), 1e-12)

        val toggled = FocusSettings().withSoundChannel(SoundChannel.WHITE, enabled = true, volume = 0.2)
        assertTrue(toggled.soundEnabled(SoundChannel.WHITE))
        assertEquals(0.2, toggled.soundVolume(SoundChannel.WHITE), 1e-12)
        // Other channels untouched.
        assertTrue(toggled.soundEnabled(SoundChannel.RAIN))
    }
}
