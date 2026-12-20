package com.mindy.app

import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.HabitLogEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.util.Metrics
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** محرك الحسابات المركزي: نفس المدخلات لازم تطلع نفس الأرقام في كل الشاشات. */
class MetricsTest {

    private val now = 1_000_000_000_000L
    private val startOfToday = now - 60_000L

    private fun task(done: Boolean = false, due: Long? = null, completedAt: Long? = null) =
        TaskEntity(title = "م", dueAt = due, isCompleted = done, completedAt = completedAt)

    @Test
    fun taskStatsCountsPendingDoneOverdueAndToday() {
        val tasks = listOf(
            task(done = true, completedAt = now - 1000),
            task(done = true, completedAt = now - 5 * 86_400_000L),
            task(done = false, due = now - 10_000),
            task(done = false, due = now + 10_000),
            task(done = false)
        )
        val stats = Metrics.taskStats(tasks, now, startOfToday)
        assertEquals(5, stats.total)
        assertEquals(2, stats.done)
        assertEquals(3, stats.pending)
        assertEquals(1, stats.overdue)
        assertEquals(1, stats.doneToday)
        assertEquals(40, stats.percent)
    }

    @Test
    fun emptyTaskListHasZeroPercent() {
        val stats = Metrics.taskStats(emptyList(), now, startOfToday)
        assertEquals(0, stats.percent)
        assertEquals(0, stats.total)
    }

    @Test
    fun habitStatsCountsTheDayOnly() {
        val habits = listOf(HabitEntity(id = 1, name = "قراءة"), HabitEntity(id = 2, name = "مشي"))
        val logs = listOf(
            HabitLogEntity(habitId = 1, epochDay = 100),
            HabitLogEntity(habitId = 2, epochDay = 99)
        )
        val stats = Metrics.habitStats(habits, logs, epochDay = 100)
        assertEquals(1, stats.done)
        assertEquals(2, stats.total)
        assertEquals(50, stats.percent)
    }

    @Test
    fun moneyStatsUsesOneFormulaForIncomeExpenseAndNet() {
        val tx = listOf(
            TransactionEntity(type = FinanceRepository.INCOME, amount = 3200.0, category = "دخل", date = 500),
            TransactionEntity(type = FinanceRepository.EXPENSE, amount = 1530.0, category = "مصروف", date = 600),
            TransactionEntity(type = FinanceRepository.EXPENSE, amount = 999.0, category = "مصروف", date = 5000)
        )
        val stats = Metrics.moneyStats(tx, fromMillis = 0, toMillis = 1000)
        assertEquals(3200.0, stats.income, 0.001)
        assertEquals(1530.0, stats.expense, 0.001)
        assertEquals(1670.0, stats.net, 0.001)
    }

    @Test
    fun workDaysScheduledCountsOnlyTheScheduleDays() {
        // الشغل من السبت للخميس: الجمعة بس خارج الجدول.
        val schedule = WorkSchedule(enabled = true, days = setOf(1, 2, 3, 4, 6, 7))
        val from = LocalDate.of(2026, 12, 14).toEpochDay() // الاثنين
        val to = LocalDate.of(2026, 12, 20).toEpochDay()   // الأحد
        assertEquals(6, Metrics.workDaysScheduled(from, to, schedule))
        assertEquals(0, Metrics.workDaysScheduled(from, to, schedule.copy(enabled = false)))
    }
}
