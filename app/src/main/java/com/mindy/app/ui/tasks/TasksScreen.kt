package com.mindy.app.ui.tasks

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.db.EventEntity
import com.mindy.app.data.db.ProjectEntity
import com.mindy.app.data.db.TaskChecklistEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.ui.components.ConfirmDialog
import com.mindy.app.ui.components.EmptyState
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.components.pickDateTime
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.SuccessGreen
import com.mindy.app.ui.theme.WarnAmber
import com.mindy.app.util.Dates
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.util.TaskRepeat
import com.mindy.app.util.toast

@Composable
fun TasksScreen() {
    val viewModel: TasksViewModel = viewModel()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val projectFilter by viewModel.projectFilter.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val checklistProgress by viewModel.checklistProgress.collectAsStateWithLifecycle()
    val subtaskProgress by viewModel.subtaskProgress.collectAsStateWithLifecycle()
    val seriesMessage by viewModel.seriesMessage.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(seriesMessage) {
        seriesMessage?.let {
            context.toast(it)
            viewModel.clearSeriesMessage()
        }
    }

    var editing by remember { mutableStateOf<TaskEntity?>(null) }
    var editingItems by remember { mutableStateOf<List<TaskChecklistEntity>>(emptyList()) }
    var editingSubtasks by remember { mutableStateOf<List<TaskEntity>>(emptyList()) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<TaskEntity?>(null) }

    MindyScaffold(
        title = tr("المهام"),
        subtitle = Dates.formatDayName(System.currentTimeMillis()) + " " +
            Dates.formatDate(System.currentTimeMillis()),
        actions = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
                    .clickable { creating = true }
                    .testTag("tasks_add"),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Add, contentDescription = tr("إضافة مهمة"), tint = Palette.current.accent, modifier = Modifier.size(20.dp))
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { creating = true },
                containerColor = Palette.current.accent,
                contentColor = Palette.current.background
            ) { Icon(Icons.Filled.Add, contentDescription = tr("إضافة مهمة")) }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val total = tasks.size
            val done = tasks.count { it.isCompleted }
            val remaining = total - done
            val overdueCount = tasks.count { !it.isCompleted && it.dueAt != null && it.dueAt < System.currentTimeMillis() }
            val todayCount = tasks.count { !it.isCompleted && it.dueAt != null && Dates.isToday(it.dueAt) }
            com.mindy.app.ui.components.MindyCard(
                modifier = Modifier.padding(horizontal = 16.dp),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            trf("%s من %s مهام مكتملة", done.toString(), total.toString()),
                            style = MaterialTheme.typography.titleMedium,
                            color = Palette.current.textPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                trf("اليوم %s", todayCount.toString()),
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.current.textSecondary
                            )
                            Text(
                                trf("متبقية %s", remaining.toString()),
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.current.accent
                            )
                            if (overdueCount > 0) {
                                Text(
                                    trf("متأخرة %s", overdueCount.toString()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DangerRed
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    com.mindy.app.ui.dashboard.ProgressRing(
                        fraction = if (total == 0) 0f else done.toFloat() / total.toFloat(),
                        size = 56.dp
                    )
                }
                Spacer(Modifier.height(10.dp))
                com.mindy.app.ui.components.ProgressLine(
                    fraction = if (total == 0) 0f else done.toFloat() / total.toFloat(),
                    color = Palette.current.accent,
                    height = 6
                )
            }
            MindyTextField(
                value = query,
                onValueChange = viewModel::setQuery,
                label = tr("ابحث في المهام"),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
            LazyRow(
                modifier = Modifier.padding(bottom = 10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(TaskFilter.values().toList()) { item ->
                    val (label, count) = when (item) {
                        TaskFilter.ALL -> tr("الكل") to total
                        TaskFilter.TODAY -> tr("اليوم") to todayCount
                        TaskFilter.OVERDUE -> tr("متأخرة") to overdueCount
                        TaskFilter.COMPLETED -> tr("مكتملة") to done
                    }
                    MindyChip(
                        text = "$label $count",
                        selected = filter == item,
                        onClick = { viewModel.setFilter(item) }
                    )
                }
                item {
                    Box(Modifier.width(1.dp))
                }
            }
            if (projects.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.padding(bottom = 4.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        MindyChip(tr("كل المشاريع"), projectFilter == null) { viewModel.setProjectFilter(null) }
                    }
                    items(projects, key = { it.id }) { project ->
                        MindyChip(project.name, projectFilter == project.id) { viewModel.setProjectFilter(project.id) }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(tr("ترتيب:"), style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
                Spacer(Modifier.width(8.dp))
                MindyChip(tr("التاريخ"), sort == TaskSort.DUE) { viewModel.setSort(TaskSort.DUE) }
                Spacer(Modifier.width(6.dp))
                MindyChip(tr("الأولوية"), sort == TaskSort.PRIORITY) { viewModel.setSort(TaskSort.PRIORITY) }
                Spacer(Modifier.width(6.dp))
                MindyChip(tr("الأحدث"), sort == TaskSort.CREATED) { viewModel.setSort(TaskSort.CREATED) }
            }
            if (tasks.isEmpty()) {
                EmptyState(
                    title = tr("مفيش مهام هنا"),
                    message = tr("أضف مهمة وابدأ تنظيم يومك، وهنظهرها هنا أول ما تحتاجها."),
                    actionLabel = tr("أضف مهمة"),
                    onAction = { creating = true }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(tasks, key = { it.id }) { task ->
                        TaskRow(
                            task = task,
                            projectName = projects.firstOrNull { it.id == task.projectId }?.name,
                            checklist = checklistProgress[task.id],
                            subtasks = subtaskProgress[task.id],
                            onToggle = { viewModel.toggleCompleted(task, it) },
                            onEdit = { editing = task },
                            onDelete = { deleting = task }
                        )
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (creating) {
        TaskEditorDialog(
            initial = null,
            categories = categories,
            projects = projects,
            events = events,
            checklistItems = emptyList(),
            subtasks = emptyList(),
            onDismiss = { creating = false },
            onSave = { draft, items, subs ->
                viewModel.save(draft, items, subs)
                creating = false
            }
        )
    }
    editing?.let { task ->
        LaunchedEffect(task.id) {
            viewModel.loadChecklist(task.id) { editingItems = it }
            viewModel.loadSubtasks(task.id) { editingSubtasks = it }
        }
        TaskEditorDialog(
            initial = task,
            categories = categories,
            projects = projects,
            events = events,
            checklistItems = editingItems,
            subtasks = editingSubtasks,
            onStopSeries = {
                viewModel.stopSeries(task)
                editing = null
                editingItems = emptyList()
                editingSubtasks = emptyList()
            },
            onDismiss = { editing = null; editingItems = emptyList(); editingSubtasks = emptyList() },
            onSave = { draft, items, subs ->
                viewModel.save(draft, items, subs)
                editing = null
                editingItems = emptyList()
                editingSubtasks = emptyList()
            }
        )
    }
    deleting?.let { task ->
        ConfirmDialog(
            title = tr("حذف المهمة"),
            message = tr("سيتم حذف هذا العنصر نهائياً."),
            onConfirm = {
                viewModel.delete(task)
                deleting = null
            },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun TaskRow(
    task: TaskEntity,
    projectName: String?,
    checklist: Pair<Int, Int>?,
    subtasks: Pair<Int, Int>?,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val overdue = !task.isCompleted && task.dueAt != null && task.dueAt < System.currentTimeMillis()
    val edgeColor = when {
        task.isCompleted -> SuccessGreen
        overdue -> DangerRed
        task.priority == 2 -> DangerRed
        task.priority == 1 -> Palette.current.accent
        else -> Palette.current.textTertiary
    }
    var menu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.current.surface)
            .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(18.dp))
            .clickable { onEdit() }
            .padding(start = 12.dp, end = 10.dp, top = 12.dp, bottom = 12.dp)
            .testTag("task_row"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (task.isCompleted) Palette.current.textTertiary else Palette.current.textPrimary,
                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 2
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (task.dueAt != null) {
                    Text(
                        text = Dates.relativeDayLabel(task.dueAt) + " · " + Dates.formatTime(task.dueAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (overdue) DangerRed else Palette.current.textSecondary
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Box(
                    modifier = Modifier
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (projectName != null) trf("مشروع: %s", projectName) else task.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (projectName != null) Palette.current.accent else Palette.current.textSecondary
                    )
                }
                if (TaskRepeat.isRepeat(task.repeatRule)) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        repeatLabel(task.repeatRule, task.repeatEvery),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                }
                val progress = subtasks ?: checklist
                if (progress != null && progress.second > 0) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${progress.first}/${progress.second}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Box {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(
                        if (task.isCompleted) SuccessGreen.copy(alpha = 0.16f) else Color.Transparent,
                        CircleShape
                    )
                    .border(
                        1.5.dp,
                        if (task.isCompleted) SuccessGreen else Palette.current.outline,
                        CircleShape
                    )
                    .clickable { onToggle(!task.isCompleted) }
                    .testTag("task_toggle"),
                contentAlignment = Alignment.Center
            ) {
                if (task.isCompleted) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = tr("مكتملة"),
                        tint = SuccessGreen,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(tr("تعديل")) },
                    onClick = { menu = false; onEdit() }
                )
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(tr("حذف"), color = DangerRed) },
                    onClick = { menu = false; onDelete() }
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(38.dp)
                .background(edgeColor, RoundedCornerShape(2.dp))
        )
    }
}

@Composable
fun TaskEditorDialog(
    initial: TaskEntity?,
    categories: List<String>,
    projects: List<ProjectEntity> = emptyList(),
    events: List<EventEntity> = emptyList(),
    checklistItems: List<TaskChecklistEntity> = emptyList(),
    subtasks: List<TaskEntity> = emptyList(),
    onStopSeries: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (TaskDraft, List<TaskChecklistEntity>, List<TaskEntity>) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var dueAt by remember { mutableStateOf(initial?.dueAt) }
    var priority by remember { mutableStateOf(initial?.priority ?: 1) }
    var category by remember { mutableStateOf(initial?.category ?: tr("عام")) }
    var remind by remember { mutableStateOf(initial?.remindMinutes) }
    var projectId by remember { mutableStateOf(initial?.projectId) }
    var repeatRule by remember { mutableStateOf(initial?.repeatRule ?: TaskRepeat.NONE) }
    var repeatEvery by remember { mutableStateOf((initial?.repeatEvery ?: 1).toString()) }
    var eventId by remember { mutableStateOf(initial?.eventId) }
    var checkItems by remember(initial?.id, checklistItems) { mutableStateOf(checklistItems) }
    var subItems by remember(initial?.id, subtasks) { mutableStateOf(subtasks) }
    var newSubtask by remember { mutableStateOf("") }
    var newItem by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val reminderOptions = listOf<Pair<String, Int?>>(
        tr("بدون") to null,
        tr("عند الموعد") to 0,
        tr("قبل ٥ د") to 5,
        tr("قبل ١٠ د") to 10,
        tr("قبل ٣٠ د") to 30,
        tr("قبل ساعة") to 60
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initial == null) tr("مهمة جديدة") else tr("تعديل المهمة"),
                        style = MaterialTheme.typography.titleLarge,
                        color = Palette.current.accent,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = tr("إغلاق"), tint = Palette.current.textTertiary)
                    }
                }
                MindyTextField(title, { title = it }, tr("عنوان المهمة"))
                Spacer(Modifier.height(10.dp))
                MindyTextField(
                    description,
                    { description = it },
                    tr("الوصف (اختياري)"),
                    singleLine = false,
                    minLines = 3
                )
                Spacer(Modifier.height(14.dp))
                Text(tr("تاريخ ووقت الاستحقاق"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        pickDateTime(context, dueAt) { dueAt = it }
                    }) {
                        Text(
                            text = dueAt?.let { "${Dates.formatDate(it)} • ${Dates.formatTime(it)}" } ?: tr("تحديد التاريخ والوقت"),
                            color = Palette.current.accent
                        )
                    }
                    if (dueAt != null) {
                        IconButton(onClick = { dueAt = null }) {
                            Icon(Icons.Filled.Close, contentDescription = tr("مسح التاريخ"), tint = Palette.current.textTertiary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(tr("الأولوية"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MindyChip(tr("منخفضة"), priority == 0) { priority = 0 }
                    MindyChip(tr("متوسطة"), priority == 1) { priority = 1 }
                    MindyChip(tr("عالية"), priority == 2) { priority = 2 }
                }

                if (initial != null && TaskRepeat.isRepeat(initial.repeatRule)) {
                    Text(
                        tr("التعديل هنا بيخص المرة دي بس، مش السلسلة كلها."),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Spacer(Modifier.height(14.dp))
                Text(tr("التكرار"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { MindyChip(tr("بدون تكرار"), repeatRule == TaskRepeat.NONE) { repeatRule = TaskRepeat.NONE } }
                    item { MindyChip(tr("يومي"), repeatRule == TaskRepeat.DAILY) { repeatRule = TaskRepeat.DAILY } }
                    item { MindyChip(tr("أسبوعي"), repeatRule == TaskRepeat.WEEKLY) { repeatRule = TaskRepeat.WEEKLY } }
                    item { MindyChip(tr("شهري"), repeatRule == TaskRepeat.MONTHLY) { repeatRule = TaskRepeat.MONTHLY } }
                    item { MindyChip(tr("سنوي"), repeatRule == TaskRepeat.YEARLY) { repeatRule = TaskRepeat.YEARLY } }
                    item { MindyChip(tr("مخصص"), repeatRule == TaskRepeat.CUSTOM) { repeatRule = TaskRepeat.CUSTOM } }
                }
                if (repeatRule != TaskRepeat.NONE) {
                    Spacer(Modifier.height(6.dp))
                    MindyTextField(
                        repeatEvery,
                        { repeatEvery = it.filter { ch -> ch.isDigit() }.take(3) },
                        tr("كل كام مرة؟"),
                        keyboardType = KeyboardType.Number
                    )
                    if (dueAt == null) {
                        Text(
                            tr("التكرار يبدأ من تاريخ الاستحقاق، فحدّد التاريخ الأول."),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textTertiary
                        )
                    }
                }

                if (initial != null && TaskRepeat.isRepeat(initial.repeatRule) && onStopSeries != null) {
                    TextButton(onClick = onStopSeries) {
                        Text(tr("إيقاف التكرار (مع الاحتفاظ بالسجل)"), color = DangerRed)
                    }
                }

                if (events.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text(tr("الموعد المرتبط (اختياري)"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { MindyChip(tr("بدون موعد"), eventId == null) { eventId = null } }
                        items(events, key = { it.id }) { event ->
                            MindyChip(event.title, eventId == event.id) { eventId = event.id }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(tr("قائمة التحقق"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                Spacer(Modifier.height(6.dp))
                checkItems.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = item.isDone,
                            onCheckedChange = { checked ->
                                checkItems = checkItems.map { if (it === item) it.copy(isDone = checked) else it }
                            }
                        )
                        Text(
                            item.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.current.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { checkItems = checkItems.filter { it !== item } }) {
                            Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = Palette.current.textTertiary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.weight(1f)) {
                        MindyTextField(newItem, { newItem = it }, tr("بند جديد"))
                    }
                    TextButton(onClick = {
                        val text = newItem.trim()
                        if (text.isNotEmpty()) {
                            checkItems = checkItems + TaskChecklistEntity(
                                taskId = initial?.id ?: 0L,
                                text = text,
                                position = checkItems.size
                            )
                            newItem = ""
                        }
                    }) { Text(tr("إضافة"), color = Palette.current.accent) }
                }
                Spacer(Modifier.height(14.dp))
                Text(tr("المهام الفرعية"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                Spacer(Modifier.height(6.dp))
                subItems.forEach { sub ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = sub.isCompleted,
                            onCheckedChange = { done ->
                                subItems = subItems.map { if (it === sub) it.copy(isCompleted = done) else it }
                            }
                        )
                        Text(
                            sub.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.current.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { subItems = subItems.filter { it !== sub } }) {
                            Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = Palette.current.textTertiary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.weight(1f)) {
                        MindyTextField(newSubtask, { newSubtask = it }, tr("مهمة فرعية جديدة"))
                    }
                    TextButton(onClick = {
                        val text = newSubtask.trim()
                        if (text.isNotEmpty()) {
                            subItems = subItems + TaskEntity(title = text, category = category)
                            newSubtask = ""
                        }
                    }) { Text(tr("إضافة"), color = Palette.current.accent) }
                }

                Spacer(Modifier.height(14.dp))
                if (projects.isNotEmpty()) {
                    Text(tr("المشروع"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { MindyChip(tr("بدون مشروع"), projectId == null) { projectId = null } }
                        items(projects, key = { it.id }) { project ->
                            MindyChip(project.name, projectId == project.id) { projectId = project.id }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                MindyTextField(category, { category = it }, tr("التصنيف"))
                if (categories.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categories) { cat ->
                            MindyChip(cat, category == cat) { category = cat }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(tr("التذكير"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(reminderOptions) { option ->
                        MindyChip(option.first, remind == option.second) { remind = option.second }
                    }
                }
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error!!, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text(tr("إلغاء"), color = Palette.current.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        if (title.isBlank()) {
                            error = tr("اكتب عنوان المهمة أولاً.")
                        } else {
                            onSave(
                                TaskDraft(
                                    id = initial?.id ?: 0L,
                                    title = title,
                                    description = description,
                                    dueAt = dueAt,
                                    priority = priority,
                                    category = category,
                                    remindMinutes = if (dueAt == null) null else remind,
                                    projectId = projectId,
                                    repeatRule = if (dueAt == null) TaskRepeat.NONE else repeatRule,
                                    repeatEvery = repeatEvery.toIntOrNull() ?: 1,
                                    eventId = eventId
                                ),
                                checkItems.filter { it.text.isNotBlank() },
                                subItems.filter { it.title.isNotBlank() }
                            )
                        }
                    }) {
                        Text(tr("حفظ"), color = Palette.current.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** وصف قصير لقاعدة التكرار يظهر على صف المهمة. */
private fun repeatLabel(rule: String, every: Int): String {
    val step = every.coerceAtLeast(1)
    return when (rule) {
        TaskRepeat.DAILY -> if (step == 1) tr("يومي") else trf("كل %d يوم", step)
        TaskRepeat.WEEKLY -> if (step == 1) tr("أسبوعي") else trf("كل %d أسبوع", step)
        TaskRepeat.MONTHLY -> if (step == 1) tr("شهري") else trf("كل %d شهر", step)
        TaskRepeat.YEARLY -> if (step == 1) tr("سنوي") else trf("كل %d سنة", step)
        TaskRepeat.CUSTOM -> trf("كل %d يوم", step)
        else -> tr("بدون تكرار")
    }
}
