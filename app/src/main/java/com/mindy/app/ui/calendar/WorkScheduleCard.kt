package com.mindy.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.pickTime
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr

/** بطاقة «مواعيد الشغل» في التقويم: أيام العمل ووقت البداية والنهاية. */
@Composable
fun WorkScheduleCard(
    schedule: WorkSchedule,
    onSave: (WorkSchedule) -> Unit
) {
    var editing by remember { mutableStateOf(false) }

    MindyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    tr("مواعيد الشغل"),
                    style = MaterialTheme.typography.titleSmall,
                    color = Palette.current.accent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (schedule.enabled) schedule.daysLabel() else tr("غير مفعّلة"),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.current.textSecondary
                )
                if (schedule.enabled) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${schedule.hoursLabel()} • ${schedule.durationLabel()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.current.textPrimary
                    )
                }
            }
            TextButton(
                onClick = { editing = true },
                modifier = Modifier.testTag("work_schedule_edit")
            ) {
                Text(tr("تعديل"), color = Palette.current.accent)
            }
        }
    }

    if (editing) {
        WorkScheduleDialog(
            initial = schedule,
            onDismiss = { editing = false },
            onSave = {
                onSave(it)
                editing = false
            }
        )
    }
}

@Composable
private fun WorkScheduleDialog(
    initial: WorkSchedule,
    onDismiss: () -> Unit,
    onSave: (WorkSchedule) -> Unit
) {
    var draft by remember { mutableStateOf(initial) }
    val context = LocalContext.current

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .background(Palette.current.surfaceStrong, RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            Text(
                tr("مواعيد الشغل"),
                style = MaterialTheme.typography.titleMedium,
                color = Palette.current.accent
            )
            Spacer(Modifier.height(4.dp))
            Text(
                tr("اختار أيام الشغل ووقت البداية والنهاية."),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayChip(tr("مفعّلة"), draft.enabled) { draft = draft.copy(enabled = true) }
                DayChip(tr("موقوفة"), !draft.enabled) { draft = draft.copy(enabled = false) }
            }
            Spacer(Modifier.height(12.dp))
            WorkSchedule.dayOrder.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    row.forEach { day ->
                        DayChip(WorkSchedule.dayName(day), draft.days.contains(day)) {
                            draft = draft.copy(
                                days = if (draft.days.contains(day)) draft.days - day else draft.days + day
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(tr("من"), style = MaterialTheme.typography.bodyMedium, color = Palette.current.textSecondary)
                TextButton(onClick = {
                    pickTime(context, draft.startMinute / 60, draft.startMinute % 60) { h, m ->
                        draft = draft.copy(startMinute = h * 60 + m)
                    }
                }) {
                    Text(WorkSchedule.formatMinute(draft.startMinute), color = Palette.current.accent)
                }
                Spacer(Modifier.weight(1f))
                Text(tr("إلى"), style = MaterialTheme.typography.bodyMedium, color = Palette.current.textSecondary)
                TextButton(onClick = {
                    pickTime(context, draft.endMinute / 60, draft.endMinute % 60) { h, m ->
                        draft = draft.copy(endMinute = h * 60 + m)
                    }
                }) {
                    Text(WorkSchedule.formatMinute(draft.endMinute), color = Palette.current.accent)
                }
            }
            val scheduleError = draft.validationError()
            if (scheduleError != null) {
                Text(
                    scheduleError,
                    style = MaterialTheme.typography.labelSmall,
                    color = com.mindy.app.ui.theme.DangerRed
                )
            } else if (draft.isOvernight) {
                Text(
                    com.mindy.app.ui.i18n.trf(
                        "وردية بتكمل بعد نص الليل: %s",
                        draft.durationLabel()
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textSecondary
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(tr("إلغاء"), color = Palette.current.textSecondary)
                }
                TextButton(
                    onClick = { if (draft.isValid) onSave(draft.normalized()) },
                    enabled = draft.isValid,
                    modifier = Modifier.testTag("work_schedule_save")
                ) {
                    Text(
                        tr("حفظ"),
                        color = if (draft.isValid) Palette.current.accent else Palette.current.textTertiary
                    )
                }
            }
        }
    }
}

@Composable
private fun DayChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) Palette.current.background else Palette.current.textSecondary,
        modifier = Modifier
            .background(
                if (selected) Palette.current.accent else Palette.current.surfaceVariant,
                RoundedCornerShape(50)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}
