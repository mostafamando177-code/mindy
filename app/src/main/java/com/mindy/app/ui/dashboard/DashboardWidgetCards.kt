package com.mindy.app.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindy.app.R
import com.mindy.app.data.db.EventEntity
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.prefs.AppSettings
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.ProgressLine
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.nav.Routes
import com.mindy.app.ui.work.WorkShortcutTile
import com.mindy.app.ui.theme.ClockStyle
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.NumberStyle
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.theme.SuccessGreen
import com.mindy.app.util.Dates
import com.mindy.app.util.Money
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.delay

internal data class Shortcut(
    val route: String,
    val label: String,
    val iconRes: Int? = null,
    val vector: androidx.compose.ui.graphics.vector.ImageVector? = null
)

internal val shortcuts = listOf(
    Shortcut(Routes.TASKS, tr("المهام"), vector = Icons.Filled.CheckCircle),
    Shortcut(Routes.CALENDAR, tr("التقويم"), vector = Icons.Filled.DateRange),
    Shortcut(Routes.NOTES, tr("الملاحظات"), vector = Icons.Filled.Create),
    Shortcut(Routes.FINANCE, tr("المالية"), iconRes = R.drawable.ic_wallet),
    Shortcut(Routes.HABITS, tr("العادات"), vector = Icons.Filled.CheckCircle),
    Shortcut(Routes.TIME, tr("الوقت"), iconRes = R.drawable.ic_timer),
    Shortcut(Routes.FILES, tr("الملفات"), iconRes = R.drawable.ic_folder),
    Shortcut(Routes.REPORTS, tr("التقارير"), iconRes = R.drawable.ic_chart),
    Shortcut(Routes.TOOLS, tr("الأدوات"), vector = Icons.Filled.Build),
    Shortcut(Routes.SETTINGS, tr("الإعدادات"), vector = Icons.Filled.Build)
)

/**
 * بطاقات أدوات الرئيسية في MINDY 3.0. كل بطاقة ليها ثلاث حالات: مضغوط (بيشيل الأرقام
 * الثانوية)، قياسي، وموسّع (بيضيف صف تفاصيل). الأرقام كلها جاية من الـViewModel زي ما هي،
 * فالتصميم ما بيغيّرش أي حساب.
 */

@Composable
fun GreetingCard(
    settings: AppSettings,
    pending: Int,
    completed: Int,
    compact: Boolean
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(60_000L)
        }
    }
    val greeting = if (com.mindy.app.util.Greeting.isMorning(now.toLocalTime())) {
        tr("صباح الخير")
    } else {
        tr("مساء الخير")
    }
    val millis = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val total = pending + completed
    val ratio = if (total == 0) 0 else (completed * 100 / total)

    MindyCard(
        highlighted = true,
        containerColor = Palette.current.surfaceVariant,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = greeting + " 👋",
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.current.textPrimary
                )
                if (settings.userName.isNotBlank()) {
                    Text(
                        text = settings.userName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.current.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Dates.formatDayName(millis) + "، " + Dates.formatDate(millis),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = com.mindy.app.util.DashboardClock.format(now.toLocalTime()),
                    style = MaterialTheme.typography.displaySmall,
                    color = Palette.current.accent
                )
            }
            MoodChip(pending = pending, overdue = 0)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("✦", style = MaterialTheme.typography.labelSmall, color = Palette.current.accent)
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (pending == 0) {
                    tr("يومك فاضي — استمتع بوقتك")
                } else {
                    trf("%s مهمة متبقية · خلصت %s٪", pending.toString(), ratio.toString())
                },
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textSecondary
            )
        }
    }
}

/** شريحة الحالة المزاجية لليوم: بتتغيّر بعدد المهام المتبقية، ومش بتغيّر أي حساب. */
@Composable
private fun MoodChip(pending: Int, overdue: Int) {
    val (label, color) = when {
        overdue > 0 -> tr("يوم فيه متأخرات") to DangerRed
        pending == 0 -> tr("يوم هادي") to SuccessGreen
        pending <= 3 -> tr("يوم هادي") to Palette.current.accent
        else -> tr("يوم مشغول") to Palette.current.accent
    }
    Row(
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("✦", style = MaterialTheme.typography.labelSmall, color = color)
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
fun DayOverviewCard(
    total: Int,
    completed: Int,
    pending: Int,
    overdue: Int,
    compact: Boolean,
    onDetails: () -> Unit
) {
    val ratio = if (total == 0) 0f else completed.toFloat() / total.toFloat()
    MindyCard {
        WidgetHeader(title = if (compact) tr("يومك") else tr("نظرة على يومك"), onDetails = onDetails, compact = compact)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!compact) {
                    DayStatRow(label = tr("إجمالي المهام"), value = total, color = Palette.current.textPrimary)
                }
                DayStatRow(label = tr("مكتملة"), value = completed, color = SuccessGreen)
                DayStatRow(label = tr("متبقية"), value = pending, color = Palette.current.accent)
                if (overdue > 0) {
                    DayStatRow(label = tr("متأخرة"), value = overdue, color = DangerRed)
                }
            }
            if (!compact) {
                Spacer(Modifier.width(12.dp))
                ProgressRing(fraction = ratio)
            }
        }
        Spacer(Modifier.height(12.dp))
        ProgressLine(fraction = ratio, color = Palette.current.accent)
    }
}

