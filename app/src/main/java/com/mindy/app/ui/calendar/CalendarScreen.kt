package com.mindy.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.db.EventEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.ui.components.ConfirmDialog
import com.mindy.app.ui.components.EmptyState
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.components.pickDateTime
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.EventColors
import com.mindy.app.util.Dates
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf

private val weekDayNames = listOf(tr("السبت"), tr("الأحد"), tr("الاثنين"), tr("الثلاثاء"), tr("الأربعاء"), tr("الخميس"), tr("الجمعة"))

@Composable
fun CalendarScreen() {
    val viewModel: CalendarViewModel = viewModel()
    val selected by viewModel.selectedDate.collectAsStateWithLifecycle()
    val view by viewModel.view.collectAsStateWithLifecycle()
    val visibleMonth by viewModel.visibleMonth.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val workSchedule by viewModel.workSchedule.collectAsStateWithLifecycle()

    var editing by remember { mutableStateOf<EventEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<EventEntity?>(null) }
    var detail by remember { mutableStateOf<EventEntity?>(null) }

    val dayEvents = remember(events, selected) {
        val start = Dates.startOfDay(selected)
        val end = Dates.endOfDay(selected)
        events.filter { it.startAt in start..end }.sortedBy { it.startAt }
    }
    val dayTasks = remember(tasks, selected) {
        val start = Dates.startOfDay(selected)
        val end = Dates.endOfDay(selected)
        tasks.filter { it.dueAt != null && it.dueAt in start..end }.sortedBy { it.dueAt }
    }

    MindyScaffold(
        title = tr("التقويم"),
        subtitle = Dates.formatMonthYear(visibleMonth),
        actions = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .background(Palette.current.accent.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                        .clickable { viewModel.today() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(tr("اليوم"), style = MaterialTheme.typography.labelLarge, color = Palette.current.accent)
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
                        .clickable { creating = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Add, contentDescription = tr("إضافة موعد"), tint = Palette.current.accent, modifier = Modifier.size(20.dp))
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { creating = true },
                containerColor = Palette.current.accent,
                contentColor = Palette.current.background
            ) { Icon(Icons.Filled.Add, contentDescription = tr("إضافة موعد")) }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MindyChip(tr("شهري"), view == CalendarView.MONTH) { viewModel.setView(CalendarView.MONTH) }
                MindyChip(tr("أسبوعي"), view == CalendarView.WEEK) { viewModel.setView(CalendarView.WEEK) }
                MindyChip(tr("يومي"), view == CalendarView.DAY) { viewModel.setView(CalendarView.DAY) }
            }
            Spacer(Modifier.height(10.dp))
            com.mindy.app.ui.components.MindyCard(contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(Palette.current.surfaceVariant, RoundedCornerShape(12.dp))
                            .clickable {
                                when (view) {
                                    CalendarView.MONTH -> viewModel.previousMonth()
                                    CalendarView.WEEK -> viewModel.previousWeek()
                                    CalendarView.DAY -> viewModel.previousDay()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = tr("السابق"), tint = Palette.current.accent, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = Dates.formatMonthYear(visibleMonth),
                        style = MaterialTheme.typography.titleMedium,
                        color = Palette.current.textPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(Palette.current.surfaceVariant, RoundedCornerShape(12.dp))
                            .clickable {
                                when (view) {
                                    CalendarView.MONTH -> viewModel.nextMonth()
                                    CalendarView.WEEK -> viewModel.nextWeek()
                                    CalendarView.DAY -> viewModel.nextDay()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = tr("التالي"), tint = Palette.current.accent, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                when (view) {
                    CalendarView.MONTH -> MonthGrid(
                        month = visibleMonth,
                        selected = selected,
                        events = events,
                        workEnabled = workSchedule.enabled,
                        workDays = workSchedule.days,
                        onSelect = { viewModel.select(it) }
                    )
                    CalendarView.WEEK -> WeekList(
                        selected = selected,
                        events = events,
                        onSelect = { viewModel.select(it) }
                    )
                    CalendarView.DAY -> Unit
                }
            }
            Spacer(Modifier.height(14.dp))
            if (workSchedule.isWorkDay(selected.dayOfWeek.value)) {
                Text(
                    text = "دوام الشغل ${workSchedule.hoursLabel()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.current.accent
                )
                Spacer(Modifier.height(6.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "أحداث " + Dates.formatDayName(Dates.startOfDay(selected)) + " " + selected.dayOfMonth,
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.current.textPrimary
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = trf("%s أحداث", (dayEvents.size + dayTasks.size).toString()),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textSecondary
                )
            }
            Spacer(Modifier.height(8.dp))
            if (dayEvents.isEmpty() && dayTasks.isEmpty()) {
                EmptyState(title = tr("لا يوجد شيء في هذا اليوم"), message = tr("أضف موعداً أو مهمة لهذا اليوم."))
            } else {
                dayEvents.forEach { event ->
                    EventRow(
                        event = event,
                        onClick = { detail = event },
                        onDelete = { deleting = event }
                    )
                    Spacer(Modifier.height(8.dp))
                }
                dayTasks.forEach { task ->
                    TaskInlineRow(task)
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(80.dp))
        }
    }

    detail?.let { event ->
        com.mindy.app.ui.calendar.EventDetailSheet(
            event = event,
            onEdit = { detail = null; editing = event },
            onDelete = { detail = null; deleting = event },
            onDismiss = { detail = null }
        )
    }
    if (creating) {
        EventEditorDialog(
            initial = null,
            defaultDate = selected,
            tasks = tasks,
            onDismiss = { creating = false },
            onSave = { event -> viewModel.save(event) { creating = false } }
        )
    }
    editing?.let { event ->
        EventEditorDialog(
            initial = event,
            defaultDate = selected,
            tasks = tasks,
            onDismiss = { editing = null },
            onSave = { updated -> viewModel.save(updated) { editing = null } }
        )
    }
    deleting?.let { event ->
        ConfirmDialog(
            title = tr("حذف الموعد"),
            message = "سيتم حذف \"${event.title}\".",
            onConfirm = { viewModel.delete(event); deleting = null },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun MonthGrid(
    month: LocalDate,
    selected: LocalDate,
    events: List<EventEntity>,
    workEnabled: Boolean,
    workDays: Set<Int>,
    onSelect: (LocalDate) -> Unit
) {
    val ym = YearMonth.from(month)
    val firstDay = ym.atDay(1)
    val daysInMonth = ym.lengthOfMonth()
    val leadingBlanks = ((firstDay.dayOfWeek.value + 1) % 7)
    val cells = ArrayList<LocalDate?>()
    repeat(leadingBlanks) { cells.add(null) }
    for (day in 1..daysInMonth) cells.add(ym.atDay(day))
    while (cells.size % 7 != 0) cells.add(null)

    val eventDays = remember(events) {
        events.map { Dates.toLocalDate(it.startAt) }.toSet()
    }

    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            weekDayNames.forEach { name ->
                Text(
                    text = com.mindy.app.ui.i18n.shortWeekdayName(name),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        var index = 0
        while (index < cells.size) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val date = cells.getOrNull(index + i)
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (date != null) {
                            val isSelected = date == selected
                            val isToday = date == LocalDate.now()
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .padding(2.dp)
                                    .background(
                                        if (isSelected) Palette.current.accent else Color.Transparent,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onSelect(date) }
                                    .padding(vertical = 6.dp, horizontal = 4.dp)
                            ) {
                                Text(
                                    text = date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = when {
                                        isSelected -> Palette.current.background
                                        isToday -> Palette.current.accent
                                        else -> Palette.current.textPrimary
                                    },
                                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                                if (workEnabled && workDays.contains(date.dayOfWeek.value)) {
                                    Box(
                                        modifier = Modifier
                                            .width(14.dp)
                                            .height(2.dp)
                                            .background(
                                                if (isSelected) Palette.current.background
                                                else Palette.current.accentSoft,
                                                RoundedCornerShape(1.dp)
                                            )
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .background(
                                            if (eventDays.contains(date)) {
                                                if (isSelected) Palette.current.background else Palette.current.accent
                                            } else Color.Transparent,
                                            CircleShape
                                        )
                                )
                            }
                        }
                    }
                }
                index += 7
            }
        }
    }
}

@Composable
private fun WeekList(
    selected: LocalDate,
    events: List<EventEntity>,
    onSelect: (LocalDate) -> Unit
) {
    val weekStart = Dates.startOfWeek(selected)
    Column {
        for (i in 0 until 7) {
            val date = weekStart.plusDays(i.toLong())
            val dayEvents = events.filter { Dates.toLocalDate(it.startAt) == date }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (date == selected) Palette.current.surfaceVariant else Color.Transparent,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelect(date) }
                    .padding(vertical = 8.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.width(64.dp)) {
                    Text(
                        weekDayNames[i],
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                    Text(
                        date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (date == LocalDate.now()) Palette.current.accent else Palette.current.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    if (dayEvents.isEmpty()) {
                        Text("—", style = MaterialTheme.typography.bodySmall, color = Palette.current.textTertiary)
                    } else {
                        dayEvents.take(3).forEach { event ->
                            Text(
                                "${Dates.formatTime(event.startAt)}  ${event.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.current.textPrimary,
                                maxLines = 1
                            )
                        }
                        if (dayEvents.size > 3) {
                            Text(trf("+%s أخرى", (dayEvents.size - 3).toString()), style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventRow(event: EventEntity, onClick: () -> Unit, onDelete: () -> Unit) {
    val color = EventColors[event.colorIndex.coerceIn(0, EventColors.lastIndex)]
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.current.surface)
            .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(start = 12.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = Dates.formatTime(event.startAt),
            style = MaterialTheme.typography.labelMedium,
            color = Palette.current.textSecondary,
            modifier = Modifier.width(54.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(event.title, style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary, maxLines = 1)
            val subtitle = buildString {
                if (event.location.isNotBlank()) append(event.location)
                if (event.remindMinutes != null) {
                    if (isNotEmpty()) append(" · ")
                    append(tr("تذكير"))
                }
            }
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary, maxLines = 1)
            }
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = Palette.current.textTertiary, modifier = Modifier.size(16.dp))
        }
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(34.dp)
                .background(color, RoundedCornerShape(2.dp))
        )
    }
}

@Composable
private fun TaskInlineRow(task: TaskEntity) {
    MindyCard(contentPadding = PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(3.dp, 28.dp)
                    .background(if (task.isCompleted) Palette.current.textTertiary else Palette.current.accent, RoundedCornerShape(3.dp))
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(task.title, style = MaterialTheme.typography.bodyMedium, color = Palette.current.textPrimary)
                Text(tr("مهمة مستحقة"), style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
            }
            if (task.dueAt != null) {
                Text(Dates.formatTime(task.dueAt), style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary)
            }
        }
    }
}

@Composable
fun EventEditorDialog(
    initial: EventEntity?,
    defaultDate: LocalDate,
    tasks: List<TaskEntity>,
    onDismiss: () -> Unit,
    onSave: (EventEntity) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var startAt by remember {
        mutableStateOf(initial?.startAt ?: Dates.toMillis(defaultDate, LocalTime.of(9, 0)))
    }
    var endAt by remember {
        mutableStateOf(initial?.endAt ?: Dates.toMillis(defaultDate, LocalTime.of(10, 0)))
    }
    var remind by remember { mutableStateOf(initial?.remindMinutes) }
    var colorIndex by remember { mutableStateOf(initial?.colorIndex ?: 0) }
    var linkedTaskId by remember { mutableStateOf(initial?.taskId) }
    var error by remember { mutableStateOf<String?>(null) }

    val reminderOptions = listOf<Pair<String, Int?>>(
        tr("بدون") to null,
        tr("عند الموعد") to 0,
        tr("قبل ٥ د") to 5,
        tr("قبل ١٥ د") to 15,
        tr("قبل ٣٠ د") to 30,
        tr("قبل ساعة") to 60
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            color = Palette.current.surface,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (initial == null) tr("موعد جديد") else tr("تعديل الموعد"),
                        style = MaterialTheme.typography.titleLarge,
                        color = Palette.current.accent,
                        modifier = Modifier.weight(1f)
                    )
                }
                MindyTextField(title, { title = it }, tr("عنوان الموعد"))
                Spacer(Modifier.height(10.dp))
                MindyTextField(description, { description = it }, tr("الوصف"), singleLine = false, minLines = 2)
                Spacer(Modifier.height(10.dp))
                MindyTextField(location, { location = it }, tr("المكان (اختياري)"))
                Spacer(Modifier.height(12.dp))
                Text(tr("البداية"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                TextButton(onClick = { pickDateTime(context, startAt) { startAt = it } }) {
                    Text("${Dates.formatDate(startAt)} • ${Dates.formatTime(startAt)}", color = Palette.current.accent)
                }
                Text(tr("النهاية"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                TextButton(onClick = { pickDateTime(context, endAt) { endAt = it } }) {
                    Text("${Dates.formatDate(endAt)} • ${Dates.formatTime(endAt)}", color = Palette.current.accent)
                }
                Spacer(Modifier.height(6.dp))
                Text(tr("التذكير"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(reminderOptions) { option ->
                        MindyChip(option.first, remind == option.second) { remind = option.second }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(tr("اللون"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EventColors.forEachIndexed { index, color ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(color, CircleShape)
                                .clickable { colorIndex = index }
                        )
                    }
                }
                if (tasks.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(tr("ربط بمهمة"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { MindyChip(tr("بدون"), linkedTaskId == null) { linkedTaskId = null } }
                        items(tasks) { task ->
                            MindyChip(task.title.take(18), linkedTaskId == task.id) { linkedTaskId = task.id }
                        }
                    }
                }
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(tr("إلغاء"), color = Palette.current.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        when {
                            title.isBlank() -> error = tr("اكتب عنوان الموعد.")
                            endAt <= startAt -> error = tr("وقت النهاية لازم يكون بعد البداية. لو الموعد بيكمل بعد نص الليل، اختار تاريخ النهاية اليوم اللي بعده.")
                            else -> onSave(
                                EventEntity(
                                    id = initial?.id ?: 0L,
                                    title = title.trim(),
                                    description = description.trim(),
                                    startAt = startAt,
                                    endAt = endAt,
                                    location = location.trim(),
                                    remindMinutes = remind,
                                    taskId = linkedTaskId,
                                    colorIndex = colorIndex,
                                    createdAt = initial?.createdAt ?: System.currentTimeMillis()
                                )
                            )
                        }
                    }) { Text(tr("حفظ"), color = Palette.current.accent, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
