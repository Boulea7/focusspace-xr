package io.github.boulea7.focusspace.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.icons.PicoIcons
import com.pico.spatial.ui.design.icons.outlined.Check
import io.github.boulea7.focusspace.core.CalendarMonth
import io.github.boulea7.focusspace.core.MonthCell
import io.github.boulea7.focusspace.core.WeekStats
import io.github.boulea7.focusspace.i18n.FocusStrings
import io.github.boulea7.focusspace.tokens.FocusTokens
import java.time.LocalDate

/**
 * Near-7-day bar chart (SPEC §6 / §7). Every bar carries its numeric value on
 * top and a weekday label below, so the encoding never relies on color alone;
 * today's bar is the solid focus blue, the other six are a low-alpha blue.
 * Zero days still render a small warm-grey stub and the `0` value.
 */
@Composable
fun WeekBarChart(
    week: WeekStats,
    today: LocalDate,
    copy: FocusStrings,
    modifier: Modifier = Modifier,
) {
    val maxMinutes = maxOf(1, week.days.maxOfOrNull { it.minutes } ?: 0)
    val barMaxHeight = 104.dp
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            week.days.forEach { day ->
                val isToday = day.date == today
                Text(
                    text = day.minutes.toString(),
                    fontSize = FocusTokens.CaptionStrongSize,
                    fontWeight = if (isToday) FocusTokens.WeightBold else FocusTokens.WeightMedium,
                    color = if (isToday) FocusTokens.AccentPressed else FocusTokens.TextSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(barMaxHeight),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            week.days.forEach { day ->
                val isToday = day.date == today
                val fraction = day.minutes.toFloat() / maxMinutes.toFloat()
                val barHeight = if (day.minutes <= 0) 4.dp else (barMaxHeight.value * fraction).dp
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(barHeight)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .background(
                            if (day.minutes <= 0) {
                                FocusTokens.Track
                            } else if (isToday) {
                                FocusTokens.Accent
                            } else {
                                FocusTokens.Accent.copy(alpha = 0.28f)
                            },
                        ),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            week.days.forEach { day ->
                val isToday = day.date == today
                Text(
                    text = copy.weekdayChartShort[day.date.dayOfWeek.value - 1],
                    fontSize = FocusTokens.CaptionStrongSize,
                    fontWeight = if (isToday) FocusTokens.WeightBold else FocusTokens.WeightMedium,
                    color = if (isToday) FocusTokens.AccentPressed else FocusTokens.TextMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Fixed 42-cell Monday-first month calendar (SPEC §6 / §7). Cells are filled
 * by the five minute tiers with the focus-blue alpha scale and carry a check
 * glyph on active days; today gets an accent rim. Out-of-month padding is dimmed.
 */
@Composable
fun MonthCalendar(
    calendar: CalendarMonth,
    today: LocalDate,
    copy: FocusStrings,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            copy.weekdayShort.forEach { label ->
                Text(
                    text = label,
                    fontSize = FocusTokens.CaptionStrongSize,
                    fontWeight = FocusTokens.WeightSemibold,
                    color = FocusTokens.TextMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        calendar.weeks.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { cell ->
                    CalendarCell(
                        cell = cell,
                        today = today,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        Text(
            text = copy.calendarLegend,
            fontSize = FocusTokens.CaptionStrongSize,
            fontWeight = FocusTokens.WeightMedium,
            color = FocusTokens.TextMuted,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun CalendarCell(
    cell: MonthCell,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    val tierAlpha = when (cell.tier) {
        1 -> 0.12f
        2 -> 0.26f
        3 -> 0.44f
        else -> 0.66f
    }
    // Future in-month days are distinct from past zero-record days: a very
    // light warm track wash + muted numeral, so the grid never implies data
    // that does not exist yet (the legend documents the grey future cells).
    val isFuture = cell.inMonth && cell.date.isAfter(today)
    val fill = when {
        !cell.inMonth -> Color.Transparent
        isFuture -> FocusTokens.Track.copy(alpha = 0.12f)
        cell.tier == 0 -> FocusTokens.Track.copy(alpha = 0.35f)
        else -> FocusTokens.Accent.copy(alpha = tierAlpha)
    }
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .padding(1.dp)
            .height(42.dp)
            .clip(shape)
            .background(fill)
            .then(
                if (cell.isToday) {
                    Modifier.border(width = 1.5.dp, color = FocusTokens.AccentPressed, shape = shape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = cell.dayOfMonth.toString(),
                fontSize = FocusTokens.CaptionStrongSize,
                fontWeight = if (cell.isToday) FocusTokens.WeightBold else FocusTokens.WeightMedium,
                // The tier washes are light blue (tier3 ~#A3B6FB, tier4 ~#7592FD);
                // warm ink keeps >= 4.5:1 contrast on every tier instead of white
                // numerals that failed WCAG on the 0.44/0.66 alpha fills.
                color = when {
                    !cell.inMonth -> FocusTokens.TextMuted.copy(alpha = 0.45f)
                    isFuture -> FocusTokens.TextMuted
                    else -> FocusTokens.TextPrimary
                },
            )
            if (cell.checked) {
                Icon(
                    imageVector = PicoIcons.Outlined.Check,
                    contentDescription = null,
                    tint = if (cell.tier >= 3) FocusTokens.TextPrimary else FocusTokens.AccentPressed,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}
