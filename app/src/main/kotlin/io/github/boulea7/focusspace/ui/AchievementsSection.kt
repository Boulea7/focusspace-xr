package io.github.boulea7.focusspace.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Text
import io.github.boulea7.focusspace.core.Achievement
import io.github.boulea7.focusspace.core.AchievementIcon
import io.github.boulea7.focusspace.core.Achievements
import io.github.boulea7.focusspace.core.FocusLogData
import io.github.boulea7.focusspace.i18n.FocusStrings
import io.github.boulea7.focusspace.tokens.FocusTokens
import java.time.LocalDate

/**
 * W2 achievement badge wall (candidate #2): twelve deterministic milestones
 * evaluated by [Achievements] from the existing log, rendered as three rows
 * of four self-drawn Canvas badges (no emoji / image assets). Unlocked badges
 * get the warm gold gradient disc with the focus-blue outer ring and
 * semantic glyph colors; locked badges use the warm track disc with a muted
 * glyph and show their `progress/target`. The section is fully static (no
 * animation), so screenshot output is deterministic and reduce-motion safe.
 * All user-visible copy comes from [FocusStrings]; this file contains no CJK
 * string literals.
 */
@Composable
fun AchievementsSection(
    log: FocusLogData,
    today: LocalDate,
    copy: FocusStrings,
    opaque: Boolean,
    modifier: Modifier = Modifier,
) {
    val achievements = remember(log, today) { Achievements.evaluate(log, today) }
    val unlockedCount = achievements.count { it.unlocked }

    FocusSectionCard(
        title = copy.achievementsTitle,
        opaque = opaque,
        modifier = modifier,
    ) {
        Text(
            text = copy.achievementsSummary(unlockedCount, achievements.size),
            fontSize = FocusTokens.CaptionSize,
            fontWeight = FocusTokens.WeightSemibold,
            color = FocusTokens.AccentPressed,
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(BADGE_ROW_GAP_DP.dp),
        ) {
            achievements.chunked(BADGES_PER_ROW).forEach { rowBadges ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(BADGE_ROW_GAP_DP.dp),
                ) {
                    rowBadges.forEach { achievement ->
                        BadgeTile(
                            achievement = achievement,
                            copy = copy,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeTile(
    achievement: Achievement,
    copy: FocusStrings,
    modifier: Modifier = Modifier,
) {
    // ASCII separator only: the I18n CJK-literal gate scans main sources.
    val stateText = if (achievement.unlocked) {
        copy.achievementUnlocked
    } else {
        copy.achievementProgress(achievement.progress, achievement.target)
    }
    val description = copy.achievementDescriptions[achievement.index] + ", " + stateText
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BADGE_TILE_GAP_DP.dp),
    ) {
        Canvas(modifier = Modifier.size(BADGE_CANVAS_SIZE_DP.dp)) {
            drawBadgeDisc(unlocked = achievement.unlocked)
            drawAchievementGlyph(icon = achievement.icon, unlocked = achievement.unlocked)
        }
        Text(
            text = copy.achievementTitles[achievement.index],
            fontSize = FocusTokens.CaptionSize,
            fontWeight = if (achievement.unlocked) {
                FocusTokens.WeightSemibold
            } else {
                FocusTokens.WeightMedium
            },
            color = if (achievement.unlocked) FocusTokens.TextPrimary else FocusTokens.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stateText,
            fontSize = FocusTokens.CaptionSize,
            fontWeight = FocusTokens.WeightSemibold,
            color = if (achievement.unlocked) FocusTokens.SuccessInk else FocusTokens.TextMuted,
            maxLines = 1,
        )
    }
}

/** Gold gradient disc + blue ring when unlocked; faint warm track disc locked. */
private fun DrawScope.drawBadgeDisc(unlocked: Boolean) {
    val ringWidth = BADGE_RING_WIDTH_DP.dp.toPx()
    val radius = minOf(size.width, size.height) / 2f - ringWidth / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    if (unlocked) {
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(FocusTokens.GoldLight, FocusTokens.Gold),
                start = Offset(center.x - radius, center.y - radius),
                end = Offset(center.x + radius, center.y + radius),
            ),
            radius = radius,
            center = center,
        )
        drawCircle(
            color = FocusTokens.AccentPressed,
            radius = radius,
            center = center,
            style = Stroke(width = ringWidth),
        )
    } else {
        drawCircle(color = FocusTokens.Track, radius = radius, center = center)
        drawCircle(
            color = FocusTokens.TextMuted.copy(alpha = LOCKED_RING_ALPHA),
            radius = radius,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

/** Minimal proportional glyphs; every coordinate is a fraction of the canvas. */
private fun DrawScope.drawAchievementGlyph(icon: AchievementIcon, unlocked: Boolean) {
    val s = minOf(size.width, size.height)
    val cx = size.width / 2f
    val cy = size.height / 2f
    val strokeWidth = s * GLYPH_STROKE_FRACTION
    val mutedInk = FocusTokens.TextMuted.copy(alpha = LOCKED_GLYPH_ALPHA)

    when (icon) {
        AchievementIcon.FIRST_FOCUS -> {
            val body = if (unlocked) FocusTokens.DangerInk else mutedInk
            val leaf = if (unlocked) FocusTokens.SuccessInk else mutedInk
            // Small tomato body.
            drawCircle(color = body, radius = s * 0.19f, center = Offset(cx, cy + s * 0.09f))
            // Two leaves on top.
            drawOval(
                color = leaf,
                topLeft = Offset(cx - s * 0.21f, cy - s * 0.21f),
                size = Size(s * 0.17f, s * 0.09f),
            )
            drawOval(
                color = leaf,
                topLeft = Offset(cx + s * 0.04f, cy - s * 0.21f),
                size = Size(s * 0.17f, s * 0.09f),
            )
            drawLine(
                color = leaf,
                start = Offset(cx, cy - s * 0.12f),
                end = Offset(cx, cy - s * 0.02f),
                strokeWidth = strokeWidth * 0.8f,
                cap = StrokeCap.Round,
            )
        }

        AchievementIcon.TOMATO -> {
            val body = if (unlocked) FocusTokens.DangerInk else mutedInk
            val leaf = if (unlocked) FocusTokens.SuccessInk else mutedInk
            val bodyRadius = s * 0.25f
            val bodyCenter = Offset(cx, cy + s * 0.06f)
            drawCircle(color = body, radius = bodyRadius, center = bodyCenter)
            val topY = bodyCenter.y - bodyRadius
            drawLine(
                color = leaf,
                start = Offset(cx, topY + s * 0.02f),
                end = Offset(cx, topY - s * 0.10f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
            drawOval(
                color = leaf,
                topLeft = Offset(cx + s * 0.01f, topY - s * 0.13f),
                size = Size(s * 0.16f, s * 0.08f),
            )
        }

        AchievementIcon.STREAK -> {
            val ink = if (unlocked) FocusTokens.WoodDeep else mutedInk
            val flame = Path().apply {
                moveTo(cx, cy - s * 0.30f)
                lineTo(cx + s * 0.15f, cy - s * 0.09f)
                lineTo(cx + s * 0.09f, cy + s * 0.01f)
                lineTo(cx + s * 0.20f, cy + s * 0.13f)
                lineTo(cx + s * 0.08f, cy + s * 0.26f)
                lineTo(cx - s * 0.08f, cy + s * 0.26f)
                lineTo(cx - s * 0.20f, cy + s * 0.13f)
                lineTo(cx - s * 0.09f, cy + s * 0.01f)
                lineTo(cx - s * 0.15f, cy - s * 0.09f)
                close()
            }
            drawPath(
                path = flame,
                color = ink,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        AchievementIcon.FISH -> {
            val bodyInk = if (unlocked) FocusTokens.WoodDeep else mutedInk
            val slitInk = if (unlocked) FocusTokens.GoldLight else mutedInk
            // Elliptical fish body.
            drawOval(
                color = bodyInk,
                topLeft = Offset(cx - s * 0.27f, cy - s * 0.15f),
                size = Size(s * 0.44f, s * 0.30f),
            )
            // Triangular tail.
            val tail = Path().apply {
                moveTo(cx + s * 0.15f, cy)
                lineTo(cx + s * 0.34f, cy - s * 0.16f)
                lineTo(cx + s * 0.34f, cy + s * 0.16f)
                close()
            }
            drawPath(path = tail, color = bodyInk)
            // Carved mouth slit + eye, echoing WoodfishPad's fish language.
            drawLine(
                color = slitInk,
                start = Offset(cx - s * 0.17f, cy + s * 0.03f),
                end = Offset(cx + s * 0.05f, cy + s * 0.03f),
                strokeWidth = s * 0.045f,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = slitInk,
                radius = s * 0.026f,
                center = Offset(cx - s * 0.15f, cy - s * 0.05f),
            )
        }

        AchievementIcon.COMBO -> {
            val ink = if (unlocked) FocusTokens.AccentPressed else mutedInk
            val bolt = Path().apply {
                moveTo(cx + s * 0.07f, cy - s * 0.30f)
                lineTo(cx - s * 0.15f, cy + s * 0.03f)
                lineTo(cx + s * 0.01f, cy + s * 0.03f)
                lineTo(cx - s * 0.07f, cy + s * 0.30f)
                lineTo(cx + s * 0.16f, cy - s * 0.06f)
                lineTo(cx + s * 0.00f, cy - s * 0.06f)
                close()
            }
            drawPath(path = bolt, color = ink)
        }
    }
}

private const val BADGES_PER_ROW: Int = 4
private const val BADGE_CANVAS_SIZE_DP: Int = 46
private const val BADGE_ROW_GAP_DP: Int = 10
private const val BADGE_TILE_GAP_DP: Int = 4
private const val BADGE_RING_WIDTH_DP: Int = 2
private const val GLYPH_STROKE_FRACTION: Float = 0.06f
private const val LOCKED_GLYPH_ALPHA: Float = 0.55f
private const val LOCKED_RING_ALPHA: Float = 0.22f
