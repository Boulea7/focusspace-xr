package io.github.boulea7.focusspace.ui

import android.os.Bundle
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.filled.Gear
import com.pico.spatial.ui.design.icons.filled.Grid
import com.pico.spatial.ui.design.icons.filled.Lock
import com.pico.spatial.ui.design.icons.outlined.Check
import com.pico.spatial.ui.design.windows.Subwindow
import com.pico.spatial.ui.design.windows.SubwindowPlacement
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.platform.ViewPoint
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import io.github.boulea7.focusspace.breath.BreathMode
import io.github.boulea7.focusspace.core.FocusPreset
import io.github.boulea7.focusspace.core.PomodoroStatus
import io.github.boulea7.focusspace.core.SessionKind
import io.github.boulea7.focusspace.core.nextTimbre
import io.github.boulea7.focusspace.i18n.FocusStrings
import io.github.boulea7.focusspace.i18n.FocusStringsBank
import io.github.boulea7.focusspace.state.FocusController
import io.github.boulea7.focusspace.state.StageSignal
import io.github.boulea7.focusspace.tokens.FocusTokens
import io.github.boulea7.focusspace.tokens.focusCardSurface
import io.github.boulea7.focusspace.tokens.focusGlassSurface
import io.github.boulea7.focusspace.tokens.focusHitTarget

/**
 * W1 Focus Desk — the single main console (SPEC §5.2 / §6 IA). Top bar
 * (brand · stats · language · settings), scrollable configuration / ring /
 * woodfish / soundscape sections, and a pinned bottom CTA so the primary action
 * is always reachable at every allowed window size. Hosts the settings
 * Subwindow, the end-confirm and completion overlays, the Augment capsule and
 * the global keyboard map (K fish · T timbre · S stats · G settings ·
 * [ ] scale · Esc back).
 */
@Composable
fun FocusDesk(controller: FocusController, rootModifier: Modifier = Modifier) {
    val state by controller.state.collectAsState()
    val copy = FocusStringsBank.forLocale(state.settings.locale)
    val haptics = rememberFocusHaptics()
    val navigator = LocalSpatialNavigator.current
    val isRtl = false
    val followPoints = setOf(ViewPoint.Front, if (isRtl) ViewPoint.Right else ViewPoint.Left)

    // Let the Activity back router close the independently hosted W2.
    DisposableEffect(navigator) {
        controller.statsCloseAction = {
            runCatching {
                navigator.closeWindowContainer(
                    FocusController.FOCUS_STATS_WINDOW_ID,
                    FocusController.FOCUS_STATS_WINDOW_ID,
                )
            }
            controller.onStatsClosed()
        }
        onDispose { controller.statsCloseAction = null }
    }

    // Stage transition haptics (audio cues are played by the controller).
    LaunchedEffect(state.signalSeq) {
        if (state.signalSeq == 0L) return@LaunchedEffect
        when (state.signal) {
            is StageSignal.FocusCompleted -> haptics.success(state.settings.hapticsEnabled)
            else -> haptics.select(state.settings.hapticsEnabled)
        }
    }

    fun openStatsWindow() {
        haptics.select(state.settings.hapticsEnabled)
        runCatching {
            navigator.openWindowContainer(
                FocusController.FOCUS_STATS_WINDOW_ID,
                FocusController.FOCUS_STATS_WINDOW_ID,
                Bundle(),
            )
        }
        controller.onStatsOpened()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(rootModifier)
            .onKeyEvent { event ->
                val native = event.nativeKeyEvent
                if (native.action != AndroidKeyEvent.ACTION_DOWN) return@onKeyEvent false
                // Ignore key auto-repeat: a held Space/Enter must not bounce the
                // timer through READY/RUNNING/PAUSED or retrigger haptics, and a
                // held K must not flood woodfish taps.
                if (native.repeatCount != 0) return@onKeyEvent false
                // While a modal layer is open the root shortcuts stay dormant so
                // the topmost card / Subwindow owns the key chain (SPEC §5.9).
                // The flag covers every modal: end-confirm / completion /
                // Settings / clear-stats / demo-seed confirm cards.
                val modalOpen = state.confirmEndOpen ||
                    state.completion != null ||
                    state.settingsOpen ||
                    state.clearStatsConfirmOpen ||
                    state.demoSeedConfirmOpen
                // Key-code -> intent mapping (including the modal guard) is the
                // tested pure [routeDeskKey]; this layer only fires the wiring.
                when (routeDeskKey(native.keyCode, modalOpen)) {
                    DeskKeyIntent.FISH_TAP -> {
                        controller.tapWoodfish()
                        true
                    }

                    DeskKeyIntent.CYCLE_TIMBRE -> {
                        // Cycle the three woodfish timbres (SPEC §5.5.4); the
                        // controller previews one tap on switch. The router
                        // keeps this dormant while a modal owns the key chain.
                        controller.setTimbre(nextTimbre(state.settings.woodfishTimbre))
                        true
                    }

                    DeskKeyIntent.OPEN_STATS -> {
                        openStatsWindow()
                        true
                    }

                    DeskKeyIntent.OPEN_SETTINGS -> {
                        haptics.select(state.settings.hapticsEnabled)
                        controller.openSettings()
                        true
                    }

                    DeskKeyIntent.BACK -> {
                        // Esc always routes through the controller priority chain.
                        controller.handleBack()
                        true
                    }

                    DeskKeyIntent.SCALE_DOWN -> {
                        controller.adjustFishScale(-0.05)
                        true
                    }

                    DeskKeyIntent.SCALE_UP -> {
                        controller.adjustFishScale(0.05)
                        true
                    }

                    DeskKeyIntent.TOGGLE_PRIMARY -> {
                        // A focused overlay button already consumes Space/Enter in
                        // the bubble phase; here we only guard the global action.
                        primaryAction(controller, state, haptics)
                        true
                    }

                    DeskKeyIntent.NONE -> false
                }
            },
    ) {
        // ---- Main glass console ----
        // The exact console tree is extracted into [FocusDeskContent] so the
        // JVM screenshot tests render it without the Spatial navigator local /
        // window hosts; this call site keeps the production wiring unchanged.
        FocusDeskContent(
            controller = controller,
            haptics = haptics,
            onOpenStats = { openStatsWindow() },
            onToggleLocale = {
                haptics.select(state.settings.hapticsEnabled)
                controller.toggleLocale()
            },
            onOpenSettings = {
                haptics.select(state.settings.hapticsEnabled)
                controller.openSettings()
            },
        )

        // ---- End-session confirmation card ----
        if (state.confirmEndOpen) {
            ConfirmEndOverlay(copy = copy, state = state, controller = controller, haptics = haptics)
        }

        // ---- Natural completion panel ----
        if (state.completion != null) {
            CompletionOverlay(copy = copy, state = state, controller = controller, haptics = haptics)
        }

        // ---- Settings Subwindow ----
        if (state.settingsOpen) {
            Subwindow(
                followViewpoints = followPoints,
                placement = SubwindowPlacement.Right,
                focusable = true,
            ) {
                SettingsSubwindowContent(controller = controller, haptics = haptics)
            }
        }

        // ---- Augment capsule ----
        Augment(
            anchor = NormalizedPoint3D.Bottom,
            alignment = AugmentContentAlignment.TopCenter,
            offset = DpOffset3D(x = 0.dp, y = (-20).dp, z = 24.dp),
            followViewpoints = followPoints,
            cornerRadius = FocusTokens.RadiusPill,
            enableMaterialBackground = !state.settings.reduceTransparency,
        ) {
            Row(
                modifier = Modifier
                    .focusGlassSurface(
                        shape = RoundedCornerShape(FocusTokens.RadiusPill),
                        fill = FocusTokens.GlassPill,
                        opaque = state.settings.reduceTransparency,
                    )
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FocusTokens.GapMin),
            ) {
                Text(
                    text = capsuleStatus(copy, state),
                    fontSize = FocusTokens.MetaSize,
                    fontWeight = FocusTokens.WeightMedium,
                    color = FocusTokens.TextSecondary,
                )
                Button(
                    onClick = {
                        haptics.select(state.settings.hapticsEnabled)
                        controller.toggleLocale()
                    },
                    modifier = Modifier.focusHitTarget(),
                    shape = RoundedCornerShape(FocusTokens.RadiusPill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FocusTokens.AccentSoft,
                        contentColor = FocusTokens.AccentPressed,
                    ),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = if (state.settings.locale == io.github.boulea7.focusspace.core.AppLanguage.ZH_CN) {
                            copy.langLabelEnglish
                        } else {
                            copy.langLabelChinese
                        },
                        fontSize = FocusTokens.MetaSize,
                        fontWeight = FocusTokens.WeightBold,
                    )
                }
            }
        }
    }
}

