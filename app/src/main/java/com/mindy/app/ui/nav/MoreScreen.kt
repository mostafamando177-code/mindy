package com.mindy.app.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.mindy.app.BuildConfig
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mindy.app.R
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr

private data class MoreEntry(
    val route: String,
    val title: String,
    val description: String,
    val iconRes: Int? = null,
    val builtin: Int = 0
)

private val entries = listOf(
    MoreEntry(Routes.LIFE_RADAR, "", "", R.drawable.ic_chart),
    MoreEntry(Routes.WORK, "", "", builtin = 5),
    MoreEntry(Routes.JOBS, "", "", R.drawable.ic_briefcase),
    MoreEntry(Routes.WALLETS, "", "", R.drawable.ic_wallet),
    MoreEntry(Routes.SAVINGS, "", "", R.drawable.ic_savings),
    MoreEntry(Routes.PROJECTS, "", "", R.drawable.ic_folder),
    MoreEntry(Routes.GOALS, "", "", R.drawable.ic_target),
    MoreEntry(Routes.NOTES, "", "", builtin = 1),
    MoreEntry(Routes.HABITS, "", "", builtin = 2),
    MoreEntry(Routes.TIME, "", "", R.drawable.ic_timer),
    MoreEntry(Routes.FILES, "", "", R.drawable.ic_file),
    MoreEntry(Routes.REPORTS, "", "", R.drawable.ic_report),
    MoreEntry(Routes.NOTIFICATIONS, "", "", R.drawable.ic_bell),
    MoreEntry(Routes.ACTIVITY_LOG, "", "", R.drawable.ic_history),
    MoreEntry(Routes.TOOLS, "", "", builtin = 3),
    MoreEntry(Routes.SETTINGS, "", "", builtin = 4)
)
private fun titleFor(route: String, strings: com.mindy.app.ui.i18n.AppStrings): String = when (route) {
    Routes.JOBS -> com.mindy.app.ui.i18n.tr("الوظائف")
    Routes.GOALS -> com.mindy.app.ui.i18n.tr("الأهداف")
    Routes.NOTIFICATIONS -> com.mindy.app.ui.i18n.tr("الإشعارات")
    Routes.WALLETS -> com.mindy.app.ui.i18n.tr("المحافظ")
    Routes.SAVINGS -> com.mindy.app.ui.i18n.tr("أهداف الادخار")
    Routes.PROJECTS -> com.mindy.app.ui.i18n.tr("المشروعات")
    Routes.WORK -> strings.work
    Routes.NOTES -> strings.notes
    Routes.HABITS -> strings.habits
    Routes.TIME -> strings.time
    Routes.FILES -> strings.files
    Routes.REPORTS -> strings.reports
    Routes.ACTIVITY_LOG -> com.mindy.app.ui.i18n.tr("سجل النشاط")
    Routes.LIFE_RADAR -> com.mindy.app.ui.i18n.tr("رادار الحياة")
    Routes.TOOLS -> strings.tools
    else -> strings.settings
}

private fun descFor(route: String, strings: com.mindy.app.ui.i18n.AppStrings): String = when (route) {
    Routes.JOBS -> com.mindy.app.ui.i18n.tr("أجور ومواعيد ويوم قبض لكل وظيفة")
    Routes.WALLETS -> com.mindy.app.ui.i18n.tr("أرصدة وتحويلات بين المحافظ")
    Routes.SAVINGS -> com.mindy.app.ui.i18n.tr("خطط لمبلغ معين في موعد معين")
    Routes.PROJECTS -> com.mindy.app.ui.i18n.tr("نظّم مهامك في قوائم")
    Routes.WORK -> strings.workDesc
    Routes.NOTES -> strings.notesDesc
    Routes.HABITS -> strings.habitsDesc
    Routes.TIME -> strings.timeDesc
    Routes.FILES -> strings.filesDesc
    Routes.REPORTS -> strings.reports
    Routes.ACTIVITY_LOG -> com.mindy.app.ui.i18n.tr("كل الحركات اللي اتعملت في التطبيق")
    Routes.TOOLS -> strings.toolsDesc
    else -> strings.settingsDesc
}


