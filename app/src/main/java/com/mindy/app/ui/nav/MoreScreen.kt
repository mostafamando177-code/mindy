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
    MoreEntry(Routes.WORK, "", "", builtin = 5),
    MoreEntry(Routes.JOBS, "", "", builtin = 5),
    MoreEntry(Routes.WALLETS, "", "", R.drawable.ic_wallet),
    MoreEntry(Routes.SAVINGS, "", "", R.drawable.ic_chart),
    MoreEntry(Routes.PROJECTS, "", "", R.drawable.ic_folder),
    MoreEntry(Routes.GOALS, "", "", R.drawable.ic_chart),
    MoreEntry(Routes.NOTES, "", "", builtin = 1),
    MoreEntry(Routes.HABITS, "", "", builtin = 2),
    MoreEntry(Routes.TIME, "", "", R.drawable.ic_timer),
    MoreEntry(Routes.FILES, "", "", R.drawable.ic_folder),
    MoreEntry(Routes.REPORTS, "", "", R.drawable.ic_chart),
    MoreEntry(Routes.ACTIVITY_LOG, "", "", R.drawable.ic_timer),
    MoreEntry(Routes.TOOLS, "", "", builtin = 3),
    MoreEntry(Routes.SETTINGS, "", "", builtin = 4)
)
private fun titleFor(route: String, strings: com.mindy.app.ui.i18n.AppStrings): String = when (route) {
    Routes.JOBS -> com.mindy.app.ui.i18n.tr("الوظائف")
    Routes.GOALS -> com.mindy.app.ui.i18n.tr("الأهداف")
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
    MindyScaffold(title = strings.more, subtitle = strings.moreSubtitle) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("more_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(entries.size) { index ->
                val entry = entries[index]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Palette.current.surface, RoundedCornerShape(18.dp))
                        .clickable { onOpenRoute(entry.route) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(Palette.current.surfaceVariant, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            entry.iconRes != null -> Icon(
                                painter = painterResource(id = entry.iconRes),
                                contentDescription = null,
                                tint = Palette.current.accent,
                                modifier = Modifier.size(22.dp)
                            )
                            entry.builtin == 5 -> Icon(
                                Icons.Filled.Star, contentDescription = null, tint = Palette.current.accent,
                                modifier = Modifier.size(22.dp)
                            )
                            entry.builtin == 1 -> Icon(
                                Icons.Filled.Menu, contentDescription = null, tint = Palette.current.accent,
                                modifier = Modifier.size(22.dp)
                            )
                            entry.builtin == 2 -> Icon(
                                Icons.Filled.CheckCircle, contentDescription = null, tint = Palette.current.accent,
                                modifier = Modifier.size(22.dp)
                            )
                            entry.builtin == 3 -> Icon(
                                Icons.Filled.DateRange, contentDescription = null, tint = Palette.current.accent,
                                modifier = Modifier.size(22.dp)
                            )
                            entry.builtin == 4 -> Icon(
                                Icons.Filled.Settings, contentDescription = null, tint = Palette.current.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(titleFor(entry.route, strings), style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
                        Text(descFor(entry.route, strings), style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary)
                    }
                    Icon(
                        Icons.Filled.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = Palette.current.textTertiary
                    )
                }
            }
            item {
                Spacer(Modifier.height(8.dp))
                Text(
                    "MINDY ${BuildConfig.VERSION_NAME} — ${tr("يعمل بدون إنترنت بالكامل")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}
