package com.astrix.badge.ui.insights

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.astrix.badge.data.account.GoogleAccountStore
import com.astrix.badge.data.backup.DRIVE_FILE_SCOPE
import com.astrix.badge.data.backup.DriveBackup
import com.astrix.badge.data.backup.rememberDriveRunner
import com.astrix.badge.data.export.buildYearCsv
import com.astrix.badge.data.export.buildYearSummary
import com.astrix.badge.data.export.buildYearXlsx
import com.astrix.badge.data.local.Budget
import com.astrix.badge.data.local.Category
import com.astrix.badge.data.local.CategoryTotal
import com.astrix.badge.data.local.MonthCategoryTotal
import com.astrix.badge.data.util.DateRange
import com.astrix.badge.data.util.HistoryFilter
import com.astrix.badge.data.util.display
import com.astrix.badge.data.util.money
import com.astrix.badge.ui.components.Card
import com.astrix.badge.ui.components.CategoryChips
import com.astrix.badge.ui.components.NeuChip
import com.astrix.badge.ui.components.NeuIconButton
import com.astrix.badge.ui.components.NeuRadio
import com.astrix.badge.ui.components.ScreenBackground
import com.astrix.badge.ui.components.plural
import com.astrix.badge.ui.theme.Holo
import com.astrix.badge.ui.theme.LocalNeu
import com.astrix.badge.ui.theme.neuInset
import com.astrix.badge.ui.viewmodel.BadgeViewModel
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt
import java.time.format.TextStyle as JavaTextStyle

// One month's total, used for the strip under each year
private class MonthBar(val monthNumber: Int, val total: Double)

// One slice of a mini donut
private class DonutSegment(val amount: Double, val color: Color)

// One row of the list: a month or a year
private class PeriodSummary(
    val key: String,
    val title: String,
    val total: Double,
    val count: Int,
    val categories: List<CategoryTotal>,
    val start: Long,
    val end: Long,
    val months: List<MonthBar>,
    val isCurrent: Boolean,
    // Total of ALL categories in this period (differs from total when a category filter is on)
    val overallTotal: Double
)

private fun buildPeriods(
    rows: List<MonthCategoryTotal>,
    years: Boolean,
    categoryFilter: Long?
): List<PeriodSummary> {
    val zone = ZoneId.systemDefault()
    fun ms(date: LocalDate): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()
    fun keyOf(r: MonthCategoryTotal): String = if (years) r.month.take(4) else r.month

    val overall = rows.groupBy { keyOf(it) }.mapValues { (_, g) -> g.sumOf { it.total } }
    val used = if (categoryFilter != null) rows.filter { it.categoryId == categoryFilter } else rows
    val nowMonth = YearMonth.now().toString()
    val nowYear = LocalDate.now().year.toString()

    return used
        .groupBy { keyOf(it) }
        .map { (key, group) ->
            val categories = group
                .groupBy { it.categoryId }
                .map { (id, items) -> CategoryTotal(id, items.sumOf { it.total }) }
                .sortedByDescending { it.total }
            val total = group.sumOf { it.total }
            val count = group.sumOf { it.expenseCount }

            if (years) {
                val year = key.toInt()
                val byMonth = group.groupBy { it.month.takeLast(2).toInt() }
                PeriodSummary(
                    key = key,
                    title = key,
                    total = total,
                    count = count,
                    categories = categories,
                    start = ms(LocalDate.of(year, 1, 1)),
                    end = ms(LocalDate.of(year + 1, 1, 1)),
                    months = (1..12).map { m -> MonthBar(m, byMonth[m]?.sumOf { it.total } ?: 0.0) },
                    isCurrent = key == nowYear,
                    overallTotal = overall[key] ?: total
                )
            } else {
                val ym = YearMonth.parse(key)
                PeriodSummary(
                    key = key,
                    title = monthTitle(ym),
                    total = total,
                    count = count,
                    categories = categories,
                    start = ms(ym.atDay(1)),
                    end = ms(ym.plusMonths(1).atDay(1)),
                    months = emptyList(),
                    isCurrent = key == nowMonth,
                    overallTotal = overall[key] ?: total
                )
            }
        }
        .sortedByDescending { it.key }
}