@Composable
fun MoreScreen(onOpenRoute: (String) -> Unit) {
    val strings = com.mindy.app.ui.i18n.LocalAppStrings.current
    val queryState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    val query = queryState.value
    val tools = entries.filter { it.route != Routes.SETTINGS && it.route != Routes.ACTIVITY_LOG }
    val shown = if (query.isBlank()) tools else tools.filter {
        titleFor(it.route, strings).contains(query.trim(), true) ||
            descFor(it.route, strings).contains(query.trim(), true)
    }
    val favorites = tools.take(4).filter { fav -> shown.any { it.route == fav.route } }

    MindyScaffold(title = strings.more, subtitle = tr("كل أدوات MINDY")) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("more_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                com.mindy.app.ui.components.MindyTextField(
                    value = query,
                    onValueChange = { queryState.value = it },
                    label = tr("ابحث في الأدوات")
                )
            }
            if (favorites.isNotEmpty()) {
                item {
                    SectionHeader(title = tr("المفضلة"), trailing = tr("تعديل"))
                }
                item { ToolGrid(favorites, strings, onOpenRoute) }
            }
            item {
                SectionHeader(
                    title = tr("كل الأدوات"),
                    trailing = com.mindy.app.ui.i18n.trf("%s أداة", shown.size.toString())
                )
            }
            item { ToolGrid(shown, strings, onOpenRoute) }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Palette.current.surface, RoundedCornerShape(18.dp))
                ) {
                    SettingRow(
                        title = tr("سجل النشاط"),
                        subtitle = tr("كل الحركات اللي اتعملت في التطبيق"),
                        icon = { Icon(painterResource(R.drawable.ic_timer), null, tint = Palette.current.accent, modifier = Modifier.size(20.dp)) },
                        onClick = { onOpenRoute(Routes.ACTIVITY_LOG) }
                    )
                    SettingRow(
                        title = strings.settings,
                        subtitle = tr("الحساب، المظهر، الأمان"),
                        icon = { Icon(Icons.Filled.Settings, null, tint = Palette.current.accent, modifier = Modifier.size(20.dp)) },
                        onClick = { onOpenRoute(Routes.SETTINGS) }
                    )
                    SettingRow(
                        title = tr("البحث الشامل"),
                        subtitle = tr("ابحث في المهام والمواعيد والمعاملات والملاحظات"),
                        icon = { Icon(Icons.Filled.Search, null, tint = Palette.current.accent, modifier = Modifier.size(20.dp)) },
                        onClick = { onOpenRoute(Routes.SEARCH) }
                    )
                    SettingRow(
                        title = tr("الملف الشخصي"),
                        subtitle = tr("بياناتك وأرقامك واختصارات الإعدادات"),
                        icon = { Icon(Icons.Filled.Person, null, tint = Palette.current.accent, modifier = Modifier.size(20.dp)) },
                        onClick = { onOpenRoute(Routes.PROFILE) }
                    )
                    SettingRow(
                        title = tr("كل الأدوات"),
                        subtitle = strings.toolsDesc,
                        icon = { Icon(Icons.Filled.Menu, null, tint = Palette.current.accent, modifier = Modifier.size(20.dp)) },
                        onClick = { onOpenRoute(Routes.TOOLS) }
                    )
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        "MINDY ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@Composable
private fun SectionHeader(title: String, trailing: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
        Spacer(Modifier.weight(1f))
        Text(trailing, style = MaterialTheme.typography.labelSmall, color = Palette.current.accent)
    }
}

@Composable
private fun ToolGrid(
    items: List<MoreEntry>,
    strings: com.mindy.app.ui.i18n.AppStrings,
    onOpenRoute: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(4).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { entry ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenRoute(entry.route) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(62.dp)
                                .background(Palette.current.surface, RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            ToolIcon(entry)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            titleFor(entry.route, strings),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textSecondary,
                            maxLines = 1
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ToolIcon(entry: MoreEntry) {
    val tint = Palette.current.accent
    val size = Modifier.size(24.dp)
    when {
        entry.iconRes != null -> Icon(painterResource(entry.iconRes), null, tint = tint, modifier = size)
        entry.builtin == 5 -> Icon(Icons.Filled.Star, null, tint = tint, modifier = size)
        entry.builtin == 1 -> Icon(Icons.Filled.Menu, null, tint = tint, modifier = size)
        entry.builtin == 2 -> Icon(Icons.Filled.CheckCircle, null, tint = tint, modifier = size)
        entry.builtin == 3 -> Icon(Icons.Filled.DateRange, null, tint = tint, modifier = size)
        else -> Icon(Icons.Filled.Settings, null, tint = tint, modifier = size)
    }
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(Palette.current.surfaceVariant, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) { icon() }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary)
        }
        Icon(Icons.Filled.KeyboardArrowLeft, null, tint = Palette.current.textTertiary)
    }
}
