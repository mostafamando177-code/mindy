package com.mindy.app

import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.util.WorkPay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/**
 * المرتب من السجلات المحفوظة فعلًا: حدود الفترة (شهر كامل)، والسلفة بتخصم متبقيها بس،
 * وقراءة المرتب أكتر من مرة ما بتضاعفش الخصم.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class WorkPayrollLedgerTest {

    private val container get() = MindyApp.instance.container
    private val repo get() = container.workRepo

    @Before
    fun clean() = runBlocking {
        repo.all().forEach { repo.delete(it.id) }
        repo.allAdvances().forEach { repo.deleteAdvance(it.id) }
    }

    private fun day(date: LocalDate): Long = date.toEpochDay()

    @Test
    fun theAdvanceDeductionUsesTheOutstandingRemainderThroughSavedRows() = runBlocking {
        val month = YearMonth.of(2026, 1)
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 1, 5)), dayRate = 300.0))
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 1, 6)), dayRate = 300.0))
        repo.saveAdvance(
            WorkAdvanceEntity(
                epochDay = day(LocalDate.of(2026, 1, 7)),
                amount = 250.0,
                repaidAmount = 100.0
            )
        )

        val entries = repo.all()
        val advances = repo.allAdvances()
        assertEquals("المتبقي على السلفة بس", 150.0, WorkPay.advancesIn(advances, month), 0.0001)
        assertEquals(600.0, WorkPay.expectedFor(entries, month), 0.0001)
        assertEquals(450.0, WorkPay.payableExpected(entries, advances, month), 0.0001)
        assertEquals(0.0, WorkPay.shortfall(entries, advances, month), 0.0001)
    }

    @Test
    fun aFullyRepaidAdvanceDeductsNothingFromThePay() = runBlocking {
        val month = YearMonth.of(2026, 2)
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 2, 2)), dayRate = 400.0))
        repo.saveAdvance(
            WorkAdvanceEntity(
                epochDay = day(LocalDate.of(2026, 2, 3)),
                amount = 250.0,
                repaidAmount = 250.0
            )
        )

        val advances = repo.allAdvances()
        assertEquals(0.0, WorkPay.advancesIn(advances, month), 0.0001)
        assertEquals(400.0, WorkPay.payableExpected(repo.all(), advances, month), 0.0001)
    }

    @Test
    fun thePeriodIsTheWholeCalendarMonthAndBoundariesDoNotBleed() = runBlocking {
        val january = YearMonth.of(2026, 1)
        val february = YearMonth.of(2026, 2)
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 1, 1)), dayRate = 100.0))
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 1, 31)), dayRate = 200.0))
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 2, 1)), dayRate = 900.0))

        val entries = repo.all()
        assertEquals("١ يناير و٣١ يناير بس", 300.0, WorkPay.expectedFor(entries, january), 0.0001)
        assertEquals("١ فبراير لوحده", 900.0, WorkPay.expectedFor(entries, february), 0.0001)
        assertEquals(2, WorkPay.daysIn(entries, january))
        assertEquals(1, WorkPay.daysIn(entries, february))

        // يوم القبض ٣: الفترة المدفوعة في ٣ فبراير هي يناير، وفي ٤ فبراير تبقى فبراير.
        assertEquals(january, WorkPay.periodForPayday(LocalDate.of(2026, 2, 2), 3))
        assertEquals(january, WorkPay.periodForPayday(LocalDate.of(2026, 2, 3), 3))
        assertEquals(february, WorkPay.periodForPayday(LocalDate.of(2026, 2, 4), 3))
    }

    @Test
    fun readingThePayTwiceNeverDeductsTwiceAndRestDaysAreFree() = runBlocking {
        val month = YearMonth.of(2026, 3)
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 3, 2)), dayRate = 300.0))
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 3, 3)), isRest = true))
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 3, 4)), isAbsent = true))
        repo.saveAdvance(WorkAdvanceEntity(epochDay = day(LocalDate.of(2026, 3, 5)), amount = 50.0))

        val first = WorkPay.payableExpected(repo.all(), repo.allAdvances(), month)
        val second = WorkPay.payableExpected(repo.all(), repo.allAdvances(), month)
        val third = WorkPay.payableExpected(repo.all(), repo.allAdvances(), month)

        assertEquals("يوم شغل واحد بس بأجر", 300.0, WorkPay.expectedFor(repo.all(), month), 0.0001)
        assertEquals("الراحة والغياب بأجر صفر ومش بيتخصموا مرتين", 250.0, first, 0.0001)
        assertEquals(first, second, 0.0001)
        assertEquals(first, third, 0.0001)
        assertEquals("السلفة اتخصمت مرة واحدة", 1, repo.allAdvances().size)
    }

    @Test
    fun shortfallAppearsSeparatelyWhenAdvancesExceedThePeriodPay() = runBlocking {
        val month = YearMonth.of(2026, 4)
        repo.save(WorkEntryEntity(epochDay = day(LocalDate.of(2026, 4, 6)), dayRate = 100.0))
        repo.saveAdvance(WorkAdvanceEntity(epochDay = day(LocalDate.of(2026, 4, 7)), amount = 400.0))

        val entries = repo.all()
        val advances = repo.allAdvances()
        assertEquals("المتوقع القابل للعرض مش سالب", 0.0, WorkPay.payableExpected(entries, advances, month), 0.0001)
        assertEquals("النقص منفصل ومعلن", 300.0, WorkPay.shortfall(entries, advances, month), 0.0001)
    }
}