private fun monthTitle(ym: YearMonth): String =
    ym.month.getDisplayName(JavaTextStyle.FULL, Locale.getDefault()) + " " + ym.year

private fun sharePercent(part: Double, whole: Double): String {
    if (whole <= 0.0 || part <= 0.0) return "0"
    val p = (part / whole * 100).roundToInt()
    return if (p == 0) "<1" else p.toString()
}

// Text and "is over" flag for the monthly budgets, or null when no monthly budgets exist
private fun budgetSummary(p: PeriodSummary, budgets: List<Budget>): Pair<String, Boolean>? {
    if (budgets.isEmpty()) return null
    val over = budgets.count { b ->
        val spent = if (b.categoryId == null) {
            p.total
        } else {
            p.categories.firstOrNull { it.categoryId == b.categoryId }?.total ?: 0.0
        }
        spent > b.limitAmount
    }
    val suffix = if (p.isCurrent) " so far" else ""
    val text = when {
        over == 0 && budgets.size == 1 -> "Within your monthly budget$suffix"
        over == 0 -> "Within all " + budgets.size + " monthly budgets" + suffix
        budgets.size == 1 -> "Over your monthly budget$suffix"
        else -> "Over " + over + " of " + budgets.size + " monthly budgets" + suffix
    }
    return text to (over > 0)
}

