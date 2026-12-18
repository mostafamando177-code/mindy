package com.mindy.app

import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.util.WorkPay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * سلسلة الحضور: حضور بس، على وظيفة واحدة، الراحة لا تزيد ولا تقطع، الغياب يقطع،
 * واليوم الواحد بيتحسب مرة واحدة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class WorkStreakTest {

    private val container get() = MindyApp.instance.container

    /** كل الأيام شغل: عشان الاختبار ما يتوقفش على يوم الأسبوع. */
    private val everyDay = WorkSchedule(
        enabled = true,
        days = setOf(1, 2, 3, 4, 5, 6, 7),
        startMinute = 9 * 60,
        endMinute = 17 * 60
    )

    private fun day(date: String): Long = LocalDate.parse(date).toEpochDay()

    private val today = LocalDate.of(2026, 12, 17)

    @Test
    fun anExplicitAbsenceBreaksTheChain() {
        val recorded = setOf(day("2026-12-16"), day("2026-12-15"), day("2026-12-13"), day("2026-12-12"))
        val absent = setOf(day("2026-12-14"))

        val streak = WorkPay.streak(recorded, everyDay, today, absentDays = absent)

        assertEquals("الغياب قطع السلسلة عند يومين", 2, streak)
    }

    @Test
    fun aRecordedRestNeitherCountsNorBreaks() {
        val recorded = setOf(day("2026-12-16"), day("2026-12-14"), day("2026-12-13"))
        val rest = setOf(day("2026-12-15"))

        val streak = WorkPay.streak(recorded, everyDay, today, restDays = rest)

        assertEquals("الراحة ما زادتش وما قطعتش", 3, streak)
    }

    @Test
    fun anUnrecordedScheduledDayBreaksButTodayDoesNot() {
        val recorded = setOf(day("2026-12-16"), day("2026-12-15"))

        assertEquals("النهاردة لسه ما انتهاش، مش بيقطع", 2, WorkPay.streak(recorded, everyDay, today))
        assertEquals(
            "يوم مجدول فات من غير تسجيل بيقطع",
            0,
            WorkPay.streak(recorded, everyDay, LocalDate.of(2026, 12, 18))
        )
    }

    @Test
    fun oneDayCountsOnceHoweverManyRowsExist() {
        val recorded = setOf(day("2026-12-16"))
        val withDuplicates = recorded + recorded

        assertEquals(1, WorkPay.streak(withDuplicates, everyDay, today))
    }

    @Test
    fun twoJobsOnTheSameDayKeepTheirOwnDays() = runBlocking {
        val repo = container.workRepo
        repo.all().forEach { repo.delete(it.id) }
        val school = container.jobRepo.save(JobEntity(name = "المدرسة", workDays = "7,1,2,3,4", usesDefaultName = false))
        val cafe = container.jobRepo.save(JobEntity(name = "الكافيه", workDays = "7,1,2,3,4", usesDefaultName = false))
        val shared = day("2026-12-16")

        repo.save(WorkEntryEntity(epochDay = shared, dayRate = 300.0, jobId = school))
        repo.save(WorkEntryEntity(epochDay = day("2026-12-15"), dayRate = 300.0, jobId = school))
        repo.save(WorkEntryEntity(epochDay = shared, dayRate = 200.0, jobId = cafe, isAbsent = true))

        val all = repo.all()
        val schoolDays = all.filter { it.jobId == school && !it.isRest && !it.isAbsent }.map { it.epochDay }.toSet()
        val cafeDays = all.filter { it.jobId == cafe && !it.isRest && !it.isAbsent }.map { it.epochDay }.toSet()
        val cafeAbsent = all.filter { it.jobId == cafe && it.isAbsent }.map { it.epochDay }.toSet()

        assertEquals("المدرسة عندها يومين", 2, WorkPay.streak(schoolDays, everyDay, today, absentDays = emptySet()))
        assertEquals("غياب الكافيه مش حضور", 0, cafeDays.size)
        assertEquals(
            "غياب الكافيه بيقطع سلسلتها هي بس",
            0,
            WorkPay.streak(cafeDays, everyDay, today, absentDays = cafeAbsent)
        )
        assertTrue("غياب وظيفة مش بيخص التانية", day("2026-12-16") in cafeAbsent)
        assertFalse(day("2026-12-16") in cafeDays)
    }
}
