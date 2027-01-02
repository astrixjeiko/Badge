package com.astrix.badge.ui.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astrix.badge.data.alerts.NotificationLog
import com.astrix.badge.data.local.Budget
import com.astrix.badge.data.local.CategoryTotal
import com.astrix.badge.data.local.Expense
import com.astrix.badge.data.util.dayLabel
import com.astrix.badge.data.util.display
import com.astrix.badge.data.util.formatTime
import com.astrix.badge.data.util.money
import com.astrix.badge.data.util.startOfDay
import com.astrix.badge.ui.components.EditExpenseDialog
import com.astrix.badge.ui.components.ExpenseRow
import com.astrix.badge.ui.components.HoloButton
import com.astrix.badge.ui.components.LocalSelection
import com.astrix.badge.ui.components.LocalTopInset
import com.astrix.badge.ui.components.NeuIconButton
import com.astrix.badge.ui.components.liquid.AnimationStore
import com.astrix.badge.ui.components.liquid.LiquidBackground
import com.astrix.badge.ui.components.liquid.LocalPageActive
import com.astrix.badge.ui.components.pressScale
import com.astrix.badge.ui.onboarding.LocalTourTargets
import com.astrix.badge.ui.onboarding.TourTarget
import com.astrix.badge.ui.onboarding.tourTarget
import com.astrix.badge.ui.plan.DueSection
import com.astrix.badge.ui.theme.Holo
import com.astrix.badge.ui.theme.LocalNeu
import com.astrix.badge.ui.theme.holoFill
import com.astrix.badge.ui.theme.neuRaised
import com.astrix.badge.ui.viewmodel.BadgeViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val WARN_START = 0.85f

// The three cards of the carousel
private enum class SummaryPeriod(
    val title: String,
    val days: Double,
    val budgetKey: String
) {
    TODAY("Spent today", 1.0, "DAY"),
    WEEK("Spent this week", 7.0, "WEEK"),
    MONTH("Spent this month", 30.0, "MONTH")
}

private class SummaryData(val spent: Double, val limit: Double, val ratio: Float)

// Overall budgets of a period if there are any
private fun periodBudget(budgets: List<Budget>, key: String): Double {
    val ofPeriod = budgets.filter { it.period == key }
    val overall = ofPeriod.filter { it.categoryId == null }
    return (overall.ifEmpty { ofPeriod }).sumOf { it.limitAmount }
}

// The amount the card fills toward for a period
private fun budgetFor(budgets: List<Budget>, period: SummaryPeriod, fallbackDaily: Double): Double {
    val exact = periodBudget(budgets, period.budgetKey)
    if (exact > 0) return exact
    val perDay = listOf(
        periodBudget(budgets, "DAY"),
        periodBudget(budgets, "WEEK") / 7.0,
        periodBudget(budgets, "MONTH") / 30.0,
        periodBudget(budgets, "YEAR") / 365.0
    ).firstOrNull { it > 0 }
    return (perDay ?: fallbackDaily) * period.days
}

// Limit of one group of budgets (all for one category) for the card's period; 0 if none apply
private fun scopedLimit(budgets: List<Budget>, period: SummaryPeriod): Double {
    fun of(key: String) = budgets.filter { it.period == key }.sumOf { it.limitAmount }
    val exact = of(period.budgetKey)
    if (exact > 0) return exact
    val perDay = listOf(
        of("DAY"),
        of("WEEK") / 7.0,
        of("MONTH") / 30.0,
        of("YEAR") / 365.0
    ).firstOrNull { it > 0 }
    return if (perDay != null) perDay * period.days else 0.0
}

// How full the most-used category budget is (0 when there are no category budgets)
private fun categoryRatio(
    budgets: List<Budget>,
    period: SummaryPeriod,
    categoryTotals: List<CategoryTotal>
): Float {
    val spentBy = categoryTotals.associate { it.categoryId to it.total }
    return budgets
        .filter { it.categoryId != null }
        .groupBy { it.categoryId }
        .maxOfOrNull { (id, list) ->
            val limit = scopedLimit(list, period)
            if (limit > 0) ((spentBy[id] ?: 0.0) / limit).toFloat() else 0f
        } ?: 0f
}