// Writes the exported bytes to the file the user picked on Android's Save as screen
private fun saveToUri(context: Context, uri: Uri, bytes: ByteArray) {
    try {
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
        Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(context, "Couldn't save the file", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun PeriodListScreen(
    vm: BadgeViewModel,
    years: Boolean,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenStatistics: () -> Unit
) {
    val rows by vm.monthCategoryTotals.collectAsState()
    val categories by vm.categories.collectAsState()
    val budgets by vm.budgets.collectAsState()
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    var filterId by rememberSaveable { mutableStateOf<Long?>(null) }
    val filtered = filterId != null
    val filterName = filterId?.let { categoryById[it]?.display() } ?: "this category"

    val periods = remember(rows, years, filterId) { buildPeriods(rows, years, filterId) }
    val byKey = remember(periods) { periods.associateBy { it.key } }
    val monthlyBudgets = remember(budgets) { budgets.filter { it.period == "MONTH" } }

    // Year summary export: CSV or Excel through Save as, or a Google Sheet in Drive
    val context = LocalContext.current
    val account = GoogleAccountStore.account
    var exportYear by remember { mutableStateOf<Int?>(null) }
    var showExport by remember { mutableStateOf(false) }
    var exportFormat by remember { mutableStateOf("csv") }
    var exportBusy by remember { mutableStateOf(false) }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val year = exportYear
        if (uri != null && year != null) {
            val table = buildYearSummary(year, rows, categories)
            saveToUri(context, uri, buildYearCsv(table, bom = true).toByteArray(Charsets.UTF_8))
        }
    }
    val xlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        val year = exportYear
        if (uri != null && year != null) {
            val table = buildYearSummary(year, rows, categories)
            saveToUri(context, uri, buildYearXlsx(table))
        }
    }
    val runDrive = rememberDriveRunner(
        account?.email ?: "",
        onBusy = { exportBusy = it },
        onError = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() },
        scope = DRIVE_FILE_SCOPE
    )

    if (showExport && exportYear != null) {
        val year = exportYear
        AlertDialog(
            onDismissRequest = { showExport = false },
            title = { Text("Export $year summary") },
            text = {
                Column {
                    Text(
                        "One row per month with a column for each category, plus a total row.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    PeriodExportOption("csv", "CSV", "Opens in any spreadsheet app", true, exportFormat) { exportFormat = it }
                    PeriodExportOption("xlsx", "Excel (.xlsx)", "Formatted amounts and a bold total row", true, exportFormat) { exportFormat = it }
                    PeriodExportOption(
                        "sheets", "Google Sheets",
                        if (account != null) "Creates a spreadsheet in your Drive"
                        else "Sign in with Google to use this",
                        account != null, exportFormat
                    ) { exportFormat = it }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !exportBusy,
                    onClick = {
                        showExport = false
                        val y = exportYear
                        if (y != null) {
                            when (exportFormat) {
                                "csv" -> csvLauncher.launch("Badge-$y-summary.csv")
                                "xlsx" -> xlsxLauncher.launch("Badge-$y-summary.xlsx")
                                else -> runDrive { token ->
                                    val table = buildYearSummary(y, rows, categories)
                                    val link = DriveBackup.createSheet(
                                        token,
                                        "Badge $y summary",
                                        buildYearCsv(table, bom = false)
                                    )
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, link.toUri())
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        }
                    }
                ) { Text("Export") }
            },
            dismissButton = { TextButton(onClick = { showExport = false }) { Text("Cancel") } }
        )
    }

    // Highest and lowest only count finished periods (the current one is still in progress)
    val complete = remember(periods) { periods.filter { !it.isCurrent } }
    val highestKey = if (complete.size >= 2) complete.maxByOrNull { it.total }?.key else null
    val lowestKey = if (complete.size >= 2) complete.minByOrNull { it.total }?.key else null

    fun openHistory(p: PeriodSummary) {
        vm.updateFilter {
            HistoryFilter(
                sort = it.sort,
                categoryId = filterId,
                range = DateRange.CUSTOM,
                customFrom = p.start,
                customTo = p.end
            )
        }
        onOpenHistory()
    }

    fun openStatistics(p: PeriodSummary) {
        if (p.isCurrent) {
            // The current period uses the normal chips, so projections still work
            vm.setInsightPeriod(if (years) InsightPeriod.YEAR else InsightPeriod.MONTH)
        } else {
            vm.openCustomPeriod(CustomSpan(p.start, p.end, years, p.title))
        }
        onOpenStatistics()
    }

    val unit = if (years) "year" else "month"

    ScreenBackground(Modifier.fillMaxSize(), padTop = true) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NeuIconButton(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    "Back",
                    onClick = onBack,
                    size = 40.dp,
                    modifier = Modifier.padding(start = 12.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    if (years) "Spending by year" else "Spending by month",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    CategoryChips(
                        categories = categories,
                        selected = filterId,
                        anyLabel = "All categories",
                        onSelect = { filterId = it }
                    )
                }

                if (periods.isEmpty()) {
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Text(
                                if (filtered) "No expenses in $filterName yet." else "No expenses recorded yet.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    item {
                        Text(
                            if (filtered) {
                                "Tap a $unit to see its $filterName expenses in History."
                            } else {
                                "Tap a $unit to open its full statistics."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    item { SummaryCard(complete, unit) }
                    items(periods, key = { it.key }) { p ->
                        val tag = when {
                            highestKey == lowestKey -> null
                            p.key == highestKey -> "Highest"
                            p.key == lowestKey -> "Lowest"
                            else -> null
                        }
                        val onCardClick: () -> Unit = {
                            if (filtered) openHistory(p) else openStatistics(p)
                        }
                        if (years) {
                            YearCard(
                                p = p,
                                previous = byKey[(p.key.toInt() - 1).toString()],
                                filtered = filtered,
                                categoryById = categoryById,
                                tag = tag,
                                onClick = onCardClick,
                                onExport = {
                                    exportYear = p.key.toInt()
                                    showExport = true
                                },
                                onViewExpenses = { openHistory(p) }
                            )
                        } else {
                            MonthCard(
                                p = p,
                                previous = byKey[YearMonth.parse(p.key).minusMonths(1).toString()],
                                budgets = monthlyBudgets,
                                filtered = filtered,
                                categoryById = categoryById,
                                tag = tag,
                                onClick = onCardClick,
                                onViewExpenses = { openHistory(p) }
                            )
                        }
                    }
                }
            }
        }
    }
}

// Highest, lowest and average over the finished periods
@Composable
private fun SummaryCard(complete: List<PeriodSummary>, unit: String) {
    if (complete.size < 2) return
    val highest = complete.maxByOrNull { it.total } ?: return
    val lowest = complete.minByOrNull { it.total } ?: return
    val average = complete.sumOf { it.total } / complete.size

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SummaryItem("Highest", highest.title, money(highest.total), Modifier.weight(1f))
        SummaryItem("Lowest", lowest.title, money(lowest.total), Modifier.weight(1f))
        SummaryItem("Average", "per $unit", money(average), Modifier.weight(1f))
    }
}

@Composable
private fun SummaryItem(label: String, caption: String, amount: String, modifier: Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier
            .neuInset(RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = muted)
        Text(
            amount,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            caption,
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// Small "Highest" / "Lowest" label next to a title
@Composable
private fun PeriodTag(text: String) {
    val scheme = MaterialTheme.colorScheme
    val high = text == "Highest"
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = if (high) scheme.error else scheme.primary,
        modifier = Modifier
            .neuInset(RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

// The slices for a donut: category split normally, "this category vs the rest" when filtered
@Composable
private fun donutSegments(p: PeriodSummary, rows: List<BarRow>, filtered: Boolean): List<DonutSegment> {
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    if (!filtered) {
        return rows.mapIndexed { index, row -> DonutSegment(row.amount, donutColor(index, row, neutral)) }
    }
    val first = rows.firstOrNull()
    val mine = DonutSegment(p.total, if (first != null) donutColor(0, first, neutral) else neutral)
    val rest = (p.overallTotal - p.total).coerceAtLeast(0.0)
    return if (rest > 0.0) listOf(mine, DonutSegment(rest, neutral.copy(alpha = 0.25f))) else listOf(mine)
}

// A month: total, count, top category, comparison, budget status, and a small donut
@Composable
private fun MonthCard(
    p: PeriodSummary,
    previous: PeriodSummary?,
    budgets: List<Budget>,
    filtered: Boolean,
    categoryById: Map<Long, Category>,
    tag: String?,
    onClick: () -> Unit,
    onViewExpenses: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val rows = remember(p, categoryById) { buildRows(p.categories, categoryById) }
    val top = rows.firstOrNull()
    val segments = donutSegments(p, rows, filtered)
    val budgetLine = if (filtered) null else budgetSummary(p, budgets)
    val subtitle = plural(p.count, "expense") + when {
        filtered -> " · " + sharePercent(p.total, p.overallTotal) + "% of the month"
        top != null -> " · Top: " + top.label
        else -> ""
    }

    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.title, style = MaterialTheme.typography.titleMedium)
                        if (tag != null) {
                            Spacer(Modifier.width(8.dp))
                            PeriodTag(tag)
                        }
                    }
                    Text(
                        money(p.total),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                MiniDonut(segments, 64.dp)
            }

            // A month still in progress can't be fairly compared with a full one
            if (!p.isCurrent && previous != null) {
                Spacer(Modifier.height(8.dp))
                CompareLine(p.total, previous.total, previous.title)
            }

            if (budgetLine != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    budgetLine.first,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (budgetLine.second) scheme.error else scheme.primary
                )
            }

            if (!filtered) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    NeuChip("View expenses", false, onViewExpenses)
                }
            }
        }
    }
}

