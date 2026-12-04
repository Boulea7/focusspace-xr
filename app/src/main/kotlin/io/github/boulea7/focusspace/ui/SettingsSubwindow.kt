package io.github.boulea7.focusspace.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.Text
import io.github.boulea7.focusspace.breath.BreathMode
import io.github.boulea7.focusspace.core.AppLanguage
import io.github.boulea7.focusspace.core.FocusRules
import io.github.boulea7.focusspace.core.WoodfishTimbre
import io.github.boulea7.focusspace.i18n.FocusStrings
import io.github.boulea7.focusspace.i18n.FocusStringsBank
import io.github.boulea7.focusspace.state.FocusController
import io.github.boulea7.focusspace.tokens.FocusTokens
import io.github.boulea7.focusspace.tokens.focusGlassSurface
import io.github.boulea7.focusspace.tokens.focusHitTarget
import kotlin.math.roundToInt

/**
 * Right-side settings Subwindow content (SPEC §6 / §9): language, display &
 * accessibility (reduce transparency / text size / reduce motion), haptics &
 * cue volume, woodfish timbre & scale, breathing defaults, and the destructive
 * clear-stats flow with its own confirmation card (24 dp destructive spacing).
 * All changes go through the single controller and persist immediately.
 */
@Composable
fun SettingsSubwindowContent(
    controller: FocusController,
    haptics: FocusHaptics,
) {
    val state by controller.state.collectAsState()
    val copy = FocusStringsBank.forLocale(state.settings.locale)
    val settings = state.settings

    Column(
        modifier = Modifier
            .width(FocusTokens.SubwindowWidth)
            // Cap the panel height so the vertical scroll always has bounded
            // constraints even if the Subwindow host measures content loosely.
            .heightIn(max = 860.dp)
            .focusGlassSurface(
                shape = RoundedCornerShape(FocusTokens.RadiusWindow),
                fill = FocusTokens.GlassWindowStrong,
                opaque = settings.reduceTransparency,
            )
            .padding(FocusTokens.WindowPadding)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(FocusTokens.Space4),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = copy.settingsTitle,
                fontSize = FocusTokens.TitleSize,
                fontWeight = FocusTokens.WeightBold,
                color = FocusTokens.TextPrimary,
            )
            FocusSecondaryButton(
                text = copy.settingsClose,
                onClick = {
                    haptics.select(settings.hapticsEnabled)
                    controller.closeSettings()
                },
            )
        }

        if (state.clearStatsConfirmOpen) {
            ClearStatsConfirm(copy = copy, haptics = haptics, controller = controller)
            return@Column
        }

        if (state.demoSeedConfirmOpen) {
            DemoSeedConfirm(copy = copy, haptics = haptics, controller = controller)
            return@Column
        }

        SettingsSection(copy.languageSection) {
            FocusSegmented(
                options = AppLanguage.entries,
                selected = settings.locale,
                onSelect = { language ->
                    haptics.select(settings.hapticsEnabled)
                    controller.setLocale(language)
                },
                label = { language ->
                    when (language) {
                        AppLanguage.ZH_CN -> copy.languageZhName
                        AppLanguage.EN_US -> copy.languageEnName
                    }
                },
            )
        }

        SettingsSection(copy.displaySection) {
            SettingSwitchRow(
                label = copy.reduceTransparency,
                checked = settings.reduceTransparency,
                onChange = {
                    haptics.select(settings.hapticsEnabled)
                    controller.setReduceTransparency(it)
                },
            )
            Text(
                text = copy.textScaleLabel,
                fontSize = FocusTokens.MetaSize,
                fontWeight = FocusTokens.WeightSemibold,
                color = FocusTokens.TextSecondary,
            )
            FocusSegmented(
                options = listOf(FocusRules.TEXT_SCALE_STANDARD, FocusRules.TEXT_SCALE_LARGE),
                selected = settings.textScale,
                onSelect = { scale ->
                    haptics.select(settings.hapticsEnabled)
                    controller.setTextScale(scale)
                },
                label = { scale ->
                    if (scale >= FocusRules.TEXT_SCALE_LARGE) copy.textLarge else copy.textStandard
                },
            )
            SettingSwitchRow(
                label = copy.reduceMotion,
                checked = settings.reduceMotion,
                onChange = {
                    haptics.select(settings.hapticsEnabled)
                    controller.setReduceMotion(it)
                },
            )
        }

        SettingsSection(copy.feedbackSection) {
            SettingSwitchRow(
                label = copy.hapticsEnabled,
                checked = settings.hapticsEnabled,
                onChange = { controller.setHapticsEnabled(it) },
            )
            SettingSwitchRow(
                label = copy.cueSoundEnabled,
                checked = settings.cueSoundEnabled,
                onChange = {
                    haptics.select(settings.hapticsEnabled)
                    controller.setCueSoundEnabled(it)
                },
            )
            Text(
                text = copy.cueVolumeLabel,
                fontSize = FocusTokens.MetaSize,
                fontWeight = FocusTokens.WeightSemibold,
                color = FocusTokens.TextSecondary,
            )
            FocusSlider(
                value = settings.cueVolume.toFloat(),
                range = 0f..1f,
                enabled = settings.cueSoundEnabled,
                onValueChange = { controller.setCueVolume(it.toDouble()) },
                keyStep = 0.05f,
                keyStepLarge = 0.10f,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SettingsSection(copy.timbreSection) {
            SettingSwitchRow(
                label = copy.woodfishSoundEnabled,
                checked = settings.woodfishSoundEnabled,
                onChange = {
                    haptics.select(settings.hapticsEnabled)
                    controller.setWoodfishSoundEnabled(it)
                },
            )
            Text(
                text = copy.woodfishTimbreLabel,
                fontSize = FocusTokens.MetaSize,
                fontWeight = FocusTokens.WeightMedium,
                color = FocusTokens.TextSecondary,
            )
            FocusSegmented(
                options = WoodfishTimbre.entries,
                selected = settings.woodfishTimbre,
                onSelect = { timbre ->
                    haptics.select(settings.hapticsEnabled)
                    controller.setTimbre(timbre)
                },
                label = { timbre ->
                    when (timbre) {
                        WoodfishTimbre.CLEAR -> copy.timbreClear
                        WoodfishTimbre.DEEP -> copy.timbreDeep
                        WoodfishTimbre.BELL -> copy.timbreBell
                    }
                },
            )
            Text(
                text = copy.fishScaleLabelSetting,
                fontSize = FocusTokens.MetaSize,
                fontWeight = FocusTokens.WeightSemibold,
                color = FocusTokens.TextSecondary,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                FocusSlider(
                    value = settings.fishScale.toFloat(),
                    range = FocusRules.FISH_SCALE_MIN.toFloat()..FocusRules.FISH_SCALE_MAX.toFloat(),
                    onValueChange = { controller.setFishScale(it.toDouble()) },
                    keyStep = 0.05f,
                    keyStepLarge = 0.10f,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${(settings.fishScale * 100).roundToInt()}%",
                    fontSize = FocusTokens.MetaSize,
                    fontWeight = FocusTokens.WeightSemibold,
                    color = FocusTokens.AccentPressed,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }

        SettingsSection(copy.breathSection) {
            SettingSwitchRow(
                label = copy.breathDefaultEnabled,
                checked = settings.breathEnabledDefault,
                onChange = {
                    haptics.select(settings.hapticsEnabled)
                    controller.setBreathDefaultEnabled(it)
                },
            )
            Text(
                text = copy.breathModeLabelSetting,
                fontSize = FocusTokens.MetaSize,
                fontWeight = FocusTokens.WeightSemibold,
                color = FocusTokens.TextSecondary,
            )
            FocusSegmented(
                options = BreathMode.entries,
                selected = settings.breathMode(),
                onSelect = { mode ->
                    haptics.select(settings.hapticsEnabled)
                    controller.setBreathMode(mode.id)
                },
                label = { mode ->
                    when (mode) {
                        BreathMode.BOX -> copy.breathModeBox
                        BreathMode.FOUR_SEVEN_EIGHT -> copy.breathMode478
                        BreathMode.RESONANT -> copy.breathModeResonant
                    }
                },
            )
        }

        SettingsSection(copy.dataSection) {
            FocusPrimaryButton(
                text = copy.demoSeedButton,
                onClick = {
                    haptics.select(settings.hapticsEnabled)
                    controller.requestDemoSeed()
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = copy.demoSeedHint,
                fontSize = FocusTokens.CaptionSize,
                fontWeight = FocusTokens.WeightMedium,
                color = FocusTokens.TextMuted,
            )
            FocusDangerButton(
                text = copy.clearStats,
                onClick = {
                    haptics.destructive(settings.hapticsEnabled)
                    controller.requestClearStats()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SettingsSection(copy.aboutSection) {
            Text(
                text = copy.aboutBody,
                fontSize = FocusTokens.MetaSize,
                fontWeight = FocusTokens.WeightMedium,
                color = FocusTokens.TextSecondary,
            )
            // Reopen the 5-step first-run coach tour (persisted v2 flag is
            // untouched by replay; finishing/skipping writes it again).
            FocusSecondaryButton(
                text = copy.coachReplay,
                onClick = {
                    haptics.select(settings.hapticsEnabled)
                    controller.replayCoach()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Text(
            text = copy.settingsBackHint,
            fontSize = FocusTokens.CaptionSize,
            fontWeight = FocusTokens.WeightMedium,
            color = FocusTokens.TextMuted,
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FocusTokens.Space3),
    ) {
        Text(
            text = title,
            fontSize = FocusTokens.TitleSmSize,
            fontWeight = FocusTokens.WeightSemibold,
            color = FocusTokens.TextPrimary,
        )
        content()
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FocusTokens.Space3),
    ) {
        Text(
            text = label,
            fontSize = FocusTokens.BodySize,
            fontWeight = FocusTokens.WeightMedium,
            color = FocusTokens.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            modifier = Modifier
                .focusHitTarget()
                .semantics { contentDescription = label },
        )
    }
}

@Composable
private fun ClearStatsConfirm(
    copy: FocusStrings,
    haptics: FocusHaptics,
    controller: FocusController,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FocusTokens.Space4),
    ) {
        Text(
            text = copy.clearStatsConfirmTitle,
            fontSize = FocusTokens.TitleSize,
            fontWeight = FocusTokens.WeightBold,
            color = FocusTokens.DangerInk,
        )
        Text(
            text = copy.clearStatsConfirmBody,
            fontSize = FocusTokens.BodySize,
            fontWeight = FocusTokens.WeightMedium,
            color = FocusTokens.TextSecondary,
        )
        // Destructive action is separated by >= 24 dp from the cancel path.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FocusTokens.DestructiveGap),
        ) {
            FocusSecondaryButton(
                text = copy.clearCancel,
                onClick = {
                    haptics.select(controller.state.value.settings.hapticsEnabled)
                    controller.cancelClearStats()
                },
                modifier = Modifier.weight(1f),
            )
            FocusDangerButton(
                text = copy.clearStatsConfirmButton,
                onClick = {
                    haptics.destructive(controller.state.value.settings.hapticsEnabled)
                    controller.confirmClearStats()
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * Confirmation card for the one-tap 28-day demo seed. It replaces the whole
 * settings body (same modal layer as [ClearStatsConfirm]); the title uses the
 * focus-pressed ink because the action is positive preview content, even
 * though it replaces the current statistics. The cancel path reuses
 * [FocusStrings.clearCancel].
 */
@Composable
private fun DemoSeedConfirm(
    copy: FocusStrings,
    haptics: FocusHaptics,
    controller: FocusController,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FocusTokens.Space4),
    ) {
        Text(
            text = copy.demoSeedConfirmTitle,
            fontSize = FocusTokens.TitleSize,
            fontWeight = FocusTokens.WeightBold,
            color = FocusTokens.AccentPressed,
        )
        Text(
            text = copy.demoSeedConfirmBody,
            fontSize = FocusTokens.BodySize,
            fontWeight = FocusTokens.WeightMedium,
            color = FocusTokens.TextSecondary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FocusTokens.DestructiveGap),
        ) {
            // The two equal-weight buttons share a 312 dp content row; the
            // six-character Chinese confirm label needs tighter horizontal
            // padding than the full-width primary CTA default to stay on one
            // line without clipping.
            val compactButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
            FocusSecondaryButton(
                text = copy.clearCancel,
                onClick = {
                    haptics.select(controller.state.value.settings.hapticsEnabled)
                    controller.cancelDemoSeed()
                },
                modifier = Modifier.weight(1f),
                contentPadding = compactButtonPadding,
            )
            FocusPrimaryButton(
                text = copy.demoSeedConfirmButton,
                onClick = {
                    haptics.select(controller.state.value.settings.hapticsEnabled)
                    controller.confirmDemoSeed()
                },
                modifier = Modifier.weight(1f),
                contentPadding = compactButtonPadding,
            )
        }
    }
}
