package io.github.boulea7.focusspace.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.Text
import io.github.boulea7.focusspace.core.FocusPreset
import io.github.boulea7.focusspace.core.FocusRules
import io.github.boulea7.focusspace.core.PomodoroStatus
import io.github.boulea7.focusspace.i18n.FocusStrings
import io.github.boulea7.focusspace.state.FocusController
import io.github.boulea7.focusspace.state.FocusUiState
import io.github.boulea7.focusspace.tokens.FocusTokens
import io.github.boulea7.focusspace.tokens.focusHitTarget
import kotlin.math.roundToInt

/**
 * W1 configuration section (SPEC §5.3): duration presets 25/5 · 50/10 ·
 * custom (1–120 focus / 1–30 short sliders), rounds 2/4/6 before a long break,
 * long-break switch + 5–60 minute length. While a block is active the controls
 * are disabled and the "applies next focus" hint is shown; the running session
 * keeps the snapshot it started with.
 */
@Composable
fun ConfigPanel(
    copy: FocusStrings,
    state: FocusUiState,
    controller: FocusController,
    haptics: FocusHaptics,
    modifier: Modifier = Modifier,
) {
    val settings = state.settings
    val editable = state.frame.status == PomodoroStatus.READY
    val isCustom = settings.focusPresetId == FocusPreset.CUSTOM.id

    FocusSectionCard(title = copy.configTitle, opaque = settings.reduceTransparency, modifier = modifier) {
        Text(
            text = copy.durationLabel,
            fontSize = FocusTokens.MetaSize,
            fontWeight = FocusTokens.WeightSemibold,
            color = FocusTokens.TextSecondary,
        )
        FocusSegmented(
            options = listOf(FocusPreset.PRESET_25_5.id, FocusPreset.PRESET_50_10.id, FocusPreset.CUSTOM.id),
            selected = settings.focusPresetId,
            enabled = editable,
            onSelect = { id ->
                haptics.select(settings.hapticsEnabled)
                controller.selectPreset(id)
            },
            label = { id ->
                when (id) {
                    FocusPreset.PRESET_25_5.id -> copy.preset25
                    FocusPreset.PRESET_50_10.id -> copy.preset50
                    else -> copy.presetCustom
                }
            },
        )

        if (isCustom) {
            ConfigSliderRow(
                label = copy.customFocusLabel,
                valueText = copy.minutesValue(settings.customFocusMin),
                value = settings.customFocusMin.toFloat(),
                range = FocusRules.FOCUS_MIN_MINUTES.toFloat()..FocusRules.FOCUS_MAX_MINUTES.toFloat(),
                enabled = editable,
                onValueChange = { controller.setCustomFocusMin(it.roundToInt()) },
            )
            ConfigSliderRow(
                label = copy.customShortLabel,
                valueText = copy.minutesValue(settings.customShortMin),
                value = settings.customShortMin.toFloat(),
                range = FocusRules.SHORT_BREAK_MIN_MINUTES.toFloat()..FocusRules.SHORT_BREAK_MAX_MINUTES.toFloat(),
                enabled = editable,
                onValueChange = { controller.setCustomShortMin(it.roundToInt()) },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FocusTokens.Space4),
        ) {
            Text(
                text = copy.roundsLabel,
                fontSize = FocusTokens.MetaSize,
                fontWeight = FocusTokens.WeightMedium,
                color = FocusTokens.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            FocusSegmented(
                options = FocusRules.ROUND_OPTIONS,
                selected = settings.roundsBeforeLong,
                enabled = editable,
                modifier = Modifier.weight(1.4f),
                onSelect = { rounds ->
                    haptics.select(settings.hapticsEnabled)
                    controller.setRoundsBeforeLong(rounds)
                },
                label = { rounds -> rounds.toString() },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FocusTokens.Space3),
        ) {
            Switch(
                checked = settings.longBreakEnabled,
                onCheckedChange = { enabled ->
                    haptics.select(settings.hapticsEnabled)
                    controller.setLongBreakEnabled(enabled)
                },
                enabled = editable,
                modifier = Modifier
                    .focusHitTarget()
                    .semantics { contentDescription = copy.longBreakLabel },
            )
            Text(
                text = copy.longBreakLabel,
                fontSize = FocusTokens.BodySize,
                fontWeight = FocusTokens.WeightMedium,
                color = FocusTokens.TextPrimary,
            )
            if (settings.longBreakEnabled) {
                Text(
                    text = copy.longBreakMinutesLabel,
                    fontSize = FocusTokens.MetaSize,
                    color = FocusTokens.TextSecondary,
                    modifier = Modifier.padding(start = FocusTokens.Space2),
                )
                FocusSlider(
                    value = settings.longBreakMin.toFloat(),
                    range = FocusRules.LONG_BREAK_MIN_MINUTES.toFloat()..FocusRules.LONG_BREAK_MAX_MINUTES.toFloat(),
                    enabled = editable,
                    onValueChange = { controller.setLongBreakMin(it.roundToInt()) },
                    keyStep = 1f,
                    keyStepLarge = 5f,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = copy.minutesValue(settings.longBreakMin),
                    fontSize = FocusTokens.MetaSize,
                    fontWeight = FocusTokens.WeightSemibold,
                    color = FocusTokens.AccentPressed,
                )
            }
        }

        if (!editable) {
            Text(
                text = copy.nextSessionHint,
                fontSize = FocusTokens.MetaSize,
                fontWeight = FocusTokens.WeightMedium,
                color = FocusTokens.TextMuted,
            )
        }
    }
}

@Composable
private fun ConfigSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                fontSize = FocusTokens.MetaSize,
                fontWeight = FocusTokens.WeightMedium,
                color = FocusTokens.TextSecondary,
            )
            Text(
                text = valueText,
                fontSize = FocusTokens.BodySize,
                fontWeight = FocusTokens.WeightBold,
                color = FocusTokens.AccentPressed,
            )
        }
        FocusSlider(
            value = value,
            range = range,
            enabled = enabled,
            onValueChange = onValueChange,
            keyStep = 1f,
            keyStepLarge = 5f,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
