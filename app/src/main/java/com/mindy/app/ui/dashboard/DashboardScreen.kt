package com.mindy.app.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.R
import com.mindy.app.data.prefs.AppSettings
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.ProgressLine
import com.mindy.app.ui.components.SectionTitle
import com.mindy.app.ui.nav.Routes
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.SuccessGreen
import com.mindy.app.ui.theme.WarnAmber
import com.mindy.app.util.Dates
import com.mindy.app.util.Money
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import java.time.LocalTime
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf

private data class Shortcut(
    val route: String,
    val label: String,
    val iconRes: Int? = null,
    val vector: androidx.compose.ui.graphics.vector.ImageVector? = null
)

private val shortcuts = listOf(
    Shortcut(Routes.TASKS, tr("المهام"), vector = Icons.Filled.CheckCircle),
    Shortcut(Routes.CALENDAR, tr("التقويم"), vector = Icons.Filled.DateRange),
    Shortcut(Routes.NOTES, tr("الملاحظات"), vector = Icons.Filled.Create),
    Shortcut(Routes.FINANCE, tr("المالية"), iconRes = R.drawable.ic_wallet),
    Shortcut(Routes.HABITS, tr("العادات"), vector = Icons.Filled.Star),
    Shortcut(Routes.TIME, tr("الوقت"), iconRes = R.drawable.ic_timer),
    Shortcut(Routes.FILES, tr("الملفات"), iconRes = R.drawable.ic_folder),
    Shortcut(Routes.REPORTS, tr("التقارير"), iconRes = R.drawable.ic_chart),
    Shortcut(Routes.TOOLS, tr("الأدوات"), vector = Icons.Filled.Build),
    Shortcut(Routes.SETTINGS, tr("الإعدادات"), vector = Icons.Filled.Settings)
)

