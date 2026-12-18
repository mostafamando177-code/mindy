package com.mindy.app

import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.util.WorkPay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** قواعد الأجر ويوم القبض والاستريك. */
class WorkPayTest {

    private fun entry(day: LocalDate, rate: Double) = WorkEntryEntity(epochDay = day.toEpochDay(), dayRate = rate)
    private fun advance(day: LocalDate, amount: Double) = WorkAdvanceEntity(epochDay = day.toEpochDay(), amount = amount)
    private fun rest(day: LocalDate) = WorkEntryEntity(epochDay = day.toEpochDay(), dayRate = 0.0, isRest = true)

    @Test
    fun paydayIsClampedToShortMonths() {
        assertEquals(LocalDate.of(2026, 2, 28), WorkPay.paydayIn(YearMonth.of(2026, 2), 31))
        assertEquals(LocalDate.of(2026, 1, 25), WorkPay.paydayIn(YearMonth.of(2026, 1), 25))
    }

    @Test
    fun nextPaydayMovesToNextMonthAfterPaydayPasses() {
        val today = LocalDate.of(2026, 12, 26)
        assertEquals(LocalDate.of(2027, 1, 25), WorkPay.nextPayday(today, 25))
        assertEquals(LocalDate.of(2026, 12, 25), WorkPay.nextPayday(LocalDate.of(2026, 12, 25), 25))
    }

    @Test
    fun payPeriodIsThePreviousCalendarMonth() {
        assertEquals(YearMonth.of(2026, 11), WorkPay.periodForPayday(LocalDate.of(2026, 12, 20), 25))
        assertEquals(YearMonth.of(2026, 12), WorkPay.periodForPayday(LocalDate.of(2027, 1, 3), 25))
    }

    @Test
    fun grossSumsOnlyEntriesInsideThePeriod() {
        val entries = listOf(
            entry(LocalDate.of(2026, 11, 1), 300.0),
            entry(LocalDate.of(2026, 11, 30), 300.0),
            entry(LocalDate.of(2026, 12, 1), 500.0)
        )
        assertEquals(600.0, WorkPay.expectedFor(entries, YearMonth.of(2026, 11)), 0.001)
        assertEquals(2, WorkPay.daysIn(entries, YearMonth.of(2026, 11)))
    }

    @Test
    fun advancesInPeriodAreDeductedFromNet() {
        val entries = listOf(entry(LocalDate.of(2026, 11, 3), 400.0), entry(LocalDate.of(2026, 11, 4), 400.0))
        val advances = listOf(advance(LocalDate.of(2026, 11, 10), 250.0), advance(LocalDate.of(2026, 12, 2), 100.0))
        assertEquals(250.0, WorkPay.advancesIn(advances, YearMonth.of(2026, 11)), 0.001)
        assertEquals(550.0, WorkPay.netExpected(entries, advances, YearMonth.of(2026, 11)), 0.001)
    }

    @Test
    fun periodLabelShowsTheFullDateRange() {
        assertEquals("1/11/2026 – 30/11/2026", WorkPay.periodLabel(YearMonth.of(2026, 11)))
    }

    @Test
    fun streakCountsConsecutiveWorkdaysAndSkipsRestDays() {
        // جدول: الأحد إلى الخميس (7,1,2,3,4). الجمعة والسبت راحة.
        val schedule = WorkSchedule(enabled = true, days = setOf(7, 1, 2, 3, 4))
        val today = LocalDate.of(2026, 12, 17) // الخميس
        val recorded = setOf(
            today.toEpochDay(),
            today.minusDays(1).toEpochDay(),   // الأربعاء
            today.minusDays(2).toEpochDay(),   // الثلاثاء
            today.minusDays(3).toEpochDay(),   // الاثنين
            today.minusDays(4).toEpochDay(),   // الأحد
            today.minusDays(5).toEpochDay(),   // السبت (راحة) — لا يُحسب ولا يقطع
            today.minusDays(6).toEpochDay()    // الجمعة (راحة)
        )
        assertEquals(5, WorkPay.streak(recorded, schedule, today))
    }

    @Test
    fun streakBreaksOnAMissedScheduledDay() {
        val schedule = WorkSchedule(enabled = true, days = setOf(7, 1, 2, 3, 4))
        val today = LocalDate.of(2026, 12, 17)
        val recorded = setOf(today.toEpochDay(), today.minusDays(2).toEpochDay())
        assertEquals(1, WorkPay.streak(recorded, schedule, today))
    }

    @Test
    fun unrecordedTodayDoesNotBreakTheStreak() {
        val schedule = WorkSchedule(enabled = true, days = setOf(7, 1, 2, 3, 4))
        val today = LocalDate.of(2026, 12, 17)
        val recorded = setOf(today.minusDays(1).toEpochDay(), today.minusDays(2).toEpochDay())
        assertEquals(2, WorkPay.streak(recorded, schedule, today))
    }

    @Test
    fun restDayIsUnpaidAndNotDeductedTwice() {
        val worked = listOf(
            entry(LocalDate.of(2026, 11, 2), 300.0),
            entry(LocalDate.of(2026, 11, 3), 300.0),
            entry(LocalDate.of(2026, 11, 4), 300.0)
        )
        val withRest = listOf(
            entry(LocalDate.of(2026, 11, 2), 300.0),
            entry(LocalDate.of(2026, 11, 3), 300.0),
            rest(LocalDate.of(2026, 11, 4))
        )
        assertEquals(900.0, WorkPay.expectedFor(worked, YearMonth.of(2026, 11)), 0.001)
        assertEquals(600.0, WorkPay.expectedFor(withRest, YearMonth.of(2026, 11)), 0.001)
        assertEquals(2, WorkPay.daysIn(withRest, YearMonth.of(2026, 11)))
        assertEquals(1, WorkPay.restDaysIn(withRest, YearMonth.of(2026, 11)))
    }

