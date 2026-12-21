package com.mindy.app.ui.work

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.theme.Palette
import com.mindy.app.util.Dates
import java.time.LocalDate
import java.time.YearMonth

/** ألوان حالات الحضور: أخضر حاضر، أحمر غياب، رمادي راحة، بلا لون = غير مسجّل. */
object WorkColors {
    val present = Color(0xFF43C08A)
    val absent = Color(0xFFE4574C)
    val rest = Color(0xFF8A8FA3)
}

/**
 * تقويم شهري لتسجيل الحضور بالجملة: تختار عدة أيام بضغطة، ثم تطبّق حالة واحدة عليها.
 * الأيام غير المسجّلة بلا لون، وتختلف بصرياً عن الغياب المسجّل.
 */
@Composable
fun WorkMonthCalendar(
    month: YearMonth,
    entries: List<WorkEntryEntity>,
    selectedDays: Set<Long>,
    onToggleDay: (LocalDate) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onApply: (String) -> Unit
) {
    val byDay = entries.associateBy { it.epochDay }
    val weekNames = listOf("السبت", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة")

    Column(modifier = Modifier.fillMaxWidth().testTag("work_calendar")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPreviousMonth) {
                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = tr("السابق"), tint = Palette.current.accent)
            }
            Text(
                Dates.formatMonthYear(month.atDay(1)),
                style = MaterialTheme.typography.titleMedium,
                color = Palette.current.textPrimary,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            IconButton(onClick = onNextMonth) {
                Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = tr("التالي"), tint = Palette.current.accent)
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            weekNames.forEach {
                Text(
                    com.mindy.app.ui.i18n.shortWeekdayName(it),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        val firstDay = month.atDay(1)
        val leading = (firstDay.dayOfWeek.value + 1) % 7
        val cells = ArrayList<LocalDate?>()
        repeat(leading) { cells.add(null) }
        for (d in 1..month.lengthOfMonth()) cells.add(month.atDay(d))
        while (cells.size % 7 != 0) cells.add(null)

        var index = 0
        while (index < cells.size) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val date = cells.getOrNull(index + i)
                    Box(modifier = Modifier.weight(1f).aspectRatio(1f).padding(2.dp)) {
                        if (date != null) {
                            val entry = byDay[date.toEpochDay()]
                            val selected = selectedDays.contains(date.toEpochDay())
                            val statusColor = when {
                                entry == null -> Color.Transparent
                                entry.isAbsent -> WorkColors.absent
                                entry.isRest -> WorkColors.rest
                                else -> WorkColors.present
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .background(
                                        if (entry == null) Palette.current.surfaceVariant else statusColor.copy(alpha = 0.28f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .border(
                                        width = if (selected) 2.dp else if (entry != null) 1.dp else 0.dp,
                                        color = when {
                                            selected -> Palette.current.accent
                                            entry != null -> statusColor
                                            else -> Color.Transparent
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onToggleDay(date) }
                                    .testTag("work_day_${date.toEpochDay()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (entry != null) statusColor else Palette.current.textPrimary,
                                    fontWeight = if (selected || entry != null) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
                index += 7
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            tr("اختر الأيام ثم طبّق الحالة. الأيام بلا لون غير مسجّلة."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StatusButton(tr("حضور"), WorkColors.present, "work_apply_present") { onApply("WORK") }
            StatusButton(tr("غياب"), WorkColors.absent, "work_apply_absent") { onApply("ABSENT") }
            StatusButton(tr("راحة"), WorkColors.rest, "work_apply_rest") { onApply("REST") }
            TextButton(onClick = { onApply("CLEAR") }, modifier = Modifier.testTag("work_apply_clear")) {
                Text(tr("مسح"), color = Palette.current.textSecondary, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun StatusButton(label: String, color: Color, tag: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = Color(0xFF08080A),
        modifier = Modifier
            .background(color, CircleShape)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(tag)
    )
}
