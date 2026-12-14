package com.astrix.badge

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.lifecycleScope
import com.astrix.badge.data.alerts.notifyIfOverBudget
import com.astrix.badge.data.local.BadgeDatabase
import com.astrix.badge.data.local.Expense
import com.astrix.badge.ui.components.AccountChips
import com.astrix.badge.ui.components.AmountField
import com.astrix.badge.ui.components.CategoryChips
import com.astrix.badge.ui.components.clearFocusOnTap
import com.astrix.badge.ui.theme.BadgeTheme
import kotlinx.coroutines.launch

class QuickAddActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = BadgeDatabase.get(this).dao()
        val prefs = getSharedPreferences("badge_prefs", MODE_PRIVATE)
        setContent {
            BadgeTheme {
                val categories by dao.observeCategories().collectAsState(initial = emptyList())
                val accounts by dao.observeAccounts().collectAsState(initial = emptyList())
                var cat by remember { mutableStateOf<Long?>(null) }
                var account by remember {
                    mutableStateOf(prefs.getLong("last_account", -1L).takeIf { it >= 0 })
                }
                var note by remember { mutableStateOf("") }
                var text by remember { mutableStateOf("") }
                val chosenAccount = account?.takeIf { id -> accounts.any { it.id == id } }

                AlertDialog(
                    onDismissRequest = { finishAndRemoveTask() },
                    modifier = Modifier.clearFocusOnTap(),
                    title = { Text("Add expense") },
                    text = {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        ) {
                            Column {
                                CategoryChips(categories, cat) { cat = it }
                                AccountChips(accounts, chosenAccount) { account = it }
                            }
                            OutlinedTextField(
                                value = note,
                                onValueChange = { note = it },
                                label = { Text("Name (e.g. Lunch)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            AmountField(text, { text = it }, Modifier.fillMaxWidth())
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val a = text.toDoubleOrNull()
                            if (a != null && a > 0) {
                                lifecycleScope.launch {
                                    val expense = Expense(
                                        amount = a,
                                        categoryId = cat,
                                        note = note.trim(),
                                        accountId = chosenAccount
                                    )
                                    dao.insertExpense(expense)
                                    prefs.edit { putLong("last_account", chosenAccount ?: -1L) }
                                    refreshAllWidgets(applicationContext)
                                    notifyIfOverBudget(applicationContext, expense)
                                    finishAndRemoveTask()
                                }
                            }
                        }) { Text("Save") }
                    },
                    dismissButton = {
                        TextButton(onClick = { finishAndRemoveTask() }) { Text("Cancel") }
                    }
                )
            }
        }
    }
}
