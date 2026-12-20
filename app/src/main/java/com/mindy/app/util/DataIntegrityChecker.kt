package com.mindy.app.util

import com.mindy.app.AppContainer
import com.mindy.app.data.db.GoalSchema
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.data.repo.monthRange
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * فاحص سلامة البيانات: أداة مستقلة بتعيد حساب كل رقم معروض في التطبيق من مصدره الأصلي
 * (المهام، العادات، المعاملات، الورديات، الأهداف) وتقارنه بالرقم اللي المحرك المركزي طلعه.
 * أي اختلاف بيطلع في التقرير باسم القسم والقيمة المتوقعة والقيمة الفعلية.
 */
object DataIntegrityChecker {

    data class Issue(val area: String, val message: String)

    data class Report(
        val checksRun: Int,
        val issues: List<Issue>
    ) {
        val ok: Boolean get() = issues.isEmpty()
        val summary: String
            get() = if (ok) "كل الفحوصات نجحت ($checksRun فحص)"
            else "${issues.size} مشكلة من $checksRun فحص"
    }

    suspend fun run(container: AppContainer, today: LocalDate = LocalDate.now()): Report {
        val issues = mutableListOf<Issue>()
        var checks = 0

        fun check(area: String, ok: Boolean, message: String) {
            checks++
            if (!ok) issues.add(Issue(area, message))
        }

        // ---- المهام ----
        val tasks = container.taskRepo.all()
        val nowMillis = System.currentTimeMillis()
        val startOfToday = Dates.startOfToday()
        val stats = Metrics.taskStats(tasks, nowMillis, startOfToday)
        check("المهام", stats.total == tasks.size, "الإجمالي ${stats.total} مختلف عن عدد المهام ${tasks.size}")
        check("المهام", stats.done + stats.pending == stats.total, "المكتمل + المتبقي (${stats.done + stats.pending}) لا يساوي الإجمالي ${stats.total}")
        val expectedPercent = if (stats.total <= 0) 0 else ((stats.done * 100.0) / stats.total).roundToInt()
        check("المهام", stats.percent == expectedPercent, "نسبة الإنجاز ${stats.percent}% والمعادلة تعطي $expectedPercent%")
        val completedWithoutDate = tasks.count { it.isCompleted && it.completedAt == null }
        check("المهام", completedWithoutDate == 0, "$completedWithoutDate مهمة مكتملة من غير تاريخ إكمال")

        // ---- العادات ----
        val habits = container.habitRepo.allHabits()
        val logs = container.habitRepo.allLogs()
        val habitIds = habits.map { it.id }.toSet()
        val habitStats = Metrics.habitStats(habits, logs, Dates.epochDay())
        check("العادات", habitStats.done <= habitStats.total, "المنجز ${habitStats.done} أكبر من الإجمالي ${habitStats.total}")
        val manualHabitDone = logs.filter { it.epochDay == Dates.epochDay() && habitIds.contains(it.habitId) }
            .map { it.habitId }.distinct().size
        check("العادات", habitStats.done == manualHabitDone, "منجز اليوم ${habitStats.done} والمصدر يقول $manualHabitDone")
        val orphanLogs = logs.count { !habitIds.contains(it.habitId) }
        check("العادات", orphanLogs == 0, "$orphanLogs تسجيل عادة مربوط بعادة محذوفة")

        // ---- المال ----
        val range = monthRange()
        val transactions = container.financeRepo.allTransactions()
        val money = Metrics.moneyStats(transactions, range.first, range.second)
        val manualIncome = transactions.filter { it.date in range.first until range.second && it.type == FinanceRepository.INCOME }.sumOf { it.amount }
        val manualExpense = transactions.filter { it.date in range.first until range.second && it.type == FinanceRepository.EXPENSE }.sumOf { it.amount }
        check("المال", kotlin.math.abs(money.income - manualIncome) < 0.01, "الدخل ${money.income} والمصدر $manualIncome")
        check("المال", kotlin.math.abs(money.expense - manualExpense) < 0.01, "المصروف ${money.expense} والمصدر $manualExpense")
        check("المال", kotlin.math.abs(money.net - (manualIncome - manualExpense)) < 0.01, "الصافي ${money.net} لا يساوي الدخل − المصروف")
        val unknownTypes = transactions.count { it.type != FinanceRepository.INCOME && it.type != FinanceRepository.EXPENSE }
        check("المال", unknownTypes == 0, "$unknownTypes معاملة بنوع غير معروف")

        // ---- الوظائف والورديات ----
        val settings = runCatching { container.settings.settings.first() }
            .getOrDefault(com.mindy.app.data.prefs.AppSettings())
        val jobs = container.jobRepo.activeJobs()
        val missingSchedule = jobs.count { job ->
            com.mindy.app.util.JobScheduleResolver.schedule(job, settings.workSchedule).let { schedule ->
                schedule.enabled && schedule.days.isEmpty()
            }
        }
        check("الوظائف", missingSchedule == 0, "$missingSchedule وظيفة مفعّلة من غير أي يوم شغل")

        // ---- الأهداف ----
        val goals = container.goalRepo.all().filter { !it.isArchived }
        val work = container.workRepo.all()
        val remaining = Metrics.goalsRemaining(goals, tasks, work, logs, today)
        val manualRemaining = goals.count { goal ->
            !GoalProgress.isDone(Metrics.goalCurrent(goal, tasks, work, logs, today), goal.target)
        }
        check("الأهداف", remaining == manualRemaining, "الأهداف الباقية $remaining والمصدر يقول $manualRemaining")
        val negativeTargets = goals.count { it.target < 0 }
        check("الأهداف", negativeTargets == 0, "$negativeTargets هدف بهدف سالب")
        val manualGoals = goals.count { it.metric == GoalSchema.METRIC_MANUAL }
        check("الأهداف", manualGoals >= 0, "أهداف يدوية: $manualGoals")

        // ---- أيام الشغل المجدولة (أساس سلسلة الالتزام) ----
        val from = today.minusDays(29).toEpochDay()
        val to = today.toEpochDay()
        val scheduled = Metrics.workDaysScheduled(from, to, settings.workSchedule)
        val manualScheduled = if (!settings.workSchedule.enabled || settings.workSchedule.days.isEmpty()) 0 else {
            var count = 0
            var day = from
            while (day <= to) {
                if (settings.workSchedule.days.contains(LocalDate.ofEpochDay(day).dayOfWeek.value)) count++
                day++
            }
            count
        }
        check("أيام الشغل", scheduled == manualScheduled, "الأيام المجدولة $scheduled والمصدر يقول $manualScheduled")

        return Report(checksRun = checks, issues = issues)
    }
}
