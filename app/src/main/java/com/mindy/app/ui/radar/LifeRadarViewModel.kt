package com.mindy.app.ui.radar

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.TaskEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** الفترة اللي Radar بيحللها. */
enum class RadarPeriod(val days: Int, val label: String) {
    WEEK(7, "أسبوع"),
    MONTH(30, "شهر"),
    QUARTER(90, "٣ شهور")
}

data class RadarState(
    val period: RadarPeriod = RadarPeriod.WEEK,
    /** ترتيب كروت المجالات كما اختاره المستخدم. */
    val order: List<String> = RadarArea.defaultOrder,
    /** المجالات المخفية (اللي مش مستخدمها). */
    val hidden: Set<String> = emptySet(),
    val loading: Boolean = true,
    val result: RadarResult? = null,
    val previousOverall: Int? = null,
    val previousAreas: Map<String, Int> = emptyMap(),
    /** الفترة السابقة فيها بيانات فعلية؟ لو لأ، فرق المؤشر مالوش معنى. */
    val previousHasData: Boolean = false,
    val hasAnyData: Boolean = false
) {
    val delta: Int? get() = if (result?.overall == null || previousOverall == null) null else result.overall - previousOverall
}

/**
 * Life Radar: بيقرأ من الأنظمة الموجودة نفسها (مهام، عادات، مالية، أهداف، تركيز، شغل)
 * ومابيخزّنش أي بيانات جديدة — يعني مفيش تكرار للبيانات ومفيش نسخة احتياطية جديدة مطلوبة.
 */
class LifeRadarViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val _state = MutableStateFlow(RadarState())
    val state: StateFlow<RadarState> = _state.asStateFlow()

    private var weights: Map<String, Float> = emptyMap()
    private var layoutLoaded = false

    init { refresh() }

    fun setPeriod(period: RadarPeriod) {
        _state.value = _state.value.copy(period = period, loading = true)
        refresh()
    }

    fun setWeights(value: Map<String, Float>) {
        weights = value
        refresh()
    }

    /** ترتيب المجالات وإخفاء اللي مش مستخدمها — محفوظين مع بعض في نفس المفتاح. */
    fun setLayout(order: List<String>, hidden: Set<String>) {
        val cleanOrder = order.filter { RadarArea.byId(it) != null }.distinct()
        val full = cleanOrder + RadarArea.defaultOrder.filter { !cleanOrder.contains(it) }
        val cleanHidden = hidden.filter { RadarArea.byId(it) != null }.toSet()
        _state.value = _state.value.copy(order = full, hidden = cleanHidden)
        viewModelScope.launch {
            runCatching { container.settings.setRadarConfig(encodeLayout(full, cleanHidden)) }
        }
        // إخفاء/إظهار مجال بيغيّر درجة التوازن والتوصية، فالحساب بيعيد نفسه فورًا.
        refresh()
    }

    fun moveArea(id: String, delta: Int) {
        val order = _state.value.order.toMutableList()
        val index = order.indexOf(id)
        if (index < 0) return
        val target = index + delta
        if (target !in order.indices) return
        order.removeAt(index)
        order.add(target, id)
        setLayout(order, _state.value.hidden)
    }

    fun toggleArea(id: String, visible: Boolean) {
        val hidden = _state.value.hidden.toMutableSet()
        if (visible) hidden.remove(id) else hidden.add(id)
        setLayout(_state.value.order, hidden)
    }

    private fun encodeLayout(order: List<String>, hidden: Set<String>): String =
        "order=" + order.joinToString(",") + ";hidden=" + hidden.joinToString(",")

    private fun decodeLayout(raw: String): Pair<List<String>, Set<String>> {
        if (raw.isBlank()) return RadarArea.defaultOrder to emptySet()
        val parts = raw.split(";").associate { part ->
            val index = part.indexOf('=')
            if (index <= 0) part to "" else part.substring(0, index) to part.substring(index + 1)
        }
        val order = parts["order"].orEmpty().split(",").map { it.trim() }
            .filter { RadarArea.byId(it) != null }.distinct()
        val hidden = parts["hidden"].orEmpty().split(",").map { it.trim() }
            .filter { RadarArea.byId(it) != null }.toSet()
        return (order + RadarArea.defaultOrder.filter { !order.contains(it) }) to hidden
    }

    fun refresh() {
        val period = _state.value.period
        viewModelScope.launch {
            val today = LocalDate.now()
            val zone = ZoneId.systemDefault()
            fun startOf(date: LocalDate) = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val currentTo = startOf(today.plusDays(1))
            val currentFrom = startOf(today.minusDays(period.days - 1L))
            val previousTo = currentFrom
            val previousFrom = startOf(today.minusDays(period.days * 2L - 1L))

            val current = buildInputs(currentFrom, currentTo, period.days)
            val previous = buildInputs(previousFrom, previousTo, period.days)
            val hiddenNow = _state.value.hidden
            val result = LifeRadarEngine.compute(current, weights, hiddenNow)
            val previousResult = LifeRadarEngine.compute(previous, weights, hiddenNow)
            val layout = if (layoutLoaded) {
                _state.value.order to hiddenNow
            } else {
                decodeLayout(runCatching { container.settings.settings.first().radarConfig }.getOrDefault("")).also {
                    layoutLoaded = true
                }
            }
            _state.value = RadarState(
                period = period,
                order = layout.first,
                hidden = layout.second,
                loading = false,
                result = result,
                previousOverall = previousResult.overall,
                previousAreas = previousResult.areas.filter { it.hasData }.associate { it.area.id to it.score },
                previousHasData = previousResult.scoredAreas.isNotEmpty(),
                hasAnyData = result.scoredAreas.isNotEmpty()
            )
        }
    }

    private suspend fun buildInputs(from: Long, to: Long, days: Int): RadarInputs {
        val tasks = runCatching { container.taskRepo.all() }.getOrDefault(emptyList())
        val tasksDue = tasks.count { it.dueAt != null && it.dueAt in from until to }
        val tasksCompleted = tasks.count { it.isCompleted && (it.completedAt ?: 0L) in from until to }
        val tasksOverdue = tasks.count { !it.isCompleted && it.dueAt != null && it.dueAt < to }

        // نفس محرك الحسابات المركزي اللي الرئيسية والتقارير والودجت بيستخدموه.
        val transactions = runCatching { container.financeRepo.allTransactions() }.getOrDefault(emptyList())
        val money = com.mindy.app.util.Metrics.moneyStats(transactions, from, to)
        val income = money.income
        val expense = money.expense

        val savings = runCatching { container.savingsRepo.all() }.getOrDefault(emptyList())
            .filter { !it.isArchived && it.targetAmount > 0.0 }
        val savingsProgress = if (savings.isEmpty()) null else {
            savings.map { (it.savedAmount / it.targetAmount).toFloat().coerceIn(0f, 1f) }.average().toFloat()
        }

        val goals = buildGoals(from, to)

        val habits = runCatching { container.habitRepo.observeHabits().first() }.getOrDefault(emptyList())
        val logs = runCatching { container.habitRepo.observeLogs().first() }.getOrDefault(emptyList())
        val startEpochDay = java.time.Instant.ofEpochMilli(from).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        val endEpochDay = java.time.Instant.ofEpochMilli(to - 1).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        val periodLogs = logs.filter { it.epochDay in startEpochDay..endEpochDay }
        val expected = habits.sumOf { habit -> expectedCompletions(habit, days) }
        val done = periodLogs.map { it.habitId to it.epochDay }.distinct().size
        val bestStreak = bestStreak(habits, logs)

        val focus = runCatching { container.focusRepo.all() }.getOrDefault(emptyList())
            .filter { it.startedAt in from until to }
        val learningSessions = focus.filter { isLearning(it.label) }
        val learningMinutes = (learningSessions.sumOf { it.actualSeconds } / 60).toInt()
        val notes = runCatching { container.noteRepo.all() }.getOrDefault(emptyList())
            .filter { it.updatedAt in from until to && isLearning(it.category) }
        val focusMinutes = (focus.sumOf { it.actualSeconds } / 60).toInt()

        val workEntries = runCatching { container.workRepo.all() }.getOrDefault(emptyList())
            .filter { entry ->
                val epochDay = java.time.Instant.ofEpochMilli(from).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
                entry.epochDay in epochDay..endEpochDay
            }
        // أيام الشغل من جدول الوظيفة المختارة (مش الإعدادات العامة بس) — نفس مصدر السلسلة.
        val settingsNow = container.settings.settings.first()
        val selectedJob = container.jobRepo.activeJobs().firstOrNull { it.id == settingsNow.selectedJobId }
            ?: container.jobRepo.activeJobs().firstOrNull()
        val scheduled = com.mindy.app.util.JobScheduleResolver.schedule(selectedJob, settingsNow.workSchedule)
        val workDaysScheduled = com.mindy.app.util.Metrics.workDaysScheduled(startEpochDay, endEpochDay, scheduled)

        val cashBalance = runCatching { container.walletRepo.netBalance() }.getOrDefault(0.0)

        return RadarInputs(
            periodDays = days,
            cashBalance = cashBalance,
            tasksCompleted = tasksCompleted,
            tasksDue = tasksDue,
            tasksOverdue = tasksOverdue,
            income = income,
            expense = expense,
            savingsProgress = savingsProgress,
            goals = goals,
            habitsDone = done,
            habitsExpected = expected,
            bestStreak = bestStreak,
            learningMinutes = learningMinutes,
            learningItems = notes.size,
            focusMinutes = focusMinutes,
            workDays = workEntries.size,
            workDaysScheduled = workDaysScheduled
        )
    }

    /** تقدم الأهداف من نفس جدول الأهداف: كل هدف بيتقاس بمقياسه المسجّل. */
    private suspend fun buildGoals(from: Long, to: Long): List<GoalInput> {
        val goals = runCatching { container.goalRepo.all() }.getOrDefault(emptyList()).filter { !it.isArchived }
        if (goals.isEmpty()) return emptyList()
        val tasks = runCatching { container.taskRepo.all() }.getOrDefault(emptyList())
        val logs = runCatching { container.habitRepo.observeLogs().first() }.getOrDefault(emptyList())
        val workEntries = runCatching { container.workRepo.all() }.getOrDefault(emptyList())
        val startEpochDay = java.time.Instant.ofEpochMilli(from).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        val endEpochDay = java.time.Instant.ofEpochMilli(to - 1).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        return goals.map { goal ->
            val value = when (goal.metric) {
                "TASKS_COMPLETED" -> tasks.count { it.isCompleted && (it.completedAt ?: 0L) in from until to }
                "HABITS_DONE" -> logs.count { it.epochDay in startEpochDay..endEpochDay }
                "WORK_DAYS" -> workEntries.count { it.epochDay in startEpochDay..endEpochDay }
                else -> goal.manualValue
            }
            val progress = if (goal.target <= 0) 0f else (value.toFloat() / goal.target).coerceIn(0f, 1f)
            GoalInput(
                title = goal.title,
                progress = progress,
                stalled = progress < 0.05f && goal.createdAt < System.currentTimeMillis() - 14L * 24L * 60L * 60L * 1000L
            )
        }
    }

    private fun expectedCompletions(habit: HabitEntity, days: Int): Int {
        val weeks = (days / 7.0).coerceAtLeast(1.0)
        return when (habit.frequency) {
            "WEEKLY" -> Math.round(habit.targetPerWeek * weeks).toInt().coerceAtMost(days)
            else -> days
        }
    }

    private fun bestStreak(habits: List<HabitEntity>, logs: List<com.mindy.app.data.db.HabitLogEntity>): Int {
        if (logs.isEmpty()) return 0
        val byHabit = logs.groupBy { it.habitId }
        var best = 0
        habits.forEach { habit ->
            val days = byHabit[habit.id]?.map { it.epochDay }?.sorted() ?: return@forEach
            var streak = 1
            var current = 1
            for (i in 1 until days.size) {
                if (days[i] == days[i - 1] + 1) current++ else current = 1
                if (current > streak) streak = current
            }
            if (streak > best) best = streak
        }
        return best
    }

    private fun isLearning(text: String): Boolean {
        val value = text.trim()
        if (value.isEmpty()) return false
        return learningKeywords.any { value.contains(it, ignoreCase = true) }
    }

    private companion object {
        val learningKeywords = listOf("تعلم", "دراس", "قرا", "كورس", "مهار", "كتاب", "learn", "study", "read", "course")
    }
}
