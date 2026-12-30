package com.moneytracker.app.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.moneytracker.app.AppContainer
import com.moneytracker.app.MoneyTrackerApplication
import java.time.LocalDate
import com.moneytracker.app.core.MoneyFormatter
import com.moneytracker.app.i18n.AppLanguage
import com.moneytracker.app.i18n.S
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import com.moneytracker.app.data.db.RepeatEvery
import com.moneytracker.app.data.db.TxType
import com.moneytracker.app.ui.addedit.AddEditTransactionScreen
import com.moneytracker.app.ui.addedit.AddEditViewModel
import com.moneytracker.app.ui.calendar.CalendarScreen
import com.moneytracker.app.ui.calendar.CalendarViewModel
import com.moneytracker.app.ui.current.CurrentMoneyScreen
import com.moneytracker.app.ui.home.HomeScreen
import com.moneytracker.app.ui.home.HomeViewModel
import com.moneytracker.app.ui.money.CategoryDetailScreen
import com.moneytracker.app.ui.money.CategoryDetailViewModel
import com.moneytracker.app.ui.money.CategoryEditScreen
import com.moneytracker.app.ui.money.CategoryEditViewModel
import com.moneytracker.app.ui.money.MyMoneyScreen
import com.moneytracker.app.ui.money.MyMoneyViewModel
import com.moneytracker.app.ui.recurring.RecurringScreen
import com.moneytracker.app.ui.recurring.RecurringViewModel
import com.moneytracker.app.ui.reports.StatisticsScreen
import com.moneytracker.app.ui.reports.StatisticsViewModel
import com.moneytracker.app.ui.settings.SettingsScreen
import com.moneytracker.app.ui.settings.SettingsViewModel
import com.moneytracker.app.ui.transactions.TransactionsScreen
import com.moneytracker.app.ui.transactions.TransactionsViewModel

val LocalMoney = staticCompositionLocalOf { MoneyFormatter("OMR", 3) }

fun CreationExtras.container(): AppContainer = (this[APPLICATION_KEY] as MoneyTrackerApplication).container

object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { HomeViewModel(container()) }
        initializer { TransactionsViewModel(container()) }
        initializer { AddEditViewModel(createSavedStateHandle(), container()) }
        initializer { MyMoneyViewModel(container()) }
        initializer { CategoryDetailViewModel(createSavedStateHandle(), container()) }
        initializer { CategoryEditViewModel(createSavedStateHandle(), container()) }
        initializer { StatisticsViewModel(createSavedStateHandle(), container()) }
        initializer { CalendarViewModel(container()) }
        initializer { SettingsViewModel(container()) }
        initializer { RecurringViewModel(container()) }
    }
}

object Routes {
    const val HOME = "home"
    const val TRANSACTIONS = "transactions"
    const val MONEY = "money"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val CALENDAR = "calendar"
    const val CURRENT = "current"
    const val RECURRING = "recurring"
    const val STATS_PATTERN = "stats?tab={tab}&ym={ym}"
    const val ADD_PREFIX = "add?"
    const val CATEGORY_EDIT_PREFIX = "categoryEdit?"

    /** Sentinel values for optional category args: -2 = not preset, -1 = Available. */
    const val UNSET = -2L
    const val AVAILABLE = -1L

    fun add(
        type: TxType? = null,
        from: Long = UNSET,
        to: Long = UNSET,
        txId: Long = -1L,
        /** Pre-fill a new transaction from this one. */
        copyOf: Long = -1L,
        date: LocalDate? = null,
        repeat: RepeatEvery? = null,
    ) = "add?type=${type?.name ?: ""}&from=$from&to=$to&txId=$txId&copyOf=$copyOf" +
        "&date=${date?.toString() ?: ""}&repeat=${repeat?.name ?: ""}"

    fun place(id: Long?): Long = id ?: AVAILABLE
    fun category(id: Long) = "category/$id"
    fun categoryEdit(id: Long = -1L, goal: Boolean = false) = "categoryEdit?id=$id&goal=$goal"
    fun stats(tab: Int, month: String = "") = "stats?tab=$tab&ym=$month"
}

private data class TopLevel(val route: String, val pattern: String, val label: String, val icon: ImageVector, val tag: String)

private fun topLevelItems() = listOf(
    TopLevel(Routes.HOME, Routes.HOME, S.navHome, Icons.Rounded.Home, "nav_home"),
    TopLevel(Routes.TRANSACTIONS, Routes.TRANSACTIONS, S.navActivity, Icons.Rounded.Receipt, "nav_activity"),
    TopLevel(Routes.MONEY, Routes.MONEY, S.navMoney, Icons.Rounded.AccountBalanceWallet, "nav_money"),
    TopLevel(Routes.stats(0), Routes.STATS_PATTERN, S.navStats, Icons.Rounded.Insights, "nav_stats"),
    TopLevel(Routes.SETTINGS, Routes.SETTINGS, S.navSettings, Icons.Rounded.Settings, "nav_settings"),
)

