package com.mindy.app.ui.habits

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.repo.HabitWithLogs
import com.mindy.app.ui.components.ConfirmDialog
import com.mindy.app.ui.components.EmptyState
import com.mindy.app.ui.components.InfoRow
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.components.ProgressLine
import com.mindy.app.ui.components.pickTime
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.util.Dates
import com.mindy.app.util.HabitSchedule
import java.time.LocalDate
import java.time.YearMonth
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr

@Composable
fun HabitsScreen() {
    val viewModel: HabitsViewModel = viewModel()
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<HabitEntity?>(null) }
    var details by remember { mutableStateOf<HabitWithLogs?>(null) }
    var deleting by remember { mutableStateOf<HabitEntity?>(null) }

    val doneToday = habits.count { it.isCompletedToday() }
    val scheduledToday = habits.count { it.isScheduledToday() }

    MindyScaffold(
        title = tr("العادات"),
        subtitle = "أنجزت $doneToday من $scheduledToday مجدولة اليوم",
        floatingActionButton = {
            FloatingActionButton(
                onClick = { creating = true },
                containerColor = Palette.current.accent,
                contentColor = Palette.current.background
            ) { Icon(Icons.Filled.Add, contentDescription = tr("عادة جديدة")) }
        }
    ) { padding ->
        if (habits.isEmpty()) {
            Column(Modifier.padding(padding)) {
                EmptyState(
                    title = tr("لا توجد عادات بعد"),
                    message = tr("أضف عادة يومية أو أيامًا محددة وابدأ ببناء سلسلة الالتزام.")
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(habits, key = { it.habit.id }) { item ->
                    HabitCard(
                        item = item,
                        onToggle = { viewModel.toggle(item.habit.id) },
                        onClick = { editing = item.habit },
                        onDetails = { details = item }
                    )
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }

    if (creating) {
        HabitDialog(
            initial = null,
            onDismiss = { creating = false },
            onSave = { habit -> viewModel.save(habit) { creating = false } }
        )
    }
    editing?.let { habit ->
        HabitDialog(
            initial = habit,
            onDismiss = { editing = null },
            onSave = { updated -> viewModel.save(updated) { editing = null } },
            onDelete = { deleting = habit; editing = null }
        )
    }
    details?.let { item ->
        HabitDetailDialog(
            item = item,
            onDismiss = { details = null },
            onToggleDate = { epochDay -> viewModel.toggleOn(item.habit.id, epochDay) }
        )
    }
    deleting?.let { habit ->
        ConfirmDialog(
            title = tr("حذف العادة"),
            message = tr("سيتم حذف هذه العادة وكل سجلاتها."),
            onConfirm = { viewModel.delete(habit); deleting = null },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun HabitCard(
    item: HabitWithLogs,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onDetails: () -> Unit
) {
    val habit = item.habit
    val done = item.isCompletedToday()
    val scheduledToday = item.isScheduledToday()
    val streak = item.currentStreak()
    val expectedWeek = item.expectedInLast(7)
    val doneThisWeek = item.doneInLast(7)

    MindyCard(onClick = onClick, highlighted = done) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        when {
                            done -> Palette.current.accent
                            scheduledToday -> Palette.current.surfaceVariant
                            else -> Palette.current.surfaceVariant.copy(alpha = 0.5f)
                        },
                        CircleShape
                    )
                    .clickable { onToggle() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = if (done) tr("تم") else tr("تسجيل"),
                    tint = if (done) Palette.current.background else Palette.current.textTertiary
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(habit.name, style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
                Text(
                    buildString {
                        append(HabitSchedule.label(habit))
                        if (streak > 0) append(" • سلسلة $streak يوم")
                        append(" • ${item.completionRate(30)}% في ٣٠ يوم")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textSecondary
                )
                if (!scheduledToday) {
                    Text(
                        tr("غير مجدولة اليوم"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$streak", style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                Text(tr("سلسلة"), style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
            }
        }
        Spacer(Modifier.height(10.dp))
        ProgressLine(
            fraction = if (expectedWeek <= 0) 0f else (doneThisWeek.toFloat() / expectedWeek.toFloat()).coerceIn(0f, 1f),
            color = if (doneThisWeek >= expectedWeek) Palette.current.accent else Palette.current.accent.copy(alpha = 0.6f),
            height = 6
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "هذا الأسبوع: $doneThisWeek من $expectedWeek",
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textTertiary
            )
            TextButton(onClick = onDetails) {
                Text(tr("التقويم والإحصائيات"), color = Palette.current.accent, style = MaterialTheme.typography.labelSmall)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val today = Dates.epochDay()
            for (i in 13 downTo 0) {
                val day = today - i
                val completed = item.isCompletedOn(day)
                val scheduled = HabitSchedule.isScheduledOn(habit, Dates.dateOfEpochDay(day))
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(
                            when {
                                completed -> Palette.current.accent
                                scheduled -> Palette.current.surfaceVariant
                                else -> Palette.current.surfaceVariant.copy(alpha = 0.35f)
                            },
                            RoundedCornerShape(4.dp)
                        )
                )
            }
        }
    }
}

@Composable
private fun HabitDetailDialog(
    item: HabitWithLogs,
    onDismiss: () -> Unit,
    onToggleDate: (Long) -> Unit
) {
    val habit = item.habit
    var month by remember { mutableStateOf(YearMonth.now()) }
    val today = LocalDate.now()

    val monthStartEpoch = month.atDay(1).toEpochDay()
    val monthEndEpoch = month.atEndOfMonth().toEpochDay()
    val monthDone = item.logs.count { it.epochDay in monthStartEpoch..monthEndEpoch }
    val monthExpected = HabitSchedule.expectedInRange(
        habit,
        monthStartEpoch,
        if (month == YearMonth.now()) today.toEpochDay() else monthEndEpoch
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = Palette.current.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Column(
                modifier = Modifier
                    .heightIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Text(habit.name, style = MaterialTheme.typography.titleLarge, color = Palette.current.accent)
                Text(
                    HabitSchedule.label(habit),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textSecondary
                )
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { month = month.minusMonths(1) }) {
                        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = tr("السابق"), tint = Palette.current.accent)
                    }
                    Text(
                        Dates.formatMonthYear(month.atDay(1)),
                        style = MaterialTheme.typography.titleSmall,
                        color = Palette.current.textPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { month = month.plusMonths(1) }) {
                        Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = tr("التالي"), tint = Palette.current.accent)
                    }
                }

                HabitMonthGrid(
                    month = month,
                    item = item,
                    onToggleDate = onToggleDate
                )

                Spacer(Modifier.height(14.dp))
                Text(tr("الإحصائيات"), style = MaterialTheme.typography.titleSmall, color = Palette.current.accent)
                Spacer(Modifier.height(6.dp))
                InfoRow(tr("هذا الشهر"), "$monthDone من $monthExpected")
                InfoRow(
                    tr("نسبة هذا الشهر"),
                    if (monthExpected <= 0) "—" else "${((monthDone * 100) / monthExpected).coerceIn(0, 100)}%"
                )
                InfoRow(tr("هذا الأسبوع"), "${item.doneInLast(7)} من ${item.expectedInLast(7)}")
                InfoRow(tr("نسبة ٣٠ يومًا"), "${item.completionRate(30)}%")
                InfoRow(tr("أفضل سلسلة"), "${item.bestStreak()} يوم")
                InfoRow(tr("إجمالي الأيام المسجلة"), "${item.logs.size}")

                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(tr("إغلاق"), color = Palette.current.accent) }
                }
            }
        }
    }
}

