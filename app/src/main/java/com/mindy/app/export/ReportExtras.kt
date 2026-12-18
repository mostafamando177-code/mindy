package com.mindy.app.export

import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.DebtPaymentEntity
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.SavingsContributionEntity
import com.mindy.app.data.db.SavingsGoalEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.util.PayRules

/** حضور وغياب وراحة لكل وظيفة في الفترة. */
data class AttendanceRow(val jobName: String, val present: Int, val absent: Int, val rest: Int)

/** السلف: المبلغ الأصلي والمسدد والمتبقي لكل وظيفة في الفترة. */
data class AdvanceRow(val jobName: String, val original: Double, val repaid: Double, val outstanding: Double)

/** المرتب المتوقع لكل وظيفة في الفترة: أيام، أجر، سلف، صافي. */
data class JobPayReportRow(
    val name: String,
    val days: Int,
    val gross: Double,
    val advances: Double,
    val net: Double
)

/** هدف ادخار: المحصّل والمطلوب والنسبة. */
data class SavingsRow(val name: String, val saved: Double, val target: Double, val percent: Int)

/** دين واحد في تقرير الديون والتحصيل: الأصل والمسدد والمتبقي واللي اتحصّل منه في الفترة. */
data class DebtReportRow(
    val personName: String,
    val direction: String,
    val amount: Double,
    val paid: Double,
    val remaining: Double,
    val collectedInPeriod: Double,
    val isSettled: Boolean
)

/** نتيجة تقرير الديون والتحصيل: صفوف + إجمالي كل اتجاه على حدة. */
data class DebtCollectionReport(
    val rows: List<DebtReportRow> = emptyList(),
    val collectedFromOthersInPeriod: Double = 0.0,
    val paidToOthersInPeriod: Double = 0.0,
    val debtsCount: Int = 0
)

/** إجمالي فترة واحدة، بيستخدم في المقارنة الشهرية والسنوية. */
data class PeriodTotals(val label: String, val income: Double, val expense: Double) {
    val net: Double get() = PayRules.money(income - expense)
}

data class ComparisonBlock(
    val previous: PeriodTotals,
    val currentYear: PeriodTotals,
    val lastYear: PeriodTotals
)

/**
 * أرقام التقارير اللي البريف طالبها وما كانتش موجودة: الحضور والغياب، السلف والمرتبات،
 * الادخار والأهداف، والمقارنة الشهرية والسنوية. كلها من السجلات الحقيقية، ومفيش أي رقم تجريبي.
 */
data class ReportExtras(
    val attendance: List<AttendanceRow> = emptyList(),
    val advances: List<AdvanceRow> = emptyList(),
    val jobs: List<JobPayReportRow> = emptyList(),
    val savings: List<SavingsRow> = emptyList(),
    val savingsContributedInPeriod: Double = 0.0,
    val comparison: ComparisonBlock? = null,
    /** عدد الوظائف الموجودة، عشان الشاشة تفرّق بين "مفيش وظائف" و"وظائف بلا حركة". */
    val jobsCount: Int = 0,
    /** تقرير الديون والتحصيل: دين دين، والتحصيل اللي حصل في الفترة. */
    val debts: List<DebtReportRow> = emptyList(),
    /** فلوس حصّلتها من الناس في الفترة (ديون LENT) — مش نفس حاجة اللي سددته. */
    val collectedFromOthersInPeriod: Double = 0.0,
    /** فلوس سددتها أنا في ديوسي (ديون BORROWED) — بتتحسب لوحدها ومابتتجمعش مع التحصيل. */
    val paidToOthersInPeriod: Double = 0.0,
    val debtsCount: Int = 0
)

object ReportExtrasBuilder {

    fun attendance(
        entries: List<WorkEntryEntity>,
        jobs: List<JobEntity>,
        fromDay: Long,
        toDay: Long
    ): List<AttendanceRow> = jobs.mapNotNull { job ->
        val ofJob = entries.filter { it.jobId == job.id && it.epochDay in fromDay..toDay }
        val row = AttendanceRow(
            jobName = job.name,
            present = ofJob.count { !it.isRest && !it.isAbsent },
            absent = ofJob.count { it.isAbsent },
            rest = ofJob.count { it.isRest }
        )
        // وظيفة بلا أي تسجيل في الفترة ما بتاخدش صف فاضي.
        if (row.present + row.absent + row.rest == 0) null else row
    }

