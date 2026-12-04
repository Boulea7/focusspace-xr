package io.github.boulea7.focusspace.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.LocalDisableAlpha
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.SliderColors
import com.pico.spatial.ui.design.SliderDefaults
import com.pico.spatial.ui.design.Text
import io.github.boulea7.focusspace.tokens.FocusTokens
import io.github.boulea7.focusspace.tokens.focusCardSurface
import io.github.boulea7.focusspace.tokens.focusHitTarget
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.ui.input.key.onKeyEvent

/** A titled glass card used for each W1 section (config / fish / soundscape). */
@Composable
fun FocusSectionCard(
    title: String,
    opaque: Boolean,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .focusCardSurface(shape = RoundedCornerShape(FocusTokens.RadiusPanel), opaque = opaque)
            .padding(FocusTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(FocusTokens.Space4),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                fontSize = FocusTokens.TitleSmSize,
                fontWeight = FocusTokens.WeightSemibold,
                color = FocusTokens.TextPrimary,
            )
            if (trailing != null) trailing()
        }
        content()
    }
}

/** Primary filled CTA (focus blue, white text), always >= 60 dp tall. */
@Composable
fun FocusPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: @Composable (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = FocusTokens.ButtonMinHeight)
            .focusHitTarget(),
        shape = RoundedCornerShape(FocusTokens.RadiusControl),
        colors = ButtonDefaults.buttonColors(
            containerColor = FocusTokens.Accent,
            contentColor = FocusTokens.TextOnAccent,
        ),
        contentPadding = contentPadding,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FocusTokens.Space2),
        ) {
            if (leading != null) leading()
            Text(
                text = text,
                fontSize = FocusTokens.BodySize,
                fontWeight = FocusTokens.WeightSemibold,
                color = FocusTokens.TextOnAccent,
                maxLines = 1,
            )
        }
    }
}

/** Secondary glass button with warm ink text. */
@Composable
fun FocusSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = FocusTokens.GlassInput,
    contentColor: Color = FocusTokens.TextPrimary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = FocusTokens.ButtonMinHeight)
            .focusHitTarget(),
        shape = RoundedCornerShape(FocusTokens.RadiusControl),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        contentPadding = contentPadding,
    ) {
        Text(
            text = text,
            fontSize = FocusTokens.BodySize,
            fontWeight = FocusTokens.WeightMedium,
            color = contentColor,
            maxLines = 1,
        )
    }
}

/** Soft-red destructive button (used for "End and record" / "Clear everything"). */
@Composable
fun FocusDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FocusSecondaryButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = FocusTokens.DangerSoft,
        contentColor = FocusTokens.DangerInk,
    )
}

/**
 * Branded colors for one segmented chip in its four interaction states.
 *
 * The PICO design [Button] paints the whole button (fill + label) with
 * `LocalDisableAlpha` (default 0.3) when `enabled = false`; over the warm glass
 * card that crushed the locked preset chips to near-invisible (the selected
 * "25 / 5" chip became pale blue with washed-out white text). [FocusSegmented]
 * therefore supplies `LocalDisableAlpha = 1f` and picks explicit locked colors
 * that keep WCAG AA contrast: the selected locked chip uses brand-deep ink on
 * the pale brand-soft fill (~6:1), and unselected locked chips use
 * [FocusTokens.TextSecondary] instead of the 30%-alpha primary ink.
 */
private data class SegmentedChipColors(val container: Color, val content: Color)

@Composable
private fun segmentedChipColors(isSelected: Boolean, enabled: Boolean): SegmentedChipColors = when {
    isSelected && enabled -> SegmentedChipColors(FocusTokens.Accent, FocusTokens.TextOnAccent)
    isSelected -> SegmentedChipColors(FocusTokens.AccentSoft, FocusTokens.AccentPressed)
    enabled -> SegmentedChipColors(FocusTokens.GlassInput, FocusTokens.TextPrimary)
    else -> SegmentedChipColors(FocusTokens.GlassInput, FocusTokens.TextSecondary)
}

/**
 * Button-based segmented control (the PICO design `SegmentControls` low-level
 * DSL is avoided for stable compilation; each item is a PICO [Button] with the
 * system spatial hover / pinch chain). Every item has a >= 60 dp hit target and
 * exposes its selected state in semantics.
 */
