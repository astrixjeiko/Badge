package com.astrix.badge

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.astrix.badge.data.alerts.notifyIfOverBudget
import com.astrix.badge.data.local.BadgeDatabase
import com.astrix.badge.data.local.Expense
import com.astrix.badge.data.util.CurrencyStore
import com.astrix.badge.data.util.Periods
import com.astrix.badge.ui.home.ExpenseEntrySheet
import com.astrix.badge.ui.theme.BadgeTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

// The popup behind the widget's + button: the same top panel as Custom in the app
class QuickAddActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        CurrencyStore.load(this)
        val dao = BadgeDatabase.get(this).dao()
        val prefs = getSharedPreferences("badge_prefs", MODE_PRIVATE)
        val appContext = applicationContext
        // Saving must finish even while the panel is sliding away
        val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        setContent {
            BadgeTheme {
                val categories by dao.observeCategories().collectAsState(initial = emptyList())
                val accounts by dao.observeAccounts().collectAsState(initial = emptyList())
                val budgets by dao.observeBudgets().collectAsState(initial = emptyList())

                var visible by remember { mutableStateOf(false) }
                var closing by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { visible = true }
                LaunchedEffect(closing) {
                    if (closing) {
                        delay(340.milliseconds)
                        finishAndRemoveTask()
                    }
                }

                ExpenseEntrySheet(
                    visible = visible,
                    categories = categories,
                    accounts = accounts,
                    budgets = budgets,
                    spentFor = { dao.observeSpent(Periods.startOf(it.period), it.categoryId) },
                    initialAccount = prefs.getLong("last_account", -1L).takeIf { it >= 0 },
                    onAccountChosen = { id -> prefs.edit { putLong("last_account", id ?: -1L) } },
                    onSave = { amount, category, note, account ->
                        saveScope.launch {
                            val expense = Expense(
                                amount = amount,
                                categoryId = category,
                                note = note,
                                accountId = account
                            )
                            dao.insertExpense(expense)
                            prefs.edit { putLong("last_account", account ?: -1L) }
                            refreshAllWidgets(appContext)
                            notifyIfOverBudget(appContext, expense)
                        }
                    },
                    onDismiss = {
                        visible = false
                        closing = true
                    }
                )
            }
        }
    }
}
