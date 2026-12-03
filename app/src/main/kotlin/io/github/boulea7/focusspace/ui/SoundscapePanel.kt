package io.github.boulea7.focusspace.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.Text
import io.github.boulea7.focusspace.core.SoundChannel
import io.github.boulea7.focusspace.i18n.FocusStrings
import io.github.boulea7.focusspace.state.FocusController
import io.github.boulea7.focusspace.state.FocusUiState
import io.github.boulea7.focusspace.tokens.FocusTokens
import io.github.boulea7.focusspace.tokens.focusHitTarget
import kotlin.math.roundToInt

/**
 * Five-channel mix panel (SPEC §5.6): rain / forest birds / wind (CC0 OGG) and
 * white / brown (synthesised WAV). Each row has a self-drawn glyph, localized
 * name, a >= 60 dp PICO [Switch] and a volume slider that is only enabled while
 * the channel is on. Channels mix freely; volume drag applies live to the
 * MediaPlayer and persists on every change.
 */
@Composable
fun SoundscapePanel(
    copy: FocusStrings,
    state: FocusUiState,
    controller: FocusController,
    haptics: FocusHaptics,
    modifier: Modifier = Modifier,
) {
    val settings = state.settings
    FocusSectionCard(title = copy.soundTitle, opaque = settings.reduceTransparency, modifier = modifier) {
        Text(
            text = copy.soundHint,
            fontSize = FocusTokens.MetaSize,
            fontWeight = FocusTokens.WeightMedium,
            color = FocusTokens.TextMuted,
        )
        SoundChannel.entries.forEachIndexed { index, channel ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(FocusTokens.Hairline),
                )
            }
            val channelName = channelName(copy, channel)
            val channelPercent = (settings.soundVolume(channel) * 100).roundToInt()
            ChannelRow(
                channel = channel,
                name = channelName,
                switchDesc = copy.channelSwitchDesc(channelName),
                volumeDesc = copy.channelVolumeDesc(channelName, channelPercent),
                enabled = settings.soundEnabled(channel),
                volume = settings.soundVolume(channel),
                onToggle = { enabled ->
                    haptics.select(settings.hapticsEnabled)
                    controller.setSoundChannelEnabled(channel, enabled)
                },
                onVolume = { value -> controller.setSoundChannelVolume(channel, value) },
            )
        }
    }
}

@Composable
private fun ChannelRow(
    channel: SoundChannel,
    name: String,
    switchDesc: String,
    volumeDesc: String,
    enabled: Boolean,
    volume: Double,
    onToggle: (Boolean) -> Unit,
    onVolume: (Double) -> Unit,
) {
    val percent = (volume * 100).roundToInt()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FocusTokens.GapMin),
    ) {
        ChannelGlyph(
            channel = channel,
            tint = if (enabled) FocusTokens.Accent else FocusTokens.TextMuted,
            iconSize = 26.dp,
        )
        Text(
            text = name,
            fontSize = FocusTokens.BodySize,
            fontWeight = FocusTokens.WeightMedium,
            color = FocusTokens.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            // Flexible name column: grows with the localized label (and the
            // large-text scale) instead of clipping at a fixed 92 dp width; the
            // slider below takes the remaining space and shrinks.
            modifier = Modifier.widthIn(min = 88.dp),
        )
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            modifier = Modifier
                .focusHitTarget()
                .semantics { contentDescription = switchDesc },
        )
        FocusSlider(
            value = volume.toFloat(),
            range = 0f..1f,
            enabled = enabled,
            onValueChange = { onVolume(it.toDouble()) },
            keyStep = 0.05f,
            keyStepLarge = 0.10f,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = volumeDesc },
        )
        Text(
            text = "$percent%",
            fontSize = FocusTokens.MetaSize,
            fontWeight = FocusTokens.WeightSemibold,
            color = if (enabled) FocusTokens.AccentPressed else FocusTokens.TextMuted,
            textAlign = TextAlign.End,
            modifier = Modifier.width(46.dp),
        )
    }
}

fun channelName(copy: FocusStrings, channel: SoundChannel): String = when (channel) {
    SoundChannel.RAIN -> copy.channelRain
    SoundChannel.BIRDS -> copy.channelBirds
    SoundChannel.WIND -> copy.channelWind
    SoundChannel.WHITE -> copy.channelWhite
    SoundChannel.BROWN -> copy.channelBrown
}
