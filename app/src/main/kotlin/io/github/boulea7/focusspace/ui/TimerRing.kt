package io.github.boulea7.focusspace.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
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

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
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
                    color = FocusTokens.Accent.copy(alpha = (0.28f + 0.5f * glowAlpha).coerceIn(0f, 1f)),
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
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            if (breath != null) {
                val phaseText = when (breath.phase.labelKey) {
                    "phase_inhale" -> copy.phaseInhale
                    "phase_exhale" -> copy.phaseExhale
                    else -> copy.phaseHold
                }
                Text(
                    text = "$phaseText  ${breath.phaseCountdownSeconds}",
                    fontSize = FocusTokens.TitleSize,
                    fontWeight = FocusTokens.WeightSemibold,
                    color = FocusTokens.AccentPressed,
                    textAlign = TextAlign.Center,
                )
            }
            Text(
                text = frame.label,
                fontSize = FocusTokens.HeroNumberSize,
                fontWeight = FocusTokens.WeightBold,
                color = FocusTokens.TextPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = phaseLabel(copy, state),
                fontSize = FocusTokens.BodySize,
                fontWeight = FocusTokens.WeightMedium,
                color = if (frame.status == PomodoroStatus.PAUSED) FocusTokens.TextMuted else FocusTokens.AccentPressed,
                textAlign = TextAlign.Center,
            )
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
