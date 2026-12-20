package com.mindy.app.ui.dashboard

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mindy.app.R
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.Palette
import com.mindy.app.util.DashboardCharts
import com.mindy.app.util.Money
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** شارة أيقونة صغيرة جنب عنوان البطاقة، زي الفريمات المعتمدة. */
@Composable
private fun CardIconBadge(iconRes: Int) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(Palette.current.surfaceVariant, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = Palette.current.accent,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** عنوان البطاقة: الأيقونة والعنوان على اليمين، والتبديل على اليسار. */
@Composable
private fun ChartHeader(
    title: String,
    iconRes: Int,
    compact: Boolean = false,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            CardIconBadge(iconRes)
            Spacer(Modifier.width(if (compact) 6.dp else 10.dp))
            Text(
                title,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                color = Palette.current.accent,
                maxLines = if (compact) 1 else 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
        if (!compact) trailing()
    }
}

/** شريحة القيمة المختارة، زي "17 ج.م" في الفريم. */
@Composable
private fun ValueChip(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = Palette.current.accent,
        modifier = Modifier
            .border(1.dp, Palette.current.accent.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun BucketChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .background(
                if (selected) Palette.current.accent else Palette.current.surfaceVariant,
                RoundedCornerShape(50)
            )
            .clickable { onClick() }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Palette.current.background else Palette.current.textSecondary
        )
    }
}

internal fun monthName(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("MMMM", Locale.forLanguageTag("ar-EG")))

/** "من 1 إلى 17 ديسمبر" — نفس صياغة الفريم، مش تاريخ رقمي. */
internal fun periodTextOf(startDay: Long, endDay: Long): String {
    val start = LocalDate.ofEpochDay(startDay)
    val end = LocalDate.ofEpochDay(endDay)
    return if (startDay == endDay) {
        trf("%s %s", start.dayOfMonth.toString(), monthName(start))
    } else {
        trf("من %s إلى %s %s", start.dayOfMonth.toString(), end.dayOfMonth.toString(), monthName(end))
    }
}

/** تسمية قصيرة تحت العمود: يوم واحد أو مدى أسبوع. */
private fun shortLabelOf(startDay: Long, endDay: Long): String {
    val start = LocalDate.ofEpochDay(startDay)
    val end = LocalDate.ofEpochDay(endDay)
    return if (startDay == endDay) start.dayOfMonth.toString() else "${start.dayOfMonth}-${end.dayOfMonth}"
}

/** صياغة عدد العمليات بالعربي: واحدة، عمليتان، 3–10 عمليات، وأكتر من كده عملية. */
internal fun operationsTextOf(count: Int): String = when (count) {
    0 -> tr("مفيش عمليات")
    1 -> tr("عملية واحدة")
    2 -> tr("عمليتان")
    in 3..10 -> trf("%s عمليات", count.toString())
    else -> trf("%s عملية", count.toString())
}

/**
 * رسم المصروفات: أعمدة المصروف الشهري على محور ثابت، الإجمالي فوقه من نفس السجلات،
 * والتبديل بين يومي وأسبوعي بيغيّر التقسيم بس. الضغط بيقرا قيمة الفترة في شريحة.
 * القيم النصية للقارئ الصوتي بقت على الرسم نفسه مش قائمة ظاهرة في البطاقة.
 */
