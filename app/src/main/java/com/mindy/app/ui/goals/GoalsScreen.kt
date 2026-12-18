package com.mindy.app.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.db.GoalEntity
import com.mindy.app.data.db.GoalSchema
import com.mindy.app.ui.components.EmptyState
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.theme.SuccessGreen
import com.mindy.app.util.GoalProgress
import com.mindy.app.util.toast

/** الأهداف الأسبوعية والشهرية: كل هدف بسطر، وتقدمه محسوب من السجلات الفعلية. */
@Composable
fun GoalsScreen() {
    val viewModel: GoalsViewModel = viewModel()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<GoalEntity?>(null) }

    LaunchedEffect(Unit) { viewModel.refresh() }
    LaunchedEffect(message) {
        message?.let {
            context.toast(it)
            viewModel.clearMessage()
        }
    }

    MindyScaffold(
        title = tr("الأهداف"),
        subtitle = tr("أهداف أسبوعية وشهرية"),
        floatingActionButton = {
            IconButton(onClick = { adding = true }) {
                Icon(Icons.Filled.Add, contentDescription = tr("هدف جديد"), tint = Palette.current.accent)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (goals.isEmpty()) {
                item {
                    EmptyState(
                        title = tr("مفيش أهداف لسه"),
                        message = tr("حدّد هدف أسبوعي أو شهري، والتطبيق هيحسب تقدمك من سجلاتك.")
                    )
                }
            }
            items(goals, key = { it.id }) { goal ->
                val current = progress[goal.id] ?: goal.manualValue
                GoalRow(
                    goal = goal,
                    current = current,
                    onEdit = { editing = goal },
                    onBump = { delta -> viewModel.bumpManual(goal, delta) },
                    onDelete = { viewModel.delete(goal) }
                )
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (adding) {
        GoalDialog(
            initial = null,
            onDismiss = { adding = false },
            onSave = { goal ->
                viewModel.save(goal)
                adding = false
            }
        )
    }
    editing?.let { goal ->
        GoalDialog(
            initial = goal,
            onDismiss = { editing = null },
            onSave = { updated ->
                viewModel.save(updated)
                editing = null
            }
        )
    }
}

@Composable
private fun GoalRow(
    goal: GoalEntity,
    current: Int,
    onEdit: () -> Unit,
    onBump: (Int) -> Unit,
    onDelete: () -> Unit
) {
    val done = GoalProgress.isDone(current, goal.target)
    MindyCard(onClick = onEdit, contentPadding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(goal.title, style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
                Text(
                    periodLabel(goal.period) + " • " + metricLabel(goal.metric),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textSecondary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    trf("%d من %d", current, goal.target),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (done) SuccessGreen else Palette.current.textSecondary
                )
            }
            if (goal.metric == GoalSchema.METRIC_MANUAL) {
                TextButton(onClick = { onBump(-1) }) { Text("-", color = Palette.current.textSecondary) }
                TextButton(onClick = { onBump(1) }) { Text("+", color = Palette.current.accent) }
            }
            if (done) {
                Text(tr("تم"), style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = DangerRed, modifier = Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun GoalDialog(
    initial: GoalEntity?,
    onDismiss: () -> Unit,
    onSave: (GoalEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var period by remember { mutableStateOf(initial?.period ?: GoalSchema.PERIOD_WEEKLY) }
    var metric by remember { mutableStateOf(initial?.metric ?: GoalSchema.METRIC_TASKS) }
    var target by remember { mutableStateOf((initial?.target ?: 1).toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = Palette.current.surface, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text(
                    if (initial == null) tr("هدف جديد") else tr("تعديل الهدف"),
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.current.accent
                )
                Spacer(Modifier.height(8.dp))
                MindyTextField(title, { title = it }, tr("عنوان الهدف"))
                Spacer(Modifier.height(8.dp))
                Text(tr("الفترة"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MindyChip(tr("أسبوعي"), period == GoalSchema.PERIOD_WEEKLY) { period = GoalSchema.PERIOD_WEEKLY }
                    MindyChip(tr("شهري"), period == GoalSchema.PERIOD_MONTHLY) { period = GoalSchema.PERIOD_MONTHLY }
                }
                Spacer(Modifier.height(8.dp))
                Text(tr("المقياس"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { MindyChip(tr("مهام مكتملة"), metric == GoalSchema.METRIC_TASKS) { metric = GoalSchema.METRIC_TASKS } }
                    item { MindyChip(tr("أيام شغل"), metric == GoalSchema.METRIC_WORK_DAYS) { metric = GoalSchema.METRIC_WORK_DAYS } }
                    item { MindyChip(tr("عادات"), metric == GoalSchema.METRIC_HABITS) { metric = GoalSchema.METRIC_HABITS } }
                    item { MindyChip(tr("يدوي"), metric == GoalSchema.METRIC_MANUAL) { metric = GoalSchema.METRIC_MANUAL } }
                }
                Spacer(Modifier.height(8.dp))
                MindyTextField(target, { target = it.filter { ch -> ch.isDigit() }.take(4) }, tr("القيمة المستهدفة"), keyboardType = KeyboardType.Number)
                if (error != null) {
                    Text(error!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(tr("إلغاء"), color = Palette.current.textSecondary) }
                    TextButton(onClick = {
                        val value = target.toIntOrNull() ?: 0
                        if (title.isBlank()) {
                            error = tr("اكتب عنوان الهدف أولًا.")
                        } else if (value <= 0) {
                            error = tr("أدخل قيمة مستهدفة أكبر من صفر.")
                        } else {
                            onSave(
                                GoalEntity(
                                    id = initial?.id ?: 0L,
                                    title = title.trim(),
                                    period = period,
                                    metric = metric,
                                    target = value,
                                    manualValue = initial?.manualValue ?: 0,
                                    isArchived = initial?.isArchived ?: false,
                                    createdAt = initial?.createdAt ?: System.currentTimeMillis()
                                )
                            )
                        }
                    }) { Text(tr("حفظ"), color = Palette.current.accent, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

private fun periodLabel(period: String): String =
    if (period == GoalSchema.PERIOD_MONTHLY) tr("شهري") else tr("أسبوعي")

private fun metricLabel(metric: String): String = when (metric) {
    GoalSchema.METRIC_WORK_DAYS -> tr("أيام شغل")
    GoalSchema.METRIC_HABITS -> tr("عادات")
    GoalSchema.METRIC_MANUAL -> tr("يدوي")
    else -> tr("مهام مكتملة")
}
