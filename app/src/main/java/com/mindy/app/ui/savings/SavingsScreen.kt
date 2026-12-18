package com.mindy.app.ui.savings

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.db.SavingsGoalEntity
import com.mindy.app.data.repo.SavingsRepository
import com.mindy.app.ui.components.EmptyState
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.util.toast
import com.mindy.app.ui.theme.Palette
import com.mindy.app.util.Money
import java.time.LocalDate

/**
 * أهداف الادخار: نسبة الإنجاز، والمبلغ المطلوب شهريًا ويوميًا للوصول في الموعد.
 * المساهمة هنا تسجل المبلغ المتجمع فقط، ولا تخصم من أي محفظة،
 * لأن علاقة الادخار بالمحفظة لسه محتاجة قرار المستخدم.
 */
@Composable
fun SavingsScreen() {
    val viewModel: SavingsViewModel = viewModel()
    val goals by viewModel.goals.collectAsStateWithLifecycle()

    var adding by remember { mutableStateOf(false) }
    var contributing by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var deleting by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(message) {
        message?.let {
            context.toast(it)
            viewModel.clearMessage()
        }
    }

    MindyScaffold(
        title = tr("أهداف الادخار"),
        subtitle = tr("خطط لمبلغ معين في موعد معين"),
        floatingActionButton = {
            IconButton(onClick = { adding = true }) {
                Icon(Icons.Filled.Add, contentDescription = tr("هدف جديد"), tint = Palette.current.accent)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (goals.isEmpty()) {
                item {
                    EmptyState(
                        title = tr("مفيش أهداف ادخار"),
                        message = tr("أضف هدفك الأول من علامة + فوق.")
                    )
                }
            }
            items(goals) { goal ->
                MindyCard {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            goal.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = Palette.current.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.previewDeletion(goal); deleting = goal }) {
                            Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = DangerRed)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = SavingsRepository.progressPercent(goal) / 100f,
                        modifier = Modifier.fillMaxWidth(),
                        color = Palette.current.accent,
                        trackColor = Palette.current.surfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        SavingsRepository.progressPercent(goal).toString() + "% • " +
                            Money.format(goal.savedAmount) + " / " + Money.format(goal.targetAmount),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                    val perMonth = SavingsRepository.requiredPerMonth(goal)
                    val perDay = SavingsRepository.requiredPerDay(goal)
                    if (perMonth != null && perDay != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            tr("المطلوب شهريًا: ") + Money.format(perMonth) +
                                tr(" • يوميًا: ") + Money.format(perDay),
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.current.textSecondary
                        )
                    }
                    if (SavingsRepository.isOverdue(goal)) {
                        Text(
                            tr("الموعد فات والهدف لسه مكتملش."),
                            style = MaterialTheme.typography.labelSmall,
                            color = DangerRed
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { contributing = goal },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Palette.current.accent,
                            contentColor = Palette.current.background
                        )
                    ) { Text(tr("أضف مبلغ للهدف")) }
                }
            }
        }
    }

    if (adding) {
        GoalEditorDialog(
            onDismiss = { adding = false },
            onSave = { viewModel.save(it); adding = false }
        )
    }
    contributing?.let { goal ->
        ContributeDialog(
            goal = goal,
            onDismiss = { contributing = null },
            onConfirm = { amount -> viewModel.contribute(goal, amount); contributing = null }
        )
    }
    deleting?.let { goal ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(tr("حذف الهدف")) },
            text = {
                val preview = viewModel.deletePreview.collectAsStateWithLifecycle().value
                Column {
                    Text(tr("سيتم حذف الهدف."))
                    if (preview != null && preview.restore > 0.0) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            com.mindy.app.ui.i18n.trf(
                                "المساهمات السارية (%d) هترجع لمحافظها بمبلغ %s، والحركة هتفضل مسجّلة في سجل المساهمات.",
                                preview.count,
                                Money.format(preview.restore)
                            )
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(goal); deleting = null; viewModel.clearDeletionPreview() }) {
                    Text(tr("حذف"), color = DangerRed)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null; viewModel.clearDeletionPreview() }) { Text(tr("إلغاء")) } }
        )
    }
}

@Composable
private fun GoalEditorDialog(onDismiss: () -> Unit, onSave: (SavingsGoalEntity) -> Unit) {
    var name by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("هدف جديد")) },
        text = {
            Column {
                MindyTextField(name, { name = it }, tr("اسم الهدف"))
                Spacer(Modifier.height(8.dp))
                MindyTextField(target, { target = it }, tr("المبلغ المستهدف"), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(8.dp))
                MindyTextField(days, { days = it }, tr("المدة بالأيام (اختياري)"), keyboardType = KeyboardType.Number)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val targetValue = target.trim().toDoubleOrNull() ?: 0.0
                val deadline = days.trim().toLongOrNull()?.let { LocalDate.now().plusDays(it).toEpochDay() }
                onSave(
                    SavingsGoalEntity(
                        name = if (name.isBlank()) tr("هدف") else name.trim(),
                        targetAmount = targetValue,
                        deadlineEpochDay = deadline
                    )
                )
            }) { Text(tr("حفظ")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("إلغاء")) } }
    )
}

@Composable
private fun ContributeDialog(goal: SavingsGoalEntity, onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    var amount by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("أضف مبلغ للهدف")) },
        text = {
            Column {
                Text(
                    tr("المتبقي: ") + Money.format(SavingsRepository.remaining(goal)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.current.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                MindyTextField(amount, { amount = it }, tr("المبلغ"), keyboardType = KeyboardType.Decimal)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(amount.trim().toDoubleOrNull() ?: 0.0) }) { Text(tr("إضافة")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("إلغاء")) } }
    )
}
