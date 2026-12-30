package com.astrix.badge.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.astrix.badge.data.util.money
import com.astrix.badge.ui.components.InsetPill
import com.astrix.badge.ui.components.LocalTopInset
import com.astrix.badge.ui.components.NeuButton
import com.astrix.badge.ui.components.NeuCard
import com.astrix.badge.ui.components.NeuSegmented
import com.astrix.badge.ui.components.ScreenHeader
import com.astrix.badge.ui.components.liquid.AnimationStore
import com.astrix.badge.ui.components.plural
import com.astrix.badge.ui.onboarding.LocalTourTargets
import com.astrix.badge.ui.onboarding.TourTarget
import com.astrix.badge.ui.onboarding.tourTarget
import com.astrix.badge.ui.theme.Holo
import com.astrix.badge.ui.theme.LocalNeu
import com.astrix.badge.ui.theme.neuInset
import com.astrix.badge.ui.viewmodel.BadgeViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private val TAB_PERIODS = listOf(
    InsightPeriod.WEEK, InsightPeriod.MONTH, InsightPeriod.LAST_MONTH, InsightPeriod.YEAR
)
private val TAB_LABELS = listOf("Week", "Month", "Last month", "Year")

// "Dec 7 – Dec 13", "Dec 2026", "2026"
private fun rangeTitle(period: InsightPeriod, range: InsightRange, custom: CustomSpan?): String {
    if (period == InsightPeriod.CUSTOM && custom != null) return custom.title
    val zone = ZoneId.systemDefault()
    val start = Instant.ofEpochMilli(range.start).atZone(zone).toLocalDate()
    val last = Instant.ofEpochMilli(range.end).atZone(zone).toLocalDate().minusDays(1)
    val locale = Locale.getDefault()
    return when (period) {
        InsightPeriod.WEEK -> {
            val f = DateTimeFormatter.ofPattern("MMM d", locale)
            start.format(f) + " – " + last.format(f)
        }
        InsightPeriod.YEAR -> start.format(DateTimeFormatter.ofPattern("yyyy", locale))
        else -> start.format(DateTimeFormatter.ofPattern("MMM yyyy", locale))
    }
}

