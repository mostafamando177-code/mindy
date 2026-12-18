package com.mindy.app.export

import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.util.Money

/**
 * أوراق Excel للتقرير. القاعدة: كل مبلغ وكل عدد بيتكتب كخلية رقم حقيقية (تتجمع وتتفرز)،
 * والعناوين والملاحظات وأسماء الأشخاص بتفضل نص.
 */
object ReportXlsx {

    private fun t(value: String) = XlsxWriter.Cell.Text(value)
    private fun n(value: Double) = XlsxWriter.Cell.Number(value)
    private fun n(value: Int) = XlsxWriter.Cell.Number(value.toDouble())
    private fun n(value: Long) = XlsxWriter.Cell.Number(value.toDouble())

    fun sheets(report: ReportData, extras: ReportExtras = ReportExtras()): List<XlsxWriter.Sheet> {
        val summary = mutableListOf<List<XlsxWriter.Cell>>()
        summary.add(listOf(t("تقرير MINDY"), t(report.periodLabel)))
        summary.add(listOf(t("الفترة"), t("${report.fromLabel} - ${report.toLabel}")))
        summary.add(listOf(t("تاريخ الإنشاء"), t(com.mindy.app.util.Dates.formatDateTime(report.generatedAt))))
        summary.add(listOf(t("العملة"), t(report.currency)))
        summary.add(emptyList())
        summary.add(listOf(t("البند"), t("القيمة")))
        summary.add(listOf(t("إجمالي الدخل"), n(report.income)))
        summary.add(listOf(t("إجمالي المصروفات"), n(report.expense)))
        summary.add(listOf(t("صافي الرصيد"), n(report.balance)))
        summary.add(listOf(t("مهام مكتملة في الفترة"), n(report.tasksCompleted)))
        summary.add(listOf(t("مهام متبقية"), n(report.tasksPending)))
        summary.add(listOf(t("مهام متأخرة"), n(report.tasksOverdue)))
        summary.add(listOf(t("دقائق التركيز"), n(report.focusMinutes)))
        summary.add(listOf(t("مستحق لي"), n(report.debtsLentRemaining)))
        summary.add(listOf(t("مستحق عليّ"), n(report.debtsBorrowedRemaining)))

        val expenses = mutableListOf<List<XlsxWriter.Cell>>()
        expenses.add(listOf(t("التصنيف"), t("المبلغ")))
        report.expenseByCategory.forEach { expenses.add(listOf(t(it.category), n(it.amount))) }
        expenses.add(listOf(t("الإجمالي"), n(report.expense)))

        val incomes = mutableListOf<List<XlsxWriter.Cell>>()
        incomes.add(listOf(t("التصنيف"), t("المبلغ")))
        report.incomeByCategory.forEach { incomes.add(listOf(t(it.category), n(it.amount))) }
        incomes.add(listOf(t("الإجمالي"), n(report.income)))

        val habits = mutableListOf<List<XlsxWriter.Cell>>()
        habits.add(listOf(t("العادة"), t("أيام الإنجاز"), t("المستهدف"), t("النسبة %"), t("السلسلة")))
        report.habits.forEach { habit ->
            habits.add(
                listOf(t(habit.name), n(habit.doneDays), n(habit.targetDays), n(habit.ratePercent), n(habit.streak))
            )
        }

        val attendance = mutableListOf<List<XlsxWriter.Cell>>()
        attendance.add(listOf(t("الوظيفة"), t("حضور"), t("غياب"), t("راحة")))
        extras.attendance.forEach {
            attendance.add(listOf(t(it.jobName), n(it.present), n(it.absent), n(it.rest)))
        }

        val advances = mutableListOf<List<XlsxWriter.Cell>>()
        advances.add(listOf(t("الوظيفة"), t("الأصلي"), t("المسدد"), t("المتبقي")))
        extras.advances.forEach {
            advances.add(listOf(t(it.jobName), n(it.original), n(it.repaid), n(it.outstanding)))
        }

        val jobs = mutableListOf<List<XlsxWriter.Cell>>()
        jobs.add(listOf(t("الوظيفة"), t("أيام"), t("الأجر"), t("السلف"), t("الصافي")))
        extras.jobs.forEach {
            jobs.add(listOf(t(it.name), n(it.days), n(it.gross), n(it.advances), n(it.net)))
        }

        val savings = mutableListOf<List<XlsxWriter.Cell>>()
        savings.add(listOf(t("الهدف"), t("المحصّل"), t("المطلوب"), t("النسبة %")))
        extras.savings.forEach { savings.add(listOf(t(it.name), n(it.saved), n(it.target), n(it.percent))) }
        savings.add(listOf(t("مساهمات الفترة"), n(extras.savingsContributedInPeriod)))

        val debts = mutableListOf<List<XlsxWriter.Cell>>()
        debts.add(listOf(t("الاسم"), t("الاتجاه"), t("الأصل"), t("المسدد"), t("المتبقي"), t("حركة الفترة")))
        extras.debts.forEach {
            debts.add(
                listOf(
                    t(it.personName),
                    t(if (it.direction == FinanceRepository.LENT) "مستحق لي" else "مستحق عليّ"),
                    n(it.amount), n(it.paid), n(it.remaining), n(it.collectedInPeriod)
                )
            )
        }
        debts.add(listOf(t("تحصيل من الناس في الفترة"), n(extras.collectedFromOthersInPeriod)))
        debts.add(listOf(t("سداد لديوني في الفترة"), n(extras.paidToOthersInPeriod)))

        val comparison = mutableListOf<List<XlsxWriter.Cell>>()
        comparison.add(listOf(t("الفترة"), t("الدخل"), t("المصروفات"), t("الصافي")))
        extras.comparison?.let { block ->
            listOf(block.previous, block.currentYear, block.lastYear).forEach {
                comparison.add(listOf(t(it.label), n(it.income), n(it.expense), n(it.net)))
            }
        }

        return listOf(
            XlsxWriter.Sheet("ملخص", summary),
            XlsxWriter.Sheet("المصروفات", expenses),
            XlsxWriter.Sheet("الدخل", incomes),
            XlsxWriter.Sheet("العادات", habits),
            XlsxWriter.Sheet("الحضور والغياب", attendance),
            XlsxWriter.Sheet("السلف", advances),
            XlsxWriter.Sheet("المرتبات", jobs),
            XlsxWriter.Sheet("الادخار", savings),
            XlsxWriter.Sheet("الديون والتحصيل", debts),
            XlsxWriter.Sheet("المقارنة", comparison)
        )
    }
}
