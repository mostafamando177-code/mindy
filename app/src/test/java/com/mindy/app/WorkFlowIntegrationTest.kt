package com.mindy.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.data.repo.WorkRepository
import com.mindy.app.util.WorkPay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/**
 * مسار كامل على قاعدة بيانات حقيقية: تسجيل حضور ثم تعديل يوم فات إلى راحة ثم إرجاعه،
 * مع إعادة حساب الاستريك والمتوقع، وتأكيد عدم تكرار الصف وعدم الخصم مرتين.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class WorkFlowIntegrationTest {

    private lateinit var db: MindyDatabase
    private lateinit var repo: WorkRepository
    private val schedule = WorkSchedule(enabled = true, days = setOf(7, 1, 2, 3, 4))
    private val period = YearMonth.of(2026, 11)
    private val day1 = LocalDate.of(2026, 11, 2)
    private val day2 = LocalDate.of(2026, 11, 3)
    private val day3 = LocalDate.of(2026, 11, 4)
    private val today = LocalDate.of(2026, 11, 5)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java).allowMainThreadQueries().build()
        repo = WorkRepository(db.workDao(), db.workAdvanceDao())
    }

    @After
    fun tearDown() { db.close() }

    private fun entries() = runBlocking { repo.all() }
    private fun advances() = runBlocking { repo.allAdvances() }
    private fun streak(): Int = WorkPay.streak(
        recordedDays = entries().filter { !it.isRest }.map { it.epochDay }.toSet(),
        schedule = schedule,
        today = today,
        restDays = entries().filter { it.isRest }.map { it.epochDay }.toSet()
    )

    @Test
    fun pastDayEditsRecalculateStreakAndNetWithoutDuplicateDeduction() = runBlocking {
        listOf(day1, day2, day3).forEach { day ->
            repo.save(WorkEntryEntity(epochDay = day.toEpochDay(), checkInMinute = 540, checkOutMinute = 1020, dayRate = 300.0))
        }
        assertEquals(3, entries().size)
        assertEquals(3, streak())
        assertEquals(900.0, WorkPay.expectedFor(entries(), period), 0.001)

        repo.save(WorkEntryEntity(epochDay = day2.toEpochDay(), dayRate = 0.0, isRest = true))
        assertEquals(3, entries().size)
        assertEquals(600.0, WorkPay.expectedFor(entries(), period), 0.001)
        assertEquals(1, WorkPay.restDaysIn(entries(), period))
        assertEquals(2, WorkPay.daysIn(entries(), period))
        // يوم الراحة لا يُحسب يومًا، لكنه لا يقطع السلسلة: لولا تسجيله كانت السلسلة 1
        assertEquals(2, streak())
        assertEquals(
            1,
            WorkPay.streak(
                recordedDays = entries().filter { !it.isRest }.map { it.epochDay }.toSet(),
                schedule = schedule,
                today = today,
                restDays = emptySet()
            )
        )

        repo.save(WorkEntryEntity(epochDay = day2.toEpochDay(), checkInMinute = 600, checkOutMinute = 1080, dayRate = 300.0))
        assertEquals(3, entries().size)
        assertEquals(900.0, WorkPay.expectedFor(entries(), period), 0.001)
        assertEquals(0, WorkPay.restDaysIn(entries(), period))
        assertEquals(3, streak())
    }

    @Test
    fun advanceIsDeductedOnceAndShortfallIsSeparate() = runBlocking {
        listOf(day1, day2, day3).forEach { day ->
            repo.save(WorkEntryEntity(epochDay = day.toEpochDay(), dayRate = 300.0))
        }
        repo.saveAdvance(WorkAdvanceEntity(epochDay = day2.toEpochDay(), amount = 150.0, note = "سلفة"))

        assertEquals(900.0, WorkPay.expectedFor(entries(), period), 0.001)
        assertEquals(150.0, WorkPay.advancesIn(advances(), period), 0.001)
        assertEquals(750.0, WorkPay.payableExpected(entries(), advances(), period), 0.001)
        assertEquals(0.0, WorkPay.shortfall(entries(), advances(), period), 0.001)

        repo.saveAdvance(WorkAdvanceEntity(epochDay = day3.toEpochDay(), amount = 900.0, note = "سلفة كبيرة"))
        assertEquals(1050.0, WorkPay.advancesIn(advances(), period), 0.001)
        assertEquals(0.0, WorkPay.payableExpected(entries(), advances(), period), 0.001)
        assertEquals(150.0, WorkPay.shortfall(entries(), advances(), period), 0.001)
    }

    @Test
    fun restDayReducesTheEstimateByExactlyOneDay() = runBlocking {
        listOf(day1, day2, day3).forEach { day ->
            repo.save(WorkEntryEntity(epochDay = day.toEpochDay(), dayRate = 250.0))
        }
        val before = WorkPay.payableExpected(entries(), advances(), period)
        repo.save(WorkEntryEntity(epochDay = day3.toEpochDay(), dayRate = 0.0, isRest = true))
        val after = WorkPay.payableExpected(entries(), advances(), period)
        assertEquals(250.0, before - after, 0.001)
    }
}