// A year: more detail than a month (month strip, averages, top categories, comparison)
@Composable
private fun YearCard(
    p: PeriodSummary,
    previous: PeriodSummary?,
    filtered: Boolean,
    categoryById: Map<Long, Category>,
    tag: String?,
    onClick: () -> Unit,
    onExport: () -> Unit,
    onViewExpenses: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val rows = remember(p, categoryById) { buildRows(p.categories, categoryById) }
    val segments = donutSegments(p, rows, filtered)
    val sum = rows.sumOf { it.amount }.coerceAtLeast(0.01)
    val activeMonths = p.months.count { it.total > 0 }.coerceAtLeast(1)
    val busiest = p.months.maxByOrNull { it.total }
    val neutral = scheme.onSurfaceVariant

    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.title, style = MaterialTheme.typography.titleMedium)
                        if (tag != null) {
                            Spacer(Modifier.width(8.dp))
                            PeriodTag(tag)
                        }
                    }
                    Text(
                        money(p.total),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        plural(p.count, "expense") + " · " + plural(activeMonths, "active month"),
                        style = MaterialTheme.typography.bodySmall,
                        color = neutral
                    )
                }
                Spacer(Modifier.width(12.dp))
                MiniDonut(segments, 72.dp)
            }

            Spacer(Modifier.height(12.dp))
            MonthStrip(p.months)

            Spacer(Modifier.height(12.dp))
            DetailLine("Average per active month", money(p.total / activeMonths))
            if (busiest != null && busiest.total > 0) {
                val monthName = Month.of(busiest.monthNumber)
                    .getDisplayName(JavaTextStyle.FULL, LocalLocale.current.platformLocale)
                DetailLine("Busiest month", monthName + " · " + money(busiest.total))
            }

            if (filtered) {
                DetailLine("Share of all spending", sharePercent(p.total, p.overallTotal) + "%")
            } else {
                Spacer(Modifier.height(8.dp))
                rows.take(3).forEachIndexed { index, row ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(donutColor(index, row, neutral))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            row.label,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            money(row.amount),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            (row.amount / sum * 100).roundToInt().toString() + "%",
                            style = MaterialTheme.typography.bodySmall,
                            color = neutral,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(44.dp)
                        )
                    }
                }
            }

            // A year still in progress can't be fairly compared with a full one
            if (!p.isCurrent && previous != null) {
                Spacer(Modifier.height(8.dp))
                CompareLine(p.total, previous.total, previous.title)
            }

            if (!filtered) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    NeuChip("Export", false, onExport)
                    Spacer(Modifier.width(8.dp))
                    NeuChip("View expenses", false, onViewExpenses)
                }
            }
        }
    }
}