@Composable
private fun DayStatRow(label: String, value: Int, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
        Text(text = value.toString(), style = MaterialTheme.typography.titleMedium, color = color)
    }
}

/** حلقة النسبة الذهبية: قوس خلفية غامق + قوس ذهبي + النسبة في النص. */
@Composable
fun ProgressRing(fraction: Float, size: androidx.compose.ui.unit.Dp = 62.dp) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 6.dp.toPx()
            val inset = stroke / 2f
            drawArc(
                color = Palette.current.surfaceStrong,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - stroke, this.size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = Palette.current.accent,
                startAngle = -90f,
                sweepAngle = 360f * clamped,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - stroke, this.size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Text(
            text = "${(clamped * 100).toInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = Palette.current.textPrimary
        )
    }
}

@Composable
fun FinanceSummaryCard(
    net: Double,
    income: Double,
    expense: Double,
    currency: String,
    compact: Boolean,
    wide: Boolean,
    onDetails: () -> Unit
) {
    MindyCard(highlighted = true) {
        WidgetHeader(
            title = if (compact) tr("المالية") else tr("صافي الشهر"),
            onDetails = onDetails,
            compact = compact
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = Money.format(net, currency),
                style = NumberStyle,
                color = if (net < 0) DangerRed else Palette.current.accent
            )
        }
        if (!compact) {
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("الدخل"), style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary)
                    Text(
                        text = Money.format(income, currency),
                        style = MaterialTheme.typography.titleSmall,
                        color = SuccessGreen
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(26.dp)
                        .background(Palette.current.textTertiary.copy(alpha = 0.3f))
                )
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(tr("المصروف"), style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary)
                    Text(
                        text = Money.format(expense, currency),
                        style = MaterialTheme.typography.titleSmall,
                        color = DangerRed
                    )
                }
            }
        }
        if (wide) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = tr("المصروف والدخل لشهر ") + monthName(java.time.LocalDate.now()),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textTertiary
            )
        }
    }
}

@Composable
fun TodayEventsCard(
    events: List<EventEntity>,
    shifts: List<DashboardViewModel.NextShift>,
    openTasks: List<TaskEntity>,
    compact: Boolean,
    wide: Boolean,
    onDetails: () -> Unit
) {
    val zone = ZoneId.systemDefault()
    val todayStart = remember { java.time.LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli() }
    val todayEnd = remember { todayStart + 24L * 60L * 60L * 1000L }
    val todayEvents = events.filter { it.startAt in todayStart until todayEnd }.sortedBy { it.startAt }
    val todayShifts = shifts.filter {
        val millis = it.startAt.atZone(zone).toInstant().toEpochMilli()
        millis in todayStart until todayEnd
    }
    val limit = when {
        compact -> 2
        wide -> 6
        else -> 4
    }
    val rows = buildList {
        todayEvents.forEach { add(Triple(it.startAt, it.title, it.location.ifBlank { "" })) }
        todayShifts.forEach { shift ->
            add(
                Triple(
                    shift.startAt.atZone(zone).toInstant().toEpochMilli(),
                    trf("شغل — %s", shift.jobName),
                    tr("وردية")
                )
            )
        }
    }.sortedBy { it.first }.take(limit)

    MindyCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        WidgetHeader(title = if (compact) tr("الأحداث") else tr("أحداث اليوم"), onDetails = onDetails, compact = compact)
        Spacer(Modifier.height(6.dp))
        if (rows.isEmpty()) {
            Text(
                text = tr("مفيش أحداث النهارده — يوم فاضي"),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary
            )
        } else {
            rows.forEachIndexed { index, row ->
                TimelineRow(
                    time = Dates.formatTime(row.first),
                    title = row.second,
                    subtitle = row.third,
                    last = index == rows.lastIndex
                )
            }
        }
        if (wide && openTasks.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = trf("وكمان %s مهمة مفتوحة", openTasks.size.toString()),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textTertiary
            )
        }
    }
}