/**
 * Test-only framing anchors for the store screenshots. The screenshot host
 * asks the scroll column to align a section card to a fixed inset below the
 * scroll viewport top after the first layout, so ZH/EN frames (whose
 * ConfigPanel line metrics differ) land on identical geometry instead of
 * relying on locale-fragile fixed pixel offsets.
 */
internal enum class DeskScrollAnchor { TIMER_CARD, FISH_CARD, FISH_CONTROLS }

/**
 * Minimum glass-inner content width (dp) for the W1 dual-column console.
 * The 1120x720 production default yields 1048 dp of content width (12 dp
 * outer padding + 24 dp window padding on each side) -> dual column; the
 * 880x600 minimum window yields 808 dp -> the original single scroll column.
 */
private const val WIDE_LAYOUT_MIN_CONTENT_DP = 900

/** Height of the bottom scroll-edge fade in dp. The W1 fade is strengthened
 *  to a 40 dp three-stop gradient so the break anchor inset band only covers
 *  blank surface (glass P1-2 residual glyph). */
private const val SCROLL_FADE_HEIGHT_DP = 40

/**
 * Wide right-column hero fish base in dp. The compact timbre + scale rows are
 * embedded in the same card with [WIDE_FISH_VERTICAL_SPACING_DP] rhythm and
 * [WoodfishPad]'s compactTuning typography; 216 dp is the store-framing floor
 * and keeps the fish dominant while the right column scrolls (its 40 dp bottom
 * fade backs the fold instead of removing the rows).
 */
private const val WIDE_FISH_BASE_DP = 216

/** Tighter internal rhythm for the compact wide fish card. */
private const val WIDE_FISH_VERTICAL_SPACING_DP = 10

/**
 * Extra space after the wide WoodfishPad card (outside its surface) so the
 * following Soundscape card starts below the visible scroll viewport at
 * scroll=0; the outer column's own [FocusTokens.SectionGap] is added on top.
 */
private const val WIDE_FISH_CARD_BOTTOM_GAP_DP = 20

/**
 * Measured anchor / viewport coordinates for one scroll column. The screenshot
 * framing attaches [anchorModifier] to the section card (or its controls row)
 * and [viewportModifier] to the scrolling column; [DeskAnchorAlignment] then
 * aligns the anchor to a fixed inset below the viewport top after layout.
 */
private class DeskAnchorHost {
    var anchorCoords by mutableStateOf<LayoutCoordinates?>(null)
    var viewportCoords by mutableStateOf<LayoutCoordinates?>(null)

    val anchorModifier: Modifier
        get() = Modifier.onGloballyPositioned { anchorCoords = it }

