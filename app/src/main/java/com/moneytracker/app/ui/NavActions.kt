package com.moneytracker.app.ui

import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination

/**
 * False while a screen is still sliding in or out. Taps that land during that moment belong to the
 * old screen: acting on them used to open a screen twice, or close Home and leave a blank page.
 */
private fun NavController.isSettled(): Boolean =
    currentBackStackEntry?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true

/** Opens a screen on top of the current one. */
fun NavController.open(route: String) {
    if (isSettled()) navigate(route)
}

/** The back arrow. Never closes the last screen. */
fun NavController.goBack() {
    if (isSettled() && previousBackStackEntry != null) popBackStack()
}

/** Closes a form after its work finished, only if that form is still the one on screen. */
fun NavController.closeForm(routePrefix: String) {
    if (currentDestination?.route?.startsWith(routePrefix) == true && previousBackStackEntry != null) popBackStack()
}

/**
 * Switches to a bottom-bar tab. Every way into a tab must go through here: a tab pushed on top of
 * another one makes the first tab reopen the second when it is tapped again.
 *
 * @param pattern the destination's route pattern (differs from [route] when it has arguments)
 * @param restore return to where the user left this tab, or open it fresh with [route]'s arguments
 */
fun NavController.openTab(route: String, pattern: String = route, restore: Boolean = true) {
    if (route == Routes.HOME) {
        popBackStack(Routes.HOME, inclusive = false, saveState = true)
        return
    }
    if (!restore) clearBackStack(pattern)
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = restore
    }
}

fun NavController.openStats(tab: Int) = openTab(Routes.stats(tab), Routes.STATS_PATTERN, restore = false)
