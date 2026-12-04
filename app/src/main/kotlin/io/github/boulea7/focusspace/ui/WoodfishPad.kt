package io.github.boulea7.focusspace.ui

import android.os.SystemClock as AndroidClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import io.github.boulea7.focusspace.core.FocusRules
import io.github.boulea7.focusspace.core.WoodfishTimbre
import io.github.boulea7.focusspace.i18n.FocusStrings
import io.github.boulea7.focusspace.state.FocusController
import io.github.boulea7.focusspace.state.FocusUiState
import io.github.boulea7.focusspace.tokens.FocusTokens
import io.github.boulea7.focusspace.tokens.focusCardSurface
import io.github.boulea7.focusspace.tokens.focusHitTarget
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

/**
 * One strike's effect burst. [origin] is the real pointer landing in the fish
 * Canvas coordinate space (SPEC §5.5.2: the warm-gold halo and 6–8 particles
 * spread from the strike point); null (keyboard K / non-Compose pinch) falls
 * back to the Canvas centre.
 */
private data class FishBurst(
    val id: Int,
    val bornMs: Long,
    val enhanced: Boolean,
    val origin: Offset?,
)

/**
 * Pure origin selection for a burst: a real strike landing wins; otherwise the
 * effect centres on the Canvas. Extracted so the visual-logic contract is
 * JVM-testable without Compose rendering.
 */
internal fun burstCenter(origin: Offset?, canvasCenter: Offset): Offset =
    origin ?: canvasCenter

/**
 * W1's largest interactive piece (SPEC §5.5): an original warm-wood Canvas
 * wooden fish. Gaze hover + pinch (the PICO spatial chain drives
 * [clickable]), controller ray trigger, global `K` or focused `Space` all route
 * through [FocusController.tapWoodfish]; each tap produces the fixed five
 * feedbacks (synthesised sound, 180 ms rebound, gold ring + particles, short
 * haptic, count + 2 s combo). Rapid taps restart the rebound and add bursts
 * without queueing; counts never drop.
 */
