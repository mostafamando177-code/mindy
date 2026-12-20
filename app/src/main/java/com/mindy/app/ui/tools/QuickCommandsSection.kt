package com.mindy.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.tools.commands.CommandEngine
import com.mindy.app.ui.tools.commands.OpState
import java.time.LocalDate

/**
 * «مركز الأوامر»: تكتب طبيعي، والتطبيق يفهم العملية أو العمليات، ويعرض بالظبط
 * اللي هيتسجّل قبل ما تأكّد. كل حاجة محلية: لا شبكة، ولا نموذج لغوي، ولا تنفيذ كود.
 */
@Composable
fun QuickCommandsSection(
    onOpenRoute: (String) -> Unit = {},
    viewModel: QuickCommandsViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(state.navRoute) {
        state.navRoute?.let { route ->
            onOpenRoute(route)
            viewModel.clearNavRoute()
        }
    }
    val examples = listOf(
        "حضرت النهاردة",
        "صرفت 80 جنيه مواصلات",
        "مهمة أكلم محمد بكرة الساعة 6",
        "دخل 3000 مرتب"
    )

    MindyCard(modifier = Modifier.testTag("quick_commands")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                tr("مركز الأوامر"),
                style = MaterialTheme.typography.titleMedium,
                color = Palette.current.accent
            )
            Spacer(Modifier.weight(1f))
            Text(
                tr("MINDY COMMANDS"),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textSecondary
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            tr("اكتب بأي صيغة: «حضرت الشغل»، «أنا موجود النهاردة»، «سجل مصروف 150 أكل امبارح». شوف اللي هيتسجّل قبل التأكيد."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary
        )
        Spacer(Modifier.height(10.dp))
        MindyTextField(
            value = state.input,
            onValueChange = viewModel::onInputChange,
            label = tr("الأمر"),
            singleLine = false,
            minLines = 3,
            modifier = Modifier.testTag("quick_input")
        )

        if (state.suggestions.isNotEmpty() && state.input.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.suggestions.take(3).forEach { suggestion ->
                    MindyChip(text = suggestion, selected = false) {
                        viewModel.onInputChange(
                            if (state.input.endsWith(" ")) state.input + suggestion else state.input + " " + suggestion
                        )
                    }
                }
            }
        }

        if (state.ops.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                tr("العمليات المستخرجة") + " (" + state.ops.size + ")",
                style = MaterialTheme.typography.labelMedium,
                color = Palette.current.accent,
                modifier = Modifier.testTag("quick_preview")
            )
            state.ops.forEachIndexed { index, op ->
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            op.command.intent.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = Palette.current.accent
                        )
                        Spacer(Modifier.weight(1f))
                        MindyChip(text = tr("تعديل"), selected = false) { viewModel.openEditor(index) }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when (val s = op.state) {
                            is OpState.Ready -> s.preview
                            is OpState.NeedsInput -> s.message
                            is OpState.NeedsChoice -> s.message
                            is OpState.Blocked -> s.message
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (op.ready) Palette.current.textPrimary else DangerRed
                    )
                    if (op.state is OpState.NeedsChoice) {
                        val options = (op.state as OpState.NeedsChoice).options
                        Spacer(Modifier.height(6.dp))
                        options.take(4).forEach { option ->
                            MindyChip(text = option, selected = false, modifier = Modifier.padding(bottom = 4.dp)) {
                                viewModel.choose(index, option)
                            }
                        }
                    }
                    if (state.editing == index) {
                        CommandEditor(index, op, viewModel)
                    }
                }
            }
        }

        if (state.results.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                tr("تم") + ":",
                style = MaterialTheme.typography.labelMedium,
                color = Palette.current.accent
            )
            state.results.forEach { line ->
                Text(
                    line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.current.accent,
                    modifier = Modifier.testTag("quick_done")
                )
            }
        }

        if (state.input.isBlank() && state.history.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(tr("آخر الأوامر"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
            Spacer(Modifier.height(4.dp))
            state.history.take(4).forEach { item ->
                MindyChip(text = item, selected = false, modifier = Modifier.padding(bottom = 4.dp)) {
                    viewModel.onInputChange(item)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = viewModel::confirm,
                enabled = state.canConfirm,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Palette.current.accent),
                modifier = Modifier.testTag("quick_confirm")
            ) { Text(tr("تنفيذ"), color = Palette.current.background) }
            MindyChip(text = tr("مسح"), selected = false, modifier = Modifier.testTag("quick_cancel")) {
                viewModel.cancel()
            }
        }
        if (state.input.isBlank()) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                examples.take(2).forEach { ex ->
                    MindyChip(text = ex, selected = false) { viewModel.onInputChange(ex) }
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                examples.drop(2).forEach { ex ->
                    MindyChip(text = ex, selected = false) { viewModel.onInputChange(ex) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            tr("يفهم الفصحى والمصري، والتواريخ (النهاردة/بكرة/امبارح/الأسبوع الجاي/الساعة 6)، وأكتر من أمر في رسالة واحدة. أي غموض بيتوقف ويطلب تفاصيل بدل ما يخمّن."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary
        )
    }
}

/** تعديل بيانات العملية قبل التأكيد: مبلغ، نص، تاريخ، تصنيف. */
@Composable
private fun CommandEditor(
    index: Int,
    op: com.mindy.app.ui.tools.commands.PlannedOp,
    viewModel: QuickCommandsViewModel
) {
    val today = remember { LocalDate.now() }
    val command = op.command
    Spacer(Modifier.height(8.dp))
    if (command.amount != null || command.intent.name.startsWith("MONEY")) {
        var amountText by remember(index) { mutableStateOf(command.amount?.let { CommandEngine.money(it) } ?: "") }
        MindyTextField(
            value = amountText,
            onValueChange = { value ->
                amountText = value
                viewModel.setAmount(index, value.toDoubleOrNull())
            },
            label = tr("المبلغ"),
            singleLine = true
        )
    }
    if (command.intent.name.startsWith("TASK") || command.intent.name.startsWith("NOTE") ||
        command.intent.name.startsWith("HABIT") || command.intent.name.startsWith("GOAL") ||
        command.intent.name.startsWith("MONEY_LEND") || command.intent.name.startsWith("MONEY_BORROW")
    ) {
        var textValue by remember(index) { mutableStateOf(command.text.ifBlank { command.person }) }
        MindyTextField(
            value = textValue,
            onValueChange = { value ->
                textValue = value
                viewModel.setText(index, value)
            },
            label = tr("النص"),
            singleLine = false,
            minLines = 1
        )
    }
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MindyChip(text = tr("النهاردة"), selected = command.moment.date == today) { viewModel.setDate(index, today) }
        MindyChip(text = tr("امبارح"), selected = command.moment.date == today.minusDays(1)) {
            viewModel.setDate(index, today.minusDays(1))
        }
        MindyChip(text = tr("بكرة"), selected = command.moment.date == today.plusDays(1)) {
            viewModel.setDate(index, today.plusDays(1))
        }
    }
    if (command.intent.name == "MONEY_EXPENSE" || command.intent.name == "MONEY_INCOME" ||
        command.intent.name == "MONEY_CATEGORIZE"
    ) {
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("أكل", "مواصلات", "مشتريات").forEach { category ->
                MindyChip(text = category, selected = command.category == category) {
                    viewModel.setCategory(index, category)
                }
            }
        }
    }
}
