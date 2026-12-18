package com.mindy.app

import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.util.PayRules
import com.mindy.app.util.SavingsTransfer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/**
 * القواعد المالية الأربعة التي وافق عليها المستخدم، بالأرقام:
 * المقسوم عليه أيام الشغل المجدولة، السلفة بالمتبقي، المكافآت والخصومات في الصافي،
 * والادخار حركة داخلية محفوظة المجموع.
 */
class PayRulesTest {

    // ٦ أيام شغل في الأسبوع: السبت للخميس (١..٦)، والجمعة راحة (٧)
    private val sixDays = WorkSchedule(
        enabled = true,
        days = setOf(1, 2, 3, 4, 5, 6),
        startMinute = 9 * 60,
        endMinute = 17 * 60
    )

    @Test
    fun scheduledWorkdaysCountTheMonthsOwnWorkDays() {
        // ديسمبر ٢٠٢٦: ٣١ يومًا، الجمعة أيامها ٤ و١١ و١٨ و٢٥ → ٤ أيام راحة
        assertEquals(27, PayRules.scheduledWorkdays(YearMonth.of(2026, 12), sixDays))
        // فبراير ٢٠٢٦: ٢٨ يومًا، الجمعة ٦ و١٣ و٢٠ و٢٧ → ٢٤ يوم شغل
        assertEquals(24, PayRules.scheduledWorkdays(YearMonth.of(2026, 2), sixDays))
    }

    @Test
    fun absenceDeductionUsesScheduledDaysNotThirty() {
        // مرتب ٣٠٠٠ وفبراير فيه ٢٤ يوم شغل: اليوم = ١٢٥، ويومين غياب = ٢٥٠ (مش ٢٠٠ على أساس ٣٠)
        val deduction = PayRules.monthlyDeduction(3000.0, unpaidDays = 2, scheduledDays = 24)
        assertEquals(250.0, deduction, 0.0001)
    }

    @Test
    fun deductionIsRoundedToPiasters() {
        // ١٠٠٠ ÷ ٣٠ يوم شغل = ٣٣.٣٣٣... لليوم، ويوم واحد = ٣٣.٣٣ بعد التقريب
        assertEquals(33.33, PayRules.monthlyDeduction(1000.0, 1, 30), 0.0001)
    }

    @Test
    fun deductionNeverExceedsTheSalaryAndIsZeroWithoutASchedule() {
        assertEquals(1000.0, PayRules.monthlyDeduction(1000.0, 40, 30), 0.0001)
        assertEquals(0.0, PayRules.monthlyDeduction(1000.0, 2, 0), 0.0001)
        assertEquals(0.0, PayRules.monthlyDeduction(1000.0, 0, 30), 0.0001)
    }

    @Test
    fun advanceIsDeductedByItsOutstandingRemainderOnly() {
        // سلفة ٢٥٠ سُدد منها ١٠٠ → يتخصم ١٥٠ بس
        val outstanding = PayRules.outstandingAdvance(amount = 250.0, repaid = 100.0)
        assertEquals(150.0, outstanding, 0.0001)
        val net = PayRules.expectedNet(
            monthlyRate = 3000.0,
            unpaidDeduction = 0.0,
            outstandingAdvances = outstanding,
            rewards = 0.0,
            deductions = 0.0
        )
        assertEquals(2850.0, net, 0.0001)
    }

    @Test
    fun aFullyRepaidAdvanceDeductsNothingAndNeverGoesNegative() {
        assertEquals(0.0, PayRules.outstandingAdvance(250.0, 250.0), 0.0001)
        assertEquals(0.0, PayRules.outstandingAdvance(250.0, 400.0), 0.0001)
    }

    @Test
    fun severalAdvancesAreEachCountedOnce() {
        val total = PayRules.outstandingAdvances(listOf(250.0 to 100.0, 500.0 to 500.0, 100.0 to 0.0))
        assertEquals(250.0, total, 0.0001)
    }

    @Test
    fun rewardsAndDeductionsChangeTheNetAndCanBeShownAsSeparateLines() {
        val net = PayRules.expectedNet(
            monthlyRate = 3000.0,
            unpaidDeduction = 250.0,
            outstandingAdvances = 150.0,
            rewards = 200.0,
            deductions = 50.0
        )
        assertEquals(2750.0, net, 0.0001)
    }

    @Test
    fun noDoubleDeductionWhenTheSameAbsenceIsCountedOnce() {
        val salary = 3000.0
        val scheduled = PayRules.scheduledWorkdays(YearMonth.of(2026, 2), sixDays)
        val once = PayRules.monthlyDeduction(salary, 2, scheduled)
        val twice = PayRules.monthlyDeduction(salary, 4, scheduled)
        assertEquals("يومين مش أربعة", 250.0, once, 0.0001)
        assertEquals("٤ أيام = ضعف اليومين", 500.0, twice, 0.0001)
        assertTrue("الخصم بيزيد خطيًا مع الأيام", twice > once)
    }

    @Test
    fun monthBoundariesAreInclusiveAndUseTheRightMonth() {
        val (from, to) = PayRules.monthBounds(YearMonth.of(2026, 2))
        assertEquals(LocalDate.of(2026, 2, 1), from)
        assertEquals(LocalDate.of(2026, 2, 28), to)
        assertTrue(PayRules.inMonth(LocalDate.of(2026, 2, 1), YearMonth.of(2026, 2)))
        assertTrue(PayRules.inMonth(LocalDate.of(2026, 2, 28), YearMonth.of(2026, 2)))
        assertFalse(PayRules.inMonth(LocalDate.of(2026, 3, 1), YearMonth.of(2026, 2)))
    }

