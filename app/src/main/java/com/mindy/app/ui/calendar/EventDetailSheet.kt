package com.mindy.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mindy.app.data.db.EventEntity
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.theme.Palette
import com.mindy.app.util.Dates

/**
 * تفاصيل الموعد: شيت سفلي فيه كل معلومات الموعد وزرارين — تعديل أو حذف.
 * عرض فقط؛ الحفظ والحذف بيمرّوا على نفس مسارات شاشة التقويم.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun EventDetailSheet(
    event: EventEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Palette.current.surface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 44.dp, height = 4.dp)
                    .background(Palette.current.textTertiary.copy(alpha = 0.4f), RoundedCornerShape(2.dp))
            )
        }
    ) {
        EventDetailContent(event = event, onEdit = onEdit, onDelete = onDelete)
    }
}

@Composable
fun EventDetailContent(
    event: EventEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .background(Palette.current.accent.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(tr("موعد"), style = MaterialTheme.typography.labelSmall, color = Palette.current.accent)
                }
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Text(event.title, style = MaterialTheme.typography.headlineSmall, color = Palette.current.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                Dates.formatDayName(event.startAt) + " " + Dates.formatDate(event.startAt) + " · " +
                    Dates.formatTime(event.startAt) + " — " + Dates.formatTime(event.endAt),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary
            )
            Spacer(Modifier.height(12.dp))
            if (event.location.isNotBlank()) {
                DetailRow(tr("المكان"), event.location, Icons.Filled.LocationOn)
                Spacer(Modifier.height(8.dp))
            }
            DetailRow(
                tr("التنبيه"),
                event.remindMinutes?.let { trf("قبل %s دقيقة", it.toString()) } ?: tr("بدون تنبيه"),
                Icons.Filled.Notifications
            )
            Spacer(Modifier.height(8.dp))
            DetailRow(
                tr("المدة"),
                trf("%s دقيقة", ((event.endAt - event.startAt) / 60000L).coerceAtLeast(0L).toString()),
                Icons.Filled.DateRange
            )
            if (event.description.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                androidx.compose.material3.HorizontalDivider(thickness = 1.dp, color = Palette.current.cardBorder)
                Spacer(Modifier.height(10.dp))
                Text(event.description, style = MaterialTheme.typography.bodyMedium, color = Palette.current.textSecondary)
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .background(Palette.current.accent, RoundedCornerShape(16.dp))
                        .clickable { onEdit() },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Edit, null, tint = Palette.current.background, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("تعديل الموعد"), style = MaterialTheme.typography.labelLarge, color = Palette.current.background)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(16.dp))
                        .clickable { onDelete() },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Delete, null, tint = Palette.current.textPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("حذف"), style = MaterialTheme.typography.labelLarge, color = Palette.current.textPrimary)
                }
            }
        }
}

@Composable
private fun DetailRow(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .border(1.dp, Palette.current.accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = Palette.current.accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = Palette.current.textPrimary)
        }
    }
}
