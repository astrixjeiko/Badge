package com.astrix.badge.ui.insights

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.astrix.badge.data.local.Category
import com.astrix.badge.data.local.CategoryTotal
import com.astrix.badge.data.local.Expense
import com.astrix.badge.data.local.RangeStats
import com.astrix.badge.data.local.WeekdayTotal
import com.astrix.badge.data.util.display
import com.astrix.badge.ui.components.liquid.AnimationStore
import com.astrix.badge.ui.theme.neuInset
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import java.time.format.TextStyle as JavaTextStyle

// Periods
enum class InsightPeriod(val label: String) {
    WEEK("This week"),
    MONTH("This month"),
    LAST_MONTH("Last month"),
    YEAR("This year"),
    CUSTOM("Custom")
}

data class InsightRange(
    val start: Long,
    val end: Long,
    val prevStart: Long,
    val prevEnd: Long,
    val days: Int,
    val name: String,
    val prevName: String
)

// Everything the Insights card shows
data class InsightsState(
    val range: InsightRange,
    val categories: List<CategoryTotal>,
    val stats: RangeStats,
    val prevTotal: Double,
    val biggest: Expense?,
    val weekday: WeekdayTotal?
)

private class Spans(
    val start: LocalDate,
    val end: LocalDate,
    val prevStart: LocalDate,
    val name: String,
    val prevName: String
)

fun rangeFor(period: InsightPeriod, now: Long = System.currentTimeMillis()): InsightRange {
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()

    val s = when (period) {
        InsightPeriod.WEEK -> {
            val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
            val start = today.with(TemporalAdjusters.previousOrSame(first))
            Spans(start, start.plusWeeks(1), start.minusWeeks(1), "this week", "the same days last week")
        }
        InsightPeriod.MONTH -> {
            val start = today.withDayOfMonth(1)
            Spans(start, start.plusMonths(1), start.minusMonths(1), "this month", "the same days last month")
        }
        InsightPeriod.LAST_MONTH -> {
            val start = today.withDayOfMonth(1).minusMonths(1)
            Spans(start, start.plusMonths(1), start.minusMonths(1), "last month", "the month before")
        }
        InsightPeriod.YEAR -> {
            val start = today.withDayOfYear(1)
            Spans(start, start.plusYears(1), start.minusYears(1), "this year", "the same days last year")
        }
        InsightPeriod.CUSTOM -> {
            val start = today.withDayOfMonth(1)
            Spans(start, start.plusMonths(1), start.minusMonths(1), "this month", "the same days last month")
        }
    }

    val tomorrow = today.plusDays(1)
    val upTo = if (tomorrow.isBefore(s.end)) tomorrow else s.end
    val days = ChronoUnit.DAYS.between(s.start, upTo).toInt().coerceAtLeast(1)

    val sameStretchEnd = s.prevStart.plusDays(days.toLong())
    val prevEnd = if (sameStretchEnd.isBefore(s.start)) sameStretchEnd else s.start

    fun ms(date: LocalDate): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()
    return InsightRange(ms(s.start), ms(s.end), ms(s.prevStart), ms(prevEnd), days, s.name, s.prevName)
}

// A specific past month or year picked from the months/years list
data class CustomSpan(val start: Long, val end: Long, val isYear: Boolean, val title: String)

fun rangeForCustom(c: CustomSpan): InsightRange {
    val zone = ZoneId.systemDefault()
    val startDate = Instant.ofEpochMilli(c.start).atZone(zone).toLocalDate()
    val endDate = Instant.ofEpochMilli(c.end).atZone(zone).toLocalDate()
    val prevStartDate = if (c.isYear) startDate.minusYears(1) else startDate.minusMonths(1)
    val days = ChronoUnit.DAYS.between(startDate, endDate).toInt().coerceAtLeast(1)
    fun ms(d: LocalDate): Long = d.atStartOfDay(zone).toInstant().toEpochMilli()
    return InsightRange(
        c.start, c.end, ms(prevStartDate), c.start, days,
        "in " + c.title,
        if (c.isYear) "the year before" else "the month before"
    )
}

// Animation helpers
@Composable
fun animatedFloat(target: Float, delayMs: Int, label: String): State<Float> {
    val spec: AnimationSpec<Float> = if (AnimationStore.enabled) {
        tween(durationMillis = 700, delayMillis = delayMs, easing = FastOutSlowInEasing)
    } else {
        snap()
    }
    return animateFloatAsState(targetValue = target, animationSpec = spec, label = label)
}

@Composable
fun animatedAmount(exact: Double, visible: Boolean, delayMs: Int): Double {
    val target = if (visible) exact.toFloat() else 0f
    val shown by animatedFloat(target, delayMs, "amount")
    return if (visible && shown == target) exact else shown.toDouble()
}

// The Insights card
class BarRow(
    val key: String,
    val label: String,
    val amount: Double,
    val categoryId: Long?,
    val rank: Int
)

fun buildRows(totals: List<CategoryTotal>, byId: Map<Long, Category>): List<BarRow> {
    val positive = totals.filter { it.total > 0 }
    val rows = positive.take(4).mapIndexed { index, t ->
        val category = t.categoryId?.let { byId[it] }
        BarRow(
            key = if (t.categoryId == null) "none" else "c" + t.categoryId,
            label = category?.display() ?: "No category",
            amount = t.total,
            categoryId = category?.id,
            rank = index
        )
    }.toMutableList()

    val rest = positive.drop(4)
    if (rest.isNotEmpty()) {
        rows.add(BarRow("other", "Other (" + rest.size + ")", rest.sumOf { it.total }, null, 4))
    }
    return rows
}

internal class Tile(val label: String, val value: String, val sub: String)

internal fun weekdayName(sqliteWeekday: Int): String {
    val day = if (sqliteWeekday == 0) DayOfWeek.SUNDAY else DayOfWeek.of(sqliteWeekday)
    return day.getDisplayName(JavaTextStyle.FULL, Locale.getDefault()) + "s"
}

@Composable
fun CompareLine(total: Double, prevTotal: Double, prevName: String) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val diff = total - prevTotal
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .neuInset(shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            prevTotal <= 0.0 -> Text(
                "Nothing to compare with $prevName.",
                style = MaterialTheme.typography.bodySmall,
                color = muted
            )
            abs(diff) < 0.005 -> Text(
                "Same as $prevName.",
                style = MaterialTheme.typography.bodySmall,
                color = muted
            )
            else -> {
                val less = diff < 0
                val percent = (abs(diff) / prevTotal * 100).roundToInt()
                // Spending less is good news (teal), spending more is a warning (red)
                val color = if (less) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                Icon(
                    if (less) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    (if (percent == 0) "<1%" else "$percent%") +
                        (if (less) " less" else " more") + " than " + prevName,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = color
                )
            }
        }
    }
}
