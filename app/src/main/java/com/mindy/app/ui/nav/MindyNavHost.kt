package com.mindy.app.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mindy.app.R
import com.mindy.app.ui.activity.ActivityLogScreen
import com.mindy.app.ui.calendar.CalendarScreen
import com.mindy.app.ui.dashboard.DashboardScreen
import com.mindy.app.ui.files.FilesScreen
import com.mindy.app.ui.finance.DebtLedgerScreen
import com.mindy.app.ui.goals.GoalsScreen
import com.mindy.app.ui.finance.FinanceScreen
import com.mindy.app.ui.habits.HabitsScreen
import com.mindy.app.ui.notes.NotesScreen
import com.mindy.app.ui.reports.ReportsScreen
import com.mindy.app.ui.settings.SettingsScreen
import com.mindy.app.ui.tasks.TasksScreen
import com.mindy.app.ui.time.TimeScreen
import com.mindy.app.ui.tools.ToolsScreen
import com.mindy.app.ui.work.WorkScreen
import com.mindy.app.ui.jobs.JobsScreen
import com.mindy.app.ui.wallets.WalletsScreen
import com.mindy.app.ui.savings.SavingsScreen
import com.mindy.app.ui.projects.ProjectsScreen
import com.mindy.app.ui.theme.BackgroundPulse
import com.mindy.app.ui.theme.Palette

private data class BottomItem(
    val route: String,
    val label: String,
    val tag: String,
    val icon: ImageVector? = null,
    val iconRes: Int? = null
)

private val bottomItems = listOf(
    BottomItem(Routes.DASHBOARD, "", "tab_home", icon = Icons.Filled.Home),
    BottomItem(Routes.TASKS, "", "tab_tasks", icon = Icons.Filled.CheckCircle),
    BottomItem(Routes.CALENDAR, "", "tab_calendar", icon = Icons.Filled.DateRange),
    BottomItem(Routes.FINANCE, "", "tab_finance", iconRes = R.drawable.ic_wallet),
    BottomItem(Routes.MORE, "", "tab_more", icon = Icons.Filled.Menu)
)

private fun labelFor(route: String, strings: com.mindy.app.ui.i18n.AppStrings): String = when (route) {
    Routes.DASHBOARD -> strings.home
    Routes.TASKS -> strings.tasks
    Routes.CALENDAR -> strings.calendar
    Routes.FINANCE -> strings.finance
    else -> strings.more
}

@Composable
fun MindyNavHost() {
    val navController = rememberNavController()
    val strings = com.mindy.app.ui.i18n.LocalAppStrings.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    BackgroundPulse(route = currentRoute)

    val navContext = androidx.compose.ui.platform.LocalContext.current
    Scaffold(
        containerColor = Palette.current.scaffold,
        bottomBar = {
            NavigationBar(containerColor = Palette.current.surface, contentColor = Palette.current.accent) {
                bottomItems.forEach { item ->
                    NavigationBarItem(
                        selected = currentRoute == item.route,
                        modifier = Modifier.testTag(item.tag),
                        onClick = {
                            // فتح القسم مباشرة من أي شاشة: نرجع لبداية الرسم ثم نفتح القسم،
                            // بلا استرجاع حالة قديمة تُبقي المستخدم عالقًا في شاشة سابقة.
                            if (currentRoute != item.route) {
                                // صوت تنقل قصير، والتحكم فيه من إعدادات الأصوات.
                                runCatching {
                                    (navContext.applicationContext as com.mindy.app.MindyApp).container.sounds
                                        .play(com.mindy.app.util.SoundEvent.NAV)
                                }
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        },
                        icon = {
                            if (item.icon != null) {
                                Icon(item.icon, contentDescription = labelFor(item.route, strings))
                            } else if (item.iconRes != null) {
                                Icon(painterResource(id = item.iconRes), contentDescription = labelFor(item.route, strings))
                            }
                        },
                        label = { Text(labelFor(item.route, strings)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Palette.current.background,
                            selectedTextColor = Palette.current.accent,
                            indicatorColor = Palette.current.accent,
                            unselectedIconColor = Palette.current.textTertiary,
                            unselectedTextColor = Palette.current.textTertiary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val currentIndex = bottomItems.indexOfFirst { it.route == currentRoute }.let { if (it < 0) 0 else it }
        fun goTo(route: String?) {
            if (route == null) return
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                launchSingleTop = true
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .horizontalSectionSwipe(
                    enabled = true,
                    layoutDirection = layoutDirection,
                    key = currentRoute,
                    onSwipeForward = { goTo(bottomItems.getOrNull(currentIndex + 1)?.route) },
                    onSwipeBackward = { goTo(bottomItems.getOrNull(currentIndex - 1)?.route) }
                )
                .testTag("nav_content")
        ) {
        NavHost(
            navController = navController,
            startDestination = Routes.DASHBOARD,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(animationSpec = tween(220)) + scaleIn(initialScale = 0.985f, animationSpec = tween(220)) },
            exitTransition = { fadeOut(animationSpec = tween(140)) },
            popEnterTransition = { fadeIn(animationSpec = tween(200)) },
            popExitTransition = { fadeOut(animationSpec = tween(140)) }
        ) {
            composable(Routes.DASHBOARD) {
                DashboardScreen(onOpenRoute = { route -> navController.navigate(route) })
            }
            composable(Routes.TASKS) { TasksScreen() }
            composable(Routes.CALENDAR) { CalendarScreen() }
            composable(Routes.NOTES) { NotesScreen() }
            composable(Routes.FINANCE) {
                FinanceScreen(onOpenLedger = { debtId -> navController.navigate(Routes.debtLedger(debtId)) })
            }
            composable("${Routes.DEBT_LEDGER}/{debtId}") { entry ->
                val debtId = entry.arguments?.getString("debtId")?.toLongOrNull() ?: 0L
                DebtLedgerScreen(debtId = debtId, onBack = { navController.popBackStack() })
            }
            composable(Routes.HABITS) { HabitsScreen() }
            composable(Routes.TIME) { TimeScreen() }
            composable(Routes.FILES) { FilesScreen() }
            composable(Routes.REPORTS) { ReportsScreen() }
            composable(Routes.TOOLS) { ToolsScreen() }
            composable(Routes.SETTINGS) { SettingsScreen() }
            composable(Routes.WORK) { WorkScreen() }
            composable(Routes.JOBS) { JobsScreen() }
            composable(Routes.WALLETS) { WalletsScreen() }
            composable(Routes.SAVINGS) { SavingsScreen() }
            composable(Routes.PROJECTS) { ProjectsScreen() }
            composable(Routes.GOALS) { GoalsScreen() }
            composable(Routes.ACTIVITY_LOG) { ActivityLogScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.MORE) {
                MoreScreen(onOpenRoute = { route -> navController.navigate(route) })
            }
        }
        }
    }
}