@Composable
private fun SummaryCard(
    period: SummaryPeriod,
    data: SummaryData,
    hasBudget: Boolean,
    modifier: Modifier = Modifier
) {
    val ratio = data.ratio
    // Nothing spent means an empty card, whatever the category budgets say
    val full = data.spent > 0 && data.limit > 0 && ratio >= 1f
    val level = when {
        data.spent <= 0 -> 0f
        data.limit > 0 -> ratio.coerceIn(0f, 1f)
        data.spent > 0 -> 0.4f
        else -> 0f
    }
    val warnTarget = ((ratio - WARN_START) / (1f - WARN_START)).coerceIn(0f, 1f)
    val warn by animateFloatAsState(
        targetValue = warnTarget,
        animationSpec = if (AnimationStore.enabled) tween(700) else snap(),
        label = "card-warning"
    )
    val scheme = MaterialTheme.colorScheme
    val shadow = Shadow(Color.Black.copy(alpha = if (LocalNeu.current.isDark) 0.45f else 0f), blurRadius = 8f)

    Box(
        modifier
            .fillMaxWidth()
            .height(160.dp)
    ) {
        LiquidBackground(
            level = level,
            full = full,
            warn = warn,
            burst = true,
            modifier = Modifier.matchParentSize()
        )
        Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
            Text(
                period.title,
                style = MaterialTheme.typography.labelLarge.copy(shadow = shadow),
                color = lerp(scheme.primary, scheme.onSurface, warn),
                maxLines = 1
            )
            Text(
                money(data.spent),
                style = MaterialTheme.typography.displayMedium.copy(shadow = shadow),
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (hasBudget && data.limit > 0) {
                val left = data.limit - data.spent
                Text(
                    if (left >= 0) money(left) + " left of " + money(data.limit)
                    else money(-left) + " over " + money(data.limit),
                    style = MaterialTheme.typography.bodyMedium.copy(shadow = shadow),
                    color = scheme.onSurface.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // A clear badge says why the card turned warm
        if (full) {
            val status = when {
                data.spent > data.limit -> "Over budget"
                data.spent == data.limit -> "Limit reached"
                else -> "Category limit reached"
            }
            Text(
                status,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFFE11D48), Color(0xFFDB2777))),
                        RoundedCornerShape(50)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun PagerDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    val idle = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    Row(modifier, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val on = i == current
            val width by animateDpAsState(
                targetValue = if (on) 20.dp else 6.dp,
                animationSpec = if (AnimationStore.enabled) tween(250) else snap(),
                label = "dot-width"
            )
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .height(6.dp)
                    .width(width)
                    .then(
                        if (on) Modifier.background(Holo.horizontal(), CircleShape)
                        else Modifier.background(idle, CircleShape)
                    )
            )
        }
    }
}

@Composable
private fun QuickTile(icon: String, label: String, amount: Double, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val source = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .pressScale(source)
            .neuRaised(shape, 6.dp)
            .clip(shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        Text(icon.ifBlank { "💸" }, fontSize = 22.sp)
        Text(
            label.ifBlank { "Quick" },
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            money(amount),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
private fun CustomTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    val source = remember { MutableInteractionSource() }
    val ink = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .pressScale(source)
            .holoFill(shape)
            .clip(shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Add, contentDescription = null, tint = ink, modifier = Modifier.size(34.dp))
        Spacer(Modifier.height(2.dp))
        Text("Custom", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ink)
    }
}

@Composable
fun HomeScreen(
    vm: BadgeViewModel,
    onSeeAll: () -> Unit,
    onOpenCustom: () -> Unit,
    onOpenNotices: () -> Unit,
    onDelete: (Expense) -> Unit
) {
    val recent by vm.recent.collectAsState()
    val today by vm.todayTotal.collectAsState()
    val week by vm.weekTotal.collectAsState()
    val month by vm.monthTotal.collectAsState()
    val categories by vm.categories.collectAsState()
    val quick by vm.quickButtons.collectAsState()
    val accounts by vm.accounts.collectAsState()
    val due by vm.dueRecurring.collectAsState()
    val todayCategories by vm.todayCategories.collectAsState()
    val weekCategories by vm.weekCategories.collectAsState()
    val monthCategories by vm.monthCategories.collectAsState()
    val reference by vm.dailyReference.collectAsState()
    val budgets by vm.budgets.collectAsState()
    val resumes by vm.resumes.collectAsState()
    val notices by NotificationLog.items.collectAsState()
    val unread = notices.count { !it.read }
    val dueOffset = if (due.isNotEmpty()) 1 else 0

    // Spent, limit and how full the card is, for Daily, Weekly and Monthly
    val totals = listOf(today, week, month)
    val categoryTotals = listOf(todayCategories, weekCategories, monthCategories)
    val summaries = SummaryPeriod.entries.mapIndexed { i, p ->
        val limit = budgetFor(budgets, p, reference.amount)
        // The card follows the most-used budget: the overall one, or any single category's
        val ratio = if (limit > 0) {
            maxOf((totals[i] / limit).toFloat(), categoryRatio(budgets, p, categoryTotals[i]))
        } else 0f
        SummaryData(totals[i], limit, ratio)
    }

    var editing by remember { mutableStateOf<Expense?>(null) }
    val dateText = remember(resumes) {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
    }

    val tour = LocalTourTargets.current
    val selection = LocalSelection.current
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val pagerState = rememberPagerState { SummaryPeriod.entries.size }
    val pageActive = LocalPageActive.current

    LaunchedEffect(tour.active) {
        when (tour.active) {
            TourTarget.SUMMARY -> listState.animateScrollToItem(0)
            TourTarget.QUICK_ADD, TourTarget.CUSTOM_AMOUNT -> listState.animateScrollToItem(2 + dueOffset)
            TourTarget.NOTIFICATIONS -> listState.animateScrollToItem(0)
            else -> Unit
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(top = LocalTopInset.current, bottom = 16.dp)
    ) {
        // Date and the bell for recurring expenses
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    dateText,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    NeuIconButton(
                        Icons.Default.Notifications,
                        "Notifications",
                        onOpenNotices,
                        modifier = Modifier.tourTarget(tour, TourTarget.NOTIFICATIONS)
                    )
                    if (unread > 0) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                unread.coerceAtMost(9).toString(),
                                color = MaterialTheme.colorScheme.onError,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Daily, weekly and monthly spending: swipe between the three cards
        item {
            Column(Modifier.tourTarget(tour, TourTarget.SUMMARY)) {
                // A raised card; the liquid cards swipe inside it and never show their sides
                val well = RoundedCornerShape(28.dp)
                Box(
                    Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .neuRaised(well, 10.dp)
                        .clip(well)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                        val active = pageActive && (pagerState.currentPage == page || pagerState.targetPage == page)
                        CompositionLocalProvider(LocalPageActive provides active) {
                            SummaryCard(
                                period = SummaryPeriod.entries[page],
                                data = summaries[page],
                                hasBudget = budgets.isNotEmpty()
                            )
                        }
                    }
                }
                PagerDots(
                    count = SummaryPeriod.entries.size,
                    current = pagerState.currentPage,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                )
            }
        }

        // Recurring expenses that are due
        if (due.isNotEmpty()) {
            item(key = "due") {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    DueSection(
                        due = due,
                        onAdd = { vm.confirmRecurring(it) },
                        onSkip = { vm.skipRecurring(it) }
                    )
                }
            }
        }

        // Quick add: every button is shown at once. Up to 3 buttons share a row with Custom;
        // with more, the buttons form a 4-column grid and Custom is a wide button underneath.
        item {
            val inRow = quick.size <= 3
            Column(Modifier.padding(top = 12.dp)) {
                Text(
                    "Quick add",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val cells = quick.size + if (inRow) 1 else 0
                    Column(
                        Modifier.fillMaxWidth().tourTarget(tour, TourTarget.QUICK_ADD),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        (0 until cells).toList().chunked(4).forEach { rowCells ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                rowCells.forEach { i ->
                                    Box(Modifier.weight(1f)) {
                                        if (i < quick.size) {
                                            val b = quick[i]
                                            val icon = categories.firstOrNull { it.id == b.categoryId }?.icon.orEmpty()
                                            QuickTile(icon, b.label, b.amount) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                vm.addExpense(b.amount, b.categoryId, b.label, b.accountId)
                                            }
                                        } else {
                                            CustomTile(
                                                onClick = onOpenCustom,
                                                modifier = Modifier.tourTarget(tour, TourTarget.CUSTOM_AMOUNT)
                                            )
                                        }
                                    }
                                }
                                repeat(4 - rowCells.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    if (!inRow) {
                        HoloButton(
                            text = "Custom amount",
                            onClick = onOpenCustom,
                            icon = Icons.Default.Add,
                            height = 52.dp,
                            modifier = Modifier.fillMaxWidth().tourTarget(tour, TourTarget.CUSTOM_AMOUNT)
                        )
                    }
                    if (quick.isEmpty()) {
                        Text(
                            "Add quick buttons in Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }
        }

        // The latest expenses
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Recent",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = onSeeAll) { Text("View all") }
            }
        }

        if (recent.isEmpty()) {
            item {
                Text(
                    "No expenses yet. Tap a quick button or Custom to add one.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
        }

        itemsIndexed(recent, key = { _, e -> e.id }) { index, e ->
            val day = startOfDay(e.timestamp)
            val newDay = index == 0 || startOfDay(recent[index - 1].timestamp) != day
            Column {
                if (newDay) {
                    Text(
                        dayLabel(day),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 22.dp, top = 8.dp, bottom = 2.dp)
                    )
                }
                ExpenseRow(
                    expense = e,
                    categoryText = categories.firstOrNull { it.id == e.categoryId }?.display(),
                    detailText = formatTime(e.timestamp),
                    account = accounts.firstOrNull { it.id == e.accountId },
                    selection = selection,
                    onEdit = { editing = e },
                    onDelete = { onDelete(e) }
                )
            }
        }
    }

    editing?.let { e ->
        EditExpenseDialog(
            expense = e,
            categories = categories,
            accounts = accounts,
            onDismiss = { editing = null },
            onSave = { vm.updateExpense(it); editing = null }
        )
    }
}