@Composable
fun DashboardScreen(onOpenRoute: (String) -> Unit) {
    val viewModel: DashboardViewModel = viewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val pending by viewModel.pendingTasks.collectAsStateWithLifecycle()
    val completed by viewModel.completedTasks.collectAsStateWithLifecycle()
    val completedToday by viewModel.completedToday.collectAsStateWithLifecycle()
    val overdue by viewModel.overdueTasks.collectAsStateWithLifecycle()
    val income by viewModel.monthIncome.collectAsStateWithLifecycle()
    val expense by viewModel.monthExpense.collectAsStateWithLifecycle()
    val events by viewModel.upcomingEvents.collectAsStateWithLifecycle()
    val upcomingShifts by viewModel.upcomingShifts.collectAsStateWithLifecycle()
    val habits by viewModel.habitsSummary.collectAsStateWithLifecycle()
    val focusMinutes by viewModel.focusMinutesToday.collectAsStateWithLifecycle()
    val bucket by viewModel.bucket.collectAsStateWithLifecycle()
    val expensePoints by viewModel.expensePoints.collectAsStateWithLifecycle()
    val expenseTotal by viewModel.expenseTotal.collectAsStateWithLifecycle()
    val selectedExpense by viewModel.selectedExpense.collectAsStateWithLifecycle()
    val advancePoints by viewModel.advancePoints.collectAsStateWithLifecycle()
    val advanceTotal by viewModel.advanceTotal.collectAsStateWithLifecycle()
    val advanceCount by viewModel.advanceCount.collectAsStateWithLifecycle()
    val selectedAdvance by viewModel.selectedAdvance.collectAsStateWithLifecycle()
    val advanceOperations by viewModel.selectedAdvanceOperations.collectAsStateWithLifecycle()
    val advanceBucket by viewModel.advanceBucket.collectAsStateWithLifecycle()
    val loadingCharts by viewModel.loadingCharts.collectAsStateWithLifecycle()
    val streak by viewModel.streak.collectAsStateWithLifecycle()
    val lastTenDays by viewModel.lastTenDays.collectAsStateWithLifecycle()
    val milestoneReached by viewModel.milestoneReached.collectAsStateWithLifecycle()
    val milestoneNext by viewModel.milestoneNext.collectAsStateWithLifecycle()
    val milestoneRemaining by viewModel.milestoneRemaining.collectAsStateWithLifecycle()
    val shownJob by viewModel.shownJob.collectAsStateWithLifecycle()
    val workDays by viewModel.workDays.collectAsStateWithLifecycle()
    val workPayable by viewModel.workPayable.collectAsStateWithLifecycle()

    // الهوك الوحيد للاحتفال: بياخد القيمة مرة واحدة ويشغّل صوت الإنجاز.
    // تحديث عند كل رجوع للشاشة: بعد استرجاع نسخة احتياطية أو أي تغيير في الشغل
    // (أيام حضور/سلف/وظيفة) الأرقام لازم تتقرأ من جديد، وإلا الشاشة تفضل على لقطة قديمة
    // (ده اللي كان بيخلي الاستريك وصفر أيام الحضور يفضلوا زي ما هم بعد الاسترجاع).
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.loadCharts()
                viewModel.loadStreak()
                // الشيفت بيتحسب من جدول الشغل: لازم يتعاد عند الرجوع للشاشة،
                // وإلا شيفت عدّى يفضل معروض على إنه «قادم» لو التطبيق فاضل مفتوح.
                viewModel.loadNextShift()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // تغيير أيام/وقت الشغل أو وظيفة معروضة بيغيّر أقرب شيفت من غير ما نستنى إعادة فتح الشاشة.
    LaunchedEffect(
        settings.workEnabled, settings.workDays, settings.workStartMinute, settings.workEndMinute,
        shownJob?.id, shownJob?.workDays, shownJob?.startMinute, shownJob?.endMinute
    ) {
        viewModel.loadNextShift()
    }

    LaunchedEffect(milestoneReached) {
        if (milestoneReached != null) viewModel.celebrateMilestoneOnce()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // ‏411dp عمود واحد. من ‏600dp نفس العمود الواحد بترحيب أطول ومهام أعرض والعادات جنب المواعيد.
        // من ‏800dp عمودين: الترحيب والمهام في صف، والرسمان جنب بعض. والأفقي بيلمّ الترحيب والمهام والرصيد في صف.
        val wide = maxWidth >= 600.dp
        val twoColumn = maxWidth >= 800.dp
        val landscape = maxHeight < 520.dp
        val greetingHeight = when {
            landscape && wide -> 139.dp
            wide -> 167.dp
            else -> 148.dp
        }

    // أقسام اللوحة ككتل، عشان تتوزّع عمود واحد على الهاتف أو عمودين على الشاشة الكبيرة.
    val greetingBlock: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { minHeight ->
        GreetingCard(settings = settings, minHeight = minHeight)
    }
    val balanceBlock: @Composable () -> Unit = {
        MindyCard(highlighted = true, modifier = Modifier.heightIn(min = 127.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr("الرصيد هذا الشهر"),
                    style = MaterialTheme.typography.titleSmall,
                    color = Palette.current.accent
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_wallet),
                        contentDescription = null,
                        tint = Palette.current.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        tr("صافي الرصيد"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary
                    )
                    Text(
                        Money.format(income - expense, tr(settings.currency)),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Palette.current.accent,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = monthName(LocalDate.now()),
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.current.textSecondary,
                    modifier = Modifier
                        .border(1.dp, Palette.current.textTertiary.copy(alpha = 0.5f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("الدخل"), style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary)
                    Text(
                        Money.format(income, tr(settings.currency)),
                        style = MaterialTheme.typography.titleMedium,
                        color = SuccessGreen
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(Palette.current.textTertiary.copy(alpha = 0.35f))
                )
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(tr("المصروفات"), style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary)
                    Text(
                        Money.format(expense, tr(settings.currency)),
                        style = MaterialTheme.typography.titleMedium,
                        color = DangerRed
                    )
                }
            }
        }
    }
    val expensesBlock: @Composable () -> Unit = {
                ExpensesChartCard(
                    month = viewModel.chartMonth,
                    bucket = bucket,
                    points = expensePoints,
                    total = expenseTotal,
                    currency = tr(settings.currency),
                    selected = selectedExpense,
                    loading = loadingCharts,
                    onBucket = { viewModel.setBucket(it) },
                    onSelect = { viewModel.selectExpense(it) }
                )
    }
    val advancesBlock: @Composable () -> Unit = {
                AdvancesChartCard(
                    month = viewModel.chartMonth,
                    bucket = advanceBucket,
                    points = advancePoints,
                    total = advanceTotal,
                    count = advanceCount,
                    currency = tr(settings.currency),
                    selected = selectedAdvance,
                    operations = advanceOperations,
                    jobName = { id -> viewModel.jobNameOf(id) },
                    loading = loadingCharts,
                    onBucket = { viewModel.setAdvanceBucket(it) },
                    onSelect = { viewModel.selectAdvance(it) }
                )
    }
    val habitsBlock: @Composable () -> Unit = {
                MindyCard(modifier = Modifier.heightIn(min = 98.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionTitle(tr("عادات اليوم"))
                        Text(
                            "${habits.done} من ${habits.total}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Palette.current.accent
                        )
                    }
                    ProgressLine(
                        fraction = if (habits.total == 0) 0f else habits.done.toFloat() / habits.total.toFloat(),
                        color = Palette.current.accent
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (habits.total == 0) tr("لم تضف عادات بعد") else tr("أكمل عاداتك لتُبقي السلسلة مستمرة"),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                }
    }
    val appointmentsBlock: @Composable () -> Unit = {
                MindyCard(modifier = Modifier.heightIn(min = 85.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionTitle(tr("المواعيد القادمة"))
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { onOpenRoute(Routes.CALENDAR) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                tr("عرض التقويم"),
                                style = MaterialTheme.typography.labelMedium,
                                color = Palette.current.accent
                            )
                        }
                    }
                    // المواعيد + أقرب شيفت شغل، بترتيب زمني واحد. الشغل بياخد صفّه دايماً
                    // (مش بيتنافس على سقف المواعيد التلاتة)، وعلامته مختلفة عن المواعيد.
                    data class UpcomingRow(
                        val startAt: Long,
                        val title: String,
                        val subtitle: String,
                        val isShift: Boolean
                    )

                    val shiftRows = upcomingShifts.map { shift ->
                        val zone = java.time.ZoneId.systemDefault()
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
                    val rows = (eventRows + shiftRows).sortedBy { it.startAt }

                    if (rows.isEmpty()) {
                        Text(tr("لا توجد مواعيد قادمة"), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
                    } else {
                        rows.forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .testTag(if (row.isShift) "upcoming_shift_row" else "upcoming_event_row"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (row.isShift) Icons.Filled.Build else Icons.Filled.DateRange,
                                    contentDescription = null,
                                    tint = if (row.isShift) Palette.current.textPrimary else Palette.current.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(row.title, style = MaterialTheme.typography.bodyMedium, color = Palette.current.textPrimary)
                                    Text(
                                        row.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Palette.current.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
    }
    val streakBlock: @Composable () -> Unit = {
                StreakCard(
                    jobName = shownJob?.let { com.mindy.app.ui.i18n.jobDisplayName(it) },
                    streak = streak,
                    days = lastTenDays,
                    reached = milestoneReached,
                    next = milestoneNext,
                    remaining = milestoneRemaining,
                    onOpenCalendar = { onOpenRoute(Routes.WORK) }
                )
    }
    val workPayBlock: @Composable () -> Unit = {
                WorkPaySummaryCard(
                    jobName = shownJob?.let { com.mindy.app.ui.i18n.jobDisplayName(it) },
                    days = workDays,
                    payable = workPayable,
                    currency = tr(settings.currency),
                    onOpenWork = { onOpenRoute(Routes.WORK) }
                )
    }
    val pendingTile: @Composable (Modifier) -> Unit = { m ->
        StatTile(
            modifier = m,
            label = tr("مهام متبقية"),
            value = pending.toString(),
            hint = if (overdue > 0) "متأخرة: $overdue" else tr("لا متأخرات"),
            accent = if (overdue > 0) WarnAmber else Palette.current.accent,
            iconRes = R.drawable.ic_timer
        )
    }
    val completedTile: @Composable (Modifier) -> Unit = { m ->
        StatTile(
            modifier = m,
            label = tr("مهام مكتملة"),
            value = completed.toString(),
            hint = com.mindy.app.ui.i18n.trf("اليوم: %s", completedToday),
            accent = SuccessGreen,
            icon = Icons.Filled.CheckCircle
        )
    }
    val tasksBlock: @Composable (Boolean) -> Unit = { stacked ->
        if (stacked) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pendingTile(Modifier.fillMaxWidth())
                completedTile(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pendingTile(Modifier.weight(1f))
                completedTile(Modifier.weight(1f))
            }
        }
    }

        LazyColumn(
            modifier = Modifier
                .testTag("dashboard_root")
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Spacer(Modifier.height(8.dp)) }
            item {
                when {
                    landscape && wide -> Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(Modifier.weight(1.2f)) { greetingBlock(greetingHeight) }
                        Box(Modifier.weight(1f)) { tasksBlock(true) }
                        Box(Modifier.weight(1f)) { balanceBlock() }
                    }
                    twoColumn -> Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(Modifier.weight(1f)) { greetingBlock(greetingHeight) }
                        Box(Modifier.weight(1f)) { tasksBlock(false) }
                    }
                    else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        greetingBlock(greetingHeight)
                        tasksBlock(false)
                    }
                }
            }
            if (!(landscape && wide)) {
                item { balanceBlock() }
            }
            item { SectionTitle(tr("حركة الأموال"), modifier = Modifier.padding(top = 4.dp)) }
            item {
                if (twoColumn || landscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // المصروفات أولاً: في RTL يبقى يمين الشاشة والسلف يسارها.
                        Box(Modifier.weight(1f)) { expensesBlock() }
                        Box(Modifier.weight(1f)) { advancesBlock() }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        expensesBlock()
                        advancesBlock()
                    }
                }
            }
            item {
                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // في RTL أول عنصر بيقع على اليمين: العادات يمين والمواعيد شمال، زي فريم التابلت.
                        Box(Modifier.weight(1f)) { habitsBlock() }
                        Box(Modifier.weight(1f)) { appointmentsBlock() }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        habitsBlock()
                        appointmentsBlock()
                    }
                }
            }
            item {
                if (twoColumn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // والاستريك يمين وملخص الشغل شمال، زي فريم التابلت.
                        Box(Modifier.weight(1f)) { streakBlock() }
                        Box(Modifier.weight(1f)) { workPayBlock() }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        streakBlock()
                        workPayBlock()
                    }
                }
            }
        item {
            com.mindy.app.ui.work.WorkShortcutTile(onOpen = { onOpenRoute(Routes.WORK) })
        }
        item { SectionTitle(tr("اختصارات سريعة"), modifier = Modifier.padding(top = 4.dp)) }
        items(2) { rowIndex ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val start = rowIndex * 5
                for (i in start until minOf(start + 5, shortcuts.size)) {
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
        item { Spacer(Modifier.height(16.dp)) }
    }    }

}

