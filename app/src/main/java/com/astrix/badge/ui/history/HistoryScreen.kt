package com.astrix.badge.ui.history

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.astrix.badge.data.local.Expense
import com.astrix.badge.data.util.DateRange
import com.astrix.badge.data.util.HistoryFilter
import com.astrix.badge.data.util.HistoryItem
import com.astrix.badge.data.util.SortOrder
import com.astrix.badge.data.util.dayKey
import com.astrix.badge.data.util.dayLabel
import com.astrix.badge.data.util.display
import com.astrix.badge.data.util.formatClock
import com.astrix.badge.data.util.formatTime
import com.astrix.badge.data.util.money
import com.astrix.badge.data.util.nextDayStart
import com.astrix.badge.data.util.pickerDayStart
import com.astrix.badge.data.util.rangeLabel
import com.astrix.badge.ui.components.AccountChips
import com.astrix.badge.ui.components.CategoryChips
import com.astrix.badge.ui.components.EditExpenseDialog
import com.astrix.badge.ui.components.ExpenseRow
import com.astrix.badge.ui.components.InsetPill
import com.astrix.badge.ui.components.LocalSelection
import com.astrix.badge.ui.components.LocalTopInset
import com.astrix.badge.ui.components.NeuChip
import com.astrix.badge.ui.components.NeuIconButton
import com.astrix.badge.ui.components.NeuSearchField
import com.astrix.badge.ui.components.ScreenHeader
import com.astrix.badge.ui.onboarding.LocalTourTargets
import com.astrix.badge.ui.onboarding.TourTarget
import com.astrix.badge.ui.onboarding.tourTarget
import com.astrix.badge.ui.theme.neuRaised
import com.astrix.badge.ui.viewmodel.BadgeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@Composable
fun HistoryScreen(vm: BadgeViewModel, onDelete: (Expense) -> Unit) {
    val tour = LocalTourTargets.current
    val selection = LocalSelection.current
    val rows = vm.history.collectAsLazyPagingItems()
    val categories by vm.categories.collectAsState()
    val accounts by vm.accounts.collectAsState()
    val filter by vm.filter.collectAsState()
    val total by vm.historyTotal.collectAsState()
    val count by vm.historyCount.collectAsState()
    val dayTotals by vm.dayTotals.collectAsState()

    var editing by remember { mutableStateOf<Expense?>(null) }
    var queryText by remember { mutableStateOf(filter.query) }
    var sortMenu by remember { mutableStateOf(false) }
    var showRangePicker by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // The search and filters tuck away while scrolling down and return when scrolling up,
    // so the list gets the whole screen
    var showFilters by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        var lastIndex = 0
        var lastOffset = 0
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                val delta = if (index != lastIndex) (index - lastIndex) * 10_000 else offset - lastOffset
                if (index == 0 && offset < 24) showFilters = true
                else if (delta > 30) showFilters = false
                else if (delta < -30) showFilters = true
                lastIndex = index
                lastOffset = offset
            }
    }

    LaunchedEffect(queryText) {
        delay(250.milliseconds)
        vm.updateFilter { it.copy(query = queryText) }
    }
    LaunchedEffect(filter) { listState.scrollToItem(0) }

    LaunchedEffect(Unit) {
        vm.restored.collect { id ->
            val index = withTimeoutOrNull(2.seconds) {
                snapshotFlow {
                    rows.itemSnapshotList.indexOfFirst {
                        (it as? HistoryItem.Entry)?.expense?.id == id
                    }
                }.first { it >= 0 }
            }
            if (index != null) {
                withFrameNanos { }
                withFrameNanos { }
                val target = (index - 1).coerceAtLeast(0)
                val above = target < listState.firstVisibleItemIndex ||
                        (target == listState.firstVisibleItemIndex && listState.firstVisibleItemScrollOffset > 0)
                if (above) listState.animateScrollToItem(target)
            }
        }
    }

    val hasFilters = queryText.isNotBlank() ||
            filter.categoryId != null ||
            filter.accountId != null ||
            filter.range != DateRange.ALL
    val showDates = filter.sort == SortOrder.HIGHEST || filter.sort == SortOrder.LOWEST

    Column(Modifier.fillMaxSize()) {
        // One raised card holds the title, search, sort and all the filters
        val panel = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
        Column(
            Modifier
                .zIndex(1f)
                .fillMaxWidth()
                .neuRaised(panel, 14.dp)
                .padding(top = LocalTopInset.current, bottom = 14.dp)
        ) {
            ScreenHeader(
                "History",
                trailing = {
                    InsetPill(count.toString() + (if (count == 1) " entry" else " entries") + " · " + money(total))
                }
            )
            AnimatedVisibility(
                visible = showFilters,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
            // The tour highlights search, sort and every filter chip together
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp).tourTarget(tour, TourTarget.SEARCH)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NeuSearchField(
                        value = queryText,
                        onValueChange = { queryText = it },
                        placeholder = "Search merchant, note...",
                        modifier = Modifier
                            .weight(1f)
                    )
                    Spacer(Modifier.width(12.dp))
                    Box {
                        NeuIconButton(Icons.AutoMirrored.Filled.Sort, "Sort", onClick = { sortMenu = true }, size = 48.dp)
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SortOrder.entries.forEach { sort ->
                                DropdownMenuItem(
                                    text = { Text((if (filter.sort == sort) "✓ " else "") + sort.label) },
                                    onClick = {
                                        vm.updateFilter { it.copy(sort = sort) }
                                        sortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                // Date range chips
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DateRange.entries.forEach { r ->
                        val label = if (r == DateRange.CUSTOM && filter.range == DateRange.CUSTOM) {
                            rangeLabel(filter.customFrom, filter.customTo)
                        } else {
                            r.label
                        }
                        NeuChip(
                            label = label,
                            selected = filter.range == r,
                            onClick = {
                                if (r == DateRange.CUSTOM) showRangePicker = true
                                else vm.updateFilter { it.copy(range = r) }
                            }
                        )
                    }
                }

                // Category chips
                CategoryChips(categories, filter.categoryId, anyLabel = "All") { id ->
                    vm.updateFilter { it.copy(categoryId = id) }
                }

                // Account chips
                AccountChips(accounts, filter.accountId, anyLabel = "All") { id ->
                    vm.updateFilter { it.copy(accountId = id) }
                }

                if (hasFilters) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(
                            "Clear filters",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    queryText = ""
                                    vm.updateFilter { HistoryFilter(sort = it.sort) }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            }
        }

        // List
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(
                    count = rows.itemCount,
                    key = rows.itemKey { item ->
                        when (item) {
                            is HistoryItem.Header -> "h" + item.dayStart
                            is HistoryItem.Entry -> "e" + item.expense.id
                        }
                    }
                ) { index ->
                    when (val item = rows[index]) {
                        is HistoryItem.Header -> Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                dayLabel(item.dayStart),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                dayTotals[dayKey(item.dayStart)]?.let { money(it) } ?: "",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        is HistoryItem.Entry -> {
                            val e = item.expense
                            ExpenseRow(
                                expense = e,
                                categoryText = categories.firstOrNull { it.id == e.categoryId }?.display(),
                                detailText = if (showDates) formatTime(e.timestamp) else formatClock(e.timestamp),
                                account = accounts.firstOrNull { it.id == e.accountId },
                                selection = selection,
                                onEdit = { editing = e },
                                onDelete = { onDelete(e) }
                            )
                        }
                        null -> Spacer(Modifier.height(1.dp))
                    }
                }
            }

            if (rows.itemCount == 0 && rows.loadState.refresh is LoadState.NotLoading) {
                Text(
                    if (hasFilters) "No matching expenses." else "No expenses yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center)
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

    if (showRangePicker) {
        DateRangeDialog(
            onDismiss = { showRangePicker = false },
            onConfirm = { from, to ->
                vm.updateFilter { it.copy(range = DateRange.CUSTOM, customFrom = from, customTo = to) }
                showRangePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeDialog(onDismiss: () -> Unit, onConfirm: (Long, Long) -> Unit) {
    val state = rememberDateRangePickerState()
    val start = state.selectedStartDateMillis
    val end = state.selectedEndDateMillis

    // One short line that guides you, then shows the chosen range
    val headlineText = when {
        start == null -> "Choose a start date"
        end == null -> "Now choose an end date"
        else -> rangeLabel(pickerDayStart(start), nextDayStart(pickerDayStart(end)))
    }

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = start != null,
                onClick = {
                    val s = start ?: return@TextButton
                    val e = end ?: s
                    onConfirm(pickerDayStart(s), nextDayStart(pickerDayStart(e)))
                }
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        DateRangePicker(
            state = state,
            modifier = Modifier.height(500.dp),
            title = {
                Text(
                    "Select dates",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp)
                )
            },
            headline = {
                Text(
                    headlineText,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp)
                )
            },
            showModeToggle = false
        )
    }
}
