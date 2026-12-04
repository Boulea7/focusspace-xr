package io.github.boulea7.focusspace.core

import java.time.LocalDate

/** Glyph family drawn by the achievement badge canvas (no emoji / assets). */
enum class AchievementIcon { FIRST_FOCUS, TOMATO, STREAK, FISH, COMBO }

/** Static definition of one milestone: id, glyph family and raw target. */
data class AchievementDef(
    val id: String,
    val icon: AchievementIcon,
    val target: Int,
)

/**
 * One evaluated badge for the current log. [progress] is the raw metric
 * clamped to `0..target` (so locked tiles show `p/t` and oversized metrics
 * clamp); [unlocked] is `raw >= target` and is what drives the gold palette.
 */
data class Achievement(
    val id: String,
    /** Stable index into [Achievements.DEFINITIONS] / the localized lists. */
    val index: Int,
    val icon: AchievementIcon,
    val target: Int,
    val progress: Int,
    val unlocked: Boolean,
)

/**
 * Deterministic milestone layer derived entirely from the existing
 * [FocusLogData] (sessions + per-day fish aggregates). No new persistence,
 * no Android dependency: the UI only renders the evaluated list and the
 * screenshot tests lock the exact unlocked set for the seeded library.
 *
 * Metrics:
 *  - tomatoes: completed `kind=FOCUS` sessions (natural completion only);
 *  - first focus: any FOCUS session, including an early-ended one;
 *  - streak: [FocusStats.streak] (today-empty-but-yesterday rule, cross-month);
 *  - fish taps: sum of `fishTapsByDate`;
 *  - best combo: max of `bestComboByDate`.
 */
object Achievements {

    const val COUNT: Int = 12

    /** Order is the contract shared with the ZH/EN title/description lists. */
    val DEFINITIONS: List<AchievementDef> = listOf(
        AchievementDef("first_focus", AchievementIcon.FIRST_FOCUS, 1),
        AchievementDef("tomatoes_10", AchievementIcon.TOMATO, 10),
        AchievementDef("tomatoes_50", AchievementIcon.TOMATO, 50),
        AchievementDef("tomatoes_100", AchievementIcon.TOMATO, 100),
        AchievementDef("streak_3", AchievementIcon.STREAK, 3),
        AchievementDef("streak_7", AchievementIcon.STREAK, 7),
        AchievementDef("streak_28", AchievementIcon.STREAK, 28),
        AchievementDef("fish_100", AchievementIcon.FISH, 100),
        AchievementDef("fish_1000", AchievementIcon.FISH, 1_000),
        AchievementDef("fish_10000", AchievementIcon.FISH, 10_000),
        AchievementDef("combo_10", AchievementIcon.COMBO, 10),
        AchievementDef("combo_25", AchievementIcon.COMBO, 25),
    )

    fun evaluate(log: FocusLogData, today: LocalDate): List<Achievement> {
        val completedTomatoes = log.sessions.count {
            it.kind == SessionKind.FOCUS && it.completed
        }
        val firstFocusRaw = if (log.sessions.any { it.kind == SessionKind.FOCUS }) 1 else 0
        val streakRaw = FocusStats.streak(log.sessions, today)
        val totalFishRaw = log.fishTapsByDate.values.sum()
        val bestComboRaw = log.bestComboByDate.values.maxOrNull() ?: 0

        val rawById: Map<String, Int> = mapOf(
            "first_focus" to firstFocusRaw,
            "tomatoes_10" to completedTomatoes,
            "tomatoes_50" to completedTomatoes,
            "tomatoes_100" to completedTomatoes,
            "streak_3" to streakRaw,
            "streak_7" to streakRaw,
            "streak_28" to streakRaw,
            "fish_100" to totalFishRaw,
            "fish_1000" to totalFishRaw,
            "fish_10000" to totalFishRaw,
            "combo_10" to bestComboRaw,
            "combo_25" to bestComboRaw,
        )

        return DEFINITIONS.mapIndexed { index, def ->
            val raw = rawById[def.id] ?: 0
            Achievement(
                id = def.id,
                index = index,
                icon = def.icon,
                target = def.target,
                progress = raw.coerceIn(0, def.target),
                unlocked = raw >= def.target,
            )
        }
    }
}
