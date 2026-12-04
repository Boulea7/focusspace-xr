package io.github.boulea7.focusspace.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.onKeyEvent
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.LocalDisableAlpha
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.ArrowLeft
import com.pico.spatial.ui.design.icons.outlined.ArrowRight
import io.github.boulea7.focusspace.core.AppLanguage
import io.github.boulea7.focusspace.core.DateKeys
import io.github.boulea7.focusspace.core.FocusStats
import io.github.boulea7.focusspace.core.FocusSession
import io.github.boulea7.focusspace.core.SessionKind
import io.github.boulea7.focusspace.i18n.FocusStrings
import io.github.boulea7.focusspace.i18n.FocusStringsBank
import io.github.boulea7.focusspace.state.FocusController
import io.github.boulea7.focusspace.tokens.FocusTokens
import io.github.boulea7.focusspace.tokens.focusCardSurface
import io.github.boulea7.focusspace.tokens.focusGlassSurface
import io.github.boulea7.focusspace.tokens.focusHitTarget
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * LazyColumn item index of [AchievementsSection] inside [StatsWindowContent]:
 * 0 = four KPI tiles, 1 = week chart card, 2 = calendar card, 3 =
 * achievement wall, 4 = recent-title (followed by the recent record items).
 * Used only by the test-only `frameAchievements` anchor bootstrap.
 */
private const val ACHIEVEMENTS_ITEM_INDEX: Int = 3

/**
 * W2 independent statistics window (SPEC §5.9 / §6, id
 * [FocusController.FOCUS_STATS_WINDOW_ID]). It is read-only over the same
 * [FocusController.state] as W1: four big numbers, the 7-day chart, the
 * navigable month calendar and the latest 20 records all refresh in the same
 * recomposition. Month paging never goes beyond the current month; Esc / B is
 * routed through the controller back stack (which closes this window).
 */