@Composable
private fun TimelineRow(time: String, title: String, subtitle: String, last: Boolean) {
    Row(modifier = Modifier.fillMaxWidth()) {
        // الخط الزمني على اليمين في RTL: عمود النقطة والخط، وبعده الوقت ثم النص.
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(22.dp)) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(Palette.current.accent, CircleShape)
            )
            if (!last) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(18.dp)
                        .background(Palette.current.accent.copy(alpha = 0.35f))
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f).padding(bottom = if (last) 0.dp else 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = Palette.current.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = time,
            style = MaterialTheme.typography.labelMedium,
            color = Palette.current.accent
        )
    }
}

@Composable
fun HabitsCard(
    habits: List<HabitEntity>,
    doneIds: Set<Long>,
    summary: HabitsSummary,
    compact: Boolean,
    wide: Boolean,
    onDetails: () -> Unit
) {
    MindyCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        WidgetHeader(
            title = tr("العادات"),
            onDetails = onDetails,
            compact = compact,
            trailing = {
                if (!compact) {
                    Text(
                        text = trf("%s من %s", summary.done.toString(), summary.total.toString()),
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.current.accent
                    )
                }
            }
        )
        Spacer(Modifier.height(10.dp))
        if (habits.isEmpty()) {
            Text(
                text = tr("لم تضف عادات بعد"),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary
            )
        } else {
            val shown = if (compact) habits.take(2) else habits
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                shown.forEach { habit ->
                    val done = doneIds.contains(habit.id)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (done) Palette.current.accent.copy(alpha = 0.16f) else Palette.current.surfaceVariant,
                                RoundedCornerShape(10.dp)
                            )
                            .then(
                                if (done) Modifier.border(
                                    1.dp,
                                    Palette.current.accent.copy(alpha = 0.45f),
                                    RoundedCornerShape(10.dp)
                                ) else Modifier
                            )
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = habit.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (done) Palette.current.accent else Palette.current.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            val ratio = if (summary.total == 0) 0f else summary.done.toFloat() / summary.total.toFloat()
            ProgressLine(fraction = ratio, color = Palette.current.accent)
            if (wide) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = tr("أكمل عاداتك لتُبقي السلسلة مستمرة"),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
            }
        }
    }
}

