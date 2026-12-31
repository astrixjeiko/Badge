@file:Suppress("DEPRECATION")

package com.astrix.badge.ui.home

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.astrix.badge.data.local.Account
import com.astrix.badge.data.local.Budget
import com.astrix.badge.data.local.Category
import com.astrix.badge.data.util.CurrencyStore
import com.astrix.badge.data.util.display
import com.astrix.badge.data.util.money
import com.astrix.badge.ui.components.HoloButton
import com.astrix.badge.ui.components.InsetPill
import com.astrix.badge.ui.components.NeuIconButton
import com.astrix.badge.ui.components.liquid.AnimationStore
import com.astrix.badge.ui.theme.neuField
import com.astrix.badge.ui.theme.neuRaised
import com.astrix.badge.ui.viewmodel.BadgeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlin.time.Duration.Companion.milliseconds

private val AMOUNT_PATTERN = Regex("[0-9]{0,9}[.]?[0-9]{0,2}")
private val BUDGET_PERIODS = listOf("DAY", "WEEK", "MONTH", "YEAR")

// The Custom expense panel: it slides down from the top and uses the normal keyboard
@Composable
fun CustomExpenseSheet(visible: Boolean, vm: BadgeViewModel, onDismiss: () -> Unit) {
    val categories by vm.categories.collectAsState()
    val accounts by vm.accounts.collectAsState()
    val budgets by vm.budgets.collectAsState()
    ExpenseEntrySheet(
        visible = visible,
        categories = categories,
        accounts = accounts,
        budgets = budgets,
        spentFor = { vm.spentFlow(it.period, it.categoryId) },
        initialAccount = vm.lastAccountId(),
        onAccountChosen = { vm.rememberAccount(it) },
        onSave = { amount, category, note, account -> vm.addExpense(amount, category, note, account) },
        onDismiss = onDismiss
    )
}

// The panel itself. The app and the widget's add button both use it, so they look the same.
@Composable
fun ExpenseEntrySheet(
    visible: Boolean,
    categories: List<Category>,
    accounts: List<Account>,
    budgets: List<Budget>,
    spentFor: (Budget) -> Flow<Double>,
    initialAccount: Long?,
    onAccountChosen: (Long?) -> Unit,
    onSave: (Double, Long?, String, Long?) -> Unit,
    onDismiss: () -> Unit
) {
    val animate = AnimationStore.enabled
    BackHandler(enabled = visible, onBack = onDismiss)

    Box(Modifier.fillMaxSize()) {
        // Dimmed background; tapping it closes the panel
        AnimatedVisibility(
            visible = visible,
            enter = if (animate) fadeIn(tween(220)) else EnterTransition.None,
            exit = if (animate) fadeOut(tween(200)) else ExitTransition.None
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = if (animate) {
                slideInVertically(tween(360, easing = FastOutSlowInEasing)) { -it } + fadeIn(tween(200))
            } else EnterTransition.None,
            exit = if (animate) {
                slideOutVertically(tween(260, easing = FastOutLinearInEasing)) { -it } + fadeOut(tween(220))
            } else ExitTransition.None
        ) {
            SheetContent(categories, accounts, budgets, spentFor, initialAccount, onAccountChosen, onSave, onDismiss)
        }
    }
}