@Composable
private fun HabitMonthGrid(
    month: YearMonth,
    item: HabitWithLogs,
    onToggleDate: (Long) -> Unit
) {
    val habit = item.habit
    val firstDay = month.atDay(1)
    val leadingBlanks = ((firstDay.dayOfWeek.value + 1) % 7)
    val daysInMonth = month.lengthOfMonth()
    val cells = ArrayList<LocalDate?>()
    repeat(leadingBlanks) { cells.add(null) }
    for (day in 1..daysInMonth) cells.add(month.atDay(day))
    while (cells.size % 7 != 0) cells.add(null)

    val weekNames = listOf(tr("السبت"), tr("الأحد"), tr("الاثنين"), tr("الثلاثاء"), tr("الأربعاء"), tr("الخميس"), tr("الجمعة"))
    val today = LocalDate.now()

    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            weekNames.forEach { name ->
                Text(
                    com.mindy.app.ui.i18n.shortWeekdayName(name),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        var index = 0
        while (index < cells.size) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val date = cells.getOrNull(index + i)
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (date != null) {
                            val completed = item.isCompletedOn(date.toEpochDay())
                            val scheduled = HabitSchedule.isScheduledOn(habit, date)
                            val isFuture = date.isAfter(today)
                            Box(
                                modifier = Modifier
                                    .padding(2.dp)
                                    .size(34.dp)
                                    .background(
                                        when {
                                            completed -> Palette.current.accent
                                            scheduled -> Palette.current.surfaceVariant
                                            else -> Palette.current.surfaceVariant.copy(alpha = 0.3f)
                                        },
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable(enabled = !isFuture) {
                                        onToggleDate(date.toEpochDay())
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        completed -> Palette.current.background
                                        isFuture -> Palette.current.textTertiary
                                        else -> Palette.current.textPrimary
                                    },
                                    fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
                index += 7
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LegendDot(Palette.current.accent, tr("مكتمل"))
            LegendDot(Palette.current.surfaceVariant, tr("مجدول"))
            LegendDot(Palette.current.surfaceVariant.copy(alpha = 0.3f), tr("غير مجدول"))
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
    }
}

@Composable
fun HabitDialog(
    initial: HabitEntity?,
    onDismiss: () -> Unit,
    onSave: (HabitEntity) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var frequency by remember { mutableStateOf(initial?.frequency ?: "DAILY") }
    var target by remember { mutableStateOf(initial?.targetPerWeek ?: 7) }
    var selectedDays by remember {
        mutableStateOf(HabitSchedule.parseDays(initial?.daysOfWeek ?: ""))
    }
    var remindEnabled by remember { mutableStateOf(initial?.reminderHour != null) }
    var hour by remember { mutableStateOf(initial?.reminderHour ?: 8) }
    var minute by remember { mutableStateOf(initial?.reminderMinute ?: 0) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = Palette.current.surface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Column(
                modifier = Modifier
                    .heightIn(max = 660.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (initial == null) tr("عادة جديدة") else tr("تعديل العادة"),
                        style = MaterialTheme.typography.titleLarge,
                        color = Palette.current.accent,
                        modifier = Modifier.weight(1f)
                    )
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = Palette.current.textTertiary)
                        }
                    }
                }
                MindyTextField(name, { name = it }, tr("اسم العادة"))
                Spacer(Modifier.height(10.dp))
                MindyTextField(description, { description = it }, tr("وصف مختصر (اختياري)"))
                Spacer(Modifier.height(12.dp))
                Text(tr("التكرار"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MindyChip(tr("أيام محددة"), frequency == "DAILY") { frequency = "DAILY" }
                    MindyChip(tr("هدف أسبوعي"), frequency == "WEEKLY") { frequency = "WEEKLY" }
                }
                if (frequency == "DAILY") {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        tr("اختر الأيام (اتركها فارغة = كل يوم)"),
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.current.textSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items((1..7).toList()) { day ->
                            MindyChip(
                                HabitSchedule.dayNames[day] ?: day.toString(),
                                selectedDays.contains(day)
                            ) {
                                selectedDays = if (selectedDays.contains(day)) selectedDays - day
                                else selectedDays + day
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (selectedDays.isEmpty()) tr("كل يوم")
                        else selectedDays.sorted().mapNotNull { HabitSchedule.dayNames[it] }.joinToString(tr("، ")),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.accent
                    )
                } else {
                    Spacer(Modifier.height(10.dp))
                    Text(tr("عدد المرات في الأسبوع"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items((1..7).toList()) { value ->
                            MindyChip(value.toString(), target == value) { target = value }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("تذكير"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                    Spacer(Modifier.width(10.dp))
                    MindyChip(if (remindEnabled) tr("مُفعّل") else tr("متوقف"), remindEnabled) {
                        remindEnabled = !remindEnabled
                    }
                }
                if (remindEnabled) {
                    TextButton(onClick = {
                        pickTime(context, hour, minute) { h, m -> hour = h; minute = m }
                    }) {
                        Text(
                            tr("الوقت: ") + String.format(java.util.Locale.US, "%02d:%02d", hour, minute),
                            color = Palette.current.accent
                        )
                    }
                    Text(
                        tr("التذكير يُطلق في الأيام المجدولة فقط."),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                }
                if (error != null) {
                    Text(error!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(tr("إلغاء"), color = Palette.current.textSecondary) }
                    TextButton(onClick = {
                        if (name.isBlank()) error = tr("اكتب اسم العادة.")
                        else onSave(
                            HabitEntity(
                                id = initial?.id ?: 0L,
                                name = name.trim(),
                                description = description.trim(),
                                frequency = frequency,
                                targetPerWeek = if (frequency == "DAILY") 7 else target,
                                daysOfWeek = if (frequency == "DAILY") HabitSchedule.encodeDays(selectedDays) else "",
                                reminderHour = if (remindEnabled) hour else null,
                                reminderMinute = if (remindEnabled) minute else null,
                                colorIndex = initial?.colorIndex ?: 0,
                                isArchived = initial?.isArchived ?: false,
                                createdAt = initial?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    }) { Text(tr("حفظ"), color = Palette.current.accent, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
