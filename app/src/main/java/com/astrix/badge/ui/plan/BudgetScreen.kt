package com.astrix.badge.ui.plan

import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.astrix.badge.data.local.Budget
import com.astrix.badge.data.local.Category
import com.astrix.badge.data.util.display
import com.astrix.badge.data.util.money
import com.astrix.badge.data.util.plainAmount
import com.astrix.badge.ui.components.AmountField
import com.astrix.badge.ui.components.CategoryChips
import com.astrix.badge.ui.components.InsetPill
import com.astrix.badge.ui.components.LocalSelection
import com.astrix.badge.ui.components.NeuCheckbox
import com.astrix.badge.ui.components.NeuChip
import com.astrix.badge.ui.components.OutlinedTextField
import com.astrix.badge.ui.components.clearFocusOnTap
import com.astrix.badge.ui.components.liquid.LiquidBackground
import com.astrix.badge.ui.onboarding.LocalTourTargets
import com.astrix.badge.ui.theme.holoBorder
import com.astrix.badge.ui.theme.neuRaised
import com.astrix.badge.ui.viewmodel.BadgeViewModel
import kotlin.math.roundToInt

@Composable
fun BudgetScreen(vm: BadgeViewModel, onDelete: (Budget) -> Unit, newTrigger: Int = 0) {
    val tour = LocalTourTargets.current
    val selection = LocalSelection.current
    val haptics = LocalHapticFeedback.current
    val budgets by vm.budgets.collectAsState()
    val categories by vm.categories.collectAsState()
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Budget?>(null) }
    // The "+ New" button lives in the header; a changed counter means it was tapped
    val seenTrigger = remember { newTrigger }
    LaunchedEffect(newTrigger) { if (newTrigger != seenTrigger) showAdd = true }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(budgets, key = { it.id }) { b ->
                val spent by remember(b.period, b.categoryId) {
                    vm.spentFlow(b.period, b.categoryId)
                }.collectAsState(initial = 0.0)
                val ratio = if (b.limitAmount > 0) (spent / b.limitAmount).toFloat() else 0f
                val over = spent > b.limitAmount
                val left = b.limitAmount - spent
                val catName = categories.firstOrNull { it.id == b.categoryId }?.display() ?: "All spending"
                val resets = when (b.period) {
                    "DAY" -> "Resets daily"
                    "WEEK" -> "Resets weekly"
                    "YEAR" -> "Resets yearly"
                    else -> "Resets monthly"
                }
                val selected = selection.isSelected(b)
                val selecting = selection.active
                val shape = RoundedCornerShape(26.dp)
                val warn = ((ratio - 0.85f) / 0.15f).coerceIn(0f, 1f)

                Box(
                    Modifier
                        .fillMaxWidth()
                        .neuRaised(shape, 8.dp)
                        .then(if (selected) Modifier.holoBorder(shape, 2.dp) else Modifier)
                        .clip(shape)
                        .pointerInput(b, selecting) {
                            detectTapGestures(
                                onLongPress = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selection.toggle(b)
                                },
                                onTap = { if (selecting) selection.toggle(b) else editing = b }
                            )
                        }
                ) {
                    // A holographic liquid along the bottom, higher as the budget fills
                    run {
                        val brim = ratio >= 1f
                        LiquidBackground(
                            level = if (ratio > 0f) 0.22f + 0.6f * ratio.coerceIn(0f, 1f) else 0f,
                            full = brim,
                            warn = warn,
                            burst = true,
                            bubbles = false,
                            modifier = if (brim) Modifier.matchParentSize()
                            else Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(104.dp)
                        )
                    }
                    Column(Modifier.padding(start = 18.dp, top = 16.dp, end = 12.dp, bottom = 16.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    b.name.ifBlank { catName },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    (if (b.name.isNotBlank()) "$catName · " else "") +
                                        resets + " · " + (ratio * 100).roundToInt() + "% used",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (ratio >= 1f) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (selecting) {
                                NeuCheckbox(checked = selected, onCheckedChange = null)
                            } else {
                                InsetPill(if (over) money(-left) + " over" else money(left) + " left")
                                IconButton(onClick = { onDelete(b) }, modifier = Modifier.size(36.dp)) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = if (ratio >= 1f) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(40.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                money(spent),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                " / " + money(b.limitAmount),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        // Shown in the middle of the screen when there are no budgets
        if (budgets.isEmpty()) {
            Text(
                "No budgets yet. Tap + New to add.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp)
            )
        }
    }

    if (showAdd) {
        BudgetDialog(
            title = "New budget",
            initial = null,
            categories = categories,
            onDismiss = { showAdd = false },
            onSave = { n, p, c, a -> vm.addBudget(n, p, c, a); showAdd = false }
        )
    }

    editing?.let { b ->
        BudgetDialog(
            title = "Edit budget",
            initial = b,
            categories = categories,
            onDismiss = { editing = null },
            onSave = { n, p, c, a ->
                vm.updateBudget(b.copy(name = n, period = p, categoryId = c, limitAmount = a))
                editing = null
            }
        )
    }
}

@Composable
fun BudgetDialog(
    title: String,
    initial: Budget?,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (String, String, Long?, Double) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var period by remember { mutableStateOf(initial?.period ?: "MONTH") }
    var cat by remember { mutableStateOf(initial?.categoryId) }
    var amount by remember { mutableStateOf(initial?.let { plainAmount(it.limitAmount) } ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.clearFocusOnTap(),
        title = { Text(title) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("DAY", "WEEK", "MONTH", "YEAR").forEach { p ->
                            NeuChip(
                                label = p.lowercase().replaceFirstChar { it.uppercase() },
                                selected = period == p,
                                onClick = { period = p }
                            )
                        }
                    }
                    CategoryChips(categories, cat, anyLabel = "All") { cat = it }
                }
                AmountField(amount, { amount = it }, Modifier.fillMaxWidth(), label = "Limit")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                amount.toDoubleOrNull()?.takeIf { it > 0 }?.let { onSave(name.trim(), period, cat, it) }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
