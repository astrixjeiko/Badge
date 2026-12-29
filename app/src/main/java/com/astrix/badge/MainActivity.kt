package com.astrix.badge

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.astrix.badge.data.account.GoogleAccountStore
import com.astrix.badge.data.account.googleErrorMessage
import com.astrix.badge.data.account.linkGoogleAccount
import com.astrix.badge.data.alerts.BudgetAlerts
import com.astrix.badge.data.alerts.NotificationLog
import com.astrix.badge.data.backup.DriveBackup
import com.astrix.badge.data.backup.parseDriveTime
import com.astrix.badge.data.backup.rememberDriveRunner
import com.astrix.badge.data.backup.restoreFromJson
import com.astrix.badge.data.backup.saveLastBackupTime
import com.astrix.badge.data.local.Account
import com.astrix.badge.data.local.Budget
import com.astrix.badge.data.local.Category
import com.astrix.badge.data.local.Expense
import com.astrix.badge.data.local.QuickButton
import com.astrix.badge.data.local.Recurring
import com.astrix.badge.data.util.CurrencyStore
import com.astrix.badge.data.util.DateRange
import com.astrix.badge.data.util.HistoryFilter
import com.astrix.badge.ui.components.BadgeNavBar
import com.astrix.badge.ui.components.GoogleSignInButton
import com.astrix.badge.ui.components.LocalSelection
import com.astrix.badge.ui.components.LocalTopInset
import com.astrix.badge.ui.components.ScreenBackground
import com.astrix.badge.ui.components.SelectionBar
import com.astrix.badge.ui.components.SelectionState
import com.astrix.badge.ui.components.SetAccountDialog
import com.astrix.badge.ui.components.clearFocusOnTap
import com.astrix.badge.ui.components.liquid.AnimationStore
import com.astrix.badge.ui.components.liquid.LocalPageActive
import com.astrix.badge.ui.components.plural
import com.astrix.badge.ui.history.HistoryScreen
import com.astrix.badge.ui.home.CustomExpenseSheet
import com.astrix.badge.ui.home.HomeScreen
import com.astrix.badge.ui.home.NotificationPopup
import com.astrix.badge.ui.insights.InsightsScreen
import com.astrix.badge.ui.insights.StatisticsScreen
import com.astrix.badge.ui.onboarding.LocalTourTargets
import com.astrix.badge.ui.onboarding.SplashOverlay
import com.astrix.badge.ui.onboarding.TourOverlay
import com.astrix.badge.ui.onboarding.TourTarget
import com.astrix.badge.ui.onboarding.TourTargets
import com.astrix.badge.ui.onboarding.WelcomeScreen
import com.astrix.badge.ui.onboarding.tourTarget
import com.astrix.badge.ui.plan.PlanScreen
import com.astrix.badge.ui.settings.SettingsScreen
import com.astrix.badge.ui.theme.BadgeTheme
import com.astrix.badge.ui.viewmodel.BadgeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class MainActivity : ComponentActivity() {
    private val vm: BadgeViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)

        // The animated splash inside the app takes over from the system splash right away

        enableEdgeToEdge()
        CurrencyStore.load(this)
        NotificationLog.load(this)
        AnimationStore.load(this)
        GoogleAccountStore.load(this)
        scheduleRecurringChecks(this)
        scheduleAutoBackup(this)

        val startTab = intent.getIntExtra(BudgetAlerts.EXTRA_OPEN_TAB, 0).coerceIn(0, 4)
        val prefs = getSharedPreferences("badge_prefs", MODE_PRIVATE)
        if (!prefs.getBoolean("welcome_done", false) && prefs.getBoolean("tour_done", false)) {
            prefs.edit { putBoolean("welcome_done", true) } // existing user: skip welcome
        }
        val showWelcome = !prefs.getBoolean("welcome_done", false)
        setContent { BadgeTheme { BadgeApp(startTab = startTab, welcome = showWelcome) } }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshPeriods()
    }
}

