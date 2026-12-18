package com.mindy.app.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

/**
 * «الأوامر السريعة»: تلصق أمرًا نصيًا، يظهر بالضبط ما سيُسجَّل، ثم تؤكّد أو تلغي.
 * كل شيء محلي: لا شبكة ولا تنفيذ كود، والقائمة المسموحة صغيرة وموثّقة.
 */
@Composable
fun QuickCommandsSection(viewModel: QuickCommandsViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val examples = listOf(
        "حضور",
        "حضور امبارح",
        "غياب 12/12",
        "راحة",
        "مهمة اشتري حليب",
        "ملاحظة فكرة جديدة للشغل",
        "مصروف 50 بنزين"
    )

    MindyCard(modifier = Modifier.testTag("quick_commands")) {
        Text(
            tr("الأوامر السريعة"),
            style = MaterialTheme.typography.titleMedium,
            color = Palette.current.accent
        )
        Spacer(Modifier.height(4.dp))
        Text(
            tr("اكتب أمرًا أو الصقه، وشوف بالظبط إيه اللي هيتسجّل قبل ما تأكّد. مفيش حاجة تتسجّل لوحدها."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary
        )
        Spacer(Modifier.height(10.dp))
        MindyTextField(
            value = state.input,
            onValueChange = viewModel::onInputChange,
            label = tr("الأمر"),
            singleLine = false,
            minLines = 2,
            modifier = Modifier.testTag("quick_input")
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            examples.take(3).forEach { ex ->
                MindyChip(text = ex, selected = false) { viewModel.onInputChange(ex) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            examples.drop(3).forEach { ex ->
                MindyChip(text = ex, selected = false) { viewModel.onInputChange(ex) }
            }
        }
        if (state.preview.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .testTag("quick_preview")
                    .padding(0.dp)
            ) {
                Text(
                    if (state.blocked) tr("مش هيتسجّل") else tr("هيتسجّل"),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.blocked) DangerRed else Palette.current.accent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    state.preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.current.textPrimary
                )
            }
        }
        if (state.done.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                tr("تم التسجيل: ") + state.done,
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.current.accent,
                modifier = Modifier.testTag("quick_done")
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = viewModel::confirm,
                enabled = state.preview.isNotBlank() && !state.blocked,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Palette.current.accent),
                modifier = Modifier.testTag("quick_confirm")
            ) { Text(tr("تأكيد"), color = Palette.current.background) }
            MindyChip(text = tr("إلغاء"), selected = false, modifier = Modifier.testTag("quick_cancel")) {
                viewModel.cancel()
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            tr("الصيغ المسموحة: حضور / غياب / راحة [تاريخ]، مهمة نص، ملاحظة نص، مصروف رقم وصف اختياري. التاريخ: النهاردة أو امبارح أو 12/12 أو 2026-12-12."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary
        )
    }
}