/**
 * بطاقة الترحيب حسب التصميم المعتمد: التحية سطر، والاسم سطر مستقل 34–38sp،
 * ثم اليوم والتاريخ، وساعة اختيارية بتتحدّث كل دقيقة وهي ظاهرة بس.
 * البطاقة حدودها ذهبية رفيعة وارتفاعها المرجعي 148dp وهي بتتمدد مع الاسم والتكبير.
 */
@Composable
private fun GreetingCard(
    settings: AppSettings,
    minHeight: androidx.compose.ui.unit.Dp = 148.dp
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(60_000L)
        }
    }
    // كلمتين بس: صبح لحد 11:59 ومساء من 12:00، والحد في Greeting عشان عليه اختبار.
    val greeting = if (com.mindy.app.util.Greeting.isMorning(now.toLocalTime())) {
        tr("صباح الخير")
    } else {
        tr("مساء الخير")
    }
    val millis = now.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    MindyCard(highlighted = true, containerColor = Palette.current.surfaceVariant) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Palette.current.textSecondary
                )
                if (settings.userName.isNotBlank()) {
                    Text(
                        text = settings.userName,
                        style = MaterialTheme.typography.headlineMedium,
                        fontSize = 34.sp,
                        color = Palette.current.accent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = Dates.formatDayName(millis) + " " + Dates.formatDate(millis),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.current.textSecondary
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GreetingMedallion(size = 92.dp)
                Spacer(Modifier.height(10.dp))
                TimeChip(com.mindy.app.util.DashboardClock.format(now.toLocalTime()))
            }
        }
    }
}