@Composable
fun ExpensesChartCard(
    month: YearMonth,
    bucket: DashboardCharts.Bucket,
    points: List<DashboardCharts.ExpensePoint>,
    total: Double,
    currency: String,
    selected: DashboardCharts.ExpensePoint?,
    loading: Boolean,
    onBucket: (DashboardCharts.Bucket) -> Unit,
    onSelect: (DashboardCharts.ExpensePoint?) -> Unit,
    compact: Boolean = false
) {
    MindyCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        ChartHeader(
            title = if (compact) tr("المصروفات") else tr("المصروفات الشهرية"),
            iconRes = R.drawable.ic_chart,
            compact = compact
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BucketChip(tr("يومي"), bucket == DashboardCharts.Bucket.DAY) { onBucket(DashboardCharts.Bucket.DAY) }
                BucketChip(tr("أسبوعي"), bucket == DashboardCharts.Bucket.WEEK) { onBucket(DashboardCharts.Bucket.WEEK) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                periodTextOf(
                    month.atDay(1).toEpochDay(),
                    minOf(LocalDate.now(), month.atEndOfMonth()).toEpochDay()
                ),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textTertiary
            )
            Text(
                Money.format(total, currency),
                style = MaterialTheme.typography.headlineSmall,
                color = Palette.current.accent,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(6.dp))

        when {
            loading -> Text(
                tr("بيحمّل الشهر…"),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary
            )
            total <= 0.0 -> Text(
                tr("مفيش مصروفات مسجّلة الشهر ده"),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary
            )
            else -> {
                val bars = points.map { ChartBar(shortLabelOf(it.startDay, it.endDay), it.total) }
                val selectedIndex = selected?.let { picked -> points.indexOfFirst { it.startDay == picked.startDay } }
                    ?.takeIf { it >= 0 }
                MindyBarChart(
                    bars = bars,
                    barColor = DangerRed,
                    plotHeight = 64.dp,
                    showAxis = !compact,
                    selectedIndex = selectedIndex,
                    onSelect = { index ->
                        val point = points.getOrNull(index)
                        onSelect(if (point == null || point.total <= 0.0) null else point)
                    }
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (selected == null) {
                            tr("اضغط على عمود يقرا قيمته")
                        } else {
                            periodTextOf(selected.startDay, selected.endDay)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary
                    )
                    if (selected != null) {
                        ValueChip(Money.format(selected.total, currency))
                    }
                }
            }
        }
    }
}

/**
 * رسم السلف: أعمدة ذهبية على نفس المحور الثابت، الإجمالي بالمبالغ الأصلية وعدد العمليات فوقه.
 * الضغط بيكشف عمليات اليوم: المبلغ والتاريخ والوظيفة والملاحظة لو موجودة.
 */
@Composable
fun AdvancesChartCard(
    month: YearMonth,
    bucket: DashboardCharts.Bucket,
    points: List<DashboardCharts.AdvancePoint>,
    total: Double,
    count: Int,
    currency: String,
    selected: DashboardCharts.AdvancePoint?,
    operations: List<com.mindy.app.data.db.WorkAdvanceEntity>,
    jobName: (Long) -> String,
    loading: Boolean,
    onBucket: (DashboardCharts.Bucket) -> Unit,
    onSelect: (DashboardCharts.AdvancePoint?) -> Unit,
    compact: Boolean = false
) {
    MindyCard {
        ChartHeader(
            title = if (compact) tr("السلف") else tr("السلف الشهرية"),
            iconRes = R.drawable.ic_wallet,
            compact = compact
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BucketChip(tr("يومي"), bucket == DashboardCharts.Bucket.DAY) { onBucket(DashboardCharts.Bucket.DAY) }
                BucketChip(tr("أسبوعي"), bucket == DashboardCharts.Bucket.WEEK) { onBucket(DashboardCharts.Bucket.WEEK) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                trf("%s • %s", operationsTextOf(count), monthName(LocalDate.now())),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textTertiary
            )
            Text(
                Money.format(total, currency),
                style = MaterialTheme.typography.headlineSmall,
                color = Palette.current.accent,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(10.dp))

        when {
            loading -> Text(
                tr("بيحمّل الشهر…"),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary
            )
            points.isEmpty() -> Text(
                tr("مفيش سلف مسجّلة الشهر ده"),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary
            )
            else -> {
                val bars = points.map { ChartBar(shortLabelOf(it.startDay, it.endDay), it.totalOriginal) }
                val selectedIndex = selected?.let { picked -> points.indexOfFirst { it.startDay == picked.startDay } }
                    ?.takeIf { it >= 0 }
                MindyBarChart(
                    bars = bars,
                    barColor = Palette.current.accent,
                    showAxis = !compact,
                    selectedIndex = selectedIndex,
                    onSelect = { index ->
                        val point = points.getOrNull(index)
                        onSelect(if (point == null || point.totalOriginal <= 0.0) null else point)
                    }
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (selected == null) {
                            tr("اضغط على يوم يشوف عملياته")
                        } else {
                            trf(
                                "%s • %s",
                                periodTextOf(selected.startDay, selected.endDay),
                                operationsTextOf(selected.count)
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary
                    )
                    if (selected != null) {
                        ValueChip(Money.format(selected.totalOriginal, currency))
                    }
                }
                if (operations.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    operations.forEach { operation ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                jobName(operation.jobId),
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.current.textSecondary
                            )
                            Text(
                                Money.format(operation.amount, currency) +
                                    if (operation.note.isBlank()) "" else " • ${operation.note}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.current.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