@Composable
private fun SheetContent(
    categories: List<Category>,
    accounts: List<Account>,
    budgets: List<Budget>,
    spentFor: (Budget) -> Flow<Double>,
    initialAccount: Long?,
    onAccountChosen: (Long?) -> Unit,
    onSave: (Double, Long?, String, Long?) -> Unit,
    onDismiss: () -> Unit
) {

    // Fresh every time the panel opens
    var text by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    // Starts on the category used for the last custom expense
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("badge_prefs", Context.MODE_PRIVATE) }
    var cat by remember { mutableStateOf(prefs.getLong("last_category", -1L).takeIf { it >= 0 }) }
    // Ignore a remembered category that has since been deleted
    val chosenCategory = cat?.takeIf { id -> categories.any { it.id == id } }
    var account by remember { mutableStateOf(initialAccount) }
    val chosenAccount = account?.takeIf { id -> accounts.any { it.id == id } }
    val amount = text.toDoubleOrNull()?.takeIf { it > 0 }

    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val amountFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(200.milliseconds)
        amountFocus.requestFocus()
        keyboard?.show()
    }

    val submit = {
        if (amount != null) {
            prefs.edit { putLong("last_category", chosenCategory ?: -1L) }
            onSave(amount, chosenCategory, note.trim(), chosenAccount)
            focusManager.clearFocus()
            keyboard?.hide()
            onDismiss()
        }
    }
    val close = {
        focusManager.clearFocus()
        keyboard?.hide()
        onDismiss()
    }

    // The budget this expense counts against: the category's own, otherwise the overall one
    fun pick(id: Long?) = BUDGET_PERIODS.firstNotNullOfOrNull { p ->
        budgets.firstOrNull { it.period == p && it.categoryId == id }
    }
    val relevant = pick(chosenCategory) ?: pick(null)
    val spentFlow: Flow<Double> = remember(relevant?.id, relevant?.period) {
        relevant?.let { spentFor(it) } ?: flowOf(0.0)
    }
    val spentSoFar by spentFlow.collectAsState(0.0)

    val shape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .neuRaised(shape, 16.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer, shape)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 20.dp)
    ) {
        // Close, title, Add
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            NeuIconButton(Icons.Default.Close, "Close", close, size = 40.dp)
            Text(
                "New Expense",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            HoloButton("Add", submit, enabled = amount != null, height = 40.dp)
        }

        // The amount
        val amountStyle = MaterialTheme.typography.displayMedium.copy(
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(CurrencyStore.symbol, style = amountStyle)
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = text,
                onValueChange = { if (it.matches(AMOUNT_PATTERN)) text = it },
                singleLine = true,
                textStyle = amountStyle,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                modifier = Modifier
                    .width((maxOf(text.length, 4) * 26 + 8).dp)
                    .widthIn(max = 260.dp)
                    .focusRequester(amountFocus),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (text.isEmpty()) {
                            Text(
                                "0.00",
                                style = amountStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            )
                        }
                        inner()
                    }
                }
            )
        }

        // Budget status
        if (relevant != null) {
            val left = relevant.limitAmount - (spentSoFar + (amount ?: 0.0))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                InsetPill(
                    text = relevant.name.ifBlank { "Budget" } + " · " +
                        if (left >= 0) money(left) + " left" else money(-left) + " over",
                    dot = if (left >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        // Category and account
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val catName = categories.firstOrNull { it.id == cat }?.display() ?: "No category"
            PickerPill(label = catName, modifier = Modifier.weight(1f)) { closeMenu ->
                DropdownMenuItem(text = { Text("No category") }, onClick = { cat = null; closeMenu() })
                categories.forEach { c ->
                    DropdownMenuItem(text = { Text(c.display()) }, onClick = { cat = c.id; closeMenu() })
                }
            }
            if (accounts.isNotEmpty()) {
                val current = accounts.firstOrNull { it.id == chosenAccount }
                PickerPill(
                    label = current?.name ?: "No account",
                    dot = current?.let { Color(it.color) },
                    modifier = Modifier.weight(1f)
                ) { closeMenu ->
                    DropdownMenuItem(
                        text = { Text("No account") },
                        onClick = { account = null; onAccountChosen(null); closeMenu() }
                    )
                    accounts.forEach { a ->
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(a.color)))
                                    Spacer(Modifier.width(8.dp))
                                    Text(a.name)
                                }
                            },
                            onClick = { account = a.id; onAccountChosen(a.id); closeMenu() }
                        )
                    }
                }
            }
        }

        // The name
        Spacer(Modifier.height(12.dp))
        var noteFocused by remember { mutableStateOf(false) }
        BasicTextField(
            value = note,
            onValueChange = { note = it },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { noteFocused = it.isFocused }
                .neuField(RoundedCornerShape(20.dp), noteFocused),
            decorationBox = { inner ->
                Box(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                    if (note.isEmpty()) {
                        Text(
                            "Name (e.g. Lunch)",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }
                    inner()
                }
            }
        )
    }
}

// A dropdown that looks like a raised pill
@Composable
private fun PickerPill(
    label: String,
    modifier: Modifier = Modifier,
    dot: Color? = null,
    menu: @Composable ColumnScope.(close: () -> Unit) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Box(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .neuRaised(shape, 5.dp)
                .clip(shape)
                .clickable { open = true }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (dot != null) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            menu { open = false }
        }
    }
}