@Composable
fun StatsWindowContent(
    controller: FocusController,
    rootModifier: Modifier = Modifier,
    // Production call site (inside the Spatial WindowContainer) supplies the
    // LocalSpatialNavigator close + controller sync; the JVM screenshot tests
    // pass an empty lambda so this content stays free of Spatial locals.
    onClose: () -> Unit = {},
    // Test-only store framing: when true, after the first layout the list
    // scrolls so the month-calendar card (all six weeks, the today cell and
    // the legend) sits fully inside the 820 dp window viewport instead of the
    // first frame stopping at scroll=0 with the calendar bottom clipped.
    frameCalendar: Boolean = false,
    calendarTopInsetDp: Int = 12,
    // Test-only store framing: when true, after the first layout the list
    // scrolls so the achievement wall card top sits at the same 12 dp inset.
    frameAchievements: Boolean = false,
) {
    val state by controller.state.collectAsState()
    val copy = FocusStringsBank.forLocale(state.settings.locale)
    val today = state.stats.today
    val opaqueSurfaces = state.settings.reduceTransparency

    var viewedYear by remember { mutableIntStateOf(today.year) }
    var viewedMonth by remember { mutableIntStateOf(today.monthValue) }
    val canGoNext = viewedYear < today.year ||
        (viewedYear == today.year && viewedMonth < today.monthValue)

    val calendar = remember(viewedYear, viewedMonth, state.log.sessions, today) {
        FocusStats.monthGrid(viewedYear, viewedMonth, state.log.sessions, today)
    }

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var calendarCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var achievementsCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var listCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    LaunchedEffect(frameCalendar, calendarCoords, listCoords) {
        if (!frameCalendar) return@LaunchedEffect
        val calendarAnchor = calendarCoords ?: return@LaunchedEffect
        val listViewport = listCoords ?: return@LaunchedEffect
        val insetPx = with(density) { calendarTopInsetDp.dp.toPx() }.roundToInt()
        val visualTop = calendarAnchor.positionInRoot().y - listViewport.positionInRoot().y
        // LazyColumn applies scroll internally; a raw delta moves the list so
        // the calendar card lands `insetPx` below the viewport top.
        val delta = visualTop - insetPx
        if (kotlin.math.abs(delta) > 0.5f) listState.dispatchRawDelta(delta)
    }
    LaunchedEffect(frameAchievements, achievementsCoords, listCoords) {
        if (!frameAchievements) return@LaunchedEffect
        val listViewport = listCoords ?: return@LaunchedEffect
        val anchorCoords = achievementsCoords
        // The achievement wall is the 4th LazyColumn item and sits fully below
        // the scroll-0 viewport, so it is not composed yet and its position
        // callback is null. Jump to its item index first; the coordinate
        // callback then re-launches this effect and applies the exact 12 dp
        // inset delta (same math as the calendar anchor).
        if (anchorCoords == null) {
            listState.scrollToItem(ACHIEVEMENTS_ITEM_INDEX)
            return@LaunchedEffect
        }
        val insetPx = with(density) { calendarTopInsetDp.dp.toPx() }.roundToInt()
        val visualTop = anchorCoords.positionInRoot().y - listViewport.positionInRoot().y
        val delta = visualTop - insetPx
        if (kotlin.math.abs(delta) > 0.5f) listState.dispatchRawDelta(delta)
    }

    DisposableEffect(Unit) {
        onDispose { controller.onStatsClosed() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(rootModifier)
            .padding(12.dp)
            .onKeyEvent { event ->
                val native = event.nativeKeyEvent
                if (native.action != AndroidKeyEvent.ACTION_DOWN) return@onKeyEvent false
                // Ignore key auto-repeat so a held S/Esc cannot bounce the
                // close route; mirrors the W1 root keyboard guard.
                if (native.repeatCount != 0) return@onKeyEvent false
                when (native.keyCode) {
                    // Esc / B back chain and the S stats shortcut both close
                    // W2 through FocusController.handleBack() (the W1-registered
                    // statsCloseAction closes the Spatial window container).
                    AndroidKeyEvent.KEYCODE_ESCAPE,
                    AndroidKeyEvent.KEYCODE_S,
                    -> {
                        controller.handleBack()
                        true
                    }

                    else -> false
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .focusGlassSurface(
                    shape = RoundedCornerShape(FocusTokens.RadiusWindow),
                    fill = FocusTokens.GlassWindow,
                    opaque = state.settings.reduceTransparency,
                )
                .padding(FocusTokens.WindowPadding),
            verticalArrangement = Arrangement.spacedBy(FocusTokens.GapMin),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = copy.statsTitle,
                        fontSize = FocusTokens.DisplaySize,
                        fontWeight = FocusTokens.WeightBold,
                        color = FocusTokens.TextPrimary,
                    )
                    Text(
                        text = copy.statsSubtitle,
                        fontSize = FocusTokens.MetaSize,
                        fontWeight = FocusTokens.WeightMedium,
                        color = FocusTokens.TextMuted,
                    )
                }
                FocusSecondaryButton(
                    text = copy.closeWindow,
                    onClick = onClose,
                )
            }

            // The list is wrapped so the shared ScrollBottomFade can overlay the
            // viewport's bottom edge and soften the calendar / records fold
            // instead of a hard clip (glass P1-3).
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coordinates -> listCoords = coordinates },
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(FocusTokens.GapMin),
                ) {
                // ITEM 4 / onboarding W2: a zero-data library leads with the
                // centered hero card + CTA (closes W2 back to W1); the KPI /
                // chart / calendar / achievement wall stay below it.
                if (state.stats.recent.isEmpty()) {
                    item {
                        EmptyStatsHero(
                            copy = copy,
                            onStart = onClose,
                            opaque = opaqueSurfaces,
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FocusTokens.Space3),
                    ) {
                        StatTile(copy.statTodayMinutes, state.stats.todayMinutes.toString(), FocusTokens.AccentPressed, Modifier.weight(1f), opaqueSurfaces)
                        StatTile(copy.statTodayTomatoes, state.stats.todayTomatoes.toString(), FocusTokens.SuccessInk, Modifier.weight(1f), opaqueSurfaces)
                        StatTile(copy.statStreak, state.stats.streak.toString(), FocusTokens.WoodDark, Modifier.weight(1f), opaqueSurfaces)
                        StatTile(copy.statTodayFish, state.stats.todayFishTaps.toString(), FocusTokens.WoodDeep, Modifier.weight(1f), opaqueSurfaces)
                    }
                }

                item {
                    FocusSectionCard(title = copy.weekTitle, opaque = state.settings.reduceTransparency) {
                        WeekBarChart(week = state.stats.week, today = today, copy = copy)
                    }
                }

                item {
                    FocusSectionCard(
                        title = copy.calendarTitle,
                        opaque = state.settings.reduceTransparency,
                        modifier = if (frameCalendar) {
                            Modifier.onGloballyPositioned { coordinates -> calendarCoords = coordinates }
                        } else {
                            Modifier
                        },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MonthNavButton(
                                    icon = PicoIcons.Outlined.ArrowLeft,
                                    desc = copy.monthPrevDesc,
                                    enabled = true,
                                    onClick = {
                                        if (viewedMonth == 1) {
                                            viewedMonth = 12
                                            viewedYear -= 1
                                        } else {
                                            viewedMonth -= 1
                                        }
                                    },
                                )
                                Text(
                                    text = copy.monthLabel(viewedYear, viewedMonth),
                                    fontSize = FocusTokens.BodySize,
                                    fontWeight = FocusTokens.WeightSemibold,
                                    color = FocusTokens.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                                MonthNavButton(
                                    icon = PicoIcons.Outlined.ArrowRight,
                                    desc = copy.monthNextDesc,
                                    enabled = canGoNext,
                                    onClick = {
                                        if (viewedMonth == 12) {
                                            viewedMonth = 1
                                            viewedYear += 1
                                        } else {
                                            viewedMonth += 1
                                        }
                                    },
                                )
                            }
                        },
                    ) {
                        MonthCalendar(calendar = calendar, today = today, copy = copy)
                    }
                }

                item {
                    AchievementsSection(
                        log = state.log,
                        today = today,
                        copy = copy,
                        opaque = opaqueSurfaces,
                        modifier = if (frameAchievements) {
                            Modifier.onGloballyPositioned { coordinates ->
                                achievementsCoords = coordinates
                            }
                        } else {
                            Modifier
                        },
                    )
                }

                if (state.stats.recent.isNotEmpty()) {
                    item {
                        Text(
                            text = copy.recentTitle,
                            fontSize = FocusTokens.TitleSmSize,
                            fontWeight = FocusTokens.WeightSemibold,
                            color = FocusTokens.TextPrimary,
                        )
                    }

                    items(state.stats.recent, key = { it.id }) { session ->
                        RecordRow(
                            session = session,
                            copy = copy,
                            locale = state.settings.locale,
                            today = today,
                            opaque = opaqueSurfaces,
                        )
                    }
                }
            }
            ScrollBottomFade(modifier = Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

/**
 * W2 zero-data hero (ITEM 4 / onboarding F4): the first LazyColumn item when
 * the log has no recent sessions. It replaces the old one-line empty card with
 * a titled card, the revised >=1-minute explanation and a full-width primary
 * CTA that reuses [StatsWindowContent]'s `onClose` route (production closes
 * W2 via LocalSpatialNavigator and returns to the W1 desk; screenshot hosts
 * pass an empty lambda). No new icon or asset.
 */
@Composable
private fun EmptyStatsHero(
    copy: FocusStrings,
    onStart: () -> Unit,
    opaque: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .focusCardSurface(
                shape = RoundedCornerShape(FocusTokens.RadiusPanel),
                opaque = opaque,
            )
            .padding(FocusTokens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(FocusTokens.Space3),
    ) {
        Text(
            text = copy.emptyStatsTitle,
            fontSize = FocusTokens.TitleSmSize,
            fontWeight = FocusTokens.WeightBold,
            color = FocusTokens.TextPrimary,
        )
        Text(
            text = copy.emptyStats,
            fontSize = FocusTokens.BodySize,
            fontWeight = FocusTokens.WeightMedium,
            color = FocusTokens.TextSecondary,
        )
        FocusPrimaryButton(
            text = copy.emptyStatsCta,
            onClick = onStart,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    opaque: Boolean = false,
) {
    Column(
        modifier = modifier
            .focusCardSurface(
                shape = RoundedCornerShape(FocusTokens.RadiusPanel),
                opaque = opaque,
            )
            .padding(vertical = FocusTokens.CardPadding, horizontal = FocusTokens.Space2),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FocusTokens.Space2),
    ) {
        Text(
            text = value,
            fontSize = FocusTokens.DisplaySize,
            fontWeight = FocusTokens.WeightBold,
            color = valueColor,
        )
        Text(
            text = label,
            fontSize = FocusTokens.CaptionSize,
            fontWeight = FocusTokens.WeightMedium,
            color = FocusTokens.TextSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun MonthNavButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    // Neutralise the PICO IconButton's 0.3 disabled-layer alpha (same pattern as
    // FocusSegmented): the disabled right chevron keeps the identical 60 dp
    // GlassInput square as the enabled left one; only the chevron ink drops to
    // TextMuted so the two month buttons read as one component language.
    CompositionLocalProvider(LocalDisableAlpha provides 1f) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .size(FocusTokens.HitMin)
                .focusHitTarget()
                .semantics { contentDescription = desc },
            shape = RoundedCornerShape(FocusTokens.RadiusControl),
            colors = ButtonDefaults.buttonColors(
                containerColor = FocusTokens.GlassInput,
                contentColor = FocusTokens.TextPrimary,
            ),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) FocusTokens.TextPrimary else FocusTokens.TextMuted,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/**
 * Recent-record description line (ITEM 4 / onboarding F4-F5). An early-ended
 * FOCUS block (`completed == false`) reports the REAL active duration from
 * [FocusSession.actualSeconds] (`0 分 12 秒 · 专注`), so a 12-second trial no
 * longer masquerades as the planned 25 minutes; naturally completed focus and
 * both break kinds keep the planned-minute copy. Extracted as an internal pure
 * function so [io.github.boulea7.focusspace.ui.RecordDescriptionTest] locks
 * the bilingual contract.
 */
internal fun recordDescription(session: FocusSession, copy: FocusStrings): String = when (session.kind) {
    SessionKind.FOCUS -> if (!session.completed) {
        copy.recordFocusEarly(session.actualSeconds / 60, session.actualSeconds % 60)
    } else {
        copy.recordFocus(session.plannedMinutes)
    }

    SessionKind.SHORT_BREAK -> copy.recordShortBreak(session.plannedMinutes)
    SessionKind.LONG_BREAK -> copy.recordLongBreak(session.plannedMinutes)
}

@Composable
private fun RecordRow(
    session: FocusSession,
    copy: FocusStrings,
    locale: AppLanguage,
    today: java.time.LocalDate,
    opaque: Boolean = false,
) {
    val description = recordDescription(session, copy)
    val tag: String
    val tagColor: androidx.compose.ui.graphics.Color
    val tagBg: androidx.compose.ui.graphics.Color
    when {
        session.kind == SessionKind.FOCUS && session.completed -> {
            tag = copy.recordCompletedTag; tagColor = FocusTokens.SuccessInk; tagBg = FocusTokens.SuccessSoft
        }
        session.kind == SessionKind.FOCUS && !session.completed -> {
            tag = copy.recordEarlyTag; tagColor = FocusTokens.DangerInk; tagBg = FocusTokens.DangerSoft
        }
        session.kind != SessionKind.FOCUS && !session.completed -> {
            tag = copy.recordSkippedTag; tagColor = FocusTokens.TextSecondary; tagBg = FocusTokens.Track
        }
        else -> {
            tag = copy.recordCompletedTag; tagColor = FocusTokens.SuccessInk; tagBg = FocusTokens.SuccessSoft
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusCardSurface(
                shape = RoundedCornerShape(FocusTokens.RadiusRow),
                opaque = opaque,
            )
            .padding(horizontal = FocusTokens.CardPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FocusTokens.Space3),
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(tagColor),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = formatRecordDate(session.date, copy, locale, today),
                fontSize = FocusTokens.CaptionSize,
                fontWeight = FocusTokens.WeightMedium,
                color = FocusTokens.TextMuted,
            )
            Text(
                text = description,
                fontSize = FocusTokens.BodySize,
                fontWeight = FocusTokens.WeightMedium,
                color = FocusTokens.TextPrimary,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(FocusTokens.RadiusPill))
                .background(tagBg)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = tag,
                fontSize = FocusTokens.CaptionSize,
                fontWeight = FocusTokens.WeightSemibold,
                color = tagColor,
            )
        }
    }
}

private fun formatRecordDate(
    dateKey: String,
    copy: FocusStrings,
    locale: AppLanguage,
    today: java.time.LocalDate,
): String {
    val date = DateKeys.parseDayKey(dateKey) ?: return dateKey
    return when {
        date == today -> copy.recordToday
        date == today.minusDays(1) -> copy.recordYesterday
        locale == AppLanguage.ZH_CN ->
            date.format(DateTimeFormatter.ofPattern(copy.datePatternShort, Locale.CHINA))
        else ->
            date.format(DateTimeFormatter.ofPattern(copy.datePatternShort, Locale.US))
    }
}
