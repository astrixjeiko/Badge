package com.astrix.badge.ui.components

import android.annotation.SuppressLint
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.astrix.badge.data.local.Account
import com.astrix.badge.data.local.Category
import com.astrix.badge.data.local.Expense
import com.astrix.badge.data.local.QuickButton
import com.astrix.badge.data.util.formatClock
import com.astrix.badge.data.util.formatDate
import com.astrix.badge.data.util.fromPickerMillis
import com.astrix.badge.data.util.hourOf
import com.astrix.badge.data.util.minuteOf
import com.astrix.badge.data.util.plainAmount
import com.astrix.badge.data.util.toPickerMillis
import com.astrix.badge.data.util.withTime
import com.astrix.badge.ui.components.emoji.EmojiPickerDialog
import com.astrix.badge.ui.components.emoji.IconPickerButton

@Composable
fun EditCategoryDialog(
    category: Category,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit
) {
    var name by remember { mutableStateOf(category.name) }
    var icon by remember { mutableStateOf(category.icon) }
    var showPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.clearFocusOnTap(),
        title = { Text("Edit category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    IconPickerButton(icon) { showPicker = true }
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (icon.isNotBlank()) {
                    TextButton(onClick = { icon = "" }) { Text("Remove icon") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) onSave(category.copy(name = name.trim(), icon = icon))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showPicker) {
        EmojiPickerDialog(
            onDismiss = { showPicker = false },
            onPick = { icon = it; showPicker = false }
        )
    }
}

@Composable
fun EditQuickButtonDialog(
    button: QuickButton,
    categories: List<Category>,
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onSave: (QuickButton) -> Unit
) {
    var label by remember { mutableStateOf(button.label) }
    var amount by remember { mutableStateOf(plainAmount(button.amount)) }
    var cat by remember { mutableStateOf(button.categoryId) }
    var acc by remember {
        mutableStateOf(button.accountId?.takeIf { id -> accounts.any { it.id == id } })
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.clearFocusOnTap(),
        title = { Text("Edit quick button") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AmountField(amount, { amount = it }, Modifier.fillMaxWidth())
                Column {
                    CategoryChips(categories, cat) { cat = it }
                    AccountChips(accounts, acc) { acc = it }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = amount.toDoubleOrNull()
                if (label.isNotBlank() && a != null && a > 0) {
                    onSave(
                        button.copy(label = label.trim(), amount = a, categoryId = cat, accountId = acc)
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@SuppressLint("AutoboxingStateCreation")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditExpenseDialog(
    expense: Expense,
    categories: List<Category>,
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit
) {
    var note by remember { mutableStateOf(expense.note) }
    var amount by remember { mutableStateOf(plainAmount(expense.amount)) }
    var cat by remember { mutableStateOf(expense.categoryId) }
    var acc by remember {
        mutableStateOf(expense.accountId?.takeIf { id -> accounts.any { it.id == id } })
    }
    var timestamp by remember { mutableStateOf(expense.timestamp) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.clearFocusOnTap(),
        title = { Text("Edit expense") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AmountField(amount, { amount = it }, Modifier.fillMaxWidth())
                Column {
                    CategoryChips(categories, cat) { cat = it }
                    AccountChips(accounts, acc) { acc = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f)
                    ) { Text(formatDate(timestamp)) }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(1f)
                    ) { Text(formatClock(timestamp)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = amount.toDoubleOrNull()
                if (a != null && a > 0) {
                    onSave(
                        expense.copy(
                            note = note.trim(), amount = a, categoryId = cat,
                            accountId = acc, timestamp = timestamp
                        )
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = toPickerMillis(timestamp))
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { timestamp = fromPickerMillis(it, timestamp) }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }

    if (showTimePicker) {
        val context = LocalContext.current
        val timeState = rememberTimePickerState(
            initialHour = hourOf(timestamp),
            initialMinute = minuteOf(timestamp),
            is24Hour = DateFormat.is24HourFormat(context)
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    timestamp = withTime(timestamp, timeState.hour, timeState.minute)
                    showTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Cancel") } }
        )
    }
}
