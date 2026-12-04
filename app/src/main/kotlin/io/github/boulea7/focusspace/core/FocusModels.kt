package io.github.boulea7.focusspace.core

/**
 * Record kind persisted in `focus-log.json` (`kind` field, SPEC §7).
 * Break segments are recorded but never contribute focus minutes / tomatoes.
 */
enum class SessionKind(val id: String) {
    FOCUS("focus"),
    SHORT_BREAK("short_break"),
    LONG_BREAK("long_break"),
    ;

    companion object {
        /** Tolerant parse for persisted values; unknown falls back to [FOCUS]. */
        fun fromId(id: String?): SessionKind =
            entries.firstOrNull { it.id == id } ?: FOCUS
    }
}

/** Woodfish timbre ids (settings key `woodfishTimbre`). */
enum class WoodfishTimbre(val id: String) {
    CLEAR("clear"),
    DEEP("deep"),
    BELL("bell"),
    ;

    companion object {
        val DEFAULT: WoodfishTimbre = CLEAR

        fun fromId(id: String?): WoodfishTimbre =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/**
 * Keyboard `T` timbre cycle (SPEC §5.5.4): CLEAR -> DEEP -> BELL -> CLEAR,
 * following the segmented control's [WoodfishTimbre.entries] order. Pure so
 * the cycle is locked by [io.github.boulea7.focusspace.core.WoodfishTimbreTest].
 */
internal fun nextTimbre(current: WoodfishTimbre): WoodfishTimbre =
    WoodfishTimbre.entries[(WoodfishTimbre.entries.indexOf(current) + 1) % WoodfishTimbre.entries.size]

/**
 * The five mixable soundscape channels (SPEC §5.6 / §7). [id] is both the
 * JSON `soundChannels` key and the SharedPreferences suffix
 * (`sound_<id>_enabled` / `sound_<id>_volume`). Rain is the only channel
 * enabled by default at 40 %; the other four default off at 50 %.
 */
enum class SoundChannel(
    val id: String,
    val defaultEnabled: Boolean,
    val defaultVolume: Double,
) {
    RAIN("rain", true, 0.4),
    BIRDS("birds", false, 0.5),
    WIND("wind", false, 0.5),
    WHITE("white", false, 0.5),
    BROWN("brown", false, 0.5),
    ;

    companion object {
        val IDS: List<String> = entries.map { it.id }

        fun fromId(id: String?): SoundChannel? =
            entries.firstOrNull { it.id == id }

        fun defaultEnabledMap(): Map<String, Boolean> =
            entries.associate { it.id to it.defaultEnabled }

        fun defaultVolumeMap(): Map<String, Double> =
            entries.associate { it.id to it.defaultVolume }
    }
}

/**
 * One persisted focus / break record (SPEC §7 `sessions[]`).
 *
 * @param date local device timezone day key `yyyy-MM-dd`.
 * @param roundIndex focus-block index inside the current long-break cycle (1-based, 1..roundsBeforeLong).
 * @param cycleIndex long-break cycle number (1-based; increments after a long break).
 * @param completed `true` only when the block's active time reached its plan (natural completion).
 * @param soundChannels per-channel volume snapshot at record time (`rain`..`brown`, 0..1).
 * @param fishTaps woodfish taps counted during this block.
 */
data class FocusSession(
    val id: String,
    val date: String,
    val kind: SessionKind,
    val roundIndex: Int,
    val cycleIndex: Int,
    val plannedMinutes: Int,
    val actualSeconds: Int,
    val completed: Boolean,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val soundChannels: Map<String, Double> = emptyMap(),
    val fishTaps: Int = 0,
) {
    /**
     * A focus record contributes minutes / streak / calendar lighting iff it is
     * a focus block with at least 60 active seconds (SPEC §7, Cloudbreath 60 s
     * rule). Sub-60 s early ends stay in the log but never light a day.
     */
    val countsAsFocusMinute: Boolean
        get() = kind == SessionKind.FOCUS && actualSeconds >= FocusRules.MIN_COUNT_SECONDS
}

/**
 * Root document of `filesDir/focusspace/focus-log.json` (`schemaVersion=1`).
 * Fish aggregates are kept per local day key so killing the process preserves
 * today's tap count and best combo.
 */
data class FocusLogData(
    val schemaVersion: Int = CURRENT_SCHEMA,
    val updatedAtEpochMs: Long = 0L,
    val sessions: List<FocusSession> = emptyList(),
    val fishTapsByDate: Map<String, Int> = emptyMap(),
    val bestComboByDate: Map<String, Int> = emptyMap(),
) {
    companion object {
        const val CURRENT_SCHEMA: Int = 1
    }
}
