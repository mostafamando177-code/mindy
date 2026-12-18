package com.mindy.app

import com.mindy.app.data.backup.BackupCodec
import com.mindy.app.data.backup.BackupManager
import com.mindy.app.data.backup.BackupResult
import com.mindy.app.data.db.PayAdjustmentEntity
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkAuditSchema
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.repo.WorkRepository
import com.mindy.app.util.WorkPay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/**
 * مسارات المرتب المحفوظة: مكافأة وخصم بسطر مستقل، وسداد سلفة بيقلل المخصوم،
 * وكل حركة ليها سطر تدقيق، والنسخة الاحتياطية بتحمل السطور دي وترجّعها.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class PayrollAdjustmentPersistedTest {

    private val container get() = MindyApp.instance.container
    private val repo get() = container.workRepo
    private val audit get() = container.database.workAuditDao()

    @Before
    fun clean() = runBlocking {
        repo.all().forEach { repo.delete(it.id) }
        repo.allAdvances().forEach { repo.deleteAdvance(it.id) }
        container.database.payAdjustmentDao().deleteAll()
        audit.deleteAll()
    }

    private fun day(date: LocalDate): Long = date.toEpochDay()

    @Test
    fun aRewardAndADeductionArePersistedAndShowOnTheirOwnLines() = runBlocking {
        val month = YearMonth.of(2026, 5)
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 5, 4)), dayRate = 300.0))
        repo.saveAdjustment(
            PayAdjustmentEntity(
                jobId = repo.activeJobId() ?: 0L,
                epochDay = day(LocalDate.of(2026, 5, 5)),
                kind = PayAdjustmentEntity.REWARD,
                amount = 120.0,
                note = "شغل إضافي"
            )
        )
        repo.saveAdjustment(
            PayAdjustmentEntity(
                jobId = repo.activeJobId() ?: 0L,
                epochDay = day(LocalDate.of(2026, 5, 6)),
                kind = PayAdjustmentEntity.DEDUCTION,
                amount = 45.0,
                note = "تأخير"
            )
        )

        val adjustments = repo.allAdjustments()
        assertEquals(2, adjustments.size)
        assertEquals(120.0, WorkPay.rewardsIn(adjustments, month), 0.0001)
        assertEquals(45.0, WorkPay.deductionsIn(adjustments, month), 0.0001)
        assertEquals(
            "أجر ٣٠٠ + مكافأة ١٢٠ − خصم ٤٥",
            375.0,
            WorkPay.netFor(repo.all(), repo.allAdvances(), adjustments, month),
            0.0001
        )
        assertEquals(
            "كل سطر ليه سطر تدقيق",
            2,
            audit.all().count { it.action == WorkAuditSchema.ACTION_REWARD || it.action == WorkAuditSchema.ACTION_DEDUCTION }
        )
    }

    @Test
    fun aPartialRepaymentReducesOnlyTheRemainderAndIsAudited() = runBlocking {
        val month = YearMonth.of(2026, 6)
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 6, 1)), dayRate = 500.0))
        val advanceId = repo.saveAdvance(
            WorkAdvanceEntity(
                epochDay = day(LocalDate.of(2026, 6, 2)),
                amount = 250.0,
                jobId = repo.activeJobId() ?: 0L
            )
        )

        val applied = repo.repayAdvance(advanceId, 100.0)

        assertTrue(applied is WorkRepository.RepayResult.Done)
        assertEquals(100.0, (applied as WorkRepository.RepayResult.Done).applied, 0.0001)
        assertEquals(150.0, applied.outstanding, 0.0001)
        val saved = repo.allAdvances().single()
        assertEquals(100.0, saved.repaidAmount, 0.0001)
        assertEquals("المتبقي بس هو المخصوم", 150.0, WorkPay.advancesIn(repo.allAdvances(), month), 0.0001)
        assertEquals(350.0, WorkPay.netFor(repo.all(), repo.allAdvances(), repo.allAdjustments(), month), 0.0001)
        assertTrue(
            "السداد مسجّل في التدقيق",
            audit.all().any { it.action == WorkAuditSchema.ACTION_ADVANCE_REPAY && it.entryId == advanceId }
        )
    }

    @Test
    fun repayingMoreThanRemainsIsRejectedWithTheOutstandingAmount() = runBlocking {
        val advanceId = repo.saveAdvance(
            WorkAdvanceEntity(
                epochDay = day(LocalDate.of(2026, 7, 2)),
                amount = 250.0,
                repaidAmount = 200.0,
                jobId = repo.activeJobId() ?: 0L
            )
        )

        val tooMuch = repo.repayAdvance(advanceId, 100.0)

        assertTrue("المبلغ الأكبر من المتبقي بيترفض", tooMuch is WorkRepository.RepayResult.Rejected)
        tooMuch as WorkRepository.RepayResult.Rejected
        assertEquals(WorkRepository.RepayReason.EXCEEDS_OUTSTANDING, tooMuch.reason)
        assertEquals("المتبقي الحقيقي معروف", 50.0, tooMuch.outstanding, 0.0001)
        assertEquals("ما اتسجلش مبلغ أصغر من اللي اتكتب", 200.0, repo.allAdvances().single().repaidAmount, 0.0001)
        assertEquals("مفيش سطر تدقيق للسداد المرفوض", 0, audit.all().count { it.action == WorkAuditSchema.ACTION_ADVANCE_REPAY })

        val exact = repo.repayAdvance(advanceId, 50.0)
        assertTrue(exact is WorkRepository.RepayResult.Done)
        assertEquals(0.0, (exact as WorkRepository.RepayResult.Done).outstanding, 0.0001)
        assertEquals(250.0, repo.allAdvances().single().repaidAmount, 0.0001)

        val again = repo.repayAdvance(advanceId, 10.0)
        assertTrue(again is WorkRepository.RepayResult.Rejected)
        assertEquals(WorkRepository.RepayReason.ALREADY_SETTLED, (again as WorkRepository.RepayResult.Rejected).reason)
        assertEquals(0.0, WorkPay.advancesIn(repo.allAdvances(), YearMonth.of(2026, 7)), 0.0001)
    }

    @Test
    fun deletingAnAdjustmentKeepsTheAuditHistory() = runBlocking {
        val item = PayAdjustmentEntity(
            jobId = repo.activeJobId() ?: 0L,
            epochDay = day(LocalDate.of(2026, 8, 3)),
            kind = PayAdjustmentEntity.REWARD,
            amount = 80.0
        )
        val id = repo.saveAdjustment(item)
        val before = audit.all().size

        repo.deleteAdjustment(id)

        assertNull("السطر اتمسح من الكشف", container.database.payAdjustmentDao().byId(id))
        assertEquals("مكافأة + حذف سطرين تدقيق", before + 1, audit.all().size)
    }

    @Test
    fun aBackupCarriesAdjustmentsAndRestoringBringsThemBack() = runBlocking {
        repo.saveAdjustment(
            PayAdjustmentEntity(
                jobId = repo.activeJobId() ?: 0L,
                epochDay = day(LocalDate.of(2026, 9, 3)),
                kind = PayAdjustmentEntity.DEDUCTION,
                amount = 60.0,
                note = "خصم"
            )
        )
        val payload = container.backup.snapshot()
        val json = BackupCodec.encode(payload, "2.0", 1L)
        val decoded = BackupCodec.decode(json) as BackupResult.Success
        assertEquals(1, decoded.payload.payAdjustments.size)
        assertEquals(60.0, decoded.payload.payAdjustments.first().amount, 0.0001)

        container.database.payAdjustmentDao().deleteAll()
        assertEquals(0, repo.allAdjustments().size)

        val outcome = container.backup.restore(decoded.payload)
        assertTrue(outcome is BackupManager.RestoreOutcome.Complete)
        val restored = repo.allAdjustments().single()
        assertEquals(PayAdjustmentEntity.DEDUCTION, restored.kind)
        assertEquals(60.0, restored.amount, 0.0001)
    }

    @Test
    fun aBackupAlsoCarriesWorkAuditAndSavingsContributions() = runBlocking {
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 10, 5)), dayRate = 100.0))
        val payload = container.backup.snapshot()
        assertTrue("سجل التدقيق موجود في النسخة", payload.workAudit.isNotEmpty())
        assertNotNull(payload.savingsContributions)

        val json = BackupCodec.encode(payload, "2.0", 1L)
        val decoded = BackupCodec.decode(json) as BackupResult.Success
        assertEquals(payload.workAudit.size, decoded.payload.workAudit.size)
    }

    @Test
    fun unpaidRestOnAScheduledDayDeductsLikeAnAbsenceAndAnUnscheduledDayDoesNot() = runBlocking {
        val month = YearMonth.of(2026, 3)
        val schedule = com.mindy.app.data.prefs.WorkSchedule(
            enabled = true,
            days = setOf(1, 2, 3, 4, 5),
            startMinute = 540,
            endMinute = 1020
        )
        val monday = LocalDate.of(2026, 3, 2)
        val tuesday = LocalDate.of(2026, 3, 3)
        val saturday = LocalDate.of(2026, 3, 7)
        val entries = listOf(
            WorkEntryEntity(epochDay = day(monday), isAbsent = true),
            WorkEntryEntity(epochDay = day(tuesday), isRest = true),
            WorkEntryEntity(epochDay = day(saturday), isRest = true)
        )

        assertEquals("الغياب + راحة يوم مجدول", 2, WorkPay.unpaidDaysForMonthly(entries, month, schedule))
        val scheduled = com.mindy.app.util.PayRules.scheduledWorkdays(month, schedule)
        assertEquals(
            "خصم ٢ من أيام الشهر المجدولة",
            com.mindy.app.util.PayRules.money(3000.0 / scheduled * 2),
            com.mindy.app.util.PayRules.monthlyDeduction(3000.0, 2, scheduled),
            0.0001
        )
    }

    @Test
    fun anAbsenceAndARestOnTheSameDayAreCountedOnce() = runBlocking {
        val month = YearMonth.of(2026, 4)
        val schedule = com.mindy.app.data.prefs.WorkSchedule(enabled = true, days = setOf(1, 2, 3, 4, 5), startMinute = 540, endMinute = 1020)
        val entries = listOf(
            WorkEntryEntity(epochDay = day(LocalDate.of(2026, 4, 6)), isAbsent = true, isRest = true)
        )
        assertEquals(1, WorkPay.unpaidDaysForMonthly(entries, month, schedule))
    }

    @Test
    fun theDailyPathStillNeverSubtractsRestTwice() = runBlocking {
        val month = YearMonth.of(2026, 5)
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 5, 4)), dayRate = 300.0))
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 5, 5)), dayRate = 300.0, isRest = true))
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 5, 6)), isRest = true))

        val entries = repo.all()
        assertEquals("أجر يوم واحد بس", 300.0, WorkPay.expectedFor(entries, month), 0.0001)
        assertEquals(
            "المتوقع الصافي = الأجر، ومفيش خصم إضافي للراحة",
            300.0,
            WorkPay.netFor(entries, repo.allAdvances(), repo.allAdjustments(), month),
            0.0001
        )
        assertEquals("يوم واحد مش راحة", 1, WorkPay.daysIn(entries, month))
    }
}
