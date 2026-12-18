package com.mindy.app.export

import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.FocusSessionEntity
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.HabitLogEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.util.Dates
import java.time.LocalDate

enum class ReportPeriod(val label: String) {
    DAY("يومي"),
    WEEK("أسبوعي"),
    MONTH("شهري"),

    /** فترة يختارها المستخدم من/إلى؛ مداها بيتحسب في الـ view model. */
    CUSTOM("مخصص")
}

data class CategoryAmount(val category: String, val amount: Double)

data class DayAmount(val epochDay: Long, val amount: Double)

data class HabitReport(
    val name: String,
    val doneDays: Int,
    val targetDays: Int,
    val ratePercent: Int,
    val streak: Int
)

data class ReportData(
    val periodLabel: String,
    val fromLabel: String,
    val toLabel: String,
    val generatedAt: Long,
    val currency: String,
    val income: Double,
    val expense: Double,
    val expenseByCategory: List<CategoryAmount>,
    val expenseByDay: List<DayAmount>,
    val incomeByCategory: List<CategoryAmount>,
    val tasksCompleted: Int,
    val tasksPending: Int,
    val tasksOverdue: Int,
    val habits: List<HabitReport>,
    val focusMinutes: Long,
    val debtsLentRemaining: Double,
    val debtsBorrowedRemaining: Double
) {
    val balance: Double get() = income - expense
}

object ReportBuilder {

    fun rangeFor(period: ReportPeriod, reference: LocalDate = LocalDate.now()): Pair<Long, Long> =
        when (period) {
            ReportPeriod.DAY -> Dates.startOfDay(reference) to Dates.endOfDay(reference)
            ReportPeriod.WEEK -> {
                val start = Dates.startOfWeek(reference)
                Dates.toMillis(start) to Dates.endOfDay(start.plusDays(6))
            }
            ReportPeriod.MONTH -> {
                val ym = java.time.YearMonth.from(reference)
                Dates.toMillis(ym.atDay(1)) to Dates.endOfDay(ym.atEndOfMonth())
            }
            // الفترة المخصصة مداها جاي من الـ view model، فمفيش مدى افتراضي هنا.
            ReportPeriod.CUSTOM -> Dates.startOfDay(reference) to Dates.endOfDay(reference)
        }

    /**
     * مدى الفترة المخصصة: من بداية يوم "من" لآخر لحظة في يوم "إلى".
     * لو المستخدم عكسهم بنرتّبهم بدل ما نرجّع مدى فاضي.
     */
    fun customRange(from: LocalDate, to: LocalDate): Pair<Long, Long> {
        val start = minOf(from, to)
        val end = maxOf(from, to)
        return Dates.toMillis(start) to Dates.endOfDay(end)
    }

    /**
     * عنوان الفترة المختصر لشاشة التقارير: «شهري • 1–31 ديسمبر 2026»،
     * ولو الفترة في شهرين مختلفين بيتكتب الشهرين، ولو في سنتين بيتكتبوا كاملين.
     */
    fun compactRangeLabel(from: LocalDate, to: LocalDate): String {
        val month = java.time.format.DateTimeFormatter.ofPattern("MMMM", java.util.Locale.forLanguageTag("ar-EG"))
        val start = minOf(from, to)
        val end = maxOf(from, to)
        return when {
            start.year != end.year ->
                "${start.dayOfMonth} ${start.format(month)} ${start.year} – ${end.dayOfMonth} ${end.format(month)} ${end.year}"
            start.monthValue != end.monthValue ->
                "${start.dayOfMonth} ${start.format(month)} – ${end.dayOfMonth} ${end.format(month)} ${end.year}"
            start.dayOfMonth == end.dayOfMonth -> "${start.dayOfMonth} ${end.format(month)} ${end.year}"
            else -> "${start.dayOfMonth}–${end.dayOfMonth} ${end.format(month)} ${end.year}"
        }
    }