@Composable
fun UpcomingCard(
    events: List<EventEntity>,
    shifts: List<DashboardViewModel.NextShift>,
    compact: Boolean,
    onDetails: () -> Unit
) {
    data class UpcomingRow(val startAt: Long, val title: String, val subtitle: String, val isShift: Boolean)

    val zone = ZoneId.systemDefault()
    val shiftRows = shifts.map { shift ->
        val millis = shift.startAt.atZone(zone).toInstant().toEpochMilli()
        UpcomingRow(
            startAt = millis,
            title = trf("شغل — %s", shift.jobName),
            subtitle = "${Dates.relativeDayLabel(millis)} • ${Dates.formatTime(millis)}",
            isShift = true
        )
    }
    val eventRows = events.map { event ->
        UpcomingRow(
            startAt = event.startAt,
            title = event.title,
            subtitle = "${Dates.relativeDayLabel(event.startAt)} • ${Dates.formatTime(event.startAt)}",
            isShift = false
        )
    }
    val ordered = (eventRows + shiftRows).sortedBy { it.startAt }
    // الوضع المختصر بيعرض صفين بس، لكن لازم تفضل وردية الشغل ظاهرة: لو موعدين أقرب سبقوا
    // الوردية، بندخل أقرب وردية مكان التاني بدل ما تختفي خالص.
    val rows = if (!compact) ordered else {
        val limited = ordered.take(2)
        if (shiftRows.isNotEmpty() && limited.none { it.isShift }) {
            val firstShift = ordered.first { it.isShift }
            (limited.take(1) + firstShift).sortedBy { it.startAt }
        } else {
            limited
        }
    }

    MindyCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        WidgetHeader(title = if (compact) tr("القادمة") else tr("المواعيد القادمة"), onDetails = onDetails, compact = compact)
        Spacer(Modifier.height(8.dp))
        if (rows.isEmpty()) {
            Text(
                text = tr("لا توجد مواعيد قادمة"),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary
            )
        } else {
            rows.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .testTag(if (row.isShift) "upcoming_shift_row" else "upcoming_event_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .background(Palette.current.surfaceVariant, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (row.isShift) Icons.Filled.Build else Icons.Filled.DateRange,
                            contentDescription = null,
                            tint = Palette.current.accent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Spacer(Modifier.width(if (compact) 6.dp else 10.dp))
                    if (compact) {
                        // نص الشاشة: سطر واحد لكل موعد — العنوان، وبعده الوقت، وكل نص بيتقصّ بنقط.
                        Text(
                            text = row.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = Palette.current.textPrimary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = Dates.formatTime(row.startAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    } else {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = row.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = Palette.current.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = row.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.current.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecentTasksCard(tasks: List<TaskEntity>, compact: Boolean, onDetails: () -> Unit) {
    MindyCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        WidgetHeader(title = if (compact) tr("المهام") else tr("المهام الأخيرة"), onDetails = onDetails, compact = compact)
        Spacer(Modifier.height(8.dp))
        if (tasks.isEmpty()) {
            Text(
                text = tr("مفيش مهام مفتوحة — خلصت كل حاجة"),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary
            )
        } else {
            tasks.forEach { task ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(Palette.current.accent, CircleShape)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.current.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!compact && task.dueAt != null) {
                        Text(
                            text = Dates.relativeDayLabel(task.dueAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QuickActionsCard(onOpenRoute: (String) -> Unit, compact: Boolean) {
    MindyCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        WidgetHeader(title = if (compact) tr("اختصارات") else tr("اختصارات سريعة"), compact = compact)
        Spacer(Modifier.height(10.dp))
        // في نص الشاشة 3 اختصارات في الصف بدل 5، وإلا النص بيتقصّر لعمود حروف.
        val perRow = if (compact) 3 else 5
        val rows = if (compact) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(rows) { rowIndex ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val start = rowIndex * perRow
                    for (i in start until minOf(start + perRow, shortcuts.size)) {
                        val shortcut = shortcuts[i]
                        ShortcutTile(
                            modifier = Modifier.weight(1f),
                            tag = "shortcut_" + shortcut.route,
                            label = shortcut.label,
                            iconRes = shortcut.iconRes,
                            vector = shortcut.vector,
                            onClick = { onOpenRoute(shortcut.route) }
                        )
                    }
                }
            }
        }
        if (!compact) {
            Spacer(Modifier.height(8.dp))
            WorkShortcutTile(onOpen = { onOpenRoute(Routes.WORK) })
        }
    }
}

@Composable
private fun ShortcutTile(
    modifier: Modifier = Modifier,
    tag: String,
    label: String,
    iconRes: Int?,
    vector: androidx.compose.ui.graphics.vector.ImageVector?,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
            .testTag(tag)
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 4.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(Palette.current.background, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    iconRes != null -> Icon(
                        painterResource(id = iconRes),
                        contentDescription = null,
                        tint = Palette.current.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    vector != null -> Icon(
                        vector,
                        contentDescription = null,
                        tint = Palette.current.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    else -> Icon(
                        Icons.Filled.Menu,
                        contentDescription = null,
                        tint = Palette.current.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textPrimary,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * كارت رادار الحياة في الرئيسية: الدرجة العامة وأقوى/أضعف مجال،
 * والأرقام بتتحسب من نفس محرك الرادار اللي في شاشته — مفيش حساب تاني.
 */
@Composable
fun RadarCard(
    compact: Boolean,
    onDetails: () -> Unit
) {
    val viewModel: com.mindy.app.ui.radar.LifeRadarViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    // نفس محرك الرادار، وإعادة حساب عند الظهور عشان ما يفضلش رقم قديم من أول فتح للتطبيق.
    androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.refresh() }
    val result = state.result
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                com.mindy.app.ui.i18n.tr("رادار الحياة"),
                style = MaterialTheme.typography.titleMedium,
                color = Palette.current.textPrimary
            )
            Spacer(Modifier.weight(1f))
            // مفيش ليبل فترة عايم في الرأس: الفترة ظاهرة في اسم الشاشة نفسها،
            // والليبل كان بيطلع بره الكارت في العرض الكامل.
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                result?.overall?.toString() ?: "—",
                style = MaterialTheme.typography.displaySmall,
                fontSize = if (compact) 30.sp else 38.sp,
                color = Palette.current.accent
            )
            Spacer(Modifier.width(6.dp))
            Text(
                com.mindy.app.ui.i18n.tr("من ١٠٠"),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textSecondary
            )
            Spacer(Modifier.weight(1f))
            state.delta?.let { delta ->
                Text(
                    (if (delta >= 0) "+" else "") + delta,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (delta >= 0) com.mindy.app.ui.theme.SuccessGreen else com.mindy.app.ui.theme.DangerRed
                )
            }
        }
        if (result == null || result.scoredAreas.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                com.mindy.app.ui.i18n.tr("لسه مفيش بيانات كفاية — سجّل مهام أو مصاريف وهتلاقي الرادار اتحرك."),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textSecondary
            )
        } else {
            Spacer(Modifier.height(10.dp))
            val visible = state.order.mapNotNull { id -> result.areas.firstOrNull { it.area.id == id } }
                .filter { !state.hidden.contains(it.area.id) }
                .take(if (compact) 2 else 6)
            visible.forEach { area ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        area.area.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary,
                        modifier = Modifier.width(if (compact) 62.dp else 96.dp),
                        maxLines = 1
                    )
                    Spacer(Modifier.width(8.dp))
                    com.mindy.app.ui.components.ProgressLine(
                        fraction = if (area.hasData) area.score / 100f else 0f,
                        color = if (area.hasData) Palette.current.accent else Palette.current.surfaceVariant,
                        height = 5,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (area.hasData) area.score.toString() else "—",
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textPrimary
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            com.mindy.app.ui.i18n.tr("افتح الرادار"),
            style = MaterialTheme.typography.labelMedium,
            color = Palette.current.accent,
            modifier = Modifier.clickable { onDetails() }
        )
    }
}

/** أقرب موعد: سطر واحد بس — العنوان والوقت وأيقونة، زي المرجع. */
@Composable
fun NextEventCard(
    events: List<EventEntity>,
    shifts: List<DashboardViewModel.NextShift>,
    compact: Boolean = false,
    onDetails: () -> Unit
) {
    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val nextEvent = events.filter { it.startAt >= now }.minByOrNull { it.startAt }
    val nextShift = shifts.firstOrNull()
    val title: String
    val whenText: String
    if (nextEvent != null && (nextShift == null || nextEvent.startAt <= nextShift.startAt.atZone(zone).toInstant().toEpochMilli())) {
        title = nextEvent.title
        whenText = if (com.mindy.app.util.Dates.isToday(nextEvent.startAt)) {
            com.mindy.app.util.Dates.formatTime(nextEvent.startAt)
        } else if (compact) {
            com.mindy.app.util.Dates.formatTime(nextEvent.startAt)
        } else {
            com.mindy.app.util.Dates.formatShortDate(nextEvent.startAt) + " · " + com.mindy.app.util.Dates.formatTime(nextEvent.startAt)
        }
    } else if (nextShift != null) {
        title = nextShift.jobName + " — " + tr("شغل")
        whenText = nextShift.startAt.format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale("ar")))
    } else {
        title = tr("مفيش مواعيد جاية")
        whenText = "—"
    }
    MindyCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(tr("أقرب موعد"), style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary)
                Spacer(Modifier.height(2.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Palette.current.textPrimary,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                whenText,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                color = Palette.current.accent,
                maxLines = 1,
                softWrap = false,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(Palette.current.surfaceVariant, RoundedCornerShape(11.dp))
                    .clickable { onDetails() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.DateRange, null, tint = Palette.current.accent, modifier = Modifier.size(17.dp))
            }
        }
    }
}

/**
 * اختصار «MINDY COMMANDS» في الرئيسية: مخ ذهبي على أسود، وحواف ناعمة، وglow هادي.
 * الاختصار بيتحرك ويتغيّر حجمه بنظام تخصيص الرئيسية زي أي كارت تاني.
 */
@Composable
fun CommandsShortcutCard(compact: Boolean, onOpen: () -> Unit) {
    val accent = Palette.current.accent
    MindyCard(
        highlighted = true,
        containerColor = Palette.current.surfaceVariant,
        onClick = onOpen,
        contentPadding = PaddingValues(if (compact) 12.dp else 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(if (compact) 38.dp else 46.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.mipmap.ic_mindy_commands),
                    contentDescription = null,
                    modifier = Modifier.size(if (compact) 26.dp else 32.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MINDY COMMANDS",
                    style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                    color = accent,
                    maxLines = if (compact) 2 else 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (compact) tr("اكتب أمرك بالعربي")
                    else tr("اكتب أمرك بالعربي: مصروف، مهمة، حضور، ملاحظة"),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.current.textSecondary,
                    maxLines = if (compact) 1 else 2
                )
            }
        }
    }
}