// One radio row in the export dialog
@Composable
private fun PeriodExportOption(
    key: String,
    title: String,
    subtitle: String,
    enabled: Boolean,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onSelect(key) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NeuRadio(selected = selected == key && enabled, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
    }
}

// Twelve small bars, one per month, with the month's first letter underneath
@Composable
private fun MonthStrip(months: List<MonthBar>) {
    val scheme = MaterialTheme.colorScheme
    val max = months.maxOfOrNull { it.total }?.takeIf { it > 0 } ?: 1.0

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        months.forEach { m ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .neuInset(RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (m.total > 0) {
                        val fraction = (m.total / max).toFloat().coerceIn(0.1f, 1f)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fraction)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Holo.iridescent[3], Holo.iridescent[1], Holo.iridescent[2])
                                    )
                                )
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    Month.of(m.monthNumber).getDisplayName(JavaTextStyle.NARROW, LocalLocale.current.platformLocale),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant
                )
            }
        }
    }
}

// A small ring chart
@Composable
private fun MiniDonut(segments: List<DonutSegment>, diameter: Dp) {
    val sum = segments.sumOf { it.amount }.coerceAtLeast(0.01)
    val neu = LocalNeu.current

    Canvas(Modifier.size(diameter)) {
        val strokeWidth = diameter.toPx() * 0.16f
        val inset = strokeWidth / 2
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        // The well the ring sits in
        drawArc(
            brush = Brush.linearGradient(listOf(neu.insetTop, neu.insetBottom)),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokeWidth + 3.dp.toPx())
        )
        val gap = if (segments.size > 1) 2f else 0f
        var startAngle = -90f
        segments.forEach { segment ->
            val sweep = (segment.amount / sum * 360.0).toFloat()
            drawArc(
                color = segment.color,
                startAngle = startAngle,
                sweepAngle = (sweep - gap).coerceAtLeast(0.5f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth)
            )
            startAngle += sweep
        }
    }
}