@Composable
fun BadgeApp(startTab: Int = 0, welcome: Boolean = false, vm: BadgeViewModel = viewModel()) {
    var tab by rememberSaveable { mutableIntStateOf(startTab) }
    var showNotices by rememberSaveable { mutableStateOf(false) }
    var showSplash by rememberSaveable { mutableStateOf(AnimationStore.enabled) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showWelcome by rememberSaveable { mutableStateOf(welcome) }
    var signingIn by remember { mutableStateOf(false) }
    var restoreEmail by remember { mutableStateOf<String?>(null) }
    var restoreStatus by remember { mutableStateOf("Connecting to Google…") }
    val finishWelcome: () -> Unit = {
        context.getSharedPreferences("badge_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("welcome_done", true) }
        showWelcome = false
    }
    BackHandler(enabled = showWelcome) { }
    val updatePrefs = remember { context.getSharedPreferences("badge_prefs", Context.MODE_PRIVATE) }
    var skippedVersion by remember { mutableStateOf(updatePrefs.getString("update_skipped", null)) }
    LaunchedEffect(showWelcome) {
        if (!showWelcome) Updates.autoCheck(context)
    }
    val showTour by vm.showTour.collectAsState()
    val tourTargets = remember { TourTargets() }
    val selection = remember { SelectionState() }
    val accounts by vm.accounts.collectAsState()
    var showSetAccount by remember { mutableStateOf(false) }
    var showStats by rememberSaveable { mutableStateOf(false) }
    var showCustom by rememberSaveable { mutableStateOf(false) }

    val lastCount = remember { mutableIntStateOf(0) }
    if (selection.count > 0) lastCount.intValue = selection.count
    val lastTotal = remember { mutableDoubleStateOf(0.0) }
    if (selection.active) lastTotal.doubleValue = selection.expenses.values.sumOf { it.amount }

    LaunchedEffect(tab) { selection.clear() }
    BackHandler(enabled = selection.active) { selection.clear() }
    BackHandler(enabled = showStats) { showStats = false }

    val showUndo: (String, () -> Unit) -> Unit = { message, onUndo ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                message = message,
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) onUndo()
        }
    }

    val deleteWithUndo: (Expense) -> Unit = { e ->
        vm.deleteExpense(e)
        showUndo("Expense deleted") { vm.restoreExpense(e) }
    }

    val deleteBudgetWithUndo: (Budget) -> Unit = { b ->
        vm.deleteBudgets(listOf(b))
        showUndo("Budget deleted") { vm.restoreBudgets(listOf(b)) }
    }

    val deleteCategoryWithUndo: (Category) -> Unit = { c ->
        vm.deleteCategory(c)
        showUndo("Category deleted") { vm.restoreCategory(c) }
    }

    val deleteButtonWithUndo: (QuickButton) -> Unit = { b ->
        vm.deleteQuickButton(b)
        showUndo("Quick button deleted") { vm.restoreQuickButton(b) }
    }

    val deleteAccountWithUndo: (Account) -> Unit = { a ->
        vm.deleteAccount(a)
        showUndo("Account deleted") { vm.restoreAccount(a) }
    }

    val deleteRecurringWithUndo: (Recurring) -> Unit = { r ->
        vm.deleteRecurring(r)
        showUndo("Recurring expense deleted") { vm.restoreRecurring(r) }
    }

    val deleteSelected: () -> Unit = {
        val expenses = selection.expenses.values.toList()
        val budgets = selection.budgets.values.toList()
        selection.clear()
        if (expenses.isNotEmpty()) {
            vm.deleteExpenses(expenses)
            showUndo(plural(expenses.size, "expense") + " deleted") { vm.restoreExpenses(expenses) }
        } else if (budgets.isNotEmpty()) {
            vm.deleteBudgets(budgets)
            showUndo(plural(budgets.size, "budget") + " deleted") { vm.restoreBudgets(budgets) }
        }
    }

    val setAccountForSelected: (Long?) -> Unit = { accountId ->
        val list = selection.expenses.values.toList()
        selection.clear()
        showSetAccount = false
        vm.setAccount(list, accountId)
        val name = accounts.firstOrNull { it.id == accountId }?.name
        val message = if (name != null) {
            plural(list.size, "expense") + " set to " + name
        } else {
            "Account cleared on " + plural(list.size, "expense")
        }
        showUndo(message) { vm.restoreAccounts(list) }
    }

    val onSetAccount: (() -> Unit)? =
        if (selection.expenses.isNotEmpty()) ({ showSetAccount = true }) else null

    val selectAllExpenses: () -> Unit = {
        scope.launch { selection.selectExpenses(vm.filteredExpenses()) }
    }
    val selectAllBudgets: () -> Unit = { selection.selectBudgets(vm.budgets.value) }
    val onSelectAll: (() -> Unit)? = when (tab) {
        2 -> selectAllExpenses
        3 -> selectAllBudgets
        else -> null
    }

    val tabs = listOf(
        "Home" to Icons.Default.Home,
        "Insights" to Icons.Default.BarChart,
        "History" to Icons.Default.History,
        "Plan" to Icons.Default.AccountBalanceWallet,
        "Settings" to Icons.Default.Settings
    )

    val pagerState = rememberPagerState(initialPage = tab) { tabs.size }
    var jumping by remember { mutableStateOf(false) }

    LaunchedEffect(tab) {
        val from = pagerState.currentPage
        if (from != tab) {
            jumping = true
            try {
                if (AnimationStore.enabled && !showTour) {
                    if (kotlin.math.abs(tab - from) > 1) {
                        pagerState.scrollToPage(if (tab > from) tab - 1 else tab + 1)
                    }
                    pagerState.animateScrollToPage(tab)
                } else {
                    pagerState.scrollToPage(tab)
                }
            } finally {
                jumping = false
            }
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (!jumping && page != tab) tab = page
        }
    }

    CompositionLocalProvider(
        LocalTourTargets provides tourTargets,
        LocalSelection provides selection
    ) {
        ScreenBackground(Modifier.clearFocusOnTap()) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    AnimatedVisibility(
                        visible = selection.active,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        SelectionBar(
                            count = lastCount.intValue,
                            total = lastTotal.doubleValue,
                            onClose = { selection.clear() },
                            onSelectAll = onSelectAll,
                            onSetAccount = onSetAccount,
                            onDelete = deleteSelected
                        )
                    }
                },
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    BadgeNavBar(
                        items = tabs,
                        selected = pagerState.targetPage,
                        onSelect = { tab = it; showStats = false },
                        itemModifier = { label ->
                            if (label == "History") Modifier.tourTarget(tourTargets, TourTarget.NAV_HISTORY) else Modifier
                        }
                    )
                }
            ) { padding ->
                // Pages draw their own top edge under the status bar, unless the selection bar is showing
                val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val pageTop = if (selection.active) 0.dp else statusTop
                Box(
                    Modifier.padding(
                        top = if (selection.active) padding.calculateTopPadding() else 0.dp,
                        bottom = padding.calculateBottomPadding()
                    )
                ) {
                    CompositionLocalProvider(LocalTopInset provides pageTop) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        beyondViewportPageCount = 1,
                        userScrollEnabled = !selection.active && !showStats && !showTour && !showCustom
                    ) { page ->
                        CompositionLocalProvider(
                            LocalPageActive provides (pagerState.currentPage == page)
                        ) {
                            when (page) {
                                0 -> HomeScreen(
                                    vm,
                                    onSeeAll = { tab = 2 },
                                    onOpenCustom = { showCustom = true },
                                    onOpenNotices = { showNotices = true },
                                    onDelete = deleteWithUndo
                                )
                                1 -> InsightsScreen(
                                    vm,
                                    onCategoryClick = { categoryId ->
                                        val range = vm.insights.value.range
                                        vm.updateFilter {
                                            HistoryFilter(
                                                sort = it.sort,
                                                categoryId = categoryId,
                                                range = DateRange.CUSTOM,
                                                customFrom = range.start,
                                                customTo = range.end
                                            )
                                        }
                                        tab = 2
                                    },
                                    onSeeAll = { showStats = true }
                                )
                                2 -> HistoryScreen(vm, onDelete = deleteWithUndo)
                                3 -> PlanScreen(
                                    vm,
                                    onDeleteBudget = deleteBudgetWithUndo,
                                    onDeleteRecurring = deleteRecurringWithUndo
                                )
                                else -> SettingsScreen(
                                    vm,
                                    onDeleteCategory = deleteCategoryWithUndo,
                                    onDeleteAccount = deleteAccountWithUndo,
                                    onDeleteButton = deleteButtonWithUndo,
                                    onSignedIn = { restoreStatus = "Connecting to Google…"; restoreEmail = it },
                                    restoring = restoreEmail != null,
                                    restoreStatus = restoreStatus
                                )
                            }
                        }
                    }

                    }

                    // The content fades out above the bottom bar instead of being cut off
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(24.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, MaterialTheme.colorScheme.background)
                                )
                            )
                    )

                    AnimatedVisibility(
                        visible = showStats,
                        modifier = Modifier.fillMaxSize(),
                        enter = slideInHorizontally(tween(300)) { it / 4 } + fadeIn(tween(300)),
                        exit = slideOutHorizontally(tween(250)) { it / 4 } + fadeOut(tween(200))
                    ) {
                        CompositionLocalProvider(LocalTopInset provides pageTop) {
                            StatisticsScreen(
                                vm = vm,
                                onBack = { showStats = false },
                                onOpenHistory = {
                                    showStats = false
                                    tab = 2
                                }
                            )
                        }
                    }
                }
            }
            if (showSetAccount && selection.expenses.isNotEmpty()) {
                SetAccountDialog(
                    count = selection.expenses.size,
                    accounts = accounts,
                    onDismiss = { showSetAccount = false },
                    onPick = setAccountForSelected
                )
            }
            CustomExpenseSheet(visible = showCustom, vm = vm, onDismiss = { showCustom = false })
            NotificationPopup(
                visible = showNotices,
                onDismiss = {
                    showNotices = false
                    NotificationLog.markAllRead()
                },
                onOpen = { notice ->
                    NotificationLog.markRead(notice.id)
                    showNotices = false
                    tab = 3
                }
            )

            // The animated splash: the icon fills with liquid while the app loads
            if (showSplash) {
                val loadedCategories by vm.categories.collectAsState()
                var timedOut by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    delay(3500.milliseconds)
                    timedOut = true
                }
                SplashOverlay(
                    ready = loadedCategories.isNotEmpty() || timedOut,
                    onFinished = { showSplash = false }
                )
            }
            AnimatedVisibility(
                visible = showTour && !showWelcome,
                modifier = Modifier.fillMaxSize(),
                enter = fadeIn(tween(400)),
                exit = fadeOut(tween(250))
            ) {
                TourOverlay(
                    targets = tourTargets,
                    onTab = { tab = it },
                    onFinish = {
                        tab = 0
                        vm.finishTour()
                    }
                )
            }
            AnimatedVisibility(
                visible = showWelcome,
                modifier = Modifier.fillMaxSize(),
                exit = fadeOut(tween(300))
            ) {
                WelcomeScreen(
                    animations = AnimationStore.enabled,
                    busy = signingIn,
                    status = if (restoreEmail != null) restoreStatus else null,
                    signInButton = {
                        GoogleSignInButton(
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !signingIn,
                            onClick = {
                                signingIn = true
                                scope.launch {
                                    val result = linkGoogleAccount(context)
                                    result.onSuccess {
                                        GoogleAccountStore.save(context, it)
                                        restoreStatus = "Connecting to Google…"
                                        restoreEmail = it.email
                                    }
                                    result.onFailure { error ->
                                        googleErrorMessage(error)?.let {
                                            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                                        }
                                        signingIn = false
                                    }
                                }
                            }
                        )
                    },
                    onGuest = {
                        restoreEmail = null
                        signingIn = false
                        finishWelcome()
                    }
                )
            }
            restoreEmail?.let { email ->
                AutoRestore(email, onStatus = { restoreStatus = it }) { restored ->
                    if (restored) vm.finishTour() // existing user: no tutorial
                    finishWelcome()
                    restoreEmail = null
                    signingIn = false
                }
            }
            Updates.available?.let { info ->
                if (!showWelcome && info.version != skippedVersion) {
                    UpdateDialog(info) {
                        skippedVersion = info.version
                        updatePrefs.edit { putString("update_skipped", info.version) }
                    }
                }
            }
        }
    }
}

@Composable
fun AutoRestore(
    email: String,
    onStatus: (String) -> Unit,
    onFinished: (restored: Boolean) -> Unit
) {
    val context = LocalContext.current
    val runDrive = rememberDriveRunner(
        email,
        onBusy = { },
        onError = {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            onFinished(false)
        }
    )
    LaunchedEffect(Unit) {
        runDrive { token ->
            onStatus("Looking for your backup…")
            val remote = DriveBackup.find(token)
            if (remote == null) {
                onFinished(false) // new user: continue to the tutorial
            } else {
                onStatus("Restoring your data…")
                val json = DriveBackup.download(token, remote.id)
                restoreFromJson(context, json)
                saveLastBackupTime(context, parseDriveTime(remote.modifiedTime))
                onFinished(true)
            }
        }
    }
}