    fun advances(
        advances: List<WorkAdvanceEntity>,
        jobs: List<JobEntity>,
        fromDay: Long,
        toDay: Long
    ): List<AdvanceRow> = jobs.mapNotNull { job ->
        val ofJob = advances.filter { it.jobId == job.id && it.epochDay in fromDay..toDay }
        val original = PayRules.money(ofJob.sumOf { it.amount })
        val repaid = PayRules.money(ofJob.sumOf { it.repaidAmount })
        val row = AdvanceRow(
            jobName = job.name,
            original = original,
            repaid = repaid,
            outstanding = PayRules.money((original - repaid).coerceAtLeast(0.0))
        )
        // سلفة صفر على وظيفة مش حركة، فالصف بيتشال.
        if (row.original == 0.0 && row.repaid == 0.0 && row.outstanding == 0.0) null else row
    }

    fun jobs(
        entries: List<WorkEntryEntity>,
        advances: List<WorkAdvanceEntity>,
        jobs: List<JobEntity>,
        fromDay: Long,
        toDay: Long
    ): List<JobPayReportRow> = jobs.mapNotNull { job ->
        val present = entries.filter { it.jobId == job.id && it.epochDay in fromDay..toDay && !it.isRest && !it.isAbsent }
        val gross = PayRules.money(present.sumOf { it.dayRate })
        val advancesTotal = PayRules.money(
            advances.filter { it.jobId == job.id && it.epochDay in fromDay..toDay }.sumOf { it.amount }
        )
        val row = JobPayReportRow(
            name = job.name,
            days = present.size,
            gross = gross,
            advances = advancesTotal,
            net = PayRules.money((gross - advancesTotal).coerceAtLeast(0.0))
        )
        // مرتب صفر وأيام صفر وسلف صفر: مفيش حركة، فالصف بيتشال.
        if (row.days == 0 && row.gross == 0.0 && row.advances == 0.0 && row.net == 0.0) null else row
    }

    fun savings(
        goals: List<SavingsGoalEntity>,
        contributions: List<SavingsContributionEntity>,
        fromMillis: Long,
        toMillis: Long
    ): Pair<List<SavingsRow>, Double> {
        val rows = goals.map { goal ->
            SavingsRow(
                name = goal.name,
                saved = PayRules.money(goal.savedAmount),
                target = PayRules.money(goal.targetAmount),
                percent = SavingsRepositoryPercent.of(goal.savedAmount, goal.targetAmount)
            )
        }
        val contributed = PayRules.money(
            contributions.filter { !it.reversed && it.at in fromMillis..toMillis }.sumOf { it.amount }
        )
        return rows to contributed
    }

    /** إجمالي دخل ومصروف لمدى زمني من نفس صفوف الحركات. */
    /**
     * تقرير الديون والتحصيل: كل دين لسه مفتوح، وكل دين اتحصّل منه في الفترة.
     * الدين المسدد قبل الفترة وما اتحصّلش منه حاجة فيها ما بياخدش صف،
     * والتحصيل بيتحسب من الدفعات نفسها مش من إجمالي الدين.
     */
    fun debts(
        debts: List<DebtEntity>,
        payments: List<DebtPaymentEntity>,
        fromMillis: Long,
        toMillis: Long
    ): DebtCollectionReport {
        val inPeriod = payments.filter { it.date in fromMillis..toMillis }
        val collectedByDebt = inPeriod.groupBy { it.debtId }.mapValues { entry ->
            PayRules.money(entry.value.sumOf { it.amount })
        }
        val rows = debts.mapNotNull { debt ->
            val paid = PayRules.money(debt.paidAmount.coerceAtMost(debt.amount).coerceAtLeast(0.0))
            val remaining = PayRules.money((debt.amount - paid).coerceAtLeast(0.0))
            val collected = collectedByDebt[debt.id] ?: 0.0
            val open = !debt.isSettled && remaining > 0.0
            if (!open && collected <= 0.0) return@mapNotNull null
            DebtReportRow(
                personName = debt.personName,
                direction = debt.direction,
                amount = PayRules.money(debt.amount),
                paid = paid,
                remaining = remaining,
                collectedInPeriod = collected,
                isSettled = debt.isSettled || remaining <= 0.0
            )
        }.sortedWith(compareByDescending<DebtReportRow> { it.remaining }.thenByDescending { it.collectedInPeriod })
        // الاتجاهين بيتجمعوا لوحدهم: تحصيل من الناس ≠ سداد لديوني.
        val lentIds = debts.filter { it.direction == FinanceRepository.LENT }.map { it.id }.toSet()
        val borrowedIds = debts.filter { it.direction == FinanceRepository.BORROWED }.map { it.id }.toSet()
        val fromOthers = PayRules.money(inPeriod.filter { it.debtId in lentIds }.sumOf { it.amount })
        val toOthers = PayRules.money(inPeriod.filter { it.debtId in borrowedIds }.sumOf { it.amount })
        return DebtCollectionReport(
            rows = rows,
            collectedFromOthersInPeriod = fromOthers,
            paidToOthersInPeriod = toOthers,
            debtsCount = debts.size
        )
    }

