package com.mindy.app.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.EventEntity
import com.mindy.app.data.prefs.AppSettings
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.data.repo.monthRange
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.util.DashboardCharts
import com.mindy.app.util.JobScheduleResolver
import com.mindy.app.util.StreakMilestones
import com.mindy.app.util.WorkPay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import com.mindy.app.util.Dates
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class HabitsSummary(val done: Int, val total: Int)

class DashboardViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val monthRange = monthRange()

    val settings: StateFlow<AppSettings> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val pendingTasks: StateFlow<Int> = container.taskRepo.pendingCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val completedTasks: StateFlow<Int> = container.taskRepo.completedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val completedToday: StateFlow<Int> = container.taskRepo.completedSince(Dates.startOfToday())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val overdueTasks: StateFlow<Int> = container.taskRepo.overdueCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** صافي الشهر من محرك الحسابات المركزي — نفس المعادلة في الودجت والتقارير والرادار. */
    val monthNet: StateFlow<Double> = combine(
        container.financeRepo.observeSum(FinanceRepository.INCOME, monthRange.first, monthRange.second),
        container.financeRepo.observeSum(FinanceRepository.EXPENSE, monthRange.first, monthRange.second)
    ) { income, expense ->
        com.mindy.app.util.Metrics.MoneyStats(income, expense).net
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val monthIncome: StateFlow<Double> =
        container.financeRepo.observeSum(FinanceRepository.INCOME, monthRange.first, monthRange.second)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val monthExpense: StateFlow<Double> =
        container.financeRepo.observeSum(FinanceRepository.EXPENSE, monthRange.first, monthRange.second)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val upcomingEvents: StateFlow<List<EventEntity>> = container.eventRepo.observeUpcoming(3)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** أقرب بداية شغل لوظيفة واحدة، محسوبة من جدولها. */
    data class NextShift(val jobName: String, val startAt: java.time.LocalDateTime)

    private val _upcomingShifts = MutableStateFlow<List<NextShift>>(emptyList())
    /** أقرب شيفت لكل وظيفة نشطة (بحد أقصى ٢)، مرتبين زمنياً. */
    val upcomingShifts: StateFlow<List<NextShift>> = _upcomingShifts.asStateFlow()

    /** بيحسب أقرب شيفت من نفس جدول الوظيفة ونفس دالة تنبيه بداية الشغل. */
    fun loadNextShift() {
        viewModelScope.launch {
            runCatching {
                val settings = container.settings.settings.first()
                val now = java.time.LocalDateTime.now()
                val activeJobs = container.jobRepo.activeJobs()
                // نفس ترتيب الشغل: الوظيفة المختارة الأول، وبعدها الباقي — عشان أقرب وردية تظهر أولاً.
                val ordered = activeJobs.sortedBy { if (it.id == settings.selectedJobId) 0 else 1 }
                val shifts = ordered.mapNotNull { job ->
                    val schedule = com.mindy.app.util.JobScheduleResolver.schedule(job, settings.workSchedule)
                    val start = com.mindy.app.reminder.WorkStartReminder.nextStart(schedule, now) ?: return@mapNotNull null
                    NextShift(job.name, start)
                }.distinctBy { it.jobName to it.startAt }.sortedBy { it.startAt }.take(2)
                _upcomingShifts.value = shifts
            }
        }
    }

    /** صافي الرصيد = رصيد المحفظة النقدية (نفس رقم شاشة المحافظ بالظبط). */
    val netBalance: StateFlow<Double> = container.financeRepo.observeTransactions()
        .map { container.walletRepo.netBalance() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    /** عادات اليوم بأسمائها، عشان الأدوات تعرض شرائح العادات زي فريم 3.0. */
    val habits: StateFlow<List<com.mindy.app.data.db.HabitEntity>> = container.habitRepo.observeHabits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** العادات المنجزة النهارده (معرّفات). */
    val habitsDoneToday: StateFlow<Set<Long>> = container.habitRepo.observeLogs()
        .map { logs ->
            val today = Dates.epochDay()
            logs.filter { it.epochDay == today }.map { it.habitId }.toSet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    /** المهام المفتوحة مرتبة بالاستحقاق، لأداة «المهام الأخيرة». */
    val openTasks: StateFlow<List<com.mindy.app.data.db.TaskEntity>> = container.taskRepo.observeAll()
        .map { tasks ->
            tasks.filter { !it.isCompleted }
                .sortedWith(compareBy({ it.dueAt ?: Long.MAX_VALUE }, { -it.id }))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** حفظ تخصيص الداشبورد (الترتيب/الظهور/الأحجام) في الإعدادات. */
    fun saveDashboardLayout(layout: DashboardLayout) {
        viewModelScope.launch { container.settings.setDashboardLayout(layout.encode()) }
    }

    val habitsSummary: StateFlow<HabitsSummary> = combine(
        container.habitRepo.observeHabits(),
        container.habitRepo.observeLogs()
    ) { habits, logs ->
        val today = Dates.epochDay()
        val doneToday = logs.filter { it.epochDay == today }.map { it.habitId }.toSet()
        HabitsSummary(done = habits.count { doneToday.contains(it.id) }, total = habits.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HabitsSummary(0, 0))

    val focusMinutesToday: StateFlow<Long> = container.focusRepo.observeSecondsSince(Dates.startOfToday())
        .map { it / 60 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)
    // ===== رسوم الرئيسية: من قاعدة البيانات، والشاشة بترسم بس =====

    /** الشهر المعروض في الرسمين: الشهر الحالي. */
    val chartMonth: YearMonth = YearMonth.now()

    private val _bucket = MutableStateFlow(DashboardCharts.Bucket.DAY)
    val bucket: StateFlow<DashboardCharts.Bucket> = _bucket.asStateFlow()

    private val _loadingCharts = MutableStateFlow(true)
    val loadingCharts: StateFlow<Boolean> = _loadingCharts.asStateFlow()

    private val _expensePoints = MutableStateFlow<List<DashboardCharts.ExpensePoint>>(emptyList())
    val expensePoints: StateFlow<List<DashboardCharts.ExpensePoint>> = _expensePoints.asStateFlow()

    private val _expenseTotal = MutableStateFlow(0.0)
    val expenseTotal: StateFlow<Double> = _expenseTotal.asStateFlow()

    private val _selectedExpense = MutableStateFlow<DashboardCharts.ExpensePoint?>(null)
    val selectedExpense: StateFlow<DashboardCharts.ExpensePoint?> = _selectedExpense.asStateFlow()

    private val _advancePoints = MutableStateFlow<List<DashboardCharts.AdvancePoint>>(emptyList())
    val advancePoints: StateFlow<List<DashboardCharts.AdvancePoint>> = _advancePoints.asStateFlow()

    private val _advanceTotal = MutableStateFlow(0.0)
    val advanceTotal: StateFlow<Double> = _advanceTotal.asStateFlow()

    private val _advanceCount = MutableStateFlow(0)
    val advanceCount: StateFlow<Int> = _advanceCount.asStateFlow()

    private val _advanceBucket = MutableStateFlow(DashboardCharts.Bucket.DAY)
    val advanceBucket: StateFlow<DashboardCharts.Bucket> = _advanceBucket.asStateFlow()

    private val _selectedAdvance = MutableStateFlow<DashboardCharts.AdvancePoint?>(null)
    val selectedAdvance: StateFlow<DashboardCharts.AdvancePoint?> = _selectedAdvance.asStateFlow()

    private val _selectedAdvanceOperations = MutableStateFlow<List<WorkAdvanceEntity>>(emptyList())
    val selectedAdvanceOperations: StateFlow<List<WorkAdvanceEntity>> = _selectedAdvanceOperations.asStateFlow()

    /** الوظيفة المعروضة في كارت الشغل: أول وظيفة نشطة. */
    private val _shownJob = MutableStateFlow<JobEntity?>(null)
    val shownJob: StateFlow<JobEntity?> = _shownJob.asStateFlow()

    private val _jobs = MutableStateFlow<List<JobEntity>>(emptyList())

    /** اسم الوظيفة لعمليات السلف المعروضة. */
    fun jobNameOf(jobId: Long): String =
        _jobs.value.firstOrNull { it.id == jobId }?.name ?: ""

    private val _streak = MutableStateFlow(0)
    val streak: StateFlow<Int> = _streak.asStateFlow()

    /** أيام السلسلة نفسها (حضور) — الصف اللي تحت الرقم بيتعرض منها، فما يتعارضش مع العدد. */
    private val _streakDays = MutableStateFlow<List<Long>>(emptyList())
    val streakDays: StateFlow<List<Long>> = _streakDays.asStateFlow()

    /** خلايا صف السلسلة: أيام السلسلة نفسها (والراحة اللي جواها) من أولها لحد النهاردة. */
    private val _streakCells = MutableStateFlow<List<DashboardCharts.DayCell>>(emptyList())
    val streakCells: StateFlow<List<DashboardCharts.DayCell>> = _streakCells.asStateFlow()

    /** إجمالي أيام الحضور في الشهر الحالي — رقم منفصل عن السلسلة وبيتعرض جنبها. */
    private val _monthPresent = MutableStateFlow(0)
    val monthPresent: StateFlow<Int> = _monthPresent.asStateFlow()

    private val _lastTenDays = MutableStateFlow<List<DashboardCharts.DayCell>>(emptyList())
    val lastTenDays: StateFlow<List<DashboardCharts.DayCell>> = _lastTenDays.asStateFlow()

    private val _milestoneReached = MutableStateFlow<Int?>(null)
    val milestoneReached: StateFlow<Int?> = _milestoneReached.asStateFlow()

    private val _milestoneNext = MutableStateFlow<Int?>(null)
    val milestoneNext: StateFlow<Int?> = _milestoneNext.asStateFlow()

    private val _milestoneRemaining = MutableStateFlow<Int?>(null)
    val milestoneRemaining: StateFlow<Int?> = _milestoneRemaining.asStateFlow()

    /** نقطة واحدة لحفلة الإنجاز لما الصوت يبقى موجود. مش بينادى على أي صوت دلوقتي. */
    private val _milestoneJustReached = MutableStateFlow<Int?>(null)
    val milestoneJustReached: StateFlow<Int?> = _milestoneJustReached.asStateFlow()

    private val _workDays = MutableStateFlow(0)
    val workDays: StateFlow<Int> = _workDays.asStateFlow()

    private val _workPayable = MutableStateFlow(0.0)
    val workPayable: StateFlow<Double> = _workPayable.asStateFlow()

    init {
        migrateDashboardCardsOnce()
        loadCharts()
        loadStreak()
        watchWorkSchedule()
        loadNextShift()
        watchAllTasksDone()
        watchPaydayChime()
    }

    /**
     * ترحيل مرة واحدة: كارتين كانوا مخفيين افتراضياً في تخطيط الرئيسية —
     * «المواعيد القادمة» (اللي بيعرض وردية الشغل الجاية) و«إجراءات سريعة»
     * (اختصارات الأوامر اللي المستخدم طلبها في الرئيسية). التخطيطات المحفوظة قبل
     * التعديل شايلاهم في المخفي، فبنشيلهم مرة واحدة بس وبنعلّم إن الترحيل اتنفّذ —
     * فلو المستخدم خفاهم بعد كده بقراره، ما يتفتحوش تاني.
     */
    private fun migrateDashboardCardsOnce() {
        viewModelScope.launch {
            runCatching {
                if (container.settings.upcomingCardMigrated()) return@runCatching
                val current = container.settings.settings.first().dashboardLayout
                val layout = com.mindy.app.ui.dashboard.DashboardLayout.decode(current)
                val showThese = setOf(
                    com.mindy.app.ui.dashboard.DashboardWidgets.UPCOMING,
                    com.mindy.app.ui.dashboard.DashboardWidgets.QUICK
                )
                if (layout.hidden.any { it in showThese }) {
                    container.settings.setDashboardLayout(
                        layout.copy(hidden = layout.hidden - showThese).encode()
                    )
                }
                container.settings.setUpcomingCardMigrated()
            }
        }
    }

    /**
     * إعادة قراءة كل أرقام الرئيسية لما المستخدم يرجع للتطبيق (بعد استرجاع نسخة أو
     * تعديل من شاشة تانية). آمنة تتنده كتير: كل الدوال بتقرأ من المصدر وبتحدّث الحالة.
     */
    fun refreshOnResume() {
        loadCharts()
        loadStreak()
        loadNextShift()
    }

    /**
     * تحديث فوري جوه التطبيق: أي تغيير في «مواعيد الشغل» (مفعّلة/موقوفة، الأيام، الساعات)
     * بيعيد حساب السلسلة والسطر التوضيحي وإجمالي الشهر في نفس اللحظة، من غير ما يحتاج
     * يخرج من التطبيق ويدخل تاني. أول إصدار هو الحالة الحالية فمش بنعيد الحساب عليه.
     */
    private fun watchWorkSchedule() {
        viewModelScope.launch {
            container.settings.settings
                .map { s ->
                    Triple(s.workSchedule.enabled, s.workSchedule.days, s.workSchedule.startMinute to s.workSchedule.endMinute)
                }
                .distinctUntilChanged()
                .drop(1)
                .collect { loadStreak() }
        }
    }

    /**
     * صوت التوقيع لما كل مهام اليوم تخلص: بيتشغل مرة واحدة في اليوم، واليوم محفوظ في الإعدادات،
     * فإعادة فتح الصفحة أو تشغيل التطبيق تاني مش بتعيده.
     */
    private fun watchAllTasksDone() {
        viewModelScope.launch {
            combine(
                container.taskRepo.pendingCount(),
                container.taskRepo.completedSince(com.mindy.app.util.Dates.startOfToday())
            ) { pending, completed -> pending to completed }
                .collect { (pending, completed) ->
                    if (pending == 0 && completed > 0) {
                        val today = com.mindy.app.util.Dates.epochDay()
                        if (container.settings.soundAllDoneDay() != today) {
                            container.settings.setSoundAllDoneDay(today)
                            container.sounds.play(com.mindy.app.util.SoundEvent.ALL_DONE)
                        }
                    }
                }
        }
    }

    /**
     * صوت استحقاق المرتب: بيتشغل مرة واحدة في يوم القبض لما التطبيق يكون مفتوح،
     * واليوم محفوظ في الإعدادات فمش بيتكرر مع كل فتح للصفحة.
     */
    private fun watchPaydayChime() {
        viewModelScope.launch {
            runCatching {
                val today = LocalDate.now()
                val settings = container.settings.settings.first()
                val job = container.jobRepo.activeJobs().firstOrNull()
                val paydayDay = if (job != null) {
                    com.mindy.app.util.JobScheduleResolver.paydayDay(job, settings.paydayDay)
                } else {
                    settings.paydayDay
                }
                if (today.dayOfMonth != paydayDay) return@launch
                val epochDay = today.toEpochDay()
                if (container.settings.soundPaydayDay() == epochDay) return@launch
                container.settings.setSoundPaydayDay(epochDay)
                container.sounds.play(com.mindy.app.util.SoundEvent.PAYDAY)
            }
        }
    }

    /** الاحتفال بالمستوى: بياخد القيمة مرة واحدة من الهوك الوحيد ويشغّل الصوت. */
    fun celebrateMilestoneOnce() {
        if (_milestoneJustReached.value == null) return
        _milestoneJustReached.value = null
        container.sounds.play(com.mindy.app.util.SoundEvent.STREAK)
    }

    fun setBucket(value: DashboardCharts.Bucket) {
        if (_bucket.value == value) return
        _bucket.value = value
        _selectedExpense.value = null
        loadCharts()
    }

    /** نفس التقسيم لرسم السلف: يومي أو أسبوعي، والاختيار بيتلغى لما التقسيم يتغيّر. */
    fun setAdvanceBucket(value: DashboardCharts.Bucket) {
        if (_advanceBucket.value == value) return
        _advanceBucket.value = value
        _selectedAdvance.value = null
        _selectedAdvanceOperations.value = emptyList()
        loadCharts()
    }

    fun loadCharts() {
        viewModelScope.launch {
            runCatching {
                val (expensePoints, expenseTotal) = container.dashboard.expenseChart(chartMonth, _bucket.value)
                val (advancePoints, advanceTotal) = container.dashboard.advanceChart(chartMonth, _advanceBucket.value)
                _expensePoints.value = expensePoints
                _expenseTotal.value = expenseTotal
                _advancePoints.value = advancePoints
                _advanceTotal.value = advanceTotal
                _advanceCount.value = DashboardCharts.advancesCount(advancePoints)
            }
            _loadingCharts.value = false
        }
    }

    /** الضغط على عمود مصروفات: أقرب فترة معروضة، والأيام الجاية مش بتتختار. */
    fun selectExpense(point: DashboardCharts.ExpensePoint?) {
        _selectedExpense.value = point
    }

    fun selectAdvance(point: DashboardCharts.AdvancePoint?) {
        _selectedAdvance.value = point
        if (point == null) {
            _selectedAdvanceOperations.value = emptyList()
            return
        }
        viewModelScope.launch {
            _selectedAdvanceOperations.value = runCatching {
                container.dashboard.advanceOperations(point.startDay, point.endDay)
            }.getOrDefault(emptyList())
        }
    }

    fun loadStreak() {
        viewModelScope.launch {
            runCatching {
                val jobs = container.jobRepo.activeJobs()
                _jobs.value = jobs
                val settingsNow = container.settings.settings.first()
                // نفس الوظيفة اللي شاشة الشغل شغالة عليها: المختارة المحفوظة، وإلا الأولى.
                val job = jobs.firstOrNull { it.id == settingsNow.selectedJobId } ?: jobs.firstOrNull()
                _shownJob.value = job
                val settings = container.settings.settings.first()
                val schedule = JobScheduleResolver.schedule(job, settings.workSchedule)
                val entries: List<WorkEntryEntity> = container.workRepo.all()
                val today = LocalDate.now()
                val ofJob = if (job == null) emptyList() else entries.filter { it.jobId == job.id }
                val detail = WorkPay.streakDetail(
                    recordedDays = ofJob.filter { !it.isRest && !it.isAbsent }.map { it.epochDay }.toSet(),
                    schedule = schedule,
                    today = today,
                    restDays = ofJob.filter { it.isRest }.map { it.epochDay }.toSet(),
                    absentDays = ofJob.filter { it.isAbsent }.map { it.epochDay }.toSet()
                )
                val value = detail.count
                _streak.value = value
                _streakDays.value = detail.days
                // صف التواريخ = آخر ١٠ أيام (نفس الصف اللي بيستخدمه التطبيق في مكان تاني)،
                // والنار بتتحط على أيام الحضور المجدولة بس، فعدد النيرات = عدد الأيام المعروضة
                // بالظبط. السلسلة نفسها (الممكن تكون أطول من الصف) بتفضل في الرقم الكبير.
                _streakCells.value = if (job == null) emptyList()
                else DashboardCharts.lastTenDays(entries, job.id, today).map { cell ->
                    cell.copy(
                        scheduled = com.mindy.app.util.WorkPay.isWorkday(
                            LocalDate.ofEpochDay(cell.epochDay),
                            schedule
                        )
                    )
                }
                val monthStart = today.withDayOfMonth(1).toEpochDay()
                _monthPresent.value = ofJob.count {
                    !it.isRest && !it.isAbsent && it.epochDay in monthStart..today.toEpochDay()
                }
                _lastTenDays.value = if (job == null) emptyList() else DashboardCharts.lastTenDays(entries, job.id, today)
                // الاحتفال مرة واحدة: بنقارن بالمستوى المسجّل في الإعدادات، ونسجّله قبل ما نطلقه،
                // فإعادة فتح الصفحة أو إعادة تشغيل العملية مش بيعيدوا الاحتفال.
                val reachedLevel = StreakMilestones.reached(value) ?: 0
                _milestoneReached.value = if (reachedLevel > 0) reachedLevel else null
                _milestoneNext.value = StreakMilestones.next(value)
                _milestoneRemaining.value = StreakMilestones.remainingToNext(value)
                _milestoneJustReached.value = null
                if (reachedLevel > 0 && reachedLevel > container.settings.streakCelebratedLevel()) {
                    container.settings.setStreakCelebratedLevel(reachedLevel)
                    _milestoneJustReached.value = reachedLevel
                }

                // ملخص الشغل والمرتب لنفس الوظيفة المعروضة، من نفس السجلات.
                val period = com.mindy.app.util.WorkPay.periodForPayday(today, settings.paydayDay)
                val jobEntries = if (job == null) emptyList() else entries.filter { it.jobId == job.id }
                val jobAdvances = if (job == null) {
                    emptyList()
                } else {
                    container.workRepo.allAdvances().filter { it.jobId == job.id }
                }
                _workDays.value = com.mindy.app.util.WorkPay.daysIn(jobEntries, period)
                _workPayable.value = com.mindy.app.util.WorkPay.payableExpected(jobEntries, jobAdvances, period)
            }
        }
    }

}