/**
 * ميدالية الترحيب زي فريم التصميم: حلقة ذهبية، حلقة داخلية متقطعة، قوسان بيقطعوا بعض
 * بميل، شرارتان صغيرتان فوق يمين وشمال، وحرف M في النص بذهبي، وهالة خفيفة ورا الكل.
 * مرسومة بالكود مش صورة، عشان تفضل حادة على أي خلفية وأي مقاس.
 */
@Composable
private fun GreetingMedallion(size: androidx.compose.ui.unit.Dp = 92.dp) {
    val gold = Palette.current.accent
    // حجم الحرف ثابت بالنسبة للدايرة، فمش بيكبر مع تكبير خط النظام ويفيض برّا الحلقة.
    val letterSize = with(androidx.compose.ui.platform.LocalDensity.current) { (size * 0.40f).toSp() }
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f
            val middle = this.center
            // هالة ناعمة ورا الميدالية
            drawCircle(
                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                    colors = listOf(gold.copy(alpha = 0.20f), androidx.compose.ui.graphics.Color.Transparent),
                    center = middle,
                    radius = radius
                ),
                radius = radius,
                center = middle
            )
            val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                floatArrayOf(3.dp.toPx(), 3.dp.toPx())
            )
            // الحلقة الذهبية الأساسية والحلقة الداخلية المتقطعة
            drawCircle(
                color = gold.copy(alpha = 0.85f),
                radius = radius * 0.60f,
                center = middle,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx())
            )
            drawCircle(
                color = gold.copy(alpha = 0.40f),
                radius = radius * 0.70f,
                center = middle,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = dash
                )
            )
            // قوسان (بيضاويان) بيميلوا ويقطعوا الحلقة
            rotate(degrees = 22f, pivot = middle) {
                drawOval(
                    color = gold.copy(alpha = 0.55f),
                    topLeft = androidx.compose.ui.geometry.Offset(middle.x - radius * 0.98f, middle.y - radius * 0.32f),
                    size = androidx.compose.ui.geometry.Size(radius * 1.96f, radius * 0.64f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
                )
            }
            rotate(degrees = -38f, pivot = middle) {
                drawOval(
                    color = gold.copy(alpha = 0.45f),
                    topLeft = androidx.compose.ui.geometry.Offset(middle.x - radius * 0.88f, middle.y - radius * 0.26f),
                    size = androidx.compose.ui.geometry.Size(radius * 1.76f, radius * 0.52f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
                )
            }
            // شرارتان صغيرتان: فوق يمين وشمال الحلقة
            fun sparkle(cx: Float, cy: Float, arm: Float) {
                drawLine(gold.copy(alpha = 0.75f), androidx.compose.ui.geometry.Offset(cx - arm, cy), androidx.compose.ui.geometry.Offset(cx + arm, cy), strokeWidth = 1.4.dp.toPx())
                drawLine(gold.copy(alpha = 0.75f), androidx.compose.ui.geometry.Offset(cx, cy - arm), androidx.compose.ui.geometry.Offset(cx, cy + arm), strokeWidth = 1.4.dp.toPx())
            }
            sparkle(middle.x - radius * 0.62f, middle.y - radius * 0.66f, radius * 0.10f)
            sparkle(middle.x + radius * 0.56f, middle.y - radius * 0.70f, radius * 0.08f)
        }
        Text(
            text = "M",
            fontSize = letterSize,
            fontWeight = FontWeight.Bold,
            color = gold
        )
    }
}