    val viewportModifier: Modifier
        get() = Modifier.onGloballyPositioned { viewportCoords = it }
}

/**
 * Aligns [host]'s anchor inside [scrollState]'s viewport to [insetDp] below
 * the viewport top, using the same formula as the original single-column
 * framing: `target = visualTop + scrollValue - insetPx`, clamped to the scroll
 * range, and only scrolls when the target actually changes. When [enabled] is
 * false (no anchor requested, e.g. the production-default overview frame) no
 * anchor is attached and the scroll state stays at its initial position.
 */
@Composable
private fun DeskAnchorAlignment(
    scrollState: ScrollState,
    host: DeskAnchorHost,
    insetDp: Int,
    enabled: Boolean,
) {
    val density = LocalDensity.current
    val anchorCoords = host.anchorCoords
    val viewportCoords = host.viewportCoords
    LaunchedEffect(enabled, scrollState, insetDp, anchorCoords, viewportCoords) {
        if (!enabled) return@LaunchedEffect
        val anchor = anchorCoords ?: return@LaunchedEffect
        val viewport = viewportCoords ?: return@LaunchedEffect
        val insetPx = with(density) { insetDp.dp.toPx() }.roundToInt()
        // Current visual top of the anchor inside the scroll viewport; the plain
        // verticalScroll column translates content by -scrollState.value, so the
        // anchor's natural content offset is visualTop + scrollValue.
        val visualTop = anchor.positionInRoot().y - viewport.positionInRoot().y
        val target = (visualTop + scrollState.value - insetPx)
            .roundToInt()
            .coerceIn(0, scrollState.maxValue)
        if (target != scrollState.value) scrollState.scrollTo(target)
    }
}

/**
 * The exact interior tree of the W1 MainPlanarWindow glass panel: the top
 * bar, the fixed first-run [CoachTourCard] (when `state.coachVisible`), the
 * scrollable configuration / timer-ring / woodfish / soundscape sections and
 * the pinned bottom CTA. It deliberately contains no Spatial SDK
 * window host (`Subwindow` / `Augment` / `WindowContainer`) and reads no
 * Spatial CompositionLocal, so the JVM screenshot tests can render the real
 * tree under Robolectric with sample [FocusController] state and empty action
 * lambdas. Production [FocusDesk] calls this with its real navigator-backed
 * callbacks; behavior is unchanged.
 *
 * [initialScrollYPx] seeds the narrow fallback scroll column (pixels at the
 * test density) so store frames can land on the timer / woodfish / mixer
 * sections; the production call uses the default top position. At glass-inner
 * content width >= [WIDE_LAYOUT_MIN_CONTENT_DP] the middle area renders two
 * independent scroll columns (timer-first left, woodfish-first right); below
 * that breakpoint it keeps the original single column. [anchorSection] /
 * [anchorTopInsetDp] optionally re-align the named section after layout for
 * locale-independent store framing (screenshot tests only; per-column hosts).
 */
