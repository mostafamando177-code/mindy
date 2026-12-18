package com.mindy.app.data.repo

import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.util.DashboardCharts
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * قراءة أرقام الشاشة الرئيسية من قاعدة البيانات.
 *
 * الشاشة مابتحسبش حاجة بنفسها: المصروفات والسلف بيقروا من جداولهم في الشهر المطلوب،
 * والسلف ما بتدخلش في المصروفات، والدخل المتوقع مش بيتضاف لأي إجمالي.
 */
class DashboardRepository(private val db: MindyDatabase) {

    suspend fun expensesForMonth(month: YearMonth, zone: ZoneId = ZoneId.systemDefault()): List<TransactionEntity> {
        val from = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return db.transactionDao().between(from, to).filter { it.type == FinanceRepository.EXPENSE }
    }

    suspend fun advancesForMonth(month: YearMonth): List<WorkAdvanceEntity> =
        db.workAdvanceDao().betweenDays(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())

    /** لقطة رسم المصروفات + إجماليه، الاتنين من نفس السجلات فما يختلفوش. */
    suspend fun expenseChart(
        month: YearMonth,
        bucket: DashboardCharts.Bucket,
        zone: ZoneId = ZoneId.systemDefault()
    ): Pair<List<DashboardCharts.ExpensePoint>, Double> {
        val rows = expensesForMonth(month, zone)
        val points = DashboardCharts.expensePoints(month, bucket, rows, zone)
        return points to DashboardCharts.expenseTotalForMonth(month, rows, zone)
    }

    suspend fun advanceChart(
        month: YearMonth,
        bucket: DashboardCharts.Bucket = DashboardCharts.Bucket.DAY
    ): Pair<List<DashboardCharts.AdvancePoint>, Double> {
        val rows = advancesForMonth(month)
        val points = DashboardCharts.advancePoints(month, rows, bucket)
        return points to DashboardCharts.advancesTotal(points)
    }

    /** عمليات سلف فترة معروضة (يوم أو أسبوع) للكشف عند الضغط على العمود. */
    suspend fun advanceOperations(fromDay: Long, toDay: Long = fromDay): List<WorkAdvanceEntity> =
        db.workAdvanceDao().betweenDays(fromDay, toDay)

    /** آخر عشرة أيام حضور للوظيفة المختارة. */
    suspend fun lastTenDays(jobId: Long, today: LocalDate = LocalDate.now()): List<DashboardCharts.DayCell> =
        DashboardCharts.lastTenDays(db.workDao().all(), jobId, today)
}