/** شريحة الساعة تحت الميدالية: أيقونة ساعة + الوقت كامل، مش مقصوص. */
@Composable
private fun TimeChip(text: String) {
    Row(
        modifier = Modifier
            .background(Palette.current.background, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_timer),
            contentDescription = null,
            tint = Palette.current.accent,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = Palette.current.accent,
            maxLines = 1
        )
    }
}

@Composable
private fun StatTile(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    hint: String,
    accent: Color,
    iconRes: Int? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    MindyCard(
        modifier = modifier.heightIn(min = 95.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
                Spacer(Modifier.height(6.dp))
                Text(value, style = MaterialTheme.typography.headlineMedium, color = accent)
                Spacer(Modifier.height(2.dp))
                Text(hint, style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(accent.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                when {
                    iconRes != null -> Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    icon != null -> Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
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
            .background(Palette.current.surfaceVariant, RoundedCornerShape(16.dp))
            .testTag(tag)
            .clickable { onClick() }
            .padding(vertical = 14.dp, horizontal = 4.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(Palette.current.background, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    iconRes != null -> Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = Palette.current.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    vector != null -> Icon(
                        vector,
                        contentDescription = null,
                        tint = Palette.current.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    else -> Icon(Icons.Filled.Menu, contentDescription = null, tint = Palette.current.accent, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