@Composable
fun InsightsScreen(
    vm: BadgeViewModel,
    onCategoryClick: (Long) -> Unit,
    onSeeAll: () -> Unit
) {
    val period by vm.insightPeriod.collectAsState()
    val state by vm.insights.collectAsState()
    val extras by vm.statsExtras.collectAsState()
    val custom by vm.customSpan.collectAsState()
    val categories by vm.categories.collectAsState()
    val tour = LocalTourTargets.current

    val byId = remember(categories) { categories.associateBy { it.id } }
    val rows = remember(state.categories, byId) { buildRows(state.categories, byId) }
    val bars = remember(extras, period) { buildStatBars(period, extras.range, extras.byMonth, extras.buckets) }
    val stats = state.stats
    val range = state.range

    val listState = rememberLazyListState()
    LaunchedEffect(tour.active) {
        if (tour.active == TourTarget.INSIGHTS) listState.animateScrollToItem(0)
        if (tour.active == TourTarget.STATISTICS) {
            // Bring the bottom of the category card, where the button is, to mid-screen
            listState.animateScrollToItem(1)
            val view = listState.layoutInfo
            view.visibleItemsInfo.firstOrNull { it.index == 1 }?.let { card ->
                listState.animateScrollBy(card.offset + card.size - view.viewportEndOffset * 0.6f)
            }
        }
    }

    LazyColumn(state = listState, contentPadding = PaddingValues(top = LocalTopInset.current, bottom = 16.dp)) {
        // Heading and period switch (the tutorial points here)
        item {
            Column(Modifier.tourTarget(tour, TourTarget.INSIGHTS)) {
                ScreenHeader("Insights") {
                    InsetPill(rangeTitle(period, range, custom))
                }
                NeuSegmented(
                    options = TAB_LABELS,
                    selected = TAB_PERIODS.indexOf(period),
                    onSelect = { vm.setInsightPeriod(TAB_PERIODS[it]) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        // Where the money went
        item {
            NeuCard(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                depth = 10.dp
            ) {
                Column(Modifier.padding(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 8.dp)) {
                    if (stats.expenseCount == 0) {
                        Text(
                            "No expenses " + range.name + ".",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SpendDonut(rows, stats.total, Modifier.size(136.dp))
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val neutral = MaterialTheme.colorScheme.onSurfaceVariant
                                rows.forEachIndexed { index, row ->
                                    val id = row.categoryId
                                    LegendRow(
                                        color = donutColor(index, row, neutral),
                                        label = row.label,
                                        amount = row.amount,
                                        percent = if (stats.total > 0) (row.amount / stats.total * 100).roundToInt() else 0,
                                        onClick = if (id != null) ({ onCategoryClick(id) }) else null
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        CompareLine(stats.total, state.prevTotal, range.prevName)
                    }
                    Spacer(Modifier.height(10.dp))
                    NeuButton(onClick = onSeeAll, modifier = Modifier.fillMaxWidth().tourTarget(tour, TourTarget.STATISTICS)) {
                        Text("See all statistics")
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        // Numbers at a glance
        if (stats.expenseCount > 0) {
            item {
                val biggest = state.biggest
                val weekday = state.weekday
                val tiles = buildList {
                    add(Tile("Per day", money(stats.total / range.days), "over " + plural(range.days, "day")))
                    add(Tile("Expenses", stats.expenseCount.toString(), "avg " + money(stats.total / stats.expenseCount)))
                    if (biggest != null) {
                        val category = biggest.categoryId?.let { byId[it] }
                        add(Tile("Biggest", money(biggest.amount), biggest.note.ifBlank { category?.name ?: "Expense" }))
                    }
                    if (period != InsightPeriod.WEEK && stats.expenseCount >= 10 && weekday != null) {
                        add(Tile("Busiest day", weekdayName(weekday.weekday), money(weekday.total)))
                    }
                }
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    tiles.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEach { StatTile(it, Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // The bar chart over time
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (extras.byMonth) "Monthly rhythm" else "Daily rhythm",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
            }
            RhythmChart(bars, Modifier.padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun LegendRow(color: Color, label: String, amount: Double, percent: Int, onClick: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(Modifier.padding(top = 5.dp).size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                money(amount) + " · " + percent + "%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SpendDonut(rows: List<BarRow>, total: Double, modifier: Modifier = Modifier) {
    var appeared by remember { mutableStateOf(!AnimationStore.enabled) }
    LaunchedEffect(Unit) { appeared = true }
    val progress by animatedFloat(if (appeared) 1f else 0f, 0, "donut")
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val neu = LocalNeu.current
    val colors = rows.mapIndexed { i, row -> donutColor(i, row, neutral) }

    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val thickness = 16.dp.toPx()
            val inset = thickness / 2
            val arcSize = Size(size.width - thickness, size.height - thickness)
            val topLeft = Offset(inset, inset)
            // The well the ring sits in
            drawArc(
                brush = Brush.linearGradient(listOf(neu.insetTop, neu.insetBottom)),
                startAngle = 0f, sweepAngle = 360f, useCenter = false,
                topLeft = topLeft, size = arcSize,
                style = Stroke(width = thickness + 4.dp.toPx())
            )
            if (total > 0) {
                val gap = if (rows.size > 1) 7f else 0f
                var cursor = -90f
                rows.forEachIndexed { i, row ->
                    val full = (row.amount / total * 360.0).toFloat()
                    val sweep = max(full - gap, 1f) * progress
                    drawArc(
                        color = colors[i],
                        startAngle = cursor + gap / 2,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = thickness, cap = StrokeCap.Round)
                    )
                    cursor += full
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "Total spent",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                money(total),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StatTile(tile: Tile, modifier: Modifier) {
    Column(
        modifier
            .neuInset(RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            tile.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            tile.value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            tile.sub,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// Tall capsules, one per day (or month); tap one to read its amount
@Composable
private fun RhythmChart(bars: List<StatBar>, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val defaultKey = bars.firstOrNull { it.isNow }?.key ?: bars.lastOrNull { it.total > 0 }?.key
    var picked by remember(bars) { mutableStateOf<String?>(null) }
    val selectedKey = picked ?: defaultKey
    val selected = bars.firstOrNull { it.key == selectedKey }
    val maxTotal = bars.maxOfOrNull { it.total } ?: 0.0
    val dense = bars.size > 14

    var appeared by remember { mutableStateOf(!AnimationStore.enabled) }
    LaunchedEffect(Unit) { appeared = true }

    NeuCard(modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), depth = 10.dp) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 16.dp)) {
            Box(Modifier.fillMaxWidth().height(32.dp), contentAlignment = Alignment.Center) {
                if (selected != null) {
                    InsetPill(selected.title + " · " + money(selected.total))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().height(132.dp),
                horizontalArrangement = Arrangement.spacedBy(if (dense) 2.dp else 8.dp)
            ) {
                bars.forEachIndexed { index, bar ->
                    val target = if (appeared && maxTotal > 0 && !bar.isFuture) (bar.total / maxTotal).toFloat() else 0f
                    val fill by animatedFloat(target, (index * 20).coerceAtMost(400), "rhythm")
                    val isSelected = bar.key == selectedKey
                    val capsule = RoundedCornerShape(50)
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .neuInset(capsule)
                            .clip(capsule)
                            .clickable(role = Role.Button) { picked = bar.key }
                    ) {
                        // A minimum height so tiny amounts are still visible
                        val shown = if (fill > 0f) fill.coerceAtLeast(0.06f) else 0f
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .fillMaxHeight(shown)
                                .clip(capsule)
                                .background(
                                    Brush.verticalGradient(
                                        if (isSelected) listOf(Holo.iridescent[3], Holo.iridescent[1], Holo.iridescent[2])
                                        else listOf(Holo.iridescent[1].copy(alpha = 0.85f), Holo.iridescent[2].copy(alpha = 0.85f))
                                    )
                                )
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            // Axis labels (sparse when there are many bars)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (dense) 2.dp else 8.dp)
            ) {
                bars.forEachIndexed { index, bar ->
                    val show = !dense || index % 5 == 0 || bar.isNow
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (show) {
                            Text(
                                bar.axis,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (bar.key == selectedKey) FontWeight.Bold else FontWeight.Normal,
                                color = if (bar.key == selectedKey) scheme.primary else scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Visible
                            )
                        }
                    }
                }
            }
        }
    }
}
