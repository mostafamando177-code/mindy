package com.mindy.app.util

import com.mindy.app.data.db.GoalEntity
import com.mindy.app.data.db.GoalSchema
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.HabitLogEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.data.repo.FinanceRepository
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * محرك الحسابات المركزي: كل مؤشر بيتحسب هنا مرة واحدة، وكل الشاشات والودجت
 * والتقارير والرادار بيقروا نفس النتيجة. ممنوع أي شاشة تحسب نفس المؤشر بطريقتها.
 *
 * الدوال نقيّة (بتاخد البيانات وترجع الأرقام) عشان تتختبر لوحدها، والقراءة من قاعدة
 * البيانات تفضل مسؤولية المستدعي.
 */
object Metrics {

    /** إحصائيات المهام: الإجمالي، المكتمل، المتبقي، المتأخر، والمكتمل النهاردة. */
    data class TaskStats(
        val total: Int,
        val done: Int,
        val pending: Int,
        val overdue: Int,
        val doneToday: Int
    ) {
        /** نسبة الإنجاز ٠..١٠٠ — نفس المعادلة في كل مكان. */
        val percent: Int get() = if (total <= 0) 0 else ((done * 100.0) / total).roundToInt()
    }

    fun taskStats(tasks: List<TaskEntity>, nowMillis: Long, startOfTodayMillis: Long): TaskStats {
        var done = 0
        var pending = 0
        var overdue = 0
        var doneToday = 0
        tasks.forEach { task ->
            if (task.isCompleted) {
                done++
                if ((task.completedAt ?: 0L) >= startOfTodayMillis) doneToday++
            } else {
                pending++
                val due = task.dueAt
                if (due != null && due < nowMillis) overdue++
            }
        }
        return TaskStats(total = tasks.size, done = done, pending = pending, overdue = overdue, doneToday = doneToday)
    }

    /** إحصائيات عادات يوم واحد: المنجز من الإجمالي. */
    data class HabitStats(val done: Int, val total: Int) {
        val percent: Int get() = if (total <= 0) 0 else ((done * 100.0) / total).roundToInt()
    }

    fun habitStats(habits: List<HabitEntity>, logs: List<HabitLogEntity>, epochDay: Long): HabitStats {
        val doneIds = logs.filter { it.epochDay == epochDay }.map { it.habitId }.toSet()
        return HabitStats(done = habits.count { doneIds.contains(it.id) }, total = habits.size)
    }

    /** المال في فترة: الدخل والمصروف والصافي — معادلة واحدة للرئيسية والتقارير والرادار والودجت. */
    data class MoneyStats(val income: Double, val expense: Double) {
        val net: Double get() = income - expense
    }

    fun moneyStats(transactions: List<TransactionEntity>, fromMillis: Long, toMillis: Long): MoneyStats {
        val inRange = transactions.filter { it.date in fromMillis until toMillis }
        val income = inRange.filter { it.type == FinanceRepository.INCOME }.sumOf { it.amount }
        val expense = inRange.filter { it.type == FinanceRepository.EXPENSE }.sumOf { it.amount }
        return MoneyStats(income = income, expense = expense)
    }

    /**
     * القيمة الحالية للهدف من البيانات الفعلية — نفس الدالة اللي شاشة الأهداف بتستخدمها،
     * فمفيش رقمين مختلفين لنفس الهدف بين الشاشة والودجت.
     */
    fun goalCurrent(
        goal: GoalEntity,
        tasks: List<TaskEntity>,
        work: List<WorkEntryEntity>,
        habitLogs: List<HabitLogEntity>,
        today: LocalDate = LocalDate.now()
    ): Int {
        val window = GoalProgress.window(goal.period, today)
        return when (goal.metric) {
            GoalSchema.METRIC_TASKS -> tasks.count {
                it.isCompleted && it.completedAt != null &&
                    it.completedAt in window.fromMillis..window.toMillis
            }
            GoalSchema.METRIC_WORK_DAYS -> work.filter {
                !it.isRest && !it.isAbsent && it.epochDay in window.fromDay..window.toDay
            }.map { it.epochDay }.distinct().size
            GoalSchema.METRIC_HABITS -> habitLogs.count { it.epochDay in window.fromDay..window.toDay }
            else -> goal.manualValue
        }
    }

    /** الأهداف اللي لسه ما وصلتش لهدفها — الرقم اللي بيتعرض في تقرير الودجت. */
    fun goalsRemaining(
        goals: List<GoalEntity>,
        tasks: List<TaskEntity>,
        work: List<WorkEntryEntity>,
        habitLogs: List<HabitLogEntity>,
        today: LocalDate = LocalDate.now()
    ): Int = goals.count { goal ->
        !GoalProgress.isDone(goalCurrent(goal, tasks, work, habitLogs, today), goal.target)
    }

    /** أيام الشغل المجدولة في مدى أيام: صفر لو الجدول موقوف، وإلا بنعد أيام الجدول. */
    fun workDaysScheduled(fromEpochDay: Long, toEpochDay: Long, schedule: WorkSchedule): Int {
        if (!schedule.enabled || schedule.days.isEmpty() || toEpochDay < fromEpochDay) return 0
        var count = 0
        var day = fromEpochDay
        while (day <= toEpochDay) {
            if (schedule.days.contains(LocalDate.ofEpochDay(day).dayOfWeek.value)) count++
            day++
        }
        return count
    }
}