@Composable
internal fun FocusDeskContent(
    controller: FocusController,
    haptics: FocusHaptics,
    onOpenStats: () -> Unit,
    onToggleLocale: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    initialScrollYPx: Int = 0,
    anchorSection: DeskScrollAnchor? = null,
    anchorTopInsetDp: Int = 16,
) {
    val state by controller.state.collectAsState()
    val copy = FocusStringsBank.forLocale(state.settings.locale)
    // The narrow fallback keeps the original single column and its seeded
    // initial scroll; the wide layout has two independent columns. With no
    // anchor requested (production-default overview) all three stay at 0.
    val narrowScrollState = rememberScrollState(initial = initialScrollYPx)
    val leftScrollState = rememberScrollState()
    val rightScrollState = rememberScrollState()
    val narrowAnchorHost = remember { DeskAnchorHost() }
    val leftTimerAnchorHost = remember { DeskAnchorHost() }
    val rightFishAnchorHost = remember { DeskAnchorHost() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp)
            .focusGlassSurface(
                shape = RoundedCornerShape(FocusTokens.RadiusWindow),
                fill = FocusTokens.GlassWindow,
                opaque = state.settings.reduceTransparency,
            )
            .padding(FocusTokens.WindowPadding),
        verticalArrangement = Arrangement.spacedBy(FocusTokens.SectionGap),
    ) {
        TopBar(
            copy = copy,
            statsOpen = state.statsOpen,
            langLabel = if (state.settings.locale == io.github.boulea7.focusspace.core.AppLanguage.ZH_CN) {
                copy.langLabelEnglish
            } else {
                copy.langLabelChinese
            },
            onOpenStats = onOpenStats,
            onToggleLocale = onToggleLocale,
            onOpenSettings = onOpenSettings,
        )

        // First-run 5-step coach tour. It lives in the fixed outer column
        // (outside both scroll columns) so the whole card is visible at the
        // 1120x720 default and the 880x600 minimum with scroll=0 (onboarding
        // F1); the weighted middle area simply shrinks around it.
        if (state.coachVisible) {
            CoachTourCard(
                copy = copy,
                state = state,
                controller = controller,
                haptics = haptics,
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            // maxWidth is the glass-inner content width: 1048 dp at the
            // 1120x720 production default, 808 dp at the 880x600 minimum.
            val wide = maxWidth >= WIDE_LAYOUT_MIN_CONTENT_DP.dp
            // Preset / round controls are locked whenever a session is active
            // (RUNNING or PAUSED); the wide first screen swaps the tall config
            // card for a one-row locked summary so the left column ends inside
            // the 480 dp scroll viewport at scroll=0.
            val configEditable = state.frame.status == PomodoroStatus.READY
            if (wide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(FocusTokens.SectionGap),
                ) {
                    // Left console column: recovery banner, then the timer ring
                    // BEFORE configuration so the complete ring (arc / time /
                    // phase / round) sits inside the ~480 dp first viewport at
                    // scroll=0 - the roadshow first-screen composition. The
                    // scrolling column is wrapped so the bottom fade can overlay
                    // its viewport edge without affecting scroll geometry.
                    Box(
                        modifier = Modifier
                            .weight(1.05f)
                            .fillMaxHeight(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(leftScrollState)
                                .then(
                                    if (anchorSection == DeskScrollAnchor.TIMER_CARD) {
                                        leftTimerAnchorHost.viewportModifier
                                    } else {
                                        Modifier
                                    },
                                ),
                            verticalArrangement = Arrangement.spacedBy(FocusTokens.SectionGap),
                        ) {
                            val recoveryCode = state.recoveryCode
                            if (recoveryCode != null) {
                                RecoveryBanner(code = recoveryCode, copy = copy, onDismiss = controller::dismissRecoveryBanner)
                            }

                            TimerSection(
                                copy = copy,
                                state = state,
                                controller = controller,
                                haptics = haptics,
                                // 224-240 dp is the sanctioned compact range; 240 keeps
                                // the four-line break/breath ring legible while the
                                // whole card stays inside the ~480 dp first viewport.
                                ringHeight = 240.dp,
                                cardModifier = if (anchorSection == DeskScrollAnchor.TIMER_CARD) {
                                    leftTimerAnchorHost.anchorModifier
                                } else {
                                    Modifier
                                },
                            )

                            if (configEditable) {
                                ConfigPanel(copy = copy, state = state, controller = controller, haptics = haptics)
                            } else {
                                LockedConfigSummary(copy = copy, state = state)
                                // One-row today progress from the same stats
                                // snapshot the W2 KPI tiles read (todayMinutes /
                                // todayTomatoes); no new state or persistence.
                                TodayFocusSummary(copy = copy, state = state)
                            }
                        }
                        ScrollBottomFade(
                            modifier = Modifier.align(Alignment.BottomCenter),
                            heightDp = SCROLL_FADE_HEIGHT_DP.dp,
                        )
                    }

                    // Right console column: the woodfish hero at a compact
                    // 216 dp base with 10 dp section rhythm and the compact
                    // three-timbre segmented row + A− / percent / A+ / slider
                    // scale row restored inside the production wide card
                    // (compactTuning: Caption percentage, tight rhythm), so
                    // the store fish-controls frame and the head path render
                    // the same controls. The card is taller than the scroll
                    // viewport at scroll=0; the column scrolls and the 40 dp
                    // bottom fade softens the fold instead of dropping the
                    // rows. The extra bottom gap pushes the Soundscape card
                    // below the fold; the same controls also remain in the
                    // narrow / standalone hosts and in SettingsSubwindow.
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rightScrollState)
                                .then(
                                    if (anchorSection == DeskScrollAnchor.FISH_CARD ||
                                        anchorSection == DeskScrollAnchor.FISH_CONTROLS
                                    ) {
                                        rightFishAnchorHost.viewportModifier
                                    } else {
                                        Modifier
                                    },
                                ),
                            verticalArrangement = Arrangement.spacedBy(FocusTokens.SectionGap),
                        ) {
                            WoodfishPad(
                                copy = copy,
                                state = state,
                                controller = controller,
                                haptics = haptics,
                                fishBaseSize = WIDE_FISH_BASE_DP.dp,
                                verticalSpacing = WIDE_FISH_VERTICAL_SPACING_DP.dp,
                                // The production wide hero and the test frames
                                // all compose the compact tuning block now; the
                                // FISH_CONTROLS anchor attaches to the timbre
                                // row via controlsAnchorModifier below.
                                showTuningControls = true,
                                compactTuning = true,
                                modifier = Modifier
                                    .padding(bottom = WIDE_FISH_CARD_BOTTOM_GAP_DP.dp)
                                    .then(
                                        if (anchorSection == DeskScrollAnchor.FISH_CARD) {
                                            rightFishAnchorHost.anchorModifier
                                        } else {
                                            Modifier
                                        },
                                    ),
                                controlsAnchorModifier = if (anchorSection == DeskScrollAnchor.FISH_CONTROLS) {
                                    rightFishAnchorHost.anchorModifier
                                } else {
                                    Modifier
                                },
                            )

                            SoundscapePanel(copy = copy, state = state, controller = controller, haptics = haptics)

                            Text(
                                text = copy.keyboardHint,
                                fontSize = FocusTokens.CaptionSize,
                                fontWeight = FocusTokens.WeightMedium,
                                color = FocusTokens.TextMuted,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        ScrollBottomFade(
                            modifier = Modifier.align(Alignment.BottomCenter),
                            heightDp = SCROLL_FADE_HEIGHT_DP.dp,
                        )
                    }
                }

                DeskAnchorAlignment(
                    scrollState = leftScrollState,
                    host = leftTimerAnchorHost,
                    insetDp = anchorTopInsetDp,
                    enabled = anchorSection == DeskScrollAnchor.TIMER_CARD,
                )
                DeskAnchorAlignment(
                    scrollState = rightScrollState,
                    host = rightFishAnchorHost,
                    insetDp = anchorTopInsetDp,
                    enabled = anchorSection == DeskScrollAnchor.FISH_CARD ||
                        anchorSection == DeskScrollAnchor.FISH_CONTROLS,
                )
            } else {
                // Narrow fallback (880x600 minimum): the original single scroll
                // column with the original section order and anchor math. The
                // layout itself is unchanged; only the bottom fade overlay is
                // added so scrolled content reads as scrollable at the edge.
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(narrowScrollState)
                            .then(narrowAnchorHost.viewportModifier),
                        verticalArrangement = Arrangement.spacedBy(FocusTokens.SectionGap),
                    ) {
                        val recoveryCode = state.recoveryCode
                        if (recoveryCode != null) {
                            RecoveryBanner(code = recoveryCode, copy = copy, onDismiss = controller::dismissRecoveryBanner)
                        }

                        ConfigPanel(copy = copy, state = state, controller = controller, haptics = haptics)

                        TimerSection(
                            copy = copy,
                            state = state,
                            controller = controller,
                            haptics = haptics,
                            cardModifier = if (anchorSection == DeskScrollAnchor.TIMER_CARD) {
                                narrowAnchorHost.anchorModifier
                            } else {
                                Modifier
                            },
                        )

                        WoodfishPad(
                            copy = copy,
                            state = state,
                            controller = controller,
                            haptics = haptics,
                            modifier = if (anchorSection == DeskScrollAnchor.FISH_CARD) {
                                narrowAnchorHost.anchorModifier
                            } else {
                                Modifier
                            },
                            controlsAnchorModifier = if (anchorSection == DeskScrollAnchor.FISH_CONTROLS) {
                                narrowAnchorHost.anchorModifier
                            } else {
                                Modifier
                            },
                        )

                        SoundscapePanel(copy = copy, state = state, controller = controller, haptics = haptics)

                        Text(
                            text = copy.keyboardHint,
                            fontSize = FocusTokens.CaptionSize,
                            fontWeight = FocusTokens.WeightMedium,
                            color = FocusTokens.TextMuted,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    ScrollBottomFade(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        heightDp = SCROLL_FADE_HEIGHT_DP.dp,
                    )
                }

                DeskAnchorAlignment(
                    scrollState = narrowScrollState,
                    host = narrowAnchorHost,
                    insetDp = anchorTopInsetDp,
                    enabled = anchorSection != null,
                )
            }
        }

        BottomControlBar(copy = copy, state = state, controller = controller, haptics = haptics)
    }
}