    fun build(
        period: ReportPeriod,
        from: Long,
        to: Long,
        transactions: List<TransactionEntity>,
        tasks: List<TaskEntity>,
        habits: List<HabitEntity>,
        habitLogs: List<HabitLogEntity>,
        debts: List<DebtEntity>,
        sessions: List<FocusSessionEntity>,
        currency: String,
        now: Long = System.currentTimeMillis()
    ): ReportData {
        val inPeriod = transactions.filter { it.date in from..to }
        val income = inPeriod.filter { it.type == FinanceRepository.INCOME }.sumOf { it.amount }
        val expense = inPeriod.filter { it.type == FinanceRepository.EXPENSE }.sumOf { it.amount }

        val expenseByCategory = inPeriod
            .filter { it.type == FinanceRepository.EXPENSE }
            .groupBy { it.category }
            .map { CategoryAmount(it.key, it.value.sumOf { item -> item.amount }) }
            .sortedByDescending { it.amount }

        val expenseByDay = inPeriod
            .filter { it.type == FinanceRepository.EXPENSE }
            .groupBy { Dates.epochDay(Dates.toLocalDate(it.date)) }
            .map { DayAmount(it.key, it.value.sumOf { entry -> entry.amount }) }
            .sortedBy { it.epochDay }

        val incomeByCategory = inPeriod
            .filter { it.type == FinanceRepository.INCOME }
            .groupBy { it.category }
            .map { CategoryAmount(it.key, it.value.sumOf { item -> item.amount }) }
            .sortedByDescending { it.amount }

        val completedInPeriod = tasks.count {
            it.isCompleted && it.completedAt != null && it.completedAt in from..to
        }
        val pending = tasks.count { !it.isCompleted }
        val overdue = tasks.count {
            !it.isCompleted && it.dueAt != null && it.dueAt < now
        }

        val daysInPeriod = ((to - from) / 86_400_000L).toInt().coerceAtLeast(1)
        val fromEpoch = Dates.epochDay(Dates.toLocalDate(from))
        val toEpoch = Dates.epochDay(Dates.toLocalDate(to))

        val habitReports = habits.map { habit ->
            val logs = habitLogs.filter { it.habitId == habit.id && it.epochDay in fromEpoch..toEpoch }
            val target = if (habit.frequency == "WEEKLY") {
                when (period) {
                    ReportPeriod.DAY -> 1
                    ReportPeriod.WEEK -> habit.targetPerWeek
                    ReportPeriod.MONTH -> habit.targetPerWeek * 4
                    // الفترة المخصصة: المستهدف الأسبوعي موزّع على عدد أيام الفترة.
                    ReportPeriod.CUSTOM -> ((habit.targetPerWeek.toDouble() / 7.0) * daysInPeriod).toInt()
                        .coerceAtLeast(1)
                }
            } else {
                daysInPeriod
            }
            val done = logs.map { it.epochDay }.distinct().size
            val rate = if (target <= 0) 0 else ((done * 100) / target).coerceIn(0, 100)
            HabitReport(
                name = habit.name,
                doneDays = done,
                targetDays = target,
                ratePercent = rate,
                streak = streakOf(logs.map { it.epochDay }.toSet())
            )
        }

        val focusSeconds = sessions
            .filter { it.startedAt in from..to && it.type != "BREAK" }
            .sumOf { it.actualSeconds.toLong() }

        val lentRemaining = debts
            .filter { it.direction == FinanceRepository.LENT && !it.isSettled }
            .sumOf { (it.amount - it.paidAmount).coerceAtLeast(0.0) }
        val borrowedRemaining = debts
            .filter { it.direction == FinanceRepository.BORROWED && !it.isSettled }
            .sumOf { (it.amount - it.paidAmount).coerceAtLeast(0.0) }

        return ReportData(
            periodLabel = period.label,
            fromLabel = Dates.formatDate(from),
            toLabel = Dates.formatDate(to),
            generatedAt = now,
            currency = currency,
            income = income,
            expense = expense,
            expenseByCategory = expenseByCategory,
            expenseByDay = expenseByDay,
            incomeByCategory = incomeByCategory,
            tasksCompleted = completedInPeriod,
            tasksPending = pending,
            tasksOverdue = overdue,
            habits = habitReports,
            focusMinutes = focusSeconds / 60,
            debtsLentRemaining = lentRemaining,
            debtsBorrowedRemaining = borrowedRemaining
        )
    }

    fun streakOf(days: Set<Long>): Int {
        if (days.isEmpty()) return 0
        var streak = 0
        var cursor = Dates.epochDay()
        if (!days.contains(cursor)) {
            cursor -= 1
            if (!days.contains(cursor)) return 0
        }
        while (days.contains(cursor)) {
            streak++
            cursor--
        }
        return streak
    }
}
