package com.mindy.app

import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.HabitLogEntity
import com.mindy.app.data.prefs.TimerState
import com.mindy.app.data.repo.HabitWithLogs
import com.mindy.app.reminder.TimerDecision
import com.mindy.app.reminder.TimerRecovery
import com.mindy.app.util.Dates
import com.mindy.app.util.HabitSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HabitScheduleTest {

    private fun daily(days: String = "") = HabitEntity(id = 1, name = "قراءة", frequency = "DAILY", daysOfWeek = days)
    private fun weekly(target: Int) = HabitEntity(id = 2, name = "رياضة", frequency = "WEEKLY", targetPerWeek = target)

    @Test
    fun parsesAndEncodesDays() {
        assertEquals(setOf(1, 3, 6), HabitSchedule.parseDays("6,3,1"))
        assertEquals(setOf(1, 3, 6), HabitSchedule.parseDays(" 1 , 3 , 6 "))
        assertEquals(emptySet<Int>(), HabitSchedule.parseDays(""))
        assertEquals(emptySet<Int>(), HabitSchedule.parseDays("9,0,abc"))
        assertEquals("1,3,6", HabitSchedule.encodeDays(setOf(6, 1, 3)))
    }

    @Test
    fun emptyDaysMeansEveryDay() {
        val habit = daily("")
        for (day in 1..7) {
            assertTrue(HabitSchedule.isScheduledOn(habit, LocalDate.of(2026, 3, day)))
        }
    }

    @Test
    fun onlySelectedWeekdaysAreScheduled() {
        // 2026-03-16 يوم الاثنين (ISO 1) و 2026-03-18 الأربعاء (ISO 3)
        val habit = daily("1,3")
        assertTrue(HabitSchedule.isScheduledOn(habit, LocalDate.of(2026, 3, 16)))
        assertFalse(HabitSchedule.isScheduledOn(habit, LocalDate.of(2026, 3, 17)))
        assertTrue(HabitSchedule.isScheduledOn(habit, LocalDate.of(2026, 3, 18)))
    }

    @Test
    fun weeklyHabitIsScheduledEveryDay() {
        val habit = weekly(3)
        assertTrue(HabitSchedule.isScheduledOn(habit, LocalDate.of(2026, 3, 17)))
    }

    @Test
    fun expectedDaysInRangeForSelectedWeekdays() {
        val habit = daily("1,3")
        // أسبوع كامل: الاثنين والأربعاء فقط
        val from = LocalDate.of(2026, 3, 14).toEpochDay()
        val to = LocalDate.of(2026, 3, 20).toEpochDay()
        assertEquals(2, HabitSchedule.expectedInRange(habit, from, to))
    }

    @Test
    fun expectedDaysForEveryDayHabit() {
        val habit = daily("")
        val from = LocalDate.of(2026, 3, 14).toEpochDay()
        val to = LocalDate.of(2026, 3, 20).toEpochDay()
        assertEquals(7, HabitSchedule.expectedInRange(habit, from, to))
    }

    @Test
    fun expectedDaysForWeeklyTarget() {
        val habit = weekly(4)
        val from = LocalDate.of(2026, 3, 14).toEpochDay()
        val to = LocalDate.of(2026, 3, 20).toEpochDay()
        assertEquals(4, HabitSchedule.expectedInRange(habit, from, to))
        val monthFrom = LocalDate.of(2026, 3, 1).toEpochDay()
        val monthTo = LocalDate.of(2026, 3, 31).toEpochDay()
        assertTrue(HabitSchedule.expectedInRange(habit, monthFrom, monthTo) >= 16)
    }

    @Test
    fun labelsDescribeTheSchedule() {
        assertEquals("كل يوم", HabitSchedule.label(daily("")))
        assertEquals("3 مرات أسبوعيًا", HabitSchedule.label(weekly(3)))
        assertEquals("الاثنين، الأربعاء", HabitSchedule.label(daily("1,3")))
    }

    @Test
    fun completionRateUsesScheduledDaysNotCalendarDays() {
        val today = Dates.epochDay()
        // عادة مجدولة يومين أسبوعيًا، أُنجزت في يوم واحد من آخر ٧ أيام
        val item = HabitWithLogs(
            daily("1,3"),
            listOf(HabitLogEntity(habitId = 1, epochDay = today))
        )
        val expected = item.expectedInLast(7)
        assertTrue(expected in 1..3)
        assertTrue(item.completionRate(7) > 0)
    }

    @Test
    fun timerRecoveryResumesRunningCountdown() {
        val now = 1_000_000L
        val state = TimerState(countdownEndAt = now + 60_000, countdownTotalSec = 1500, countdownLabel = "مؤقت")
        val decision = TimerRecovery.decideCountdown(state, now)
        assertTrue(decision is TimerDecision.Resume)
        decision as TimerDecision.Resume
        assertEquals(now + 60_000, decision.endAt)
        assertEquals(1500, decision.plannedSeconds)
    }

    @Test
    fun timerRecoveryFinishesExpiredCountdown() {
        val now = 2_000_000L
        val state = TimerState(countdownEndAt = now - 10_000, countdownTotalSec = 600)
        val decision = TimerRecovery.decideCountdown(state, now)
        assertTrue(decision is TimerDecision.Finish)
        decision as TimerDecision.Finish
        assertEquals(600, decision.plannedSeconds)
        assertEquals(now - 10_000 - 600_000, decision.startedAt)
    }

    @Test
    fun timerRecoveryIgnoresIdleState() {
        assertTrue(TimerRecovery.decideCountdown(TimerState(), 5L) is TimerDecision.None)
        assertTrue(TimerRecovery.decidePomodoro(TimerState(), 5L) is TimerDecision.None)
    }

    @Test
    fun timerRecoveryHandlesPomodoroPhases() {
        val now = 3_000_000L
        val running = TimerState(
            pomodoroEndAt = now + 30_000,
            pomodoroPhase = "break",
            pomodoroTotalSec = 300,
            pomodoroStartedAt = now - 270_000
        )
        val resume = TimerRecovery.decidePomodoro(running, now)
        assertTrue(resume is TimerDecision.Resume)
        assertEquals(now - 270_000, (resume as TimerDecision.Resume).startedAt)

        val expired = running.copy(pomodoroEndAt = now - 1)
        val finish = TimerRecovery.decidePomodoro(expired, now)
        assertTrue(finish is TimerDecision.Finish)
        assertEquals(300, (finish as TimerDecision.Finish).plannedSeconds)
    }
}