@Composable
fun WoodfishPad(
    copy: FocusStrings,
    state: FocusUiState,
    controller: FocusController,
    haptics: FocusHaptics,
    modifier: Modifier = Modifier,
    // Base diameter of the hero fish before the persisted 0.8-1.4 scale and
    // the 216..460 dp coerce. The single-column desk uses the 340 dp default;
    // the W1 wide right column passes a compact 216 dp base plus a tighter
    // [verticalSpacing] and the compact tuning rows ([compactTuning]=true) so
    // the count row, full fish, gaze hint, the 木鱼音效 switch, the three
    // timbres and the A− / percent / A+ / slider row all stay in the card; the
    // right column scrolls and its 40 dp bottom fade backs the fold instead of
    // removing the rows.
    fishBaseSize: Dp = 340.dp,
    // Vertical rhythm between the card's sections. The standalone / narrow
    // hosts keep the 16 dp token; the wide in-desk hero passes 10 dp so the
    // compact card's rows keep a tight rhythm.
    verticalSpacing: Dp = FocusTokens.Space4,
    // When false the timbre FocusSegmented row and the A− / percentage / A+ /
    // slider scale row are omitted. Both controls are also duplicated in the
    // Settings subwindow (timbre section + fish-size slider). The wide W1
    // first-screen hero passes true together with [compactTuning] so the
    // production default wide card carries the same three-timbre + scale row
    // as the head path (SPEC §5.5.4 / §5.5). The narrow column and the
    // standalone screenshot hosts keep the default true / compactTuning=false
    // layout unchanged.
    showTuningControls: Boolean = true,
    // Compact tuning typography for the wide 216 dp hero: the scale percentage
    // drops to CaptionSize; the timbre segmented row stays a single
    // three-chip row and the row rhythm follows the caller's [verticalSpacing].
    // The standalone close-up / sound-toggle / narrow hosts leave this false.
    compactTuning: Boolean = false,
    // Test-only framing anchor attached to the timbre segmented row so the
    // store controls frame can scroll the 音色 / 缩放 controls into view.
    controlsAnchorModifier: Modifier = Modifier,
) {
    val settings = state.settings
    val reduceMotion = settings.reduceMotion
    val todayTaps = state.stats.todayFishTaps
    val combo = state.fishComboDisplay

    val rebound = remember { Animatable(1f) }
    val rise = remember { Animatable(0f) }
    val bursts = remember { mutableStateListOf<FishBurst>() }
    var nowMs by remember { mutableLongStateOf(AndroidClock.uptimeMillis()) }
    var burstSeq by remember { mutableIntStateOf(0) }
    // Last Compose pointer landing on the fish (fish-local coordinates). The
    // tap detector below records it on press; the burst effect consumes and
    // clears it so keyboard K / non-Compose pinch bursts fall back to centre.
    var lastTapOrigin by remember { mutableStateOf<Offset?>(null) }
    val density = LocalDensity.current
    val risePx = with(density) { 46.dp.toPx() }

    // Frame clock for the ~500 ms halo / particle lifetimes; runs at ~60 Hz and
    // only publishes a new clock while bursts are alive.
    LaunchedEffect(Unit) {
        while (true) {
            if (bursts.isNotEmpty()) {
                nowMs = AndroidClock.uptimeMillis()
                bursts.removeAll { nowMs - it.bornMs > FocusTokens.HaloLifetimeMs + 60L }
            }
            delay(16)
        }
    }

    // One rebound + floating "+1" + burst per tap sequence (new tap cancels/restarts).
    LaunchedEffect(state.fishTapSeq) {
        if (state.fishTapSeq == 0L) return@LaunchedEffect
        haptics.fishTap(settings.hapticsEnabled)
        val enhanced = state.fishComboDisplay >= 5
        // Consume the recorded landing; null for keyboard / spatial paths that
        // do not produce a Compose pointer event -> burst centres on the fish.
        val tapOrigin = lastTapOrigin
        lastTapOrigin = null
        bursts.add(
            FishBurst(
                id = ++burstSeq,
                bornMs = AndroidClock.uptimeMillis(),
                enhanced = enhanced,
                origin = tapOrigin,
            ),
        )
        while (bursts.size > 14) bursts.removeAt(0)

        rise.snapTo(0f)
        rise.animateTo(1f, tween(durationMillis = FocusTokens.FishReboundMs, easing = FastOutSlowInEasing))

        rebound.snapTo(1f)
        if (reduceMotion) {
            rebound.animateTo(0.96f, tween(FocusTokens.FishReboundReducedMs / 2, easing = LinearEasing))
            rebound.animateTo(1f, tween(FocusTokens.FishReboundReducedMs / 2, easing = LinearEasing))
        } else {
            rebound.animateTo(0.94f, tween(72, easing = FastOutSlowInEasing))
            rebound.animateTo(1f, tween(FocusTokens.FishReboundMs - 72, easing = FastOutSlowInEasing))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .focusCardSurface(shape = RoundedCornerShape(FocusTokens.RadiusPanel), opaque = settings.reduceTransparency)
            .padding(FocusTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Count + combo row.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = copy.fishToday(todayTaps),
                fontSize = FocusTokens.TitleSize,
                fontWeight = FocusTokens.WeightBold,
                color = FocusTokens.TextPrimary,
            )
            if (combo >= 2) {
                ComboBadge(text = copy.fishComboFloat(combo), enhanced = combo >= 5)
            } else {
                Text(
                    text = copy.fishTotal(state.stats.totalFishTaps),
                    fontSize = FocusTokens.MetaSize,
                    fontWeight = FocusTokens.WeightMedium,
                    color = FocusTokens.TextMuted,
                )
            }
        }

        // The big interactive fish; the container wraps the scaled fish size so
        // the 0.8–1.4 scale range never clips or overlaps the controls below.
        Box(
            modifier = Modifier
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val baseSize = fishBaseSize
            // The wide first-screen hero passes 216..240 dp; the standalone /
            // narrow hosts pass 340 dp. The floor stays at 216 dp (store framing
            // redline) while the persisted 0.8–1.4 scale is applied on top.
            val fishSize = (baseSize * settings.fishScale.toFloat()).coerceIn(216.dp, 460.dp)

            Box(
                modifier = Modifier
                    .size(fishSize)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoom, _ ->
                            if (zoom != 1f) controller.zoomFishScale(zoom)
                        }
                    }
                    // Records the real strike landing so the halo/particles
                    // spread from the tapped point (SPEC §5.5.2). This detector
                    // only stores the offset; tap counting stays in .clickable.
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = { offset -> lastTapOrigin = offset },
                        )
                    }
                    .spatialHoverEffect()
                    .clickable(
                        role = Role.Button,
                        onClick = { controller.tapWoodfish() },
                    )
                    .semantics {
                        contentDescription = copy.fishTapDesc(todayTaps)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawFishEffects(bursts, nowMs, reduceMotion)
                    scale(rebound.value, rebound.value, pivot = center) {
                        drawWoodfishBody()
                    }
                }

                // Floating "+1" rises and fades with each tap. Uses the deep wood
                // ink (>= 4.5:1 on the warm glass card); Gold stays an effect
                // color for rings/particles/badge washes only.
                if (state.fishTapSeq > 0L) {
                    Text(
                        text = copy.fishPlusOne,
                        fontSize = FocusTokens.TitleSize,
                        fontWeight = FocusTokens.WeightBold,
                        color = FocusTokens.WoodDeep,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .graphicsLayer {
                                translationY = -risePx * rise.value
                                alpha = 1f - rise.value
                            },
                    )
                }
            }
        }

        Text(
            text = copy.fishHint,
            fontSize = FocusTokens.MetaSize,
            fontWeight = FocusTokens.WeightMedium,
            color = FocusTokens.TextMuted,
            textAlign = TextAlign.Center,
        )

        // One-tap woodfish mute (persisted; mirrors the settings row). The
        // count / combo / animation path is untouched when the sound is off.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FocusTokens.GapMin),
        ) {
            Text(
                text = copy.woodfishSoundEnabled,
                fontSize = FocusTokens.BodySize,
                fontWeight = FocusTokens.WeightMedium,
                color = FocusTokens.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = settings.woodfishSoundEnabled,
                onCheckedChange = { enabled ->
                    haptics.select(settings.hapticsEnabled)
                    controller.setWoodfishSoundEnabled(enabled)
                },
                modifier = Modifier
                    .focusHitTarget()
                    .semantics { contentDescription = copy.woodfishSoundEnabled },
            )
        }

        // Timbre and scale tuning rows. The wide in-desk hero composes the same
        // block in compact mode ([compactTuning]=true, Caption percentage,
        // caller vertical rhythm); the standalone / narrow hosts render the
        // full-size block with compactTuning=false. The same controls also live
        // in SettingsSubwindow (timbre / fish-size sections).
        if (showTuningControls) {
            // Three timbres. The segmented Row keeps all three chips on one
            // line (weighted) in every host; controlsAnchorModifier re-mounts
            // the FISH_CONTROLS scroll anchor on this exact row.
            FocusSegmented(
                options = WoodfishTimbre.entries,
                selected = settings.woodfishTimbre,
                onSelect = { timbre ->
                    haptics.select(settings.hapticsEnabled)
                    controller.setTimbre(timbre)
                },
                modifier = controlsAnchorModifier,
                label = { timbre ->
                    when (timbre) {
                        WoodfishTimbre.CLEAR -> copy.timbreClear
                        WoodfishTimbre.DEEP -> copy.timbreDeep
                        WoodfishTimbre.BELL -> copy.timbreBell
                    }
                },
            )

            // Scale equivalent path: A− / percentage / A+ / slider / [ ].
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FocusTokens.GapMin),
            ) {
                FocusSquareButton(
                    label = copy.fishScaleMinusDesc,
                    onClick = {
                        haptics.select(settings.hapticsEnabled)
                        controller.adjustFishScale(-0.05)
                    },
                ) {
                    // The "A−" glyph is pure visual shorthand; the button's
                    // contentDescription carries the localized 缩小木鱼 label,
                    // so clear the glyph's own text from the accessibility tree.
                    Text(
                        "A−",
                        fontSize = FocusTokens.BodySize,
                        fontWeight = FocusTokens.WeightBold,
                        color = FocusTokens.TextPrimary,
                        modifier = Modifier.clearAndSetSemantics { },
                    )
                }
                Text(
                    text = "${(settings.fishScale * 100).roundToInt()}%",
                    // Compact wide hero uses the 13 sp caption metric so the
                    // A− / percent / A+ / slider row keeps one tight line at
                    // the 216 dp card width; standalone / narrow keep MetaSize.
                    fontSize = if (compactTuning) FocusTokens.CaptionSize else FocusTokens.MetaSize,
                    fontWeight = FocusTokens.WeightSemibold,
                    color = FocusTokens.TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                FocusSquareButton(
                    label = copy.fishScalePlusDesc,
                    onClick = {
                        haptics.select(settings.hapticsEnabled)
                        controller.adjustFishScale(0.05)
                    },
                ) {
                    // Same as the A− glyph: the localized 放大木鱼 description
                    // is the accessible name; the visual "A+" stays silent.
                    Text(
                        "A+",
                        fontSize = FocusTokens.BodySize,
                        fontWeight = FocusTokens.WeightBold,
                        color = FocusTokens.TextPrimary,
                        modifier = Modifier.clearAndSetSemantics { },
                    )
                }
                FocusSlider(
                    value = settings.fishScale.toFloat(),
                    range = FocusRules.FISH_SCALE_MIN.toFloat()..FocusRules.FISH_SCALE_MAX.toFloat(),
                    onValueChange = { controller.setFishScale(it.toDouble()) },
                    keyStep = 0.05f,
                    keyStepLarge = 0.10f,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ComboBadge(text: String, enhanced: Boolean) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(text) {
        scale.snapTo(1.25f)
        scale.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
    }
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .clip(RoundedCornerShape(FocusTokens.RadiusPill))
            .background(if (enhanced) FocusTokens.Gold.copy(alpha = 0.28f) else FocusTokens.GoldSoft)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .focusHitTarget(),
    ) {
        Text(
            text = text,
            fontSize = FocusTokens.BodySize,
            fontWeight = FocusTokens.WeightBold,
            color = FocusTokens.WoodDeep,
        )
    }
}

/** Gold expanding ring + 7 light particles per burst; reduced motion = one alpha flash. */
private fun DrawScope.drawFishEffects(
    bursts: List<FishBurst>,
    nowMs: Long,
    reduceMotion: Boolean,
) {
    val canvasCenter = center
    val baseR = minOf(size.width, size.height) * 0.30f
    for (burst in bursts) {
        // Each burst spreads from its real strike landing; null origins (keyboard
        // / non-Compose pinch) keep the historical canvas-centre behaviour.
        val c = burstCenter(burst.origin, canvasCenter)
        val t = ((nowMs - burst.bornMs) / FocusTokens.HaloLifetimeMs.toFloat()).coerceIn(0f, 1f)
        if (reduceMotion) {
            drawCircle(
                color = FocusTokens.Gold.copy(alpha = (1f - t) * 0.35f),
                radius = baseR * 1.05f,
                center = c,
            )
            continue
        }
        val strength = if (burst.enhanced) 1.35f else 1f
        // Expanding halo ring.
        val ringRadius = baseR * (0.72f + 0.62f * t) * strength.coerceAtMost(1.25f)
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(FocusTokens.GoldLight, FocusTokens.Gold, FocusTokens.GoldLight),
                center = c,
            ),
            radius = ringRadius,
            center = c,
            style = Stroke(width = (7f * (1f - t) + 2f) * (if (burst.enhanced) 1.3f else 1f), cap = StrokeCap.Round),
            alpha = (1f - t) * 0.85f,
        )
        // 7 radiating particles.
        val particleCount = 7
        for (i in 0 until particleCount) {
            val angle = (i.toFloat() / particleCount) * 2f * Math.PI.toFloat() + burst.id * 0.7f
            val dist = baseR * (0.55f + 1.05f * t) * strength
            val px = c.x + cos(angle) * dist
            val py = c.y + sin(angle) * dist
            val particleRadius = (5.5f * (1f - t) + 1.5f) * (if (burst.enhanced) 1.25f else 1f)
            drawCircle(
                color = if (i % 2 == 0) FocusTokens.GoldLight else FocusTokens.Gold,
                radius = particleRadius,
                center = Offset(px, py),
                alpha = (1f - t),
            )
        }
    }
}

