package com.myworkout.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.myworkout.app.AppContainer
import com.myworkout.app.R
import com.myworkout.app.ui.catalog.CatalogScreen
import com.myworkout.app.ui.history.HistoryScreen
import com.myworkout.app.ui.plans.PlansScreen
import com.myworkout.app.ui.report.ReportScreen
import com.myworkout.app.ui.session.SessionScreen
import com.myworkout.app.ui.settings.SettingsScreen
import com.myworkout.app.ui.today.TodayScreen
import com.myworkout.app.ui.week.SplitEditorScreen
import com.myworkout.app.ui.week.SplitsManagerScreen

private enum class TopTab(val route: String, val label: String, val iconRes: Int) {
    TODAY("today", "Oggi", R.drawable.ic_play),
    REPORT("report", "Report", R.drawable.ic_bar_chart),
    SETTINGS("settings", "Config.", R.drawable.ic_settings),
}

private object Routes {
    const val SESSION = "session/{sessionId}"
    const val SPLITS = "splits"
    const val SPLIT_EDITOR = "split/{splitId}"
    const val CATALOG = "catalog"
    const val PLANS = "plans"
    const val HISTORY = "history?sessionId={sessionId}"

    fun session(id: Long) = "session/$id"
    fun split(id: Long) = "split/$id"
    fun history(sessionId: Long = -1L) = "history?sessionId=$sessionId"
}

@Composable
fun MyWorkoutNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = TopTab.entries.any { it.route == currentRoute }

    val navigateToTab: (TopTab) -> Unit = { tab ->
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.background,
                    tonalElevation = 0.dp,
                ) {
                    TopTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { navigateToTab(tab) },
                            icon = { Icon(painterResource(tab.iconRes), contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopTab.TODAY.route,
            modifier = if (showBottomBar) Modifier.padding(innerPadding) else Modifier,
        ) {
            composable(TopTab.TODAY.route) {
                TodayScreen(
                    container = container,
                    onStartSession = { id -> navController.navigate(Routes.session(id)) },
                    onResumeSession = { id -> navController.navigate(Routes.session(id)) },
                    onOpenPlans = { navController.navigate(Routes.PLANS) },
                    onOpenSettings = { navigateToTab(TopTab.SETTINGS) },
                    onOpenHistory = { sessionId -> navController.navigate(Routes.history(sessionId)) },
                )
            }

            composable(TopTab.REPORT.route) {
                ReportScreen(container = container)
            }

            composable(TopTab.SETTINGS.route) {
                SettingsScreen(
                    container = container,
                    onOpenSplits = { navController.navigate(Routes.SPLITS) },
                    onOpenPlans = { navController.navigate(Routes.PLANS) },
                    onOpenCatalog = { navController.navigate(Routes.CATALOG) },
                )
            }

            composable(
                route = Routes.SESSION,
                arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
            ) { entry ->
                val sessionId = entry.arguments?.getLong("sessionId") ?: return@composable
                SessionScreen(
                    container = container,
                    sessionId = sessionId,
                    onBack = { navController.popBackStack() },
                    onFinished = { navController.popBackStack(TopTab.TODAY.route, inclusive = false) },
                )
            }

            composable(Routes.SPLITS) {
                SplitsManagerScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onOpenSplitEditor = { id -> navController.navigate(Routes.split(id)) },
                    onOpenPlans = { navController.navigate(Routes.PLANS) },
                )
            }

            composable(
                route = Routes.SPLIT_EDITOR,
                arguments = listOf(navArgument("splitId") { type = NavType.LongType }),
            ) { entry ->
                val splitId = entry.arguments?.getLong("splitId") ?: return@composable
                SplitEditorScreen(
                    container = container,
                    splitId = splitId,
                    onBack = { navController.popBackStack() },
                )
            }

            composable(Routes.CATALOG) {
                CatalogScreen(container = container, onBack = { navController.popBackStack() })
            }

            composable(Routes.PLANS) {
                PlansScreen(container = container, onBack = { navController.popBackStack() })
            }

            composable(
                route = Routes.HISTORY,
                arguments = listOf(
                    navArgument("sessionId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                ),
            ) { entry ->
                val initialSessionId = entry.arguments?.getLong("sessionId") ?: -1L
                HistoryScreen(
                    container = container,
                    initialExpandedSessionId = initialSessionId,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
