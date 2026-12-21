package com.mindy.app.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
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
    // طلب تنقل جاي من ويدجت الشاشة الرئيسية (كل عنصر بيفتح قسمه).
    androidx.compose.runtime.LaunchedEffect(Unit) {
        com.mindy.app.widget.WidgetNav.route.collect { target ->
            if (!target.isNullOrBlank()) {
                val route = com.mindy.app.widget.WidgetNav.consume()
                if (route != null) runCatching { navController.navigate(route) }
            }
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // كل الشاشات اللي مش من التبويبات الخمسة بتتفتح من «المزيد»، فالمزيد هو اللي بيتحدد عليها.
    val selectedTabRoute = if (bottomItems.any { it.route == currentRoute }) currentRoute else Routes.MORE

    BackgroundPulse(route = currentRoute)

    val navContext = androidx.compose.ui.platform.LocalContext.current
    Scaffold(
        // شفاف عشان صورة الخلفية (الموجة الذهبية) تبان ورا كل الشاشات،
        // كانت بتترسم ورا لون معتم فما كانتش بتبان خالص.
        containerColor = Color.Transparent,
        bottomBar = {
            // شريط تنقّل عائم (5 تبويبات): كبسولة سطحية بحدّ شعري، والتبويب النشط كبسولة ذهبية
            // فيها الأيقونة والاسم مع بعض، زي فريم MINDY 3.0.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    // ستارة خفيفة فوق الشريط: الكروت اللي بتتمر من تحته ما تبقاش واضحة وراه.
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Palette.current.background.copy(alpha = 0.94f)
                            )
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .background(Palette.current.surface, RoundedCornerShape(26.dp))
                        .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(26.dp))
                        .padding(6.dp)
                        .testTag("bottom_nav"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    bottomItems.forEach { item ->
                        val selected = selectedTabRoute == item.route
                        val label = labelFor(item.route, strings)
                        val onClick = {
                            if (!selected) {
                                runCatching {
                                    (navContext.applicationContext as com.mindy.app.MindyApp).container.sounds
                                        .play(com.mindy.app.util.SoundEvent.NAV)
                                }
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        }
                        val icon: @Composable (Color, androidx.compose.ui.unit.Dp) -> Unit = { tint, size ->
                            if (item.icon != null) {
                                Icon(item.icon, contentDescription = label, tint = tint, modifier = Modifier.size(size))
                            } else if (item.iconRes != null) {
                                Icon(
                                    painterResource(id = item.iconRes),
                                    contentDescription = label,
                                    tint = tint,
                                    modifier = Modifier.size(size)
                                )
                            }
                        }
                        androidx.compose.runtime.key(item.route) {
                        if (selected) {
                            Row(
                                // التبويب المختار بياخد مساحة أكبر من التانيين: الأيقونة والاسم
                                // جوه كبسولة واحدة، ولو المساحة ضيقة الاسم بيتقص (المها بدل المهام).
                                modifier = Modifier
                                    .weight(1.45f)
                                    .fillMaxHeight()
                                    .background(Palette.current.accent, RoundedCornerShape(20.dp))
                                    .clickable { onClick() }
                                    .padding(horizontal = 6.dp)
                                    .testTag(item.tag),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                icon(Palette.current.background, 16.dp)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Palette.current.background,
                                    maxLines = 1
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable { onClick() }
                                    .padding(vertical = 2.dp)
                                    .testTag(item.tag),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                icon(Palette.current.textTertiary, 18.dp)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Palette.current.textTertiary,
                                    maxLines = 1
                                )
                            }
                        }
                        }
                    }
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
                    enabled = !SectionSwipeLock.locked,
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
            composable(Routes.NOTIFICATIONS) {
                com.mindy.app.ui.notifications.NotificationsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.TASKS) { TasksScreen() }
            composable(Routes.CALENDAR) { CalendarScreen() }
            composable(Routes.NOTES) { NotesScreen() }
            composable(Routes.FINANCE) {
                FinanceScreen(
                    onOpenLedger = { debtId -> navController.navigate(Routes.debtLedger(debtId)) },
                    onOpenTransactions = { navController.navigate(Routes.TRANSACTIONS) }
                )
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
            composable(Routes.COMMANDS) {
                com.mindy.app.ui.tools.CommandsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenRoute = { route -> navController.navigate(route) }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(onOpenRoute = { route -> navController.navigate(route) })
            }
            composable(Routes.WORK) { WorkScreen() }
            composable(Routes.JOBS) { JobsScreen() }
            composable(Routes.WALLETS) { WalletsScreen() }
            composable(Routes.SAVINGS) { SavingsScreen() }
            composable(Routes.PROJECTS) { ProjectsScreen() }
            composable(Routes.GOALS) { GoalsScreen() }
            composable(Routes.ACTIVITY_LOG) { ActivityLogScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.SEARCH) {
                com.mindy.app.ui.search.SearchScreen(
                    onBack = { navController.popBackStack() },
                    onOpenKind = { kind ->
                        navController.navigate(
                            when (kind) {
                                com.mindy.app.ui.search.SearchViewModel.Kind.TASKS -> Routes.TASKS
                                com.mindy.app.ui.search.SearchViewModel.Kind.EVENTS -> Routes.CALENDAR
                                com.mindy.app.ui.search.SearchViewModel.Kind.TRANSACTIONS -> Routes.TRANSACTIONS
                                com.mindy.app.ui.search.SearchViewModel.Kind.NOTES -> Routes.NOTES
                            }
                        )
                    }
                )
            }
            composable(Routes.PROFILE) {
                com.mindy.app.ui.profile.ProfileScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) }
                )
            }
            composable(Routes.TRANSACTIONS) { com.mindy.app.ui.transactions.TransactionsScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.LIFE_RADAR) {
                com.mindy.app.ui.radar.LifeRadarScreen(
                    onBack = { navController.popBackStack() },
                    onOpenRoute = { route -> navController.navigate(route) }
                )
            }
            composable(Routes.MORE) {
                MoreScreen(onOpenRoute = { route -> navController.navigate(route) })
            }
        }
        }
    }
}