@Composable
fun <T> FocusSegmented(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // Neutralise the PICO Button's 0.3 disabled-layer alpha; locked chips get
    // explicit AA-readable colors from [segmentedChipColors] instead.
    CompositionLocalProvider(LocalDisableAlpha provides 1f) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FocusTokens.Space2),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val chipColors = segmentedChipColors(isSelected = isSelected, enabled = enabled)
                Button(
                    onClick = { onSelect(option) },
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = FocusTokens.HitMin)
                        .focusHitTarget()
                        .semantics {
                            // Use the key explicitly: the composable's `selected` parameter
                            // would otherwise shadow the SemanticsPropertyReceiver.selected.
                            this[SemanticsProperties.Selected] = isSelected
                        },
                    shape = RoundedCornerShape(FocusTokens.RadiusControl),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = chipColors.container,
                        contentColor = chipColors.content,
                    ),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = label(option),
                        fontSize = FocusTokens.MetaSize,
                        fontWeight = if (isSelected) FocusTokens.WeightSemibold else FocusTokens.WeightMedium,
                        color = chipColors.content,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Branded colors for the PICO [Slider] on the warm white liquid-glass cards.
 * The library defaults are tuned for dark spatial surfaces (a near-grey rail
 * and no brand progress), which rendered as a ghost bar in the store frames.
 * Enabled sliders get the focus-blue fill over the warm hairline rail and a
 * white thumb; disabled sliders (an off sound channel) keep a legible warm-grey
 * rail/fill and a near-white thumb instead of the brand blue, so the off state
 * reads without the control disappearing.
 */
@Composable
private fun focusSliderColors(enabled: Boolean): SliderColors =
    if (enabled) {
        SliderDefaults.sliderColors(
            trackColor = FocusTokens.SliderTrack,
            progressColor = FocusTokens.Accent,
            progressHighColor = FocusTokens.AccentPressed,
            thumbColor = Color.White,
            thumbHighColor = Color.White,
            segmentDotColor = FocusTokens.SliderTrack,
        )
    } else {
        SliderDefaults.sliderColors(
            trackColor = FocusTokens.SliderTrack,
            progressColor = FocusTokens.SliderDisabledFill,
            progressHighColor = FocusTokens.TextMuted,
            thumbColor = FocusTokens.SliderDisabledThumb,
            thumbHighColor = Color.White,
            segmentDotColor = FocusTokens.SliderTrack,
        )
    }

/**
 * Themed slider with keyboard arrow adjustment (±[keyStep], Shift ×[keyStepLarge]).
 * The PICO Slider also provides its own spatial drag / ray interaction.
 */
@Composable
fun FocusSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: () -> Unit = {},
    keyStep: Float = 1f,
    keyStepLarge: Float = 5f,
) {
    Slider(
        value = value.coerceIn(range),
        onValueChange = onValueChange,
        modifier = modifier
            .heightIn(min = FocusTokens.SliderMinHeight)
            .onKeyEvent { event ->
                val native = event.nativeKeyEvent
                if (native.action != AndroidKeyEvent.ACTION_DOWN) return@onKeyEvent false
                val step = if (native.isShiftPressed) keyStepLarge else keyStep
                when (native.keyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT, AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                        onValueChange((value + step).coerceIn(range))
                        true
                    }

                    AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                        onValueChange((value - step).coerceIn(range))
                        true
                    }

                    else -> false
                }
            },
        valueRange = range,
        onValueChangeFinished = onValueChangeFinished,
        enabled = enabled,
        colors = focusSliderColors(enabled),
    )
}

/** Small inline metric label + value pair used in cards / stats. */
@Composable
fun FocusMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = FocusTokens.TextPrimary,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FocusTokens.Space2),
    ) {
        Text(
            text = value,
            fontSize = FocusTokens.DisplaySize,
            fontWeight = FocusTokens.WeightBold,
            color = valueColor,
            maxLines = 1,
        )
        Text(
            text = label,
            fontSize = FocusTokens.MetaSize,
            fontWeight = FocusTokens.WeightMedium,
            color = FocusTokens.TextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

/** A 60 dp icon-only square button built on PICO Button (used for +/- steppers). */
@Composable
fun FocusSquareButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = FocusTokens.GlassInput,
    contentColor: Color = FocusTokens.TextPrimary,
    content: @Composable () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .size(FocusTokens.HitMin)
            .focusHitTarget()
            // The visual glyph (e.g. "A−") is decorative; the caller-supplied
            // localized [label] is the accessible name (SPEC §5.6 / CE-010).
            .semantics { contentDescription = label },
        shape = RoundedCornerShape(FocusTokens.RadiusControl),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        contentPadding = PaddingValues(0.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

/**
 * Subtle bottom fade for a scroll column / lazy list: a vertical gradient from
 * transparent to the opaque panel surface, pinned to the scroll viewport's
 * bottom edge (usually via `Modifier.align(Alignment.BottomCenter)` inside the
 * wrapping Box). Content that continues below the fold fades out instead of
 * being hard-clipped, so the column reads as scrollable. The overlay draws no
 * pointer input, so scroll / pinch gestures pass through.
 *
 * Extracted from the W1 FocusDesk private implementation so the three W1 scroll
 * columns and the W2 statistics LazyColumn share one fade language.
 */
@Composable
fun ScrollBottomFade(
    modifier: Modifier = Modifier,
    heightDp: Dp = 24.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp)
            .background(
                // Three-stop warm-surface fade: transparent at the content edge,
                // a half-strength surface mid-band, full SolidSurface at the
                // pinned bottom. The stronger 40 dp W1 usage keeps scrolled
                // glyphs out of the fade band (glass P1-2).
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.55f to FocusTokens.SolidSurface.copy(alpha = 0.55f),
                    1f to FocusTokens.SolidSurface,
                ),
            ),
    )
}