@Composable
fun MoneyTrackerRoot(quickAdd: TxType? = null, onQuickAddHandled: () -> Unit = {}) {
    val nav = rememberNavController()
    val topLevel = remember { topLevelItems() }
    val backStack by nav.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val snackbar = remember { SnackbarHostState() }
    NoticeEffect(snackbar)
    val showBar = topLevel.any { t -> destination?.hierarchy?.any { it.route == t.pattern } == true }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar, if (showBar) Modifier else Modifier.navigationBarsPadding()) },
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    topLevel.forEach { item ->
                        val selected = destination?.hierarchy?.any { it.route == item.pattern } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) nav.openTab(item.route, item.pattern)
                            },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag(item.tag),
                        )
                    }
                }
            }
        },
    ) { padding ->
        LanguagePickerOnFirstLaunch()
        // On tablets keep content at a comfortable reading width.
        Box(
            Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding()),
            contentAlignment = Alignment.TopCenter,
        ) {
            AppNavHost(nav, Modifier.fillMaxSize().widthIn(max = 760.dp), quickAdd, onQuickAddHandled)
        }
    }
}

@Composable
private fun AppNavHost(nav: NavHostController, modifier: Modifier, quickAdd: TxType?, onQuickAddHandled: () -> Unit) {
    val longArg = { name: String, def: Long -> navArgument(name) { type = NavType.LongType; defaultValue = def } }
    NavHost(
        navController = nav,
        startDestination = Routes.HOME,
        modifier = modifier,
        enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 14 } },
        exitTransition = { fadeOut(tween(160)) },
        popEnterTransition = { fadeIn(tween(220)) },
        popExitTransition = { fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 14 } },
    ) {
        composable(Routes.HOME) { HomeScreen(nav) }
        composable(Routes.TRANSACTIONS) { TransactionsScreen(nav) }
        composable(Routes.MONEY) { MyMoneyScreen(nav) }
        composable(
            Routes.STATS_PATTERN,
            arguments = listOf(
                navArgument("tab") { type = NavType.IntType; defaultValue = 0 },
                navArgument("ym") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { StatisticsScreen(nav) }
        composable(Routes.SETTINGS) { SettingsScreen(nav) }
        composable(Routes.CALENDAR) { CalendarScreen(nav) }
        composable(Routes.CURRENT) { CurrentMoneyScreen(nav) }
        composable(Routes.RECURRING) { RecurringScreen(nav) }
        composable(
            "add?type={type}&from={from}&to={to}&txId={txId}&copyOf={copyOf}&date={date}&repeat={repeat}",
            arguments = listOf(
                navArgument("type") { type = NavType.StringType; defaultValue = "" },
                longArg("from", Routes.UNSET),
                longArg("to", Routes.UNSET),
                longArg("txId", -1L),
                longArg("copyOf", -1L),
                navArgument("date") { type = NavType.StringType; defaultValue = "" },
                navArgument("repeat") { type = NavType.StringType; defaultValue = "" },
            ),
            enterTransition = { fadeIn(tween(200)) + slideInHorizontally(tween(260)) { it / 6 } },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
        ) { AddEditTransactionScreen(nav) }
        composable(
            "category/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { CategoryDetailScreen(nav) }
        composable(
            "categoryEdit?id={id}&goal={goal}",
            arguments = listOf(
                longArg("id", -1L),
                navArgument("goal") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { CategoryEditScreen(nav) }
    }
    // After NavHost, so the graph exists when the app is opened straight from a shortcut.
    LaunchedEffect(quickAdd) {
        if (quickAdd != null) {
            nav.navigate(Routes.add(quickAdd))
            onQuickAddHandled()
        }
    }
}

/** Shows [com.moneytracker.app.Notices] from anywhere in the app, with an optional action such as Undo. */
@Composable
private fun NoticeEffect(snackbar: SnackbarHostState) {
    val app = LocalContext.current.applicationContext as MoneyTrackerApplication
    val notice by app.container.notices.current.collectAsStateWithLifecycle()
    LaunchedEffect(notice) {
        val n = notice ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            n.text,
            actionLabel = n.actionLabel,
            duration = if (n.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        app.container.notices.done(n)
        if (result == SnackbarResult.ActionPerformed) n.action()
    }
}

/** Shown once, the first time the app opens: pick English or Arabic (changeable later in Settings). */
@Composable
private fun LanguagePickerOnFirstLaunch() {
    val app = LocalContext.current.applicationContext as MoneyTrackerApplication
    val settings by app.container.settings.settings.collectAsStateWithLifecycle()
    if (settings.languageChosen) return
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Choose your language \u00B7 \u0627\u062E\u062A\u0631 \u0644\u063A\u062A\u0643") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppLanguage.entries.forEach { lang ->
                    Button(
                        onClick = { app.container.settings.setLanguage(lang) },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("pickLanguage_${lang.name}"),
                    ) { Text(lang.nativeName, style = MaterialTheme.typography.titleMedium) }
                }
            }
        },
        confirmButton = {},
    )
}
