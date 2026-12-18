package com.mindy.app

import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.util.DashboardCharts
import com.mindy.app.util.StreakMilestones
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * أرقام الرئيسية: المصروفات والسلف من سجلاتهم، بلا ازدواج، والفترات اليومية والأسبوعية،
 * وحالات أيام الحضور، ومستويات الإنجاز.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class DashboardChartsTest {

    private val container get() = MindyApp.instance.container
    private val zone = ZoneId.systemDefault()

    private fun millis(date: String): Long =
        LocalDate.parse(date).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun expense(date: String, amount: Double) = TransactionEntity(
        type = "EXPENSE",
        amount = amount,
        category = "طعام",
        date = millis(date)
    )

    private fun income(date: String, amount: Double) = TransactionEntity(
        type = "INCOME",
        amount = amount,
        category = "أجر",
        date = millis(date)
    )

    private fun advance(date: String, amount: Double, repaid: Double = 0.0) = WorkAdvanceEntity(
        epochDay = LocalDate.parse(date).toEpochDay(),
        amount = amount,
        repaidAmount = repaid,
        jobId = 1L
    )

    @Test
    fun dailyBucketsCoverTheWholeMonthAndSumToTheTotal() {
        val december = YearMonth.of(2026, 12)
        val rows = listOf(expense("2026-12-05", 120.0), expense("2026-12-05", 80.0), expense("2026-12-31", 50.0))

        val points = DashboardCharts.expensePoints(december, DashboardCharts.Bucket.DAY, rows, zone)

        assertEquals("يوم لكل يوم في الشهر", 31, points.size)
        assertEquals(250.0, DashboardCharts.expenseTotal(points), 0.0001)
        assertEquals(250.0, DashboardCharts.expenseTotalForMonth(december, rows, zone), 0.0001)
        assertEquals(200.0, points.first { it.startDay == LocalDate.parse("2026-12-05").toEpochDay() }.total, 0.0001)
        assertEquals("اليوم اللي بعده فاضي", 0.0, points.first { it.startDay == LocalDate.parse("2026-12-06").toEpochDay() }.total, 0.0001)
    }

    @Test
    fun weeklyBucketsStartOnDayOneAndMarkThePartialPeriod() {
        val december = YearMonth.of(2026, 12)
        val rows = listOf(
            expense("2026-12-01", 10.0),
            expense("2026-12-07", 20.0),
            expense("2026-12-08", 30.0),
            expense("2026-12-31", 40.0)
        )

        val points = DashboardCharts.expensePoints(december, DashboardCharts.Bucket.WEEK, rows, zone)

        assertEquals(5, points.size)
        assertEquals(30.0, points[0].total, 0.0001)
        assertEquals(30.0, points[1].total, 0.0001)
        assertEquals(40.0, points[4].total, 0.0001)
        assertFalse("١–٧ فترة كاملة", points[0].isPartial)
        assertTrue("٢٩–٣١ فترة ناقصة", points[4].isPartial)
        assertEquals(100.0, DashboardCharts.expenseTotal(points), 0.0001)
    }

    @Test
    fun incomeAndAdvancesNeverCountAsExpenses() {
        val december = YearMonth.of(2026, 12)
        val rows = listOf(expense("2026-12-10", 70.0), income("2026-12-10", 5000.0))

        val points = DashboardCharts.expensePoints(december, DashboardCharts.Bucket.DAY, rows, zone)
        val advances = listOf(advance("2026-12-10", 250.0))

        assertEquals("الدخل مش مصروف", 70.0, DashboardCharts.expenseTotal(points), 0.0001)
        assertEquals(
            "السلفة مش مصروف",
            70.0,
            DashboardCharts.expenseTotalForMonth(december, rows, zone),
            0.0001
        )
        assertEquals(
            "إجمالي السلف بيتحسب في رسمه هو",
            250.0,
            DashboardCharts.advancesTotal(DashboardCharts.advancePoints(december, advances)),
            0.0001
        )
    }

    @Test
    fun theAdvanceChartUsesOriginalAmountsAndCountsOperations() {
        val december = YearMonth.of(2026, 12)
        val advances = listOf(
            advance("2026-12-04", 250.0, repaid = 100.0),
            advance("2026-12-04", 50.0),
            advance("2026-12-20", 300.0)
        )

        val points = DashboardCharts.advancePoints(december, advances)

        assertEquals(2, points.size)
        assertEquals("المبلغ الأصلي مش المتبقي", 300.0, points[0].totalOriginal, 0.0001)
        assertEquals(2, points[0].count)
        assertEquals(600.0, DashboardCharts.advancesTotal(points), 0.0001)
        assertEquals("عدد العمليات", 3, DashboardCharts.advancesCount(points))
        assertEquals(
            "عمليات اليوم بتيجي للكشف",
            2,
            DashboardCharts.advanceOperationsOn(LocalDate.parse("2026-12-04").toEpochDay(), advances).size
        )
    }

    @Test
    fun weeklyAdvanceBucketsSumEachWeekAndKeepTheOriginalAmounts() {
        val december = YearMonth.of(2026, 12)
        val advances = listOf(
            advance("2026-12-04", 250.0, repaid = 100.0),
            advance("2026-12-06", 50.0),
            advance("2026-12-15", 300.0),
            advance("2026-12-29", 75.0)
        )

        val points = DashboardCharts.advancePoints(december, advances, DashboardCharts.Bucket.WEEK)

        assertEquals("تلات أسابيع فيها سلف بس", 3, points.size)
        assertEquals("بداية الأسبوع الأول", LocalDate.parse("2026-12-01").toEpochDay(), points[0].startDay)
        assertEquals("نهاية الأسبوع الأول", LocalDate.parse("2026-12-07").toEpochDay(), points[0].endDay)
        assertEquals("المبلغ الأصلي مش المتبقي", 300.0, points[0].totalOriginal, 0.0001)
        assertEquals("عمليتين في نفس الأسبوع", 2, points[0].count)
        assertEquals("الأسبوع الأخير ناقص لحد آخر الشهر", LocalDate.parse("2026-12-31").toEpochDay(), points[2].endDay)
        assertEquals(675.0, DashboardCharts.advancesTotal(points), 0.0001)
        assertEquals("العدد عبر الأسابيع = عدد العمليات", 4, DashboardCharts.advancesCount(points))
    }

    @Test
    fun switchingTheAdvanceBucketRegroupsTheBarsButKeepsTheTotal() = runBlocking {
        container.workRepo.allAdvances().forEach { container.workRepo.deleteAdvance(it.id) }
        val december = YearMonth.of(2026, 12)
        val job = container.jobRepo.ensureDefaultJob()
        listOf("2026-12-02" to 100.0, "2026-12-04" to 50.0, "2026-12-20" to 400.0).forEach { (day, amount) ->
            container.workRepo.saveAdvance(
                WorkAdvanceEntity(epochDay = LocalDate.parse(day).toEpochDay(), amount = amount, jobId = job)
            )
        }

        val (daily, dailyTotal) = container.dashboard.advanceChart(december, DashboardCharts.Bucket.DAY)
        val (weekly, weeklyTotal) = container.dashboard.advanceChart(december, DashboardCharts.Bucket.WEEK)

        assertEquals("اليومي: كل عملية عمود", 3, daily.size)
        assertEquals("الأسبوعي: عمليتين في نفس الأسبوع", 2, weekly.size)
        assertEquals("الإجمالي ما بيتغيّرش مع التقسيم", dailyTotal, weeklyTotal, 0.0001)
        assertEquals(550.0, weeklyTotal, 0.0001)
        val firstWeek = weekly.first { it.startDay == LocalDate.parse("2026-12-01").toEpochDay() }
        assertEquals(2, firstWeek.count)
        assertEquals("عمليات الأسبوع كله بتيجي للكشف", 2, container.dashboard.advanceOperations(firstWeek.startDay, firstWeek.endDay).size)
    }

    @Test
    fun anUnrecordedWorkdayLeavesTheStreakZeroAndTheLineSaysWhy() {
        val today = LocalDate.of(2026, 12, 17)
        val entries = listOf("2026-12-13", "2026-12-14", "2026-12-15").map { date ->
            WorkEntryEntity(
                epochDay = LocalDate.parse(date).toEpochDay(),
                checkInMinute = 8 * 60,
                checkOutMinute = 15 * 60,
                dayRate = 100.0,
                jobId = 7L
            )
        }
        val schedule = com.mindy.app.data.prefs.WorkSchedule(
            enabled = true,
            days = setOf(1, 2, 3, 4, 5),
            startMinute = 8 * 60,
            endMinute = 15 * 60
        )

        val streak = com.mindy.app.util.WorkPay.streakForJob(entries, 7L, schedule, today)
        val cells = DashboardCharts.lastTenDays(entries, 7L, today)

        assertEquals("يوم 16 فات من غير تسجيل فالسلسلة صفر", 0, streak)
        assertEquals(
            "والسطر بيقول السبب مش بداية جديدة",
            DashboardCharts.StreakNote.BROKEN_CHAIN,
            DashboardCharts.streakNoteFor(streak, cells.count { it.state == DashboardCharts.DayState.PRESENT })
        )
    }

    @Test
    fun theStreakLineStaysANewStartWhenNothingWasEverRecorded() {
        assertEquals(
            "سلسلة شغالة: سطر التقدّم",
            DashboardCharts.StreakNote.PROGRESS,
            DashboardCharts.streakNoteFor(5, 0)
        )
        assertEquals(
            "صفر بلا أي سجل: بداية جديدة",
            DashboardCharts.StreakNote.NEW_START,
            DashboardCharts.streakNoteFor(0, 0)
        )
        assertEquals(
            "صفر مع أيام مسجّلة: سلسلة اتقطعت",
            DashboardCharts.StreakNote.BROKEN_CHAIN,
            DashboardCharts.streakNoteFor(0, 3)
        )
    }

    @Test
    fun theRemainingDaysLineUsesTheRightPluralForm() {
        assertEquals(
            "يوم واحد",
            "فاضل يوم واحد على مستوى 3",
            com.mindy.app.ui.dashboard.remainingDaysTextOf(1, 3)
        )
        assertEquals(
            "يومين",
            "فاضل يومين على مستوى 7",
            com.mindy.app.ui.dashboard.remainingDaysTextOf(2, 7)
        )
        assertEquals(
            "3 أيام",
            "فاضل 3 أيام على مستوى 7",
            com.mindy.app.ui.dashboard.remainingDaysTextOf(3, 7)
        )
        assertEquals(
            "10 أيام",
            "فاضل 10 أيام على مستوى 14",
            com.mindy.app.ui.dashboard.remainingDaysTextOf(10, 14)
        )
        assertEquals(
            "11 يوم",
            "فاضل 11 يوم على مستوى 30",
            com.mindy.app.ui.dashboard.remainingDaysTextOf(11, 30)
        )
    }

    @Test
    fun theLastTenDaysSeparatePresentRestAbsentAndUnrecorded() {
        val today = LocalDate.of(2026, 12, 17)
        fun entry(date: String, rest: Boolean = false, absent: Boolean = false) = WorkEntryEntity(
            epochDay = LocalDate.parse(date).toEpochDay(),
            dayRate = 300.0,
            jobId = 7L,
            isRest = rest,
            isAbsent = absent
        )
        val entries = listOf(
            entry("2026-12-17"),
            entry("2026-12-16", rest = true),
            entry("2026-12-15", absent = true),
            entry("2026-12-09", rest = true)
        )

        val cells = DashboardCharts.lastTenDays(entries, 7L, today)

        assertEquals(10, cells.size)
        assertEquals("الأحدث على اليمين (آخر عنصر)", today.toEpochDay(), cells.last().epochDay)
        assertEquals(DashboardCharts.DayState.PRESENT, cells.last().state)
        assertEquals(DashboardCharts.DayState.REST, cells[8].state)
        assertEquals(DashboardCharts.DayState.ABSENT, cells[7].state)
        assertEquals(DashboardCharts.DayState.UNRECORDED, cells[6].state)
        assertEquals("أول يوم في العشرة فاضي", DashboardCharts.DayState.UNRECORDED, cells.first().state)
        assertEquals("راحة ٩ ديسمبر جوه العشرة", DashboardCharts.DayState.REST, cells[1].state)
        assertEquals("✓", DashboardCharts.symbolOf(DashboardCharts.DayState.PRESENT))
        assertEquals("–", DashboardCharts.symbolOf(DashboardCharts.DayState.REST))
        assertEquals("×", DashboardCharts.symbolOf(DashboardCharts.DayState.ABSENT))
        assertEquals(
            "وظيفة تانية مش بتظهر",
            0,
            DashboardCharts.lastTenDays(entries, 8L, today).count { it.state != DashboardCharts.DayState.UNRECORDED }
        )
    }

    @Test
    fun milestonesComeFromOneListAndTheStreakNumber() {
        assertEquals(listOf(3, 7, 14, 30, 60, 100), StreakMilestones.levels)
        assertNull(StreakMilestones.reached(2))
        assertEquals(3, StreakMilestones.reached(3))
        assertEquals(3, StreakMilestones.reached(6))
        assertEquals(7, StreakMilestones.reached(7))
        assertEquals(100, StreakMilestones.reached(365))
        assertEquals(3, StreakMilestones.next(2))
        assertEquals(7, StreakMilestones.next(3))
        assertNull(StreakMilestones.next(100))
        assertEquals(1, StreakMilestones.remainingToNext(2))
        assertEquals(4, StreakMilestones.remainingToNext(3))
        assertEquals(3, StreakMilestones.justReached(3))
        assertNull("٤ مش مستوى", StreakMilestones.justReached(4))
    }

    @Test
    fun theRepositoryReadsTheMonthFromTheDatabaseWithoutDoubleCounting() = runBlocking {
        val repo = container.dashboard
        container.financeRepo.clear()
        container.workRepo.allAdvances().forEach { container.workRepo.deleteAdvance(it.id) }
        val december = YearMonth.of(2026, 12)
        val wallet = container.walletRepo.ensureDefaultWallet()

        container.financeRepo.saveTransaction(
            TransactionEntity(type = "EXPENSE", amount = 90.0, category = "طعام", date = millis("2026-12-03"), walletId = wallet)
        )
        container.financeRepo.saveTransaction(
            TransactionEntity(type = "EXPENSE", amount = 60.0, category = "مواصلات", date = millis("2026-12-09"), walletId = wallet)
        )
        container.financeRepo.saveTransaction(
            TransactionEntity(type = "INCOME", amount = 4000.0, category = "أجر", date = millis("2026-12-01"), walletId = wallet)
        )
        container.workRepo.saveAdvance(
            WorkAdvanceEntity(epochDay = LocalDate.parse("2026-12-03").toEpochDay(), amount = 200.0, jobId = container.jobRepo.ensureDefaultJob())
        )

        val (points, total) = repo.expenseChart(december, DashboardCharts.Bucket.DAY, zone)
        val (advancePoints, advanceTotal) = repo.advanceChart(december)

        assertEquals("إجمالي الرسم = مجموع الحركات", 150.0, total, 0.0001)
        assertEquals(150.0, DashboardCharts.expenseTotal(points), 0.0001)
        assertEquals("السلفة مش داخلة في المصروفات", 150.0, container.financeRepo.sum("EXPENSE", millis("2026-12-01"), millis("2027-01-01")), 0.0001)
        assertEquals(200.0, advanceTotal, 0.0001)
        assertEquals(1, DashboardCharts.advancesCount(advancePoints))
        assertEquals(1, repo.advanceOperations(LocalDate.parse("2026-12-03").toEpochDay()).size)
    }

    @Test
    fun anEmptyMonthReturnsEmptyPointsNotAnError() = runBlocking {
        container.financeRepo.clear()
        container.workRepo.allAdvances().forEach { container.workRepo.deleteAdvance(it.id) }
        val month = YearMonth.of(2025, 3)

        val (points, total) = container.dashboard.expenseChart(month, DashboardCharts.Bucket.WEEK, zone)
        val (advances, advanceTotal) = container.dashboard.advanceChart(month)

        assertEquals("شهر فاضي: أعمدة بصفر مش قائمة ناقصة", 5, points.size)
        assertEquals(0.0, total, 0.0001)
        assertTrue(DashboardCharts.expenseTotal(points) == 0.0)
        assertTrue(advances.isEmpty())
        assertEquals(0.0, advanceTotal, 0.0001)
    }
}
