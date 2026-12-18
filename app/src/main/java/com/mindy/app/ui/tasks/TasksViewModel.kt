package com.mindy.app.ui.tasks

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.EventEntity
import com.mindy.app.data.db.ProjectEntity
import com.mindy.app.data.db.TaskChecklistEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.repo.TaskSeriesEngine
import com.mindy.app.reminder.ReminderScheduler
import com.mindy.app.util.Dates
import com.mindy.app.util.TaskRepeat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.mindy.app.ui.i18n.tr

enum class TaskFilter { ALL, TODAY, OVERDUE, COMPLETED }

enum class TaskSort { DUE, PRIORITY, CREATED }

data class TaskDraft(
    val id: Long = 0,
    val title: String = "",
    val description: String = "",
    val dueAt: Long? = null,
    val priority: Int = 1,
    val category: String = tr("عام"),
    val remindMinutes: Int? = null,
    /** المشروع أو القائمة المرتبطة — اختياري */
    val projectId: Long? = null,
    val repeatRule: String = TaskRepeat.NONE,
    val repeatEvery: Int = 1,
    val eventId: Long? = null,
    val parentTaskId: Long? = null
) {
    fun toEntity(existing: TaskEntity? = null): TaskEntity = TaskEntity(
        id = id,
        title = title.trim(),
        description = description.trim(),
        dueAt = dueAt,
        priority = priority,
        category = category.ifBlank { tr("عام") },
        isCompleted = existing?.isCompleted ?: false,
        completedAt = existing?.completedAt,
        remindMinutes = remindMinutes,
        createdAt = existing?.createdAt ?: System.currentTimeMillis(),
        updatedAt = System.currentTimeMillis(),
        projectId = projectId,
        seriesId = existing?.seriesId ?: 0L,
        occurrenceIndex = existing?.occurrenceIndex ?: 0,
        repeatRule = repeatRule,
        repeatEvery = repeatEvery.coerceAtLeast(1),
        repeatAnchor = existing?.repeatAnchor ?: 0L,
        eventId = eventId,
        parentTaskId = parentTaskId
    )
}

class TasksViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val repo = container.taskRepo
    private val reminders = container.reminders

    /** مولّد مرات السلاسل المتكررة: بيتشغّل عند فتح الشاشة وبعد إكمال أي مرة. */
    private val seriesEngine = TaskSeriesEngine(container.database, repo) { created ->
        runCatching { reminders.armTask(created) }
    }

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _filter = MutableStateFlow(TaskFilter.ALL)
    val filter: StateFlow<TaskFilter> = _filter.asStateFlow()

    private val _sort = MutableStateFlow(TaskSort.DUE)
    val sort: StateFlow<TaskSort> = _sort.asStateFlow()

    /** رسالة قصيرة للمستخدم بعد إجراء على سلسلة متكررة. */
    private val _seriesMessage = MutableStateFlow<String?>(null)
    val seriesMessage: StateFlow<String?> = _seriesMessage.asStateFlow()

    fun clearSeriesMessage() { _seriesMessage.value = null }

    /** فلتر المشروع: null معناها كل المهام. */
    private val _projectFilter = MutableStateFlow<Long?>(null)
    val projectFilter: StateFlow<Long?> = _projectFilter.asStateFlow()

    private val _projects = MutableStateFlow<List<ProjectEntity>>(emptyList())
    val projects: StateFlow<List<ProjectEntity>> = _projects.asStateFlow()

    init {
        viewModelScope.launch {
            _projects.value = runCatching { container.projectRepo.all() }.getOrDefault(emptyList())
        }
        // استكمال السلاسل المتكررة: المرات اللي فاتت والمرة الجاية، بحد أقصى لكل تشغيل.
        viewModelScope.launch { runCatching { seriesEngine.ensureAll() } }
    }

    /** المواعيد القادمة لعرضها في ربط المهمة بموعد. */
    val events: StateFlow<List<EventEntity>> = container.eventRepo.observeAll()
        .map { list -> list.filter { it.startAt >= System.currentTimeMillis() }.sortedBy { it.startAt }.take(12) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val checklist = container.taskChecklistRepo

    /** تقدّم المهام الفرعية لكل مهمة أم: (المكتمل، الإجمالي). */
    val subtaskProgress: StateFlow<Map<Long, Pair<Int, Int>>> = repo.observeAll()
        .map { all ->
            all.filter { it.parentTaskId != null }
                .groupBy { it.parentTaskId!! }
                .mapValues { (_, list) -> list.count { it.isCompleted } to list.size }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** تقدّم قوائم التحقق لكل مهمة: (المنجز، الإجمالي). */
    val checklistProgress: StateFlow<Map<Long, Pair<Int, Int>>> = checklist.observeAll()
        .map { items ->
            items.groupBy { it.taskId }.mapValues { (_, list) -> list.count { it.isDone } to list.size }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** بنود قائمة تحقق مهمة واحدة، لتحميلها في محرر المهمة. */
    fun loadChecklist(taskId: Long, onLoaded: (List<TaskChecklistEntity>) -> Unit) {
        if (taskId == 0L) { onLoaded(emptyList()); return }
        viewModelScope.launch {
            onLoaded(runCatching { checklist.forTask(taskId) }.getOrDefault(emptyList()))
        }
    }

    /** المهام الفرعية لمهمة أم واحدة، لتحميلها في المحرر. */
    fun loadSubtasks(taskId: Long, onLoaded: (List<TaskEntity>) -> Unit) {
        if (taskId == 0L) { onLoaded(emptyList()); return }
        viewModelScope.launch {
            onLoaded(runCatching { repo.all().filter { it.parentTaskId == taskId } }.getOrDefault(emptyList()))
        }
    }

    /**
     * مزامنة المهام الفرعية: الموجودة بتتحدّث، والجديدة بتتربط بالمهمة الأم بعد حفظها،
     * والمحذوفة بتتشال هي بس (مش أي مهمة تانية).
     */
    private suspend fun syncSubtasks(parentId: Long, items: List<TaskEntity>) {
        val existing = runCatching { repo.all().filter { it.parentTaskId == parentId } }.getOrDefault(emptyList())
        val keepIds = items.mapNotNull { if (it.id > 0L) it.id else null }.toSet()
        existing.filter { it.id !in keepIds }.forEach { child ->
            runCatching { reminders.cancelIdentity(ReminderScheduler.taskIdentity(child.id)) }
            runCatching { repo.delete(child) }
        }
        items.forEach { child ->
            if (child.title.isBlank()) return@forEach
            if (child.id > 0L) {
                runCatching { repo.save(child.copy(parentTaskId = parentId)) }
            } else {
                val id = runCatching { repo.save(child.copy(id = 0L, parentTaskId = parentId)) }.getOrNull()
                val saved = id?.let { runCatching { repo.byId(it) }.getOrNull() }
                if (saved != null && !saved.isCompleted) runCatching { reminders.armTask(saved) }
            }
        }
    }

    /**
     * مزامنة بنود القائمة: الموجود بيتحدّث، والجديد بيتضاف، والمحذوف بيتشال.
     * البنود مش بتتلمس غير لما المهمة نفسها تتحفظ.
     */
    private suspend fun syncChecklist(taskId: Long, items: List<TaskChecklistEntity>) {
        val existing = runCatching { checklist.forTask(taskId) }.getOrDefault(emptyList())
        val keepIds = items.mapNotNull { if (it.id > 0L) it.id else null }.toSet()
        existing.filter { it.id !in keepIds }.forEach { runCatching { checklist.delete(it.id) } }
        items.forEachIndexed { index, item ->
            if (item.text.isBlank()) return@forEachIndexed
            if (item.id > 0L) {
                runCatching { checklist.update(item.copy(taskId = taskId, position = index)) }
            } else {
                runCatching { checklist.add(taskId = taskId, text = item.text, position = index) }
            }
        }
    }

    fun refreshProjects() {
        viewModelScope.launch {
            _projects.value = runCatching { container.projectRepo.all() }.getOrDefault(emptyList())
        }
    }

    val tasks: StateFlow<List<TaskEntity>> = combine(
        repo.observeAll(),
        _query,
        _filter,
        _sort,
        _projectFilter
    ) { all, query, filter, sort, projectFilter ->
        val now = System.currentTimeMillis()
        val todayEnd = Dates.endOfDay()
        val todayStart = Dates.startOfToday()
        val filtered = all.filter { task ->
            val matchesQuery = query.isBlank() ||
                task.title.contains(query, ignoreCase = true) ||
                task.description.contains(query, ignoreCase = true) ||
                task.category.contains(query, ignoreCase = true)
            if (!matchesQuery) return@filter false
            if (projectFilter != null && task.projectId != projectFilter) return@filter false
            when (filter) {
                TaskFilter.ALL -> true
                TaskFilter.TODAY -> !task.isCompleted && task.dueAt != null &&
                    task.dueAt in todayStart..todayEnd
                TaskFilter.OVERDUE -> !task.isCompleted && task.dueAt != null && task.dueAt < now
                TaskFilter.COMPLETED -> task.isCompleted
            }
        }
        when (sort) {
            TaskSort.DUE -> filtered.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenBy { it.dueAt == null }
                    .thenBy { it.dueAt ?: Long.MAX_VALUE }
                    .thenByDescending { it.priority }
            )
            TaskSort.PRIORITY -> filtered.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenByDescending { it.priority }
                    .thenBy { it.dueAt ?: Long.MAX_VALUE }
            )
            TaskSort.CREATED -> filtered.sortedWith(
                compareBy<TaskEntity> { it.isCompleted }
                    .thenByDescending { it.createdAt }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<String>> = repo.observeAll()
        .map { list -> list.map { it.category }.filter { it.isNotBlank() }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setQuery(value: String) { _query.value = value }
    fun setFilter(value: TaskFilter) { _filter.value = value }
    fun setSort(value: TaskSort) { _sort.value = value }
    fun setProjectFilter(projectId: Long?) { _projectFilter.value = projectId }

    fun save(
        draft: TaskDraft,
        checklistItems: List<TaskChecklistEntity> = emptyList(),
        subtasks: List<TaskEntity> = emptyList(),
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val existing = if (draft.id != 0L) repo.byId(draft.id) else null
            val id = repo.save(draft.toEntity(existing))
            container.sounds.play(com.mindy.app.util.SoundEvent.SAVE_OK)
            syncChecklist(id, checklistItems)
            syncSubtasks(id, subtasks)
            val saved = repo.byId(id)
            if (saved != null) {
                if (saved.isCompleted) {
                    reminders.cancelIdentity(ReminderScheduler.taskIdentity(saved.id))
                } else {
                    reminders.armTask(saved)
                }
                // المهمة المتكررة بتاخد هوية سلسلة ثابتة من أول حفظ، ورقم المرة الأولى صفر.
                if (TaskRepeat.isRepeat(saved.repeatRule) && saved.seriesId == 0L) {
                    repo.save(saved.copy(seriesId = saved.id, occurrenceIndex = 0))
                }
            }
            onDone()
        }
    }

    /** إيقاف تكرار السلسلة من غير مسح أي سجل مكتمل. */
    fun stopSeries(task: TaskEntity) {
        viewModelScope.launch {
            val seriesId = if (task.seriesId > 0L) task.seriesId else task.id
            val stopped = runCatching { seriesEngine.stopSeries(seriesId) }.getOrDefault(false)
            if (stopped) {
                container.sounds.play(com.mindy.app.util.SoundEvent.TASK_DONE)
            reminders.cancelIdentity(ReminderScheduler.taskIdentity(task.id))
                runCatching { reminders.armTask(task.copy(repeatRule = TaskRepeat.NONE)) }
                _seriesMessage.value = tr("تم إيقاف تكرار السلسلة. المرات المسجلة فاضلة زي ما هي.")
            }
        }
    }

    /**
     * إكمال مهمة متكررة: السجل الحالي بيفضل مكتمل بتاريخه (مفيش إعادة كتابة للتاريخ)،
     * ومولّد السلسلة بيتأكد إن فيه مرة جاية واحدة بالظبط. التوليد بيعتمد على
     * (seriesId، occurrenceIndex) مش على العنوان أو التاريخ، فسلسلتين بنفس الاسم
     * مستقلين، وإكمال نفس المرة مرتين مش بيولّد نسخة زيادة.
     */
    fun toggleCompleted(task: TaskEntity, completed: Boolean) {
        viewModelScope.launch {
            repo.setCompleted(task, completed)
            if (!completed) {
                reminders.armTask(task.copy(isCompleted = false))
                return@launch
            }
            reminders.cancelIdentity(ReminderScheduler.taskIdentity(task.id))
            if (!TaskRepeat.isRepeat(task.repeatRule)) return@launch
            val seriesId = if (task.seriesId > 0L) task.seriesId else task.id
            if (task.seriesId == 0L) {
                runCatching { repo.save(task.copy(seriesId = seriesId, occurrenceIndex = 0)) }
            }
            runCatching { seriesEngine.ensure(seriesId) }
        }
    }

    /**
     * حذف مهمة: بنود قائمتها بتتشال معاها (مش بيانات مالية ولا تاريخ)،
     * والمهام الفرعية بتتفصل عنها (parentTaskId = null) بدل ما تفضل معلّقة في مهمة مش موجودة.
     */
    fun delete(task: TaskEntity) {
        viewModelScope.launch {
            reminders.cancelIdentity(ReminderScheduler.taskIdentity(task.id))
            runCatching { checklist.deleteForTask(task.id) }
            runCatching {
                repo.all()
                    .filter { it.parentTaskId == task.id }
                    .forEach { child -> repo.save(child.copy(parentTaskId = null)) }
            }
            repo.delete(task)
        }
    }
}