    fun totals(
        label: String,
        transactions: List<TransactionEntity>,
        fromMillis: Long,
        toMillis: Long
    ): PeriodTotals {
        val inRange = transactions.filter { it.date in fromMillis..toMillis }
        val income = PayRules.money(
            inRange.filter { it.type == FinanceRepository.INCOME }.sumOf { it.amount }
        )
        val expense = PayRules.money(
            inRange.filter { it.type == FinanceRepository.EXPENSE }.sumOf { it.amount }
        )
        return PeriodTotals(label = label, income = income, expense = expense)
    }
}

/** نسبة التقدّم في هدف الادخار، محصورة بين 0 و100. */
object SavingsRepositoryPercent {
    fun of(saved: Double, target: Double): Int =
        if (target <= 0.0) 0 else ((saved / target) * 100).toInt().coerceIn(0, 100)
}

/**
 * تصدير CSV: قسم لكل جزء من التقرير، بعناوين عربية والقيم كأرقام خام،
 * فالمستخدم يفتحه في أي جدول. مفيش أي شبكة ولا مكتبة خارجية.
 */
object CsvExporter {

    fun build(data: ReportData, extras: ReportExtras): String {
        val sb = StringBuilder()
        fun row(vararg cells: String) {
            sb.append(cells.joinToString(",") { cell ->
                if (cell.contains(',') || cell.contains('"') || cell.contains('\n')) {
                    "\"" + cell.replace("\"", "\"\"") + "\""
                } else {
                    cell
                }
            })
            sb.append("\r\n")
        }

        row("تقرير MINDY", data.periodLabel, data.fromLabel, data.toLabel)
        row("العملة", data.currency)
        row()
        row("الملخص المالي")
        row("البند", "القيمة")
        row("الدخل", num(data.income))
        row("المصروفات", num(data.expense))
        row("الصافي", num(data.balance))
        row()
        row("المصروفات حسب التصنيف")
        row("التصنيف", "المبلغ")
        data.expenseByCategory.forEach { row(it.category, num(it.amount)) }
        row()
        row("الحضور والغياب")
        row("الوظيفة", "حضور", "غياب", "راحة")
        extras.attendance.forEach { row(it.jobName, it.present.toString(), it.absent.toString(), it.rest.toString()) }
        row()
        row("السلف")
        row("الوظيفة", "الأصلي", "المسدد", "المتبقي")
        extras.advances.forEach { row(it.jobName, num(it.original), num(it.repaid), num(it.outstanding)) }
        row()
        row("المرتبات")
        row("الوظيفة", "أيام", "الأجر", "السلف", "الصافي")
        extras.jobs.forEach { row(it.name, it.days.toString(), num(it.gross), num(it.advances), num(it.net)) }
        row()
        row("الادخار والأهداف")
        row("الهدف", "المحصّل", "المطلوب", "النسبة")
        extras.savings.forEach { row(it.name, num(it.saved), num(it.target), "${it.percent}%") }
        row()
        row("الديون والتحصيل")
        row("الاسم", "الاتجاه", "الأصل", "المسدد", "المتبقي", "تحصيل الفترة")
        extras.debts.forEach { row(it.personName, it.direction, num(it.amount), num(it.paid), num(it.remaining), num(it.collectedInPeriod)) }
        row("تحصيل من الناس في الفترة", num(extras.collectedFromOthersInPeriod))
        row("سداد لديوني في الفترة", num(extras.paidToOthersInPeriod))
        row("المساهمات في الفترة", num(extras.savingsContributedInPeriod))
        row()
        extras.comparison?.let { comparison ->
            row("المقارنة")
            row("الفترة", "الدخل", "المصروفات", "الصافي")
            listOf(comparison.previous, comparison.currentYear, comparison.lastYear).forEach {
                row(it.label, num(it.income), num(it.expense), num(it.net))
            }
            row()
        }
        row("المهام والتركيز")
        row("مكتملة", data.tasksCompleted.toString())
        row("متبقية", data.tasksPending.toString())
        row("متأخرة", data.tasksOverdue.toString())
        row("دقائق التركيز", data.focusMinutes.toString())
        row()
        row("العادات")
        row("العادة", "أيام", "المستهدف", "النسبة", "السلسلة")
        data.habits.forEach { row(it.name, it.doneDays.toString(), it.targetDays.toString(), "${it.ratePercent}%", it.streak.toString()) }
        return sb.toString()
    }

    private fun num(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString() else String.format("%.2f", value)
}