/**
 * Original warm-wood wooden-fish shape: a rounded wooden drum body with a
 * vertical wood gradient, grain arcs, a carved mouth slit and a soft highlight.
 * Drawn in the Canvas coordinate space; the caller applies the rebound scale.
 */
private fun DrawScope.drawWoodfishBody() {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f + h * 0.02f
    val bodyW = w * 0.86f
    val bodyH = h * 0.70f
    val left = cx - bodyW / 2f
    val top = cy - bodyH / 2f
    val bodySize = Size(bodyW, bodyH)

    // Warm contact shadow.
    drawOval(
        color = Color(0x336E4525),
        topLeft = Offset(cx - bodyW * 0.46f, top + bodyH * 0.86f),
        size = Size(bodyW * 0.92f, bodyH * 0.20f),
    )

    // Main wooden body with the original warm gradient.
    drawOval(
        brush = FocusTokens.WoodBrush,
        topLeft = Offset(left, top),
        size = bodySize,
    )

    // Wood grain arcs (dark warm lines, low alpha).
    val grainColor = FocusTokens.WoodDeep.copy(alpha = 0.28f)
    for (i in 1..4) {
        val inset = bodyW * (0.10f + i * 0.075f)
        drawArc(
            color = grainColor,
            startAngle = 205f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(left + inset * 0.5f, top + bodyH * (0.10f + i * 0.05f)),
            size = Size(bodyW - inset, bodyH * (0.80f - i * 0.08f)),
            style = Stroke(width = w * 0.008f, cap = StrokeCap.Round),
        )
    }

    // Upper-left softbox highlight.
    drawArc(
        color = Color.White.copy(alpha = 0.50f),
        startAngle = 205f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(left + bodyW * 0.10f, top + bodyH * 0.08f),
        size = Size(bodyW * 0.80f, bodyH * 0.62f),
        style = Stroke(width = w * 0.022f, cap = StrokeCap.Round),
    )

    // Carved mouth slit (the signature muyu opening) with a warm inner edge.
    val slitY = cy + bodyH * 0.16f
    val slitStart = Offset(cx - bodyW * 0.30f, slitY)
    val slitEnd = Offset(cx + bodyW * 0.30f, slitY - bodyH * 0.02f)
    drawLine(
        color = FocusTokens.WoodSlit,
        start = slitStart,
        end = slitEnd,
        strokeWidth = w * 0.055f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = FocusTokens.WoodLight.copy(alpha = 0.55f),
        start = Offset(slitStart.x, slitStart.y - w * 0.028f),
        end = Offset(slitEnd.x, slitEnd.y - w * 0.028f),
        strokeWidth = w * 0.014f,
        cap = StrokeCap.Round,
    )

    // Small carved rim around the slit (two short end notches).
    drawCircle(
        color = FocusTokens.WoodDeep.copy(alpha = 0.5f),
        radius = w * 0.020f,
        center = slitStart,
    )
    drawCircle(
        color = FocusTokens.WoodDeep.copy(alpha = 0.5f),
        radius = w * 0.020f,
        center = slitEnd,
    )
}
