package com.mindy.app

import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.HabitLogEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.export.ReportBuilder
import com.mindy.app.export.ReportPeriod
import com.mindy.app.util.Dates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportBuilderTest {

    @Test
    fun sumsIncomeAndExpenseWithinPeriod() {
        val now = Dates.startOfToday()
        val transactions = listOf(
            TransactionEntity(type = "INCOME", amount = 1000.0, category = "راتب", date = now + 1000),
            TransactionEntity(type = "EXPENSE", amount = 250.0, category = "طعام", date = now + 2000),
            TransactionEntity(type = "EXPENSE", amount = 50.0, category = "مواصلات", date = now + 3000)
        )
        val report = ReportBuilder.build(
            period = ReportPeriod.DAY,
            from = Dates.startOfToday(),
            to = Dates.endOfDay(),
            transactions = transactions,
            tasks = listOf(TaskEntity(title = "أ", isCompleted = true, completedAt = now + 500)),
            habits = listOf(HabitEntity(id = 1, name = "قراءة")),
            habitLogs = listOf(HabitLogEntity(habitId = 1, epochDay = Dates.epochDay())),
            debts = listOf(
                DebtEntity(personName = "أحمد", direction = "LENT", amount = 300.0, paidAmount = 100.0, date = now)
            ),
            sessions = emptyList(),
            currency = "ج.م",
            now = now + 10_000
        )
        assertEquals(1000.0, report.income, 0.0001)
        assertEquals(300.0, report.expense, 0.0001)
        assertEquals(700.0, report.balance, 0.0001)
        assertEquals(1, report.tasksCompleted)
        assertEquals(200.0, report.debtsLentRemaining, 0.0001)
        assertEquals(2, report.expenseByCategory.size)
        assertEquals("طعام", report.expenseByCategory[0].category)
        assertEquals(1, report.habits.size)
        assertEquals(100, report.habits[0].ratePercent)
    }

    @Test
    fun excludesTransactionsOutsidePeriod() {
        val old = Dates.startOfToday() - 10L * 86_400_000L
        val report = ReportBuilder.build(
            period = ReportPeriod.DAY,
            from = Dates.startOfToday(),
            to = Dates.endOfDay(),
            transactions = listOf(
                TransactionEntity(type = "EXPENSE", amount = 999.0, category = "قديم", date = old)
            ),
            tasks = emptyList(),
            habits = emptyList(),
            habitLogs = emptyList(),
            debts = emptyList(),
            sessions = emptyList(),
            currency = "ج.م"
        )
        assertEquals(0.0, report.expense, 0.0001)
        assertTrue(report.expenseByCategory.isEmpty())
    }

    @Test
    fun streakCountsConsecutiveDaysEndingToday() {
        val today = Dates.epochDay()
        val days = setOf(today, today - 1, today - 2, today - 4)
        assertEquals(3, ReportBuilder.streakOf(days))
        assertEquals(0, ReportBuilder.streakOf(emptySet()))
    }
}
