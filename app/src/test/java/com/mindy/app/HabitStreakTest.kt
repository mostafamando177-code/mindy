package com.mindy.app

import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.HabitLogEntity
import com.mindy.app.data.repo.HabitWithLogs
import com.mindy.app.util.Dates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitStreakTest {

    private fun habit() = HabitEntity(id = 1, name = "قراءة")

    @Test
    fun emptyLogsGiveZeroStreak() {
        val item = HabitWithLogs(habit(), emptyList())
        assertEquals(0, item.currentStreak())
        assertEquals(0, item.completionRate(30))
        assertFalse(item.isCompletedToday())
    }

    @Test
    fun streakCountsUpToToday() {
        val today = Dates.epochDay()
        val logs = listOf(today, today - 1, today - 2).map {
            HabitLogEntity(habitId = 1, epochDay = it)
        }
        val item = HabitWithLogs(habit(), logs)
        assertEquals(3, item.currentStreak())
        assertTrue(item.isCompletedToday())
        assertEquals(3, item.bestStreak())
    }

    @Test
    fun streakAllowsYesterdayWhenTodayNotDone() {
        val today = Dates.epochDay()
        val logs = listOf(today - 1, today - 2).map { HabitLogEntity(habitId = 1, epochDay = it) }
        val item = HabitWithLogs(habit(), logs)
        assertEquals(2, item.currentStreak())
        assertFalse(item.isCompletedToday())
    }

    @Test
    fun completionRateOverWindow() {
        val today = Dates.epochDay()
        val logs = (0 until 5).map { HabitLogEntity(habitId = 1, epochDay = today - it) }
        val item = HabitWithLogs(habit(), logs)
        assertEquals(16, item.completionRate(30))
        assertEquals(5, item.doneInLast(7))
    }
}