    @Test
    fun restAndAdvancesCombineInTheExpectedNet() {
        val entries = listOf(
            entry(LocalDate.of(2026, 11, 2), 250.0),
            entry(LocalDate.of(2026, 11, 3), 250.0),
            rest(LocalDate.of(2026, 11, 4)),
            entry(LocalDate.of(2026, 11, 5), 250.0)
        )
        val advances = listOf(advance(LocalDate.of(2026, 11, 3), 150.0))
        assertEquals(600.0, WorkPay.netExpected(entries, advances, YearMonth.of(2026, 11)), 0.001)
    }

    @Test
    fun recordedRestDayDoesNotBreakTheStreak() {
        val schedule = WorkSchedule(enabled = true, days = setOf(7, 1, 2, 3, 4))
        val today = LocalDate.of(2026, 12, 17) // الخميس
        val worked = setOf(today.toEpochDay(), today.minusDays(1).toEpochDay())
        val rest = setOf(today.minusDays(2).toEpochDay()) // الثلاثاء: راحة مسجّلة
        val moreWorked = setOf(today.minusDays(3).toEpochDay(), today.minusDays(4).toEpochDay())
        assertEquals(4, WorkPay.streak(worked + moreWorked, schedule, today, rest))
        assertEquals(2, WorkPay.streak(worked + moreWorked, schedule, today, emptySet()))
    }

    @Test
    fun januaryThirdPaysDecemberInFull() {
        val payday = LocalDate.of(2027, 1, 3)
        assertEquals(YearMonth.of(2026, 12), WorkPay.periodForPayday(payday, 3))
        assertEquals(payday, WorkPay.nextPayday(payday, 3))
    }

    @Test
    fun januaryFirstAndSecondStillBelongToDecembersPayout() {
        listOf(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 2)).forEach { day ->
            assertEquals(YearMonth.of(2026, 12), WorkPay.periodForPayday(day, 3))
        }
        val entries = listOf(
            entry(LocalDate.of(2026, 12, 31), 200.0),
            entry(LocalDate.of(2027, 1, 1), 200.0),
            entry(LocalDate.of(2027, 1, 2), 200.0)
        )
        assertEquals(200.0, WorkPay.expectedFor(entries, YearMonth.of(2026, 12)), 0.001)
        assertEquals(400.0, WorkPay.expectedFor(entries, YearMonth.of(2027, 1)), 0.001)
    }

    @Test
    fun februaryUsesItsRealLengthIncludingLeapYears() {
        val period = WorkPay.periodForPayday(LocalDate.of(2028, 3, 3), 3)
        assertEquals(YearMonth.of(2028, 2), period)
        assertEquals(29, period.lengthOfMonth())
        val entries = listOf(entry(LocalDate.of(2028, 2, 29), 150.0), entry(LocalDate.of(2028, 3, 1), 150.0))
        assertEquals(150.0, WorkPay.expectedFor(entries, period), 0.001)
        assertEquals(28, WorkPay.periodForPayday(LocalDate.of(2027, 3, 3), 3).lengthOfMonth())
    }

    @Test
    fun advancesFollowTheSameMonthBoundary() {
        val entries = listOf(entry(LocalDate.of(2026, 12, 20), 300.0), entry(LocalDate.of(2027, 1, 1), 300.0))
        val advances = listOf(
            advance(LocalDate.of(2026, 12, 28), 100.0),
            advance(LocalDate.of(2027, 1, 1), 200.0)
        )
        assertEquals(100.0, WorkPay.advancesIn(advances, YearMonth.of(2026, 12)), 0.001)
        assertEquals(200.0, WorkPay.advancesIn(advances, YearMonth.of(2027, 1)), 0.001)
        assertEquals(200.0, WorkPay.payableExpected(entries, advances, YearMonth.of(2026, 12)), 0.001)
    }

    @Test
    fun payableNeverShowsANegativeNumberAndShortfallIsSeparate() {
        val entries = listOf(entry(LocalDate.of(2026, 11, 2), 200.0))
        val advances = listOf(advance(LocalDate.of(2026, 11, 3), 500.0))
        assertEquals(0.0, WorkPay.payableExpected(entries, advances, YearMonth.of(2026, 11)), 0.001)
        assertEquals(300.0, WorkPay.shortfall(entries, advances, YearMonth.of(2026, 11)), 0.001)
    }

    @Test
    fun workdayCheckUsesTheSchedule() {
        val schedule = WorkSchedule(enabled = true, days = setOf(7, 1, 2, 3, 4))
        assertTrue(WorkPay.isWorkday(LocalDate.of(2026, 12, 17), schedule))
        assertTrue(!WorkPay.isWorkday(LocalDate.of(2026, 12, 18), schedule))
    }

    @Test
    fun aPeriodIsDueOnlyAfterItsPaydayAndNeverMeansPaid() {
        val month = YearMonth.of(2026, 1)
        assertEquals(LocalDate.of(2026, 2, 3), WorkPay.paydayForPeriod(month, 3))
        assertEquals("قبل يوم القبض متوقع", false, WorkPay.isDue(month, 3, LocalDate.of(2026, 2, 2)))
        assertEquals("في يوم القبض مستحق", true, WorkPay.isDue(month, 3, LocalDate.of(2026, 2, 3)))
        assertEquals("بعده مستحق", true, WorkPay.isDue(month, 3, LocalDate.of(2026, 3, 15)))
        assertEquals(
            "يوم القبض بيتقص لآخر يوم في الشهر",
            LocalDate.of(2026, 3, 31),
            WorkPay.paydayForPeriod(YearMonth.of(2026, 2), 31)
        )
    }
}