private fun primaryAction(
    controller: FocusController,
    state: io.github.boulea7.focusspace.state.FocusUiState,
    haptics: FocusHaptics,
) {
    when (state.frame.status) {
        PomodoroStatus.READY -> {
            haptics.commit(state.settings.hapticsEnabled)
            controller.startFocus()
        }

        PomodoroStatus.RUNNING -> {
            haptics.commit(state.settings.hapticsEnabled)
            controller.pauseFocus()
        }

        PomodoroStatus.PAUSED -> {
            haptics.commit(state.settings.hapticsEnabled)
            controller.resumeFocus()
        }
    }
}

@Composable
private fun TopBar(
    copy: FocusStrings,
    statsOpen: Boolean,
    langLabel: String,
    onOpenStats: () -> Unit,
    onToggleLocale: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FocusTokens.GapMin),
    ) {
        BrandWoodfishMark(size = 38.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = copy.brandWordmark,
                fontSize = FocusTokens.TitleSize,
                fontWeight = FocusTokens.WeightBold,
                color = FocusTokens.TextPrimary,
                maxLines = 1,
            )
        }
        Button(
            onClick = onOpenStats,
            modifier = Modifier.focusHitTarget(),
            shape = RoundedCornerShape(FocusTokens.RadiusControl),
            colors = ButtonDefaults.buttonColors(
                containerColor = FocusTokens.GlassInput,
                contentColor = FocusTokens.TextPrimary,
            ),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = PicoIcons.Filled.Grid,
                    contentDescription = copy.statsButton,
                    tint = FocusTokens.TextPrimary,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = copy.statsButton,
                    fontSize = FocusTokens.BodySize,
                    fontWeight = FocusTokens.WeightSemibold,
                    color = FocusTokens.TextPrimary,
                )
                if (statsOpen) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(FocusTokens.Success)
                            // Wire the previously dead statsOpenBadgeDesc key so
                            // the green open-state dot is announced.
                            .semantics { contentDescription = copy.statsOpenBadgeDesc },
                    )
                }
            }
        }
        Button(
            onClick = onToggleLocale,
            modifier = Modifier.focusHitTarget(),
            shape = RoundedCornerShape(FocusTokens.RadiusControl),
            colors = ButtonDefaults.buttonColors(
                // The language switch is a chrome control like the stats /
                // settings buttons: GlassInput square with deep-blue ink, not a
                // second high-saturation blue block in the top bar.
                containerColor = FocusTokens.GlassInput,
                contentColor = FocusTokens.AccentPressed,
            ),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Text(
                text = langLabel,
                fontSize = FocusTokens.BodySize,
                fontWeight = FocusTokens.WeightBold,
                color = FocusTokens.AccentPressed,
            )
        }
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .size(FocusTokens.HitMin)
                .focusHitTarget(),
            shape = RoundedCornerShape(FocusTokens.RadiusControl),
            colors = ButtonDefaults.buttonColors(
                containerColor = FocusTokens.GlassInput,
                contentColor = FocusTokens.TextPrimary,
            ),
        ) {
            Icon(
                imageVector = PicoIcons.Filled.Gear,
                contentDescription = copy.settingsButtonDesc,
                tint = FocusTokens.TextPrimary,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

/**
 * The fixed first-run 5-step coach tour card (onboarding rewrite §5 / F1-F5).
 * It is mounted in [FocusDeskContent]'s outer column AFTER the top bar and
 * BEFORE the weighted scroll area, so it stays outside both scroll columns and
 * is fully visible at the 1120x720 default and the 880x600 minimum with
 * scroll=0. Pages 1-4 advance via「下一步」; the fifth page's primary button
 * reuses [FocusStrings.startButton] and calls
 * [FocusController.finishCoachTourAndStart] (persist v2 + start the first
 * focus - 末步即开始). Back / Skip are secondary buttons; Esc / B walks the
 * same pages through [FocusController.handleBack].
 */
@Composable
private fun CoachTourCard(
    copy: FocusStrings,
    state: io.github.boulea7.focusspace.state.FocusUiState,
    controller: FocusController,
    haptics: FocusHaptics,
) {
    val step = state.coachStep.coerceIn(0, COACH_TOUR_LAST_STEP)
    val hapticsOn = state.settings.hapticsEnabled
    val title = when (step) {
        0 -> copy.coachStep1Title
        1 -> copy.coachStep2Title
        2 -> copy.coachStep3Title
        3 -> copy.coachStep4Title
        else -> copy.coachStep5Title
    }
    val body = when (step) {
        0 -> copy.coachStep1Body
        1 -> copy.coachStep2Body
        2 -> copy.coachStep3Body
        3 -> copy.coachStep4Body
        else -> copy.coachStep5Body
    }
    val compactRowPadding = androidx.compose.foundation.layout.PaddingValues(
        horizontal = 16.dp,
        vertical = 10.dp,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FocusTokens.RadiusPanel))
            .background(FocusTokens.AccentSoft)
            .padding(FocusTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(FocusTokens.Space3),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = copy.coachStepIndicator(step + 1, COACH_TOUR_TOTAL_STEPS),
                fontSize = FocusTokens.CaptionSize,
                fontWeight = FocusTokens.WeightBold,
                color = FocusTokens.AccentPressed,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(COACH_TOUR_TOTAL_STEPS) { index ->
                    Box(
                        modifier = Modifier
                            .size(if (index == step) 10.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == step) {
                                    FocusTokens.Accent
                                } else {
                                    FocusTokens.AccentPressed.copy(alpha = 0.25f)
                                },
                            ),
                    )
                }
            }
        }
        Text(
            text = title,
            fontSize = FocusTokens.TitleSmSize,
            fontWeight = FocusTokens.WeightBold,
            color = FocusTokens.TextPrimary,
        )
        Text(
            text = body,
            fontSize = FocusTokens.MetaSize,
            fontWeight = FocusTokens.WeightMedium,
            color = FocusTokens.TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FocusTokens.Space3),
        ) {
            FocusSecondaryButton(
                text = copy.coachBack,
                onClick = {
                    haptics.select(hapticsOn)
                    controller.prevCoachStep()
                },
                contentPadding = compactRowPadding,
            )
            FocusSecondaryButton(
                text = copy.coachSkip,
                onClick = {
                    haptics.select(hapticsOn)
                    controller.skipCoachTour()
                },
                contentPadding = compactRowPadding,
            )
            FocusPrimaryButton(
                text = if (step == COACH_TOUR_LAST_STEP) copy.startButton else copy.coachNext,
                onClick = {
                    haptics.commit(hapticsOn)
                    if (step == COACH_TOUR_LAST_STEP) {
                        controller.finishCoachTourAndStart()
                    } else {
                        controller.nextCoachStep()
                    }
                },
                modifier = Modifier.weight(1f),
                contentPadding = compactRowPadding,
            )
        }
    }
}

