package com.astrix.badge.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astrix.badge.data.local.Account
import com.astrix.badge.data.local.Budget
import com.astrix.badge.data.local.Expense
import com.astrix.badge.data.util.money
import com.astrix.badge.ui.theme.holoBorder
import com.astrix.badge.ui.theme.neuRaised

class SelectionState {
    var expenses by mutableStateOf<Map<Long, Expense>>(emptyMap())
        private set
    var budgets by mutableStateOf<Map<Long, Budget>>(emptyMap())
        private set

    val count: Int get() = expenses.size + budgets.size
    val active: Boolean get() = count > 0

    fun isSelected(e: Expense) = e.id in expenses
    fun isSelected(b: Budget) = b.id in budgets

    fun toggle(e: Expense) {
        expenses = if (e.id in expenses) expenses - e.id else expenses + (e.id to e)
    }

    fun toggle(b: Budget) {
        budgets = if (b.id in budgets) budgets - b.id else budgets + (b.id to b)
    }

    fun selectExpenses(list: List<Expense>) { expenses = list.associateBy { it.id } }
    fun selectBudgets(list: List<Budget>) { budgets = list.associateBy { it.id } }

    fun clear() {
        expenses = emptyMap()
        budgets = emptyMap()
    }
}

val LocalSelection = compositionLocalOf { SelectionState() }

fun plural(n: Int, word: String): String = n.toString() + " " + word + if (n == 1) "" else "s"

// Same raised, round-cornered panel as the History header
@Composable
fun SelectionBar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: (() -> Unit)?,
    onSetAccount: (() -> Unit)?,
    onDelete: () -> Unit,
    total: Double = 0.0
) {
    val panel = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
    // The space underneath keeps the panel's shadow from being cut off
    Box(Modifier.padding(bottom = 12.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .neuRaised(panel, 14.dp)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NeuIconButton(Icons.Default.Close, "Cancel selection", onClick = onClose)
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                if (total > 0) {
                    Text(
                        money(total),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    "$count selected",
                    style = if (total > 0) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium,
                    color = if (total > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            if (onSelectAll != null) {
                NeuIconButton(Icons.Default.SelectAll, "Select all", onClick = onSelectAll)
            }
            if (onSetAccount != null) {
                NeuIconButton(Icons.Default.Sell, "Set account", onClick = onSetAccount)
            }
            NeuIconButton(
                Icons.Default.Delete,
                "Delete selected",
                onClick = onDelete,
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
fun ExpenseRow(
    expense: Expense,
    categoryText: String?,
    detailText: String,
    account: Account?,
    selection: SelectionState,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val selected = selection.isSelected(expense)
    val selecting = selection.active
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(20.dp)

    // "🍔 Food": the emoji goes in the round badge, the name stays as text
    val shown = categoryText.orEmpty()
    val icon = shown.substringBefore(' ', "").takeIf { it.isNotEmpty() && !it.first().isLetterOrDigit() }
    val categoryName = if (icon != null) shown.substringAfter(' ', "") else shown
    val title = expense.note.ifBlank { categoryName.ifBlank { "Expense" } }
    val subtitle = listOfNotNull(
        categoryName.takeIf { it.isNotBlank() && expense.note.isNotBlank() },
        detailText
    ).joinToString(" · ")

    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .fillMaxWidth()
            .neuRaised(shape, 5.dp)
            .then(if (selected) Modifier.holoBorder(shape, 2.dp) else Modifier)
            .clip(shape)
            .pointerInput(expense, selecting) {
                detectTapGestures(
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        selection.toggle(expense)
                    },
                    onTap = { if (selecting) selection.toggle(expense) else onEdit() }
                )
            }
            .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).neuRaised(CircleShape, 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(icon ?: "•", fontSize = 18.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (account != null) {
                    AccountPill(account, Modifier.padding(end = 6.dp))
                }
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            "-" + money(expense.amount),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        if (selecting) {
            NeuCheckbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(start = 6.dp, end = 6.dp))
        } else {
            Box(
                Modifier
                    .padding(start = 4.dp, end = 4.dp)
                    .size(36.dp)
                    .neuRaised(CircleShape, 4.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}
