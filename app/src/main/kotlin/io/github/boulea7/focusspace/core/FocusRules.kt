package io.github.boulea7.focusspace.core

/**
 * Stable focus-duration preset ids persisted in settings `focusPreset`
 * (`25` / `50` / `custom`, SPEC §7). The first two carry their paired break
 * lengths; `custom` reads the clamped custom minute fields.
 */
enum class FocusPreset(val id: String, val focusMinutes: Int, val shortBreakMinutes: Int) {
    PRESET_25_5("25", 25, 5),
    PRESET_50_10("50", 50, 10),
    CUSTOM("custom", 25, 5),
    ;

    companion object {
        val DEFAULT: FocusPreset = PRESET_25_5

        fun fromId(id: String?): FocusPreset =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/**
 * Single source of numeric bounds and cadence rules from SPEC §5.3 / §7.
 * UI sliders, settings normalization and the engine all derive from here;
 * do not duplicate ranges in Compose code.
 */
object FocusRules {
    // Duration ranges (minutes).
    const val FOCUS_MIN_MINUTES: Int = 1
    const val FOCUS_MAX_MINUTES: Int = 120
    const val SHORT_BREAK_MIN_MINUTES: Int = 1
    const val SHORT_BREAK_MAX_MINUTES: Int = 30
    const val LONG_BREAK_MIN_MINUTES: Int = 5
    const val LONG_BREAK_MAX_MINUTES: Int = 60
    const val LONG_BREAK_DEFAULT_MINUTES: Int = 15

    // Long-break cadence: every N focus blocks, N selectable as 2/4/6.
    const val ROUNDS_DEFAULT: Int = 4
    val ROUND_OPTIONS: List<Int> = listOf(2, 4, 6)

    // Woodfish scale / audio volumes.
    const val FISH_SCALE_MIN: Double = 0.8
    const val FISH_SCALE_MAX: Double = 1.4
    const val FISH_SCALE_DEFAULT: Double = 1.0
    const val VOLUME_MIN: Double = 0.0
    const val VOLUME_MAX: Double = 1.0
    const val CUE_VOLUME_DEFAULT: Double = 0.35

    // Text scale档位 (standard / large; token reserve up to 1.3).
    const val TEXT_SCALE_STANDARD: Double = 1.0
    const val TEXT_SCALE_LARGE: Double = 1.15
    const val TEXT_SCALE_MAX: Double = 1.3

    // Woodfish combo window and persistence coalescing.
    const val COMBO_WINDOW_MS: Long = 2_000L
    const val LOG_WRITE_COALESCE_MS: Long = 300L

    // Statistics rules.
    const val MIN_COUNT_SECONDS: Int = 60
    const val MAX_RECENT_SESSIONS: Int = 20
    const val WEEK_DAYS: Int = 7
    const val CALENDAR_GRID_CELLS: Int = 42

    fun clampFocusMinutes(value: Int): Int =
        value.coerceIn(FOCUS_MIN_MINUTES, FOCUS_MAX_MINUTES)

    fun clampShortBreakMinutes(value: Int): Int =
        value.coerceIn(SHORT_BREAK_MIN_MINUTES, SHORT_BREAK_MAX_MINUTES)

    fun clampLongBreakMinutes(value: Int): Int =
        value.coerceIn(LONG_BREAK_MIN_MINUTES, LONG_BREAK_MAX_MINUTES)

    fun clampVolume(value: Double): Double =
        value.coerceIn(VOLUME_MIN, VOLUME_MAX)

    fun clampFishScale(value: Double): Double =
        value.coerceIn(FISH_SCALE_MIN, FISH_SCALE_MAX)

    fun clampTextScale(value: Double): Double =
        value.coerceIn(TEXT_SCALE_STANDARD, TEXT_SCALE_MAX)

    /**
     * Maps a persisted / arbitrary round count to one of the selectable
     * 2/4/6 options: `<=3 -> 2`, `4..5 -> 4`, `>=6 -> 6`.
     */
    fun normalizeRoundsBeforeLong(value: Int): Int = when {
        value <= 3 -> 2
        value <= 5 -> 4
        else -> 6
    }

    /**
     * Month-calendar fill tier from accumulated day minutes (SPEC §7):
     * 0 = 0; 1 = 1–24; 2 = 25–49; 3 = 50–99; 4 = >=100.
     */
    fun calendarTier(dayMinutes: Int): Int = when {
        dayMinutes <= 0 -> 0
        dayMinutes <= 24 -> 1
        dayMinutes <= 49 -> 2
        dayMinutes <= 99 -> 3
        else -> 4
    }
}

/**
 * The resolved timing configuration the engine runs against. Each started
 * block snapshots its planned duration, so changing settings while RUNNING
 * only affects the next block (SPEC §5.3.1: running controls are disabled and
 * the current session keeps the old configuration).
 */
data class FocusConfig(
    val focusMinutes: Int,
    val shortBreakMinutes: Int,
    val longBreakMinutes: Int,
    val roundsBeforeLong: Int,
    val longBreakEnabled: Boolean,
) {
    val focusMs: Long get() = focusMinutes * FocusTime.MINUTE_MS
    val shortBreakMs: Long get() = shortBreakMinutes * FocusTime.MINUTE_MS
    val longBreakMs: Long get() = longBreakMinutes * FocusTime.MINUTE_MS

    companion object {
        val DEFAULT: FocusConfig = FocusConfig(
            focusMinutes = FocusPreset.PRESET_25_5.focusMinutes,
            shortBreakMinutes = FocusPreset.PRESET_25_5.shortBreakMinutes,
            longBreakMinutes = FocusRules.LONG_BREAK_DEFAULT_MINUTES,
            roundsBeforeLong = FocusRules.ROUNDS_DEFAULT,
            longBreakEnabled = true,
        )

        /** Resolve a [FocusSettings] snapshot into a clamped engine config. */
        fun fromSettings(settings: FocusSettings): FocusConfig {
            val preset = FocusPreset.fromId(settings.focusPresetId)
            val focusMinutes = when (preset) {
                FocusPreset.PRESET_25_5 -> FocusPreset.PRESET_25_5.focusMinutes
                FocusPreset.PRESET_50_10 -> FocusPreset.PRESET_50_10.focusMinutes
                FocusPreset.CUSTOM -> FocusRules.clampFocusMinutes(settings.customFocusMin)
            }
            val shortBreakMinutes = when (preset) {
                FocusPreset.PRESET_25_5 -> FocusPreset.PRESET_25_5.shortBreakMinutes
                FocusPreset.PRESET_50_10 -> FocusPreset.PRESET_50_10.shortBreakMinutes
                FocusPreset.CUSTOM -> FocusRules.clampShortBreakMinutes(settings.customShortMin)
            }
            return FocusConfig(
                focusMinutes = focusMinutes,
                shortBreakMinutes = shortBreakMinutes,
                longBreakMinutes = FocusRules.clampLongBreakMinutes(settings.longBreakMin),
                roundsBeforeLong = FocusRules.normalizeRoundsBeforeLong(settings.roundsBeforeLong),
                longBreakEnabled = settings.longBreakEnabled,
            )
        }
    }
}