private const val COACH_TOUR_TOTAL_STEPS = 5
private const val COACH_TOUR_LAST_STEP = 4

/**
 * Compact one-row replacement for [ConfigPanel] in the WIDE dual-column layout
 * while a session is active and the preset / round controls are locked. It
 * carries the same snapshot the running session started with (preset label +
 * rounds) plus a lock mark and a short localized locked hint, so the left
 * column's timer card + this summary fit the first 1120x720 viewport at
 * scroll=0 with nothing sliced by the CTA bar. The narrow single column keeps
 * the full [ConfigPanel] (with AA-readable disabled chips).
 */
@Composable
private fun LockedConfigSummary(
    copy: FocusStrings,
    state: io.github.boulea7.focusspace.state.FocusUiState,
    modifier: Modifier = Modifier,
) {
    val settings = state.settings
    // The locked row reports the resolved minute values of the running config
    // (preset or custom) plus the long-break cadence, in the unit-ised copy
    // contract configLockedSummary(focusMin, shortBreakMin, rounds).
    val cfg = settings.focusConfig()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .focusCardSurface(
                shape = RoundedCornerShape(FocusTokens.RadiusPanel),
                opaque = settings.reduceTransparency,
            )
            .padding(horizontal = FocusTokens.CardPadding, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FocusTokens.Space3),
    ) {
        Icon(
            imageVector = PicoIcons.Filled.Lock,
            contentDescription = null,
            tint = FocusTokens.AccentPressed,
            modifier = Modifier.size(20.dp),
        )
        // The unitised config contract is the primary copy: measure it at its
        // intrinsic single-line width (Ellipsis is only a last-resort safety).
        // The hint pill owns the flexible remainder and is the element that
        // ellipsizes when a locale (EN) is wider than the column.
        Text(
            text = copy.configLockedSummary(cfg.focusMinutes, cfg.shortBreakMinutes, settings.roundsBeforeLong),
            fontSize = FocusTokens.MetaSize,
            fontWeight = FocusTokens.WeightSemibold,
            color = FocusTokens.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                text = copy.configLockedHint,
                fontSize = FocusTokens.CaptionSize,
                fontWeight = FocusTokens.WeightMedium,
                color = FocusTokens.AccentPressed,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(FocusTokens.RadiusPill))
                    .background(FocusTokens.AccentSoft)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

/**
 * Compact one-row「今日」progress under [LockedConfigSummary] in the WIDE
 * running / paused left column. It reads the same [io.github.boulea7.focusspace.core.FocusStatsSnapshot]
 * numbers the W2 KPI StatTiles use (`todayTomatoes` completed focus rounds and
 * `todayMinutes` counted focus minutes), so it adds no state, intent or
 * persistence; the screenshot fixture therefore renders the seeded
 * 6 rounds / 128 minutes. The row is sized like the locked summary and stays
 * fully above the column's strengthened 40 dp three-stop bottom fade at
 * 1120x720 scroll=0.
 */
@Composable
private fun TodayFocusSummary(
    copy: FocusStrings,
    state: io.github.boulea7.focusspace.state.FocusUiState,
    modifier: Modifier = Modifier,
) {
    val settings = state.settings
    Row(
        modifier = modifier
            .fillMaxWidth()
            .focusCardSurface(
                shape = RoundedCornerShape(FocusTokens.RadiusPanel),
                opaque = settings.reduceTransparency,
            )
            .padding(horizontal = FocusTokens.CardPadding, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FocusTokens.Space3),
    ) {
        Icon(
            imageVector = PicoIcons.Outlined.Check,
            contentDescription = null,
            tint = FocusTokens.SuccessInk,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = copy.todayFocusSummary(state.stats.todayTomatoes, state.stats.todayMinutes),
            fontSize = FocusTokens.MetaSize,
            fontWeight = FocusTokens.WeightSemibold,
            color = FocusTokens.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun RecoveryBanner(code: String, copy: FocusStrings, onDismiss: () -> Unit) {
    val unknownVersion = code == io.github.boulea7.focusspace.core.FocusLogStore.HINT_UNKNOWN_VERSION
    val corrupt = code == io.github.boulea7.focusspace.core.FocusLogStore.HINT_CORRUPT
    val isError = unknownVersion || corrupt
    val bg = if (isError) FocusTokens.DangerSoft else FocusTokens.SuccessSoft
    val ink = if (isError) FocusTokens.DangerInk else FocusTokens.SuccessInk
    val message = when {
        unknownVersion -> copy.bannerUnknownVersion
        corrupt -> copy.bannerCorrupt
        else -> copy.bannerRestored
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FocusTokens.RadiusPanel))
            .background(bg)
            .padding(horizontal = FocusTokens.CardPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FocusTokens.Space3),
    ) {
        Text(
            text = message,
            fontSize = FocusTokens.MetaSize,
            fontWeight = FocusTokens.WeightMedium,
            color = ink,
            modifier = Modifier.weight(1f),
        )
        FocusSecondaryButton(text = copy.bannerDismiss, onClick = onDismiss)
    }
}

@Composable
private fun TimerSection(
    copy: FocusStrings,
    state: io.github.boulea7.focusspace.state.FocusUiState,
    controller: FocusController,
    haptics: FocusHaptics,
    cardModifier: Modifier = Modifier,
    ringHeight: Dp = 286.dp,
) {
    val settings = state.settings
    val isBreak = state.frame.kind != null && state.frame.kind != SessionKind.FOCUS
    Column(
        modifier = cardModifier
            .fillMaxWidth()
            .focusGlassSurface(
                shape = RoundedCornerShape(FocusTokens.RadiusPanel),
                fill = FocusTokens.GlassCard,
                opaque = settings.reduceTransparency,
                elevation = FocusTokens.ShadowCardElevation,
            )
            .padding(FocusTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(FocusTokens.Space4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(ringHeight)) {
            TimerRing(copy = copy, state = state, modifier = Modifier.fillMaxSize())
        }
        if (isBreak) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FocusTokens.Space3),
            ) {
                Switch(
                    checked = state.breathActive,
                    onCheckedChange = { active ->
                        haptics.select(settings.hapticsEnabled)
                        controller.setBreathActive(active)
                    },
                    modifier = Modifier
                        .focusHitTarget()
                        .semantics { contentDescription = copy.breathToggleDesc },
                )
                Text(
                    text = copy.breathTitle,
                    fontSize = FocusTokens.BodySize,
                    fontWeight = FocusTokens.WeightSemibold,
                    color = FocusTokens.TextPrimary,
                )
                // While the breathing guide is active the round label is removed
                // from the ring centre (TimerRing); it moves to this break title
                // row as a right-aligned muted meta line.
                Text(
                    text = copy.roundLabel(state.frame.roundIndex, settings.roundsBeforeLong),
                    fontSize = FocusTokens.MetaSize,
                    color = FocusTokens.TextMuted,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End,
                )
            }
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
    }
}

@Composable
private fun BottomControlBar(
    copy: FocusStrings,
    state: io.github.boulea7.focusspace.state.FocusUiState,
    controller: FocusController,
    haptics: FocusHaptics,
) {
    val status = state.frame.status
    val kind = state.frame.kind
    val hapticsOn = state.settings.hapticsEnabled
    // The secondary rail exists only when a real action is available: an
    // active focus block can be ended (via the confirm card) and a break can
    // be skipped. READY focus has no end action, so the blue Start CTA takes
    // the whole row instead of rendering a permanently disabled ghost「结束」.
    val showSecondary = (kind == SessionKind.FOCUS && status != PomodoroStatus.READY) ||
        (kind != null && kind != SessionKind.FOCUS)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        // The primary / destructive-rail gap follows the >= 24 dp rule.
        horizontalArrangement = Arrangement.spacedBy(FocusTokens.DestructiveGap),
    ) {
        FocusPrimaryButton(
            text = when (status) {
                PomodoroStatus.READY -> copy.startButton
                PomodoroStatus.RUNNING -> copy.pauseButton
                PomodoroStatus.PAUSED -> copy.resumeButton
            },
            onClick = { primaryAction(controller, state, haptics) },
            modifier = Modifier.weight(if (showSecondary) 2f else 1f),
        )
        if (showSecondary) {
            when {
                kind == SessionKind.FOCUS -> {
                    FocusSecondaryButton(
                        text = copy.endButton,
                        onClick = {
                            haptics.select(hapticsOn)
                            controller.requestEndConfirm()
                        },
                        containerColor = FocusTokens.DangerSoft,
                        contentColor = FocusTokens.DangerInk,
                        modifier = Modifier.weight(1f),
                    )
                }

                else -> {
                    FocusSecondaryButton(
                        text = copy.skipBreakButton,
                        onClick = {
                            haptics.select(hapticsOn)
                            controller.skipBreak()
                        },
                        containerColor = FocusTokens.DangerSoft,
                        contentColor = FocusTokens.DangerInk,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfirmEndOverlay(
    copy: FocusStrings,
    state: io.github.boulea7.focusspace.state.FocusUiState,
    controller: FocusController,
    haptics: FocusHaptics,
) {
    val activeSeconds = (state.frame.activeElapsedMs / 1000L).toInt()
    val minutes = activeSeconds / 60
    val seconds = activeSeconds % 60
    OverlayScrim(onDismiss = { controller.cancelEndConfirm() }) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.86f)
                .focusGlassSurface(
                    shape = RoundedCornerShape(FocusTokens.RadiusWindow),
                    fill = FocusTokens.GlassWindowStrong,
                    opaque = state.settings.reduceTransparency,
                )
                .padding(FocusTokens.WindowPadding)
                // Consume taps on the card body so they never bubble to the
                // scrim's dismiss click (only the area outside the card closes).
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            verticalArrangement = Arrangement.spacedBy(FocusTokens.Space4),
        ) {
            Text(
                text = copy.endConfirmTitle,
                fontSize = FocusTokens.TitleSize,
                fontWeight = FocusTokens.WeightBold,
                color = FocusTokens.TextPrimary,
            )
            Text(
                text = copy.endConfirmBody(minutes, seconds),
                fontSize = FocusTokens.BodySize,
                fontWeight = FocusTokens.WeightMedium,
                color = FocusTokens.TextSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FocusTokens.DestructiveGap),
            ) {
                FocusPrimaryButton(
                    text = copy.continueFocusButton,
                    onClick = {
                        haptics.commit(state.settings.hapticsEnabled)
                        controller.cancelEndConfirm()
                    },
                    modifier = Modifier.weight(1f),
                )
                FocusDangerButton(
                    text = copy.endAndRecordButton,
                    onClick = {
                        haptics.destructive(state.settings.hapticsEnabled)
                        controller.confirmEndEarly()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CompletionOverlay(
    copy: FocusStrings,
    state: io.github.boulea7.focusspace.state.FocusUiState,
    controller: FocusController,
    haptics: FocusHaptics,
) {
    val session = state.completion ?: return
    OverlayScrim(onDismiss = { controller.dismissCompletion() }) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.86f)
                .focusGlassSurface(
                    shape = RoundedCornerShape(FocusTokens.RadiusWindow),
                    fill = FocusTokens.GlassWindowStrong,
                    opaque = state.settings.reduceTransparency,
                )
                .padding(FocusTokens.WindowPadding)
                // Card body absorbs taps; the scrim dismisses only outside the card.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            verticalArrangement = Arrangement.spacedBy(FocusTokens.Space4),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(FocusTokens.SuccessSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = PicoIcons.Outlined.Check,
                    contentDescription = null,
                    tint = FocusTokens.SuccessInk,
                    modifier = Modifier.size(40.dp),
                )
            }
            Text(
                text = copy.focusCompleteTitle,
                fontSize = FocusTokens.DisplaySize,
                fontWeight = FocusTokens.WeightBold,
                color = FocusTokens.TextPrimary,
            )
            Text(
                text = copy.focusCompleteBody(
                    session.plannedMinutes,
                    session.roundIndex,
                    state.settings.roundsBeforeLong,
                ),
                fontSize = FocusTokens.BodySize,
                fontWeight = FocusTokens.WeightMedium,
                color = FocusTokens.TextSecondary,
            )
            FocusPrimaryButton(
                text = copy.completionAck,
                onClick = {
                    haptics.select(state.settings.hapticsEnabled)
                    controller.dismissCompletion()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun OverlayScrim(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x403A3226))
            // The scrim is a dismiss surface; expose the button role so the
            // spatial / accessibility lint CE-010 is satisfied (the card body
            // consumes its own taps and never reaches this clickable).
            .clickable(role = Role.Button, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

private fun capsuleStatus(
    copy: FocusStrings,
    state: io.github.boulea7.focusspace.state.FocusUiState,
): String {
    val frame = state.frame
    val settings = state.settings
    val presetLabel = when (settings.focusPresetId) {
        io.github.boulea7.focusspace.core.FocusPreset.PRESET_25_5.id -> copy.preset25
        io.github.boulea7.focusspace.core.FocusPreset.PRESET_50_10.id -> copy.preset50
        else -> "${settings.customFocusMin}/${settings.customShortMin}"
    }
    return when (frame.status) {
        PomodoroStatus.READY -> copy.capsuleReady(presetLabel)
        PomodoroStatus.PAUSED -> copy.capsulePaused(
            frame.label,
            state.stats.todayTomatoes,
            state.stats.todayFishTaps,
        )

        PomodoroStatus.RUNNING -> when (frame.kind) {
            SessionKind.FOCUS -> copy.capsuleFocus(
                frame.label,
                state.stats.todayTomatoes,
                state.stats.todayFishTaps,
            )

            else -> copy.capsuleBreak(phaseLabel(copy, state), frame.label)
        }
    }
}
