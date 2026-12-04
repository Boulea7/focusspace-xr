package io.github.boulea7.focusspace.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import io.github.boulea7.focusspace.breath.BreathMotion
import io.github.boulea7.focusspace.core.PomodoroStatus
import io.github.boulea7.focusspace.core.SessionKind
import io.github.boulea7.focusspace.i18n.FocusStrings
import io.github.boulea7.focusspace.state.FocusUiState
import io.github.boulea7.focusspace.tokens.FocusTokens

/**
 * Central timing ring (SPEC §5.4 / §5.8). The ring fill and `mm:ss` are pure
 * functions of the engine [io.github.boulea7.focusspace.core.TimerFrame]; the
 * 200 ms tick only redraws. Fill is elapsed progress (empty at start, full ring
 * at natural completion). When the optional breathing guide is active during a
 * break, an inner phase ring scales / brightens via the vendored
 * [BreathMotion] envelope and the phase label + countdown replace the phase
 * line; the break countdown stays visible and independent.
 */
@Composable
fun TimerRing(
    copy: FocusStrings,
    state: FocusUiState,
    modifier: Modifier = Modifier,
) {
    val frame = state.frame
    val reduceMotion = state.settings.reduceMotion
    val breath = state.breathFrame

    // The W1 wide column uses a compact 224 dp ring. When the breathing
    // guide is active the centre carries a fourth (phase) line plus the inner
    // breath ring, so tighten only the centre typography / spacing there;
    // colours and ring proportions (stroke widths, 0.60 breath radius) are
    // untouched. The default 286 dp ring keeps the original metrics.
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val compactBreath = breath != null && maxHeight < COMPACT_RING_MAX_HEIGHT_DP.dp
        val numberSize = if (compactBreath) COMPACT_NUMBER_SIZE_SP.sp else FocusTokens.HeroNumberSize
        val statusSize = if (compactBreath) FocusTokens.MetaSize else FocusTokens.BodySize
        val textGap = if (compactBreath) 4.dp else 6.dp

        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val diameter = minOf(size.width, size.height) - stroke
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            val radius = diameter / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Warm-grey track (a light hairline track, never a dark border).
            drawArc(
                color = FocusTokens.Track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )

            // Elapsed progress arc with the focus-blue gradient.
            val progress = frame.elapsedProgress.toFloat().coerceIn(0f, 1f)
            if (progress > 0.001f) {
                val progressBrush = Brush.sweepGradient(
                    colors = listOf(FocusTokens.Accent, FocusTokens.AccentPressed, FocusTokens.Accent),
                    center = center,
                )
                drawArc(
                    brush = progressBrush,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }

            // Breathing phase ring driven by the vendored pure envelope.
            if (breath != null) {
                val fullness = BreathMotion.fullness(breath.phase, breath.phaseProgress, reduceMotion)
                val motionScale = BreathMotion.scale(fullness, reduceMotion).toFloat()
                val glowAlpha = BreathMotion.glowAlpha(fullness).toFloat()
                val breathRadius = radius * 0.60f * (0.94f + (motionScale - 0.88f) * 0.9f)
                val breathStroke = 9.dp.toPx()
                drawCircle(
                    color = FocusTokens.Accent.copy(alpha = (0.22f + 0.33f * glowAlpha).coerceIn(0f, 1f)),
                    radius = breathRadius,
                    center = center,
                    style = Stroke(width = breathStroke, cap = StrokeCap.Round),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            FocusTokens.AccentSoft.copy(alpha = 0.55f * glowAlpha),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = breathRadius + breathStroke,
                    ),
                    radius = breathRadius + breathStroke,
                    center = center,
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(textGap),
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            if (breath != null) {
                val phaseText = when (breath.phase.labelKey) {
                    "phase_inhale" -> copy.phaseInhale
                    "phase_exhale" -> copy.phaseExhale
                    else -> copy.phaseHold
                }
                Text(
                    text = "$phaseText · ${breath.phaseCountdownSeconds}",
                    fontSize = FocusTokens.MetaSize,
                    fontWeight = FocusTokens.WeightMedium,
                    color = FocusTokens.TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
            Text(
                text = frame.label,
                fontSize = numberSize,
                fontWeight = FocusTokens.WeightBold,
                color = FocusTokens.TextPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = phaseLabel(copy, state),
                fontSize = statusSize,
                fontWeight = FocusTokens.WeightMedium,
                color = if (frame.status == PomodoroStatus.PAUSED) FocusTokens.TextMuted else FocusTokens.AccentPressed,
                textAlign = TextAlign.Center,
            )
            // While the breathing guide is active the round label is moved out
            // of the ring centre to the break title row in FocusDesk; in the
            // ordinary focus / paused states it remains the fourth ring line.
            if (breath == null) {
                Text(
                    text = copy.roundLabel(frame.roundIndex, state.settings.roundsBeforeLong),
                    fontSize = FocusTokens.MetaSize,
                    fontWeight = FocusTokens.WeightMedium,
                    color = FocusTokens.TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Compact-ring threshold (dp): the W1 wide column ring is 224 dp. */
private const val COMPACT_RING_MAX_HEIGHT_DP = 260

/** Reduced countdown numeral size for the compact breathing ring (sp). */
private const val COMPACT_NUMBER_SIZE_SP = 38

/** Localized phase line for the ring. */
fun phaseLabel(copy: FocusStrings, state: FocusUiState): String {
    val frame = state.frame
    return when (frame.status) {
        PomodoroStatus.READY -> copy.phaseReady
        PomodoroStatus.PAUSED -> copy.phasePaused
        PomodoroStatus.RUNNING -> when (frame.kind) {
            SessionKind.FOCUS -> copy.phaseFocus
            SessionKind.SHORT_BREAK -> copy.phaseShortBreak
            SessionKind.LONG_BREAK -> copy.phaseLongBreak
            null -> copy.phaseReady
        }
    }
}
