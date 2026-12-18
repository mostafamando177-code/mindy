package com.mindy.app

import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.util.JobScheduleResolver
import kotlinx.coroutines.flow.first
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

/**
 * وردية بتعدّي نص الليل: ٦م–١٢ص بتتخزن زي ما هي، طولها ٦ ساعات، وماب تتصلّحش لوحدها لساعة.
 *
 * القاعدة الوحيدة المرفوضة: بداية = نهاية (وردية بطول صفر).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class OvernightShiftTest {

    private val container get() = MindyApp.instance.container

    private fun schedule(start: Int, end: Int) = WorkSchedule(
        enabled = true,
        days = setOf(7, 1, 2, 3, 4),
        startMinute = start,
        endMinute = end
    )

    @Test
    fun sixPmToMidnightIsSixHoursAndSurvivesNormalization() {
        val evening = schedule(18 * 60, 0)
        assertTrue(evening.isOvernight)
        assertEquals(360, evening.durationMinutes())
        assertEquals("6 ساعات", evening.durationLabel())
        assertEquals("النهاية ٠ (نص الليل) بتفضل زي ما هي", 0, evening.normalized().endMinute)
        assertEquals("البداية ٦م بتفضل زي ما هي", 18 * 60, evening.normalized().startMinute)
        assertNull("مفيش خطأ على وردية بتعدّي نص الليل", evening.validationError())
    }

    @Test
    fun eightPmToFourAmIsEightHours() {
        val night = schedule(20 * 60, 4 * 60)
        assertTrue(night.isOvernight)
        assertEquals(480, night.durationMinutes())
        assertEquals(8, night.durationMinutes() / 60)
    }

    @Test
    fun longerOvernightShiftsAreNotAssumedToBeSixHours() {
        val long = schedule(18 * 60, 4 * 60)
        assertTrue(long.isOvernight)
        assertEquals("٦م–٤ص = ١٠ ساعات", 600, long.durationMinutes())
        assertEquals("10 ساعات", long.durationLabel())

        val short = schedule(22 * 60, 2 * 60)
        assertTrue(short.isOvernight)
        assertEquals("١٠م–٢ص = ٤ ساعات", 240, short.durationMinutes())
        assertEquals("4 ساعات", short.durationLabel())
    }

    @Test
    fun twoJobsWithDifferentOvernightRangesKeepTheirOwnHours() {
        val cafe = JobEntity(name = "الكافيه", workDays = "7,1,2,3,4", startMinute = 18 * 60, endMinute = 0, paydayDay = 3)
        val warehouse = JobEntity(name = "المخزن", workDays = "7,1,2,3,4", startMinute = 20 * 60, endMinute = 4 * 60, paydayDay = 7)
        val fallback = schedule(9 * 60, 17 * 60)

        val cafeSchedule = JobScheduleResolver.schedule(cafe, fallback)
        val warehouseSchedule = JobScheduleResolver.schedule(warehouse, fallback)

        assertEquals(360, cafeSchedule.durationMinutes())
        assertEquals(480, warehouseSchedule.durationMinutes())
        assertEquals(18 * 60, cafeSchedule.startMinute)
        assertEquals(0, cafeSchedule.endMinute)
        assertEquals(20 * 60, warehouseSchedule.startMinute)
        assertEquals(4 * 60, warehouseSchedule.endMinute)
        assertEquals("كل وظيفة لسه على مواعيدها", cafeSchedule.endMinute, JobScheduleResolver.schedule(cafe, fallback).endMinute)
    }

    @Test
    fun theOrdinaryNineToFiveIsUnchanged() {
        val day = schedule(9 * 60, 17 * 60)
        assertFalse(day.isOvernight)
        assertEquals(480, day.durationMinutes())
        assertEquals("8 ساعات", day.durationLabel())
        assertEquals(17 * 60, day.normalized().endMinute)
        assertTrue(day.isValid)
    }

    @Test
    fun aZeroLengthShiftIsTheOnlyRejectedCase() {
        val zero = schedule(18 * 60, 18 * 60)
        assertEquals(0, zero.durationMinutes())
        assertFalse(zero.isValid)
        assertEquals("مدة الشغل لازم تكون أكبر من صفر.", zero.validationError())
        assertFalse("وردية بطول صفر مش بتعدّي نص الليل", zero.isOvernight)
    }

    @Test
    fun theSavedScheduleRoundTripsThroughSettingsAsAnOvernightShift() = runBlocking {
        container.settings.setWorkEnabled(true)
        container.settings.setWorkDays("7,1,2,3,4")
        container.settings.setWorkHours(18 * 60, 0)

        val saved = container.settings.settings.first().workSchedule

        assertEquals(18 * 60, saved.startMinute)
        assertEquals("النهاية اتخزنت ٠ وماتغيّرتش", 0, saved.endMinute)
        assertTrue(saved.isOvernight)
        assertEquals(360, saved.durationMinutes())
    }

    @Test
    fun aJobWithAnOvernightShiftKeepsItsHoursInTheResolvedSchedule() {
        val job = JobEntity(
            name = "الكافيه",
            workDays = "7,1,2,3,4",
            startMinute = 18 * 60,
            endMinute = 0,
            paydayDay = 3
        )

        val resolved = JobScheduleResolver.schedule(job, schedule(9 * 60, 17 * 60))

        assertEquals(18 * 60, resolved.startMinute)
        assertEquals(0, resolved.endMinute)
        assertEquals(360, resolved.durationMinutes())
    }

    @Test
    fun anOvernightShiftIsAttributedToTheDayItStarts() = runBlocking {
        val day = LocalDate.of(2026, 12, 17)
        val jobId = container.jobRepo.ensureDefaultJob()
        val repo = container.workRepo
        repo.all().forEach { repo.delete(it.id) }

        repo.save(
            WorkEntryEntity(
                epochDay = day.toEpochDay(),
                checkInMinute = 18 * 60,
                checkOutMinute = 0,
                dayRate = 300.0,
                jobId = jobId
            )
        )

        val saved = repo.byDayForJob(jobId, day.toEpochDay())
        assertEquals("السجل على يوم البداية", day.toEpochDay(), saved!!.epochDay)
        assertEquals(18 * 60, saved.checkInMinute)
        assertEquals(0, saved.checkOutMinute)
        assertNull("مفيش سجل تاني على اليوم اللي بعده", repo.byDayForJob(jobId, day.plusDays(1).toEpochDay()))
    }
}
