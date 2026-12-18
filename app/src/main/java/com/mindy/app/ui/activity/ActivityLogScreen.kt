package com.mindy.app.ui.activity

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.db.ActivityLogEntity
import com.mindy.app.data.repo.ActivityLogRepository
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.Palette
import com.mindy.app.util.Dates

/** سجل النشاط: بحث وفلترة وعرض بالتاريخ، للقراءة فقط. */
@Composable
fun ActivityLogScreen(
    onBack: () -> Unit,
    vm: ActivityLogViewModel = viewModel()
) {
    val items by vm.items.collectAsState()
    val query by vm.query.collectAsState()
    val section by vm.section.collectAsState()
    val action by vm.action.collectAsState()

    MindyScaffold(
        title = tr("سجل النشاط"),
        subtitle = tr("آخر الحركات بالتاريخ"),
        onBack = onBack
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("activity_log_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                MindyTextField(
                    value = query,
                    onValueChange = vm::setQuery,
                    label = tr("بحث في السجل")
                )
            }
            item {
                FilterRow(
                    values = vm.actions.map { actionLabel(it) },
                    selectedIndex = vm.actions.indexOf(action),
                    onSelect = { index -> vm.toggleAction(vm.actions[index]) }
                )
            }
            item {
                FilterRow(
                    values = vm.sections.map { sectionLabel(it) },
                    selectedIndex = vm.sections.indexOf(section),
                    onSelect = { index -> vm.toggleSection(vm.sections[index]) }
                )
            }
            if (items.isEmpty()) {
                item {
                    Text(
                        text = tr("مفيش حركة في الفترة دي"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.current.textSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp)
                            .testTag("activity_log_empty")
                    )
                }
            } else {
                items(items, key = { it.id }) { row -> ActivityRow(row) }
            }
        }
    }
}

@Composable
private fun FilterRow(
    values: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    androidx.compose.foundation.lazy.LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(values.size) { index ->
            MindyChip(
                text = values[index],
                selected = index == selectedIndex,
                onClick = { onSelect(index) }
            )
        }
    }
}

@Composable
private fun ActivityRow(item: ActivityLogEntity) {
    MindyCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(34.dp)
                    .background(actionColor(item.action), RoundedCornerShape(3.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "${actionLabel(item.action)} • ${sectionLabel(item.section)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = Palette.current.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                if (item.summary.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = Dates.formatDateTime(item.at),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
            }
        }
    }
}

private fun actionColor(action: String) = when (action) {
    ActivityLogRepository.Action.DELETE -> DangerRed
    ActivityLogRepository.Action.EDIT -> Palette.current.accent
    else -> Palette.current.textSecondary
}

private fun actionLabel(action: String): String = when (action) {
    ActivityLogRepository.Action.ADD -> tr("إضافة")
    ActivityLogRepository.Action.EDIT -> tr("تعديل")
    ActivityLogRepository.Action.DELETE -> tr("حذف")
    else -> action
}

private fun sectionLabel(section: String): String = when (section) {
    ActivityLogRepository.Section.TASKS -> tr("المهام")
    ActivityLogRepository.Section.NOTES -> tr("الملاحظات")
    ActivityLogRepository.Section.EVENTS -> tr("المواعيد")
    ActivityLogRepository.Section.HABITS -> tr("العادات")
    ActivityLogRepository.Section.FINANCE -> tr("المعاملات")
    ActivityLogRepository.Section.DEBTS -> tr("الديون")
    ActivityLogRepository.Section.BUDGETS -> tr("الميزانيات")
    ActivityLogRepository.Section.WORK -> tr("العمل")
    ActivityLogRepository.Section.JOBS -> tr("الوظائف")
    ActivityLogRepository.Section.WALLETS -> tr("المحافظ")
    ActivityLogRepository.Section.SAVINGS -> tr("أهداف الادخار")
    ActivityLogRepository.Section.PROJECTS -> tr("المشروعات")
    ActivityLogRepository.Section.GOALS -> tr("الأهداف")
    else -> section
}