    @Test
    fun appDayNumberingStartsOnSaturday() {
        assertEquals(1, PayRules.appDayOfWeek(LocalDate.of(2026, 12, 12))) // السبت
        assertEquals(7, PayRules.appDayOfWeek(LocalDate.of(2026, 12, 18))) // الجمعة
    }

    // ===== القاعدة الرابعة: الادخار حركة داخلية =====

    @Test
    fun aContributionMovesMoneyFromTheWalletIntoTheGoalAndConservesTheTotal() {
        val before = 1000.0 + 500.0
        val result = SavingsTransfer.contribute(
            walletBalance = 1000.0,
            savedAmount = 500.0,
            targetAmount = 2000.0,
            amount = 300.0
        )
        assertTrue(result.applied)
        assertEquals(700.0, result.walletBalance, 0.0001)
        assertEquals(800.0, result.savedAmount, 0.0001)
        assertEquals("المجموع ثابت: حركة داخلية مش مصروف", before, result.walletBalance + result.savedAmount, 0.0001)
        assertFalse(SavingsTransfer.countsAsExpense)
        assertFalse(SavingsTransfer.countsAsRealWorldTransfer)
    }

    @Test
    fun aContributionIsCappedByTheWalletAndByTheTarget() {
        val byWallet = SavingsTransfer.contribute(200.0, 0.0, 1000.0, 500.0)
        assertEquals(200.0, byWallet.amount, 0.0001)
        assertEquals(0.0, byWallet.walletBalance, 0.0001)

        val byTarget = SavingsTransfer.contribute(1000.0, 900.0, 1000.0, 500.0)
        assertEquals(100.0, byTarget.amount, 0.0001)
        assertEquals(1000.0, byTarget.savedAmount, 0.0001)
    }

    @Test
    fun zeroOrNegativeContributionsChangeNothing() {
        assertFalse(SavingsTransfer.contribute(1000.0, 0.0, 500.0, 0.0).applied)
        assertFalse(SavingsTransfer.contribute(1000.0, 0.0, 500.0, -50.0).applied)
        assertFalse(SavingsTransfer.contribute(0.0, 0.0, 500.0, 100.0).applied)
    }

    @Test
    fun reversingAContributionRestoresBothSidesExactly() {
        val contributed = SavingsTransfer.contribute(1000.0, 0.0, 5000.0, 250.0)
        val reversed = SavingsTransfer.reverse(contributed.walletBalance, contributed.savedAmount, contributed.amount)
        assertEquals("المحفظة رجعت لرصيدها الأول", 1000.0, reversed.walletBalance, 0.0001)
        assertEquals("الهدف رجع زي ما كان", 0.0, reversed.savedAmount, 0.0001)
    }

    @Test
    fun reversingMoreThanWasSavedNeverGoesNegative() {
        val reversed = SavingsTransfer.reverse(100.0, 50.0, 200.0)
        assertEquals(50.0, reversed.amount, 0.0001)
        assertEquals(150.0, reversed.walletBalance, 0.0001)
        assertEquals(0.0, reversed.savedAmount, 0.0001)
    }

    @Test
    fun unpaidDeductionDaysCountsRestOnScheduledDaysOnly() {
        val schedule = com.mindy.app.data.prefs.WorkSchedule(
            enabled = true,
            days = setOf(1, 2, 3, 4, 5),
            startMinute = 540,
            endMinute = 1020
        )
        val month = YearMonth.of(2026, 3)
        val monday = LocalDate.of(2026, 3, 2).toEpochDay()
        val tuesday = LocalDate.of(2026, 3, 3).toEpochDay()
        val saturday = LocalDate.of(2026, 3, 7).toEpochDay()

        assertEquals(
            "غياب + راحة يوم مجدول",
            2,
            PayRules.unpaidDeductionDays(month, schedule, absentDays = setOf(monday), restDays = setOf(tuesday, saturday))
        )
        assertEquals(
            "الراحة في يوم مش مجدول مش خصم",
            0,
            PayRules.unpaidDeductionDays(month, schedule, absentDays = emptySet(), restDays = setOf(saturday))
        )
        assertEquals(
            "نفس اليوم غياب وراحة = مرة واحدة",
            1,
            PayRules.unpaidDeductionDays(month, schedule, absentDays = setOf(monday), restDays = setOf(monday))
        )
    }

    @Test
    fun aMonthlyRateWithoutAScheduleDeductsNothing() {
        val noSchedule = com.mindy.app.data.prefs.WorkSchedule(enabled = false, days = emptySet(), startMinute = 540, endMinute = 1020)
        assertEquals(0, PayRules.scheduledWorkdays(YearMonth.of(2026, 3), noSchedule))
        assertEquals(
            0.0,
            PayRules.monthlyDeduction(
                3000.0,
                PayRules.unpaidDeductionDays(
                    YearMonth.of(2026, 3),
                    noSchedule,
                    absentDays = setOf(LocalDate.of(2026, 3, 2).toEpochDay()),
                    restDays = emptySet()
                ),
                PayRules.scheduledWorkdays(YearMonth.of(2026, 3), noSchedule)
            ),
            0.0001
        )
    }
}
