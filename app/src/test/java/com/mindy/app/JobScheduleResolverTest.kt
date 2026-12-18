package com.mindy.app

import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.util.JobScheduleResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * أولوية جدول العمل ويوم القبض: الوظيفة المختارة بتحكم، والإعدادات العامة هي الاحتياطي،
 * وأي قيمة غلط في الوظيفة بترجع للإعدادات بدل ما تكسر الحساب.
 */
class JobScheduleResolverTest {

    private val fallbackSchedule = WorkSchedule(
        enabled = true,
        days = setOf(7, 1, 2, 3, 4),
        startMinute = 9 * 60,
        endMinute = 17 * 60
    )

    private fun job(
        workDays: String = "7,1,2,3,4",
        start: Int = 9 * 60,
        end: Int = 17 * 60,
        payday: Int = 3
    ) = JobEntity(name = "وظيفة", workDays = workDays, startMinute = start, endMinute = end, paydayDay = payday)

    @Test
    fun withoutAJobTheSettingsWin() {
        assertEquals(25, JobScheduleResolver.paydayDay(null, 25))
        assertEquals(fallbackSchedule, JobScheduleResolver.schedule(null, fallbackSchedule))
    }

    @Test
    fun theJobPaydayOverridesTheGlobalOne() {
        assertEquals(28, JobScheduleResolver.paydayDay(job(payday = 28), 25))
    }

    @Test
    fun anImpossiblePaydayFallsBackInsteadOfBreaking() {
        assertEquals(25, JobScheduleResolver.paydayDay(job(payday = 0), 25))
        assertEquals(25, JobScheduleResolver.paydayDay(job(payday = 40), 25))
    }

    @Test
    fun theJobWorkDaysAndHoursOverrideTheSettings() {
        val schedule = JobScheduleResolver.schedule(
            job(workDays = "1,3,5", start = 10 * 60, end = 18 * 60),
            fallbackSchedule
        )
        assertEquals(setOf(1, 3, 5), schedule.days)
        assertEquals(10 * 60, schedule.startMinute)
        assertEquals(18 * 60, schedule.endMinute)
        assertTrue(schedule.enabled)
    }

    @Test
    fun emptyOrGarbageDaysFallBackToTheSettingsDays() {
        assertEquals(fallbackSchedule.days, JobScheduleResolver.schedule(job(workDays = ""), fallbackSchedule).days)
        assertEquals(fallbackSchedule.days, JobScheduleResolver.schedule(job(workDays = "x,9,0"), fallbackSchedule).days)
    }

    @Test
    fun outOfRangeHoursFallBackToTheSettings() {
        val schedule = JobScheduleResolver.schedule(job(start = -5, end = 5000), fallbackSchedule)
        assertEquals(fallbackSchedule.startMinute, schedule.startMinute)
        assertEquals(fallbackSchedule.endMinute, schedule.endMinute)
    }
}
